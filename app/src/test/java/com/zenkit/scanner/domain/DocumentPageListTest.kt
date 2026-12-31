package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocumentPageListTest {

    private fun page(id: String) = DocumentPage(id = id, sourcePath = "/tmp/$id.jpg")

    @Test
    fun addAppendsAndRespectsMaxPages() {
        val pages = listOf(page("a"), page("b"))
        assertEquals(listOf("a", "b", "c"), DocumentPageList.add(pages, page("c")).map { it.id })
        assertEquals(2, DocumentPageList.add(pages, page("c"), maxPages = 2).size)
    }

    @Test
    fun removeDeletesOnlyMatchingPage() {
        val pages = listOf(page("a"), page("b"), page("c"))
        assertEquals(listOf("a", "c"), DocumentPageList.remove(pages, "b").map { it.id })
        assertEquals(listOf("a", "b", "c"), DocumentPageList.remove(pages, "missing").map { it.id })
    }

    @Test
    fun moveShiftsPageAndClampsAtEdges() {
        val pages = listOf(page("a"), page("b"), page("c"))
        assertEquals(listOf("b", "a", "c"), DocumentPageList.move(pages, "a", 1).map { it.id })
        assertEquals(listOf("a", "c", "b"), DocumentPageList.move(pages, "c", -1).map { it.id })
        assertEquals(listOf("a", "b", "c"), DocumentPageList.move(pages, "a", -1).map { it.id })
        assertEquals(listOf("a", "b", "c"), DocumentPageList.move(pages, "c", 5).map { it.id })
        assertEquals(listOf("a", "b", "c"), DocumentPageList.move(pages, "missing", 1).map { it.id })
    }

    @Test
    fun moveToReordersByIdentityNotPositionAlone() {
        val pages = listOf(page("a"), page("b"), page("c"), page("d"))
        val moved = DocumentPageList.moveTo(pages, from = 0, to = 2)
        assertEquals(listOf("b", "c", "a", "d"), moved.map { it.id })
        val back = DocumentPageList.moveTo(pages, from = 3, to = 1)
        assertEquals(listOf("a", "d", "b", "c"), back.map { it.id })
        assertEquals(listOf("a", "b", "c", "d"), DocumentPageList.moveTo(pages, from = 9, to = 1).map { it.id })
    }

    @Test
    fun replaceKeepsOriginalPosition() {
        val pages = listOf(page("a"), page("b"), page("c"))
        val replacement = DocumentPage(
            id = "b",
            sourcePath = "/tmp/b-new.jpg",
            rotationQuarterTurns = 1,
            enhancement = DocumentEnhancement.GRAYSCALE,
        )
        val updated = DocumentPageList.replace(pages, replacement)
        assertEquals(listOf("a", "b", "c"), updated.map { it.id })
        assertEquals("/tmp/b-new.jpg", updated[1].sourcePath)
        assertEquals(1, updated[1].rotationQuarterTurns)
        assertEquals(DocumentEnhancement.GRAYSCALE, updated[1].enhancement)
        // 找不到 id 时保持不变
        assertEquals(pages, DocumentPageList.replace(pages, replacement.copy(id = "x")))
    }

    @Test
    fun rotateAllRotatesEveryPageAndWrapsAround() {
        val pages = listOf(page("a").copy(rotationQuarterTurns = 0), page("b").copy(rotationQuarterTurns = 3))
        val rotated = DocumentPageList.rotateAll(pages)
        assertEquals(listOf(1, 0), rotated.map { it.normalizedRotation })
        assertEquals(listOf(2, 1), DocumentPageList.rotateAll(rotated).map { it.normalizedRotation })
        assertEquals(0, pages[0].normalizedRotation)
    }

    @Test
    fun setEnhancementAppliesToAllPages() {
        val pages = listOf(page("a"), page("b").copy(enhancement = DocumentEnhancement.GRAYSCALE))
        val updated = DocumentPageList.setEnhancement(pages, DocumentEnhancement.BLACK_WHITE)
        assertTrue(updated.all { it.enhancement == DocumentEnhancement.BLACK_WHITE })
        // 入参保持不变
        assertEquals(DocumentEnhancement.ORIGINAL, pages[0].enhancement)
    }
}
