package com.zenkit.scanner.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.ui.theme.ScannerShapes
import kotlinx.coroutines.delay

/** 扫一扫动效令牌：与首批 ZenKit v2 页面保持同一套时长、缓动与错峰节奏。 */
object ScannerMotion {
    const val FAST_MS = 160
    const val MEDIUM_MS = 260
    const val SLOW_MS = 380
    const val REVEAL_MS = 340
    const val STAGGER_STEP_MS = 36L
    const val STAGGER_MAX_STEPS = 8

    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    val PressSpring = spring<Float>(dampingRatio = 0.55f, stiffness = 520f)
    val SettleSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
}

/** 触感反馈封装：不受全局开关影响时仍尊重系统设置。 */
class ScannerHaptics(private val view: View) {

    /** 轻点控件。 */
    fun tick() {
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }

    /** 识别成功：优先使用系统确认触感，低版本回退到虚拟按键触感。 */
    fun confirm() {
        runCatching {
            val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(feedback)
        }
    }
}

@Composable
fun rememberScannerHaptics(): ScannerHaptics {
    val view = LocalView.current
    return remember(view) { ScannerHaptics(view) }
}

/**
 * 按压回弹 + 水波纹 + 轻触感。推荐顺序：
 * `.clip(shape).pressClickable(...).background(...).border(...).padding(...)`。
 */
fun Modifier.pressClickable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    pressedScale: Float = 0.96f,
    hapticOnClick: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = ScannerMotion.PressSpring,
        label = "pressScale",
    )
    val haptics = rememberScannerHaptics()
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        enabled = enabled,
        role = role,
    ) {
        if (hapticOnClick) haptics.tick()
        onClick()
    }
}

/** 错峰入场：淡入 + 轻微上移；key 变化时重新播放（例如切换拒绝状态或识别结果）。 */
@Composable
fun RevealOnEnter(
    key: Any?,
    modifier: Modifier = Modifier,
    index: Int = 0,
    offsetY: Dp = 24.dp,
    durationMs: Int = ScannerMotion.REVEAL_MS,
    content: @Composable () -> Unit,
) {
    val progress = remember(key) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        delay(index.coerceIn(0, ScannerMotion.STAGGER_MAX_STEPS) * ScannerMotion.STAGGER_STEP_MS)
        progress.animateTo(1f, tween(durationMs, easing = ScannerMotion.StandardEasing))
    }
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * offsetY.toPx()
        },
    ) {
        content()
    }
}

/** 识别图片时的条形加载指示：圆角轨道上滑过暖橙光条。 */
@Composable
fun ScannerLoadingBar(
    track: Color,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "loadingBar")
    val x by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "loadingBarX",
    )
    Canvas(
        modifier = modifier
            .clip(ScannerShapes.Pill)
            .background(track),
    ) {
        val segment = size.width * 0.36f
        val start = size.width * x
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(color.copy(alpha = 0.25f), color, color.copy(alpha = 0.35f)),
                startX = start,
                endX = start + segment,
            ),
            topLeft = Offset(start, 0f),
            size = Size(segment, size.height),
            cornerRadius = CornerRadius(size.height / 2f),
        )
    }
}
