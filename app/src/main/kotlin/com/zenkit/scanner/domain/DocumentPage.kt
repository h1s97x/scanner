package com.zenkit.scanner.domain

/** 已拍摄的文档页面：源图路径 + 透视四角 + 旋转圈数（顺时针 90° 的倍数）+ 增强模式。 */
data class DocumentPage(
    val id: String,
    val sourcePath: String,
    val corners: DocumentQuad = DocumentQuad.full(),
    val rotationQuarterTurns: Int = 0,
    val enhancement: DocumentEnhancement = DocumentEnhancement.ORIGINAL,
) {
    /** 归一化到 0..3 的顺时针旋转圈数。 */
    val normalizedRotation: Int get() = ((rotationQuarterTurns % 4) + 4) % 4
}

/** 页面列表的纯函数操作：新增、替换、删除、重排、整体旋转与整体增强。 */
object DocumentPageList {
    const val DEFAULT_MAX_PAGES = 50

    fun add(pages: List<DocumentPage>, page: DocumentPage, maxPages: Int = DEFAULT_MAX_PAGES): List<DocumentPage> {
        if (pages.size >= maxPages) return pages
        return pages + page
    }

    fun remove(pages: List<DocumentPage>, id: String): List<DocumentPage> = pages.filterNot { it.id == id }

    /** 用 [page] 替换同 id 页面（保留原位置）；找不到时原样返回。 */
    fun replace(pages: List<DocumentPage>, page: DocumentPage): List<DocumentPage> =
        pages.map { if (it.id == page.id) page else it }

    /** 把 [id] 页向前 / 向后移动 [delta] 位，越界时停在首尾；找不到时原样返回。 */
    fun move(pages: List<DocumentPage>, id: String, delta: Int): List<DocumentPage> {
        val from = pages.indexOfFirst { it.id == id }
        if (from < 0) return pages
        val to = (from + delta).coerceIn(0, pages.lastIndex)
        return moveTo(pages, from, to)
    }

    /** 把 [from] 位置移到 [to] 位置（均按移动前的下标，越界自动钳制）。 */
    fun moveTo(pages: List<DocumentPage>, from: Int, to: Int): List<DocumentPage> {
        if (pages.isEmpty()) return pages
        if (from !in pages.indices) return pages
        val target = to.coerceIn(0, pages.lastIndex)
        if (target == from) return pages
        val mutable = pages.toMutableList()
        val item = mutable.removeAt(from)
        mutable.add(target, item)
        return mutable
    }

    /** 全部页面顺时针旋转 [delta] 个 90°。 */
    fun rotateAll(pages: List<DocumentPage>, delta: Int = 1): List<DocumentPage> =
        pages.map { it.copy(rotationQuarterTurns = it.normalizedRotation + delta) }

    /** 批量设置全部页面的增强模式。 */
    fun setEnhancement(pages: List<DocumentPage>, mode: DocumentEnhancement): List<DocumentPage> =
        pages.map { it.copy(enhancement = mode) }
}
