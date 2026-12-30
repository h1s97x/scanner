package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImageScanBatchTest {

    private val qr = ScanResult("https://example.com/1", ScanFormat.QR_CODE)
    private val code = ScanResult("ZENKIT-128", ScanFormat.CODE_128)

    @Test
    fun emptyMessagesExplainSingleAndMultipleImageFailures() {
        assertEquals("未在图片中识别到二维码或条形码", ImageScanBatch.emptyMessage(emptyList()))

        val singleNotFound = listOf(ImageScanGroup(1, "uri-1"))
        assertEquals("未在图片中识别到二维码或条形码", ImageScanBatch.emptyMessage(singleNotFound))

        val singleFailed = listOf(ImageScanGroup(1, "uri-1", error = "无法读取所选图片，请更换一张重试"))
        assertEquals("无法读取所选图片，请更换一张重试", ImageScanBatch.emptyMessage(singleFailed))

        val allNotFound = listOf(ImageScanGroup(1, "uri-1"), ImageScanGroup(2, "uri-2"))
        assertEquals("已识别 2 张图片，未识别到二维码或条形码", ImageScanBatch.emptyMessage(allNotFound))

        val partlyFailed = listOf(
            ImageScanGroup(1, "uri-1"),
            ImageScanGroup(2, "uri-2", error = "无法读取所选图片，请更换一张重试"),
            ImageScanGroup(3, "uri-3"),
        )
        assertEquals(
            "1 张图片识别失败，其余 2 张未识别到二维码或条形码",
            ImageScanBatch.emptyMessage(partlyFailed),
        )

        val allFailed = listOf(
            ImageScanGroup(1, "uri-1", error = "图片过大，无法识别，请更换一张重试"),
            ImageScanGroup(2, "uri-2", error = "图片识别失败，请更换一张重试"),
        )
        assertEquals(
            "已选 2 张图片，均无法读取：图片过大，无法识别，请更换一张重试",
            ImageScanBatch.emptyMessage(allFailed),
        )
    }

    @Test
    fun groupsTrackMultipleResultsPerImageAndLimitConstant() {
        val group = ImageScanGroup(2, "uri-2", results = listOf(qr, code), error = null)
        assertTrue(group.hasResults)
        assertEquals("图片 2", group.label)
        assertEquals(2, group.results.size)
        assertFalse(ImageScanGroup(1, "uri-1").hasResults)
        assertEquals(20, ImageScanBatch.MAX_IMAGES)
    }
}
