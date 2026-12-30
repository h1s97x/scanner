package com.zenkit.scanner.domain

/** 外部动作二次确认弹窗文案：标题、风险说明与确认按钮。 */
data class ExternalActionPrompt(
    val title: String,
    val message: String,
    val confirmLabel: String,
)

/** 扫描内容的风险提示与外部动作确认策略：先提示、再确认，复制 / 分享等基础能力不受限制。 */
object ScanContentRisk {

    fun notice(type: ScanContentType): String = when (type) {
        ScanContentType.WEB_LINK ->
            "外部网页链接：打开后将离开扫一扫并跳转浏览器，请确认来源可信，谨防钓鱼网站或诱导下载。"
        ScanContentType.WIFI ->
            "Wi-Fi 配置：前往系统面板连接前请核对网络名称，陌生 Wi-Fi 可能被用于窃听或劫持流量。"
        ScanContentType.CONTACT ->
            "联系人信息：保存前请核对姓名、电话与邮箱，避免把陌生联系人写入通讯录。"
        ScanContentType.PHONE ->
            "电话号码：将打开系统拨号盘并预填号码，请核对号码，谨防诈骗或高额吸费电话。"
        ScanContentType.SMS ->
            "短信内容：将打开系统短信应用并预填收件人与内容，发送前请核对，谨防诈骗短信。"
        ScanContentType.EMAIL ->
            "邮件信息：将打开系统邮件应用并预填收件人与内容，发送前请核对收件地址。"
        ScanContentType.TEXT ->
            "普通文本或条码内容：仅提供复制与分享，不会自动打开外部应用或跳转链接。"
    }

    /** 打开链接确认弹窗；传入 target（如 `example.com · HTTPS`）时会在正文前标注目标。 */
    fun openLinkPrompt(target: String? = null): ExternalActionPrompt = ExternalActionPrompt(
        title = "确认打开外部链接？",
        message = withTarget(
            target,
            "即将离开扫一扫并在浏览器中打开该链接。请确认来源可信，警惕钓鱼网站或诱导下载。",
        ),
        confirmLabel = "打开链接",
    )

    /** 结合地址体检结果生成链接确认弹窗：附带目标主机、HTTPS 状态与风险提醒。 */
    fun linkPromptFor(rawText: String): ExternalActionPrompt {
        val inspection = ScanLinkInspector.inspect(rawText) ?: return openLinkPrompt()
        val detail = buildString {
            if (inspection.warnings.isNotEmpty()) {
                append("风险提醒：")
                append(inspection.warnings.joinToString(" "))
                append('\n')
            }
            append("即将离开扫一扫并在浏览器中打开该链接。请确认来源可信，警惕钓鱼网站或诱导下载。")
        }
        return ExternalActionPrompt(
            title = "确认打开外部链接？",
            message = "目标：${inspection.targetLabel}\n$detail",
            confirmLabel = "打开链接",
        )
    }

    /** 外部动作确认弹窗；传入 target（网络名称、联系人、号码、收件地址等）时会在正文前标注目标。 */
    fun actionPrompt(type: ScanContentType, target: String? = null): ExternalActionPrompt? = when (type) {
        ScanContentType.WEB_LINK -> openLinkPrompt(target)
        ScanContentType.WIFI -> ExternalActionPrompt(
            title = "确认前往 Wi-Fi 设置？",
            message = withTarget(
                target,
                "即将打开系统 Wi-Fi 面板或设置页。请核对网络名称后手动连接，应用不会自动连接陌生网络。",
            ),
            confirmLabel = "去连接",
        )
        ScanContentType.CONTACT -> ExternalActionPrompt(
            title = "确认保存联系人？",
            message = withTarget(
                target,
                "即将打开系统联系人编辑页并预填姓名、电话与邮箱。请核对信息后再保存。",
            ),
            confirmLabel = "保存联系人",
        )
        ScanContentType.PHONE -> ExternalActionPrompt(
            title = "确认打开拨号盘？",
            message = withTarget(
                target,
                "即将打开系统拨号盘并预填号码，不会自动拨出。请核对号码，谨防诈骗或高额吸费电话。",
            ),
            confirmLabel = "打开拨号盘",
        )
        ScanContentType.SMS -> ExternalActionPrompt(
            title = "确认打开短信应用？",
            message = withTarget(
                target,
                "即将打开系统短信应用并预填收件人与内容，不会自动发送。请核对收件人，谨防诈骗短信。",
            ),
            confirmLabel = "打开短信应用",
        )
        ScanContentType.EMAIL -> ExternalActionPrompt(
            title = "确认打开邮件应用？",
            message = withTarget(
                target,
                "即将打开系统邮件应用并预填收件人与内容，不会自动发送。请核对收件地址。",
            ),
            confirmLabel = "打开邮件应用",
        )
        ScanContentType.TEXT -> null
    }

    private fun withTarget(target: String?, message: String): String {
        val trimmed = target?.trim().orEmpty()
        return if (trimmed.isEmpty()) message else "目标：$trimmed\n$message"
    }
}
