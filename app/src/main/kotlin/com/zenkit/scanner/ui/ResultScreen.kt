package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.domain.ContactActionParser
import com.zenkit.scanner.domain.ContactInfo
import com.zenkit.scanner.domain.EmailInfo
import com.zenkit.scanner.domain.ExternalActionPrompt
import com.zenkit.scanner.domain.ScanContentRisk
import com.zenkit.scanner.domain.ScanContentType
import com.zenkit.scanner.domain.ScanLinkInspector
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.domain.SmsInfo
import com.zenkit.scanner.domain.WifiCredentials
import com.zenkit.scanner.domain.WifiQrParser
import com.zenkit.scanner.ui.components.RevealOnEnter
import com.zenkit.scanner.ui.components.ScannerBackdrop
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 扫描结果页：展示码制/类型与原始内容，提供复制、打开链接、分享与继续扫描。 */
@Composable
fun ResultScreen(
    result: ScanResult,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onCopyPassword: (String) -> Unit,
    onOpenWifiSettings: () -> Unit,
    onSaveContact: (ContactInfo) -> Unit,
    onDial: (String) -> Unit,
    onSendSms: (SmsInfo) -> Unit,
    onSendEmail: (EmailInfo) -> Unit,
    onOpenLink: () -> Unit,
    onShare: () -> Unit,
    onScanAgain: () -> Unit,
    alternatives: List<ScanResult> = emptyList(),
    onSelectAlternative: (ScanResult) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    val revealKey = result
    val contentType = result.contentType
    val wifi = if (contentType == ScanContentType.WIFI) WifiQrParser.parse(result.rawText) else null
    val contact = if (contentType == ScanContentType.CONTACT) ContactActionParser.parseVCard(result.rawText) else null
    val phone = if (contentType == ScanContentType.PHONE) ContactActionParser.parsePhone(result.rawText) else null
    val sms = if (contentType == ScanContentType.SMS) ContactActionParser.parseSms(result.rawText) else null
    val email = if (contentType == ScanContentType.EMAIL) ContactActionParser.parseEmail(result.rawText) else null
    val hasContentDetails = wifi != null || contact != null || phone != null || sms != null || email != null
    val linkInspection = if (contentType == ScanContentType.WEB_LINK) {
        ScanLinkInspector.inspect(result.rawText)
    } else {
        null
    }
    val contactTarget = contact?.let { it.name ?: it.primaryPhone ?: it.primaryEmail }

    // 外部动作（打开链接 / 连接 Wi-Fi / 保存联系人 / 拨号 / 短信 / 邮件）一律先弹确认，复制与分享不拦截
    var pending by remember { mutableStateOf<PendingExternalAction?>(null) }
    val askExternal: (ExternalActionPrompt, () -> Unit) -> Unit = { prompt, action ->
        pending = PendingExternalAction(prompt, action)
    }
    val requestWifi = {
        val prompt = ScanContentRisk.actionPrompt(ScanContentType.WIFI, wifi?.ssid)
        if (prompt != null) askExternal(prompt, onOpenWifiSettings)
    }
    val requestLink = { askExternal(ScanContentRisk.linkPromptFor(result.rawText), onOpenLink) }

    ScannerBackdrop(modifier = modifier) {
        pending?.let { item ->
            ExternalConfirmDialog(
                prompt = item.prompt,
                onConfirm = {
                    pending = null
                    item.action()
                },
                onDismiss = { pending = null },
            )
        }
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .systemBarsPadding(),
            ) {
                // 顶部栏
                RevealOnEnter(key = revealKey, index = 0, offsetY = 14.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .pressClickable(pressedScale = 0.90f, onClick = onBack)
                                .background(palette.surface)
                                .border(1.dp, palette.hairline, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ScannerIcons.Back,
                                contentDescription = "返回",
                                modifier = Modifier.size(20.dp),
                                tint = palette.text,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "扫描结果",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.text,
                            )
                            Text(
                                text = "本机识别 · 未上传",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(6.dp))

                    // 码制与内容类型胶囊
                    RevealOnEnter(key = revealKey, index = 1, offsetY = 18.dp) {
                        Box(
                            modifier = Modifier
                                .clip(ScannerShapes.Badge)
                                .background(
                                    Brush.horizontalGradient(listOf(palette.accentSoft, palette.accentSoftEnd)),
                                )
                                .border(1.dp, palette.accent.copy(alpha = 0.14f), ScannerShapes.Badge)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = result.badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onAccentSoft,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 类型与风险提示
                    RevealOnEnter(key = revealKey, index = 1, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ScannerShapes.Control)
                                .background(palette.surfaceAlt)
                                .border(1.dp, palette.hairline, ScannerShapes.Control)
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentSoft)
                                    .border(1.dp, palette.hairline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = ScannerIcons.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                    tint = palette.onAccentSoft,
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "类型与风险提示 · ${contentType.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.text,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = ScanContentRisk.notice(contentType),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.body,
                                )
                                linkInspection?.let { inspection ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "链接目标：${inspection.targetLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.text,
                                    )
                                    inspection.warnings.forEach { warning ->
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "· $warning",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.danger,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 同一图片中的其他码
                    if (alternatives.size > 1) {
                        Spacer(Modifier.height(12.dp))
                        RevealOnEnter(key = revealKey, index = 2, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "同一图片中的其他结果（${alternatives.size}）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.muted,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    alternatives.forEach { item ->
                                        val selected = item == result
                                        Column(
                                            modifier = Modifier
                                                .widthIn(max = 220.dp)
                                                .clip(ScannerShapes.Row)
                                                .pressClickable(
                                                    enabled = !selected,
                                                    pressedScale = 0.97f,
                                                    onClick = { onSelectAlternative(item) },
                                                )
                                                .background(if (selected) palette.accentSoft else palette.surface)
                                                .border(1.dp, palette.hairline, ScannerShapes.Row)
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                        ) {
                                            Text(
                                                text = item.badgeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accentText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = item.rawText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) palette.onAccentSoft else palette.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 识别内容卡片
                    RevealOnEnter(key = revealKey, index = 2, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ScannerShapes.Panel)
                                .background(palette.surface)
                                .border(1.dp, palette.hairline, ScannerShapes.Panel)
                                .padding(18.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = ScannerIcons.Scan,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                        tint = palette.onAccentSoft,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "识别内容",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.text,
                                    )
                                    Text(
                                        text = "长按可选择部分文字",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.muted,
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ScannerShapes.Tile)
                                    .background(palette.surfaceAlt)
                                    .border(1.dp, palette.hairline, ScannerShapes.Tile)
                                    .padding(14.dp),
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = result.rawText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.text,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Wi-Fi 信息卡片
                    if (wifi != null) {
                        RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                            WifiDetailCard(
                                wifi = wifi,
                                onCopyPassword = onCopyPassword,
                                onOpenWifiSettings = requestWifi,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (contact != null) {
                        RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                            ContentDetailCard(
                                title = "联系人信息",
                                subtitle = "点按下方「保存联系人」可填入系统通讯录",
                                icon = ScannerIcons.Person,
                                rows = buildList {
                                    contact.name?.let { add("姓名" to it) }
                                    contact.primaryPhone?.let { add("电话" to it) }
                                    if (contact.phones.size > 1) {
                                        add("其他电话" to contact.phones.drop(1).joinToString("\n"))
                                    }
                                    contact.primaryEmail?.let { add("邮箱" to it) }
                                    if (contact.emails.size > 1) {
                                        add("其他邮箱" to contact.emails.drop(1).joinToString("\n"))
                                    }
                                    contact.org?.let { add("公司" to it) }
                                    contact.title?.let { add("职位" to it) }
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (phone != null) {
                        RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                            ContentDetailCard(
                                title = "电话号码",
                                subtitle = "点按下方「拨打」打开系统拨号盘",
                                icon = ScannerIcons.Phone,
                                rows = listOf("号码" to phone),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (sms != null) {
                        RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                            ContentDetailCard(
                                title = "短信信息",
                                subtitle = "点按下方「发短信」打开系统短信应用",
                                icon = ScannerIcons.Message,
                                rows = buildList {
                                    add("收件号码" to sms.number)
                                    sms.body?.let { add("短信内容" to it) }
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (email != null) {
                        RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                            ContentDetailCard(
                                title = "邮件信息",
                                subtitle = "点按下方「写邮件」打开系统邮件应用",
                                icon = ScannerIcons.Mail,
                                rows = buildList {
                                    add("收件人" to email.address)
                                    email.subject?.let { add("主题" to it) }
                                    email.body?.let { add("正文" to it) }
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // 链接提示
                    if (!hasContentDetails) {
                        RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ScannerShapes.Control)
                                    .background(palette.surfaceAlt)
                                    .border(1.dp, palette.hairline, ScannerShapes.Control)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (result.canOpenLink) palette.accentSoft else palette.surfaceHigh)
                                        .border(1.dp, palette.hairline, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (result.canOpenLink) ScannerIcons.OpenLink else ScannerIcons.Scan,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                        tint = if (result.canOpenLink) palette.onAccentSoft else palette.muted,
                                    )
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (result.canOpenLink) "网页链接" else "非网页链接",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (result.canOpenLink) palette.accentText else palette.text,
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = if (result.canOpenLink) {
                                            "可在浏览器中打开访问。"
                                        } else {
                                            "无法直接打开，可以复制或分享。"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.body,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Spacer(Modifier.height(10.dp))

                    // 快捷操作
                    RevealOnEnter(key = revealKey, index = 4, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(
                                text = "快捷操作",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.muted,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ResultAction(
                                    icon = ScannerIcons.Copy,
                                    label = "复制",
                                    enabled = true,
                                    onClick = onCopy,
                                    modifier = Modifier.weight(1f),
                                )
                                val wifiPassword = wifi?.copyablePassword
                                when {
                                    wifiPassword != null -> ResultAction(
                                        icon = ScannerIcons.Key,
                                        label = "复制密码",
                                        enabled = true,
                                        onClick = { onCopyPassword(wifiPassword) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    wifi != null -> ResultAction(
                                        icon = ScannerIcons.Wifi,
                                        label = "连接 Wi-Fi",
                                        enabled = true,
                                        onClick = requestWifi,
                                        modifier = Modifier.weight(1f),
                                    )
                                    contact != null -> ResultAction(
                                        icon = ScannerIcons.Person,
                                        label = "保存联系人",
                                        enabled = true,
                                        onClick = {
                                            val prompt = ScanContentRisk.actionPrompt(ScanContentType.CONTACT, contactTarget)
                                            if (prompt != null) askExternal(prompt) { onSaveContact(contact) }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    phone != null -> ResultAction(
                                        icon = ScannerIcons.Phone,
                                        label = "拨打",
                                        enabled = true,
                                        onClick = {
                                            val prompt = ScanContentRisk.actionPrompt(ScanContentType.PHONE, phone)
                                            if (prompt != null) askExternal(prompt) { onDial(phone) }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    sms != null -> ResultAction(
                                        icon = ScannerIcons.Message,
                                        label = "发短信",
                                        enabled = true,
                                        onClick = {
                                            val prompt = ScanContentRisk.actionPrompt(ScanContentType.SMS, sms.number)
                                            if (prompt != null) askExternal(prompt) { onSendSms(sms) }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    email != null -> ResultAction(
                                        icon = ScannerIcons.Mail,
                                        label = "写邮件",
                                        enabled = true,
                                        onClick = {
                                            val prompt = ScanContentRisk.actionPrompt(ScanContentType.EMAIL, email.address)
                                            if (prompt != null) askExternal(prompt) { onSendEmail(email) }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    else -> ResultAction(
                                        icon = ScannerIcons.OpenLink,
                                        label = "打开链接",
                                        enabled = result.canOpenLink,
                                        onClick = requestLink,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                ResultAction(
                                    icon = ScannerIcons.Share,
                                    label = "分享",
                                    enabled = true,
                                    onClick = onShare,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }

                // 底部主按钮
                RevealOnEnter(
                    key = revealKey,
                    index = 5,
                    offsetY = 16.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
                    ) {
                        ScannerPillButton(
                            text = "继续扫描",
                            icon = ScannerIcons.Scan,
                            onClick = onScanAgain,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** 待确认的外部动作：确认弹窗文案与确认后执行的动作。 */
private data class PendingExternalAction(
    val prompt: ExternalActionPrompt,
    val action: () -> Unit,
)

@Composable
private fun WifiDetailCard(
    wifi: WifiCredentials,
    onCopyPassword: (String) -> Unit,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ScannerShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ScannerShapes.Panel)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ScannerIcons.Wifi,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = palette.onAccentSoft,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Wi-Fi 信息",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Text(
                    text = "系统不允许应用静默连接，请复制密码或前往系统面板连接",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ScannerShapes.Tile)
                .background(palette.surfaceAlt)
                .border(1.dp, palette.hairline, ScannerShapes.Tile)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoRow(label = "网络名称", value = wifi.ssid)
            InfoRow(label = "密码", value = wifi.password ?: "无密码")
            InfoRow(label = "加密方式", value = wifi.securityLabel)
            if (wifi.hidden) InfoRow(label = "隐藏网络", value = "是")
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val password = wifi.copyablePassword
            if (password != null) {
                ScannerPillButton(
                    text = "复制密码",
                    icon = ScannerIcons.Key,
                    primary = true,
                    onClick = { onCopyPassword(password) },
                    modifier = Modifier.weight(1f),
                )
                ScannerPillButton(
                    text = "去连接",
                    icon = ScannerIcons.Wifi,
                    primary = false,
                    onClick = onOpenWifiSettings,
                    modifier = Modifier.weight(1f),
                )
            } else {
                ScannerPillButton(
                    text = "打开 Wi-Fi 设置",
                    icon = ScannerIcons.Wifi,
                    primary = true,
                    onClick = onOpenWifiSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ContentDetailCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ScannerShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ScannerShapes.Panel)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = palette.onAccentSoft,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ScannerShapes.Tile)
                .background(palette.surfaceAlt)
                .border(1.dp, palette.hairline, ScannerShapes.Tile)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEach { (label, value) -> InfoRow(label = label, value = value) }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalScannerPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ResultAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    Column(
        modifier = modifier
            .clip(ScannerShapes.Row)
            .pressClickable(enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ScannerShapes.Row)
            .padding(horizontal = 6.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) {
                        Brush.linearGradient(listOf(palette.accentSoft, palette.accentSoftEnd))
                    } else {
                        SolidColor(palette.surfaceAlt)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (enabled) palette.onAccentSoft else palette.muted.copy(alpha = 0.55f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) palette.text else palette.muted.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
