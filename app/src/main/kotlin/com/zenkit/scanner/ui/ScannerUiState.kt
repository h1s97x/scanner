package com.zenkit.scanner.ui

import com.zenkit.scanner.domain.ImageScanGroup
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.domain.ScanSettings

data class ScannerUiState(
    val result: ScanResult? = null,
    /** 当前结果是否以连续扫码轻提示展示并自动回到取景；历史回看为 false，展示完整结果页。 */
    val continuousPreview: Boolean = false,
    /** 一图多码待选择的候选结果；非空时展示选择面板。 */
    val resultOptions: List<ScanResult> = emptyList(),
    /** 当前结果所属图片的全部候选结果，用于在结果页内切换同一图片中的其他码。 */
    val resultAlternatives: List<ScanResult> = emptyList(),
    /** 多图批量识别后按图片分组的结果；非空时展示图片结果面板。 */
    val imageScanGroups: List<ImageScanGroup> = emptyList(),
    /** 相册批量识别进度：已处理图片数与本次总数。 */
    val imageScanCompleted: Int = 0,
    val imageScanTotal: Int = 0,
    /** 连续 / 批量扫描模式在当前会话中累积的结果（按内容与码制去重）。 */
    val batchItems: List<ScanResult> = emptyList(),
    val torchOn: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val cameraReady: Boolean = false,
    val cameraError: String? = null,
    val scanningImage: Boolean = false,
    val message: String? = null,
    val settings: ScanSettings = ScanSettings(),
    val zoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    /** 是否已长按锁定对焦与曝光（锁定后点击画面解除）。 */
    val focusLocked: Boolean = false,
    val history: List<ScanResult> = emptyList(),
)
