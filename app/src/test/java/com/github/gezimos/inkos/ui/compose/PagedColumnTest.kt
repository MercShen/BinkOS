package com.github.gezimos.inkos.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * PagedColumn 的装页纯函数（packPages）——真分页的地基：
 * 每页只装**完整**的项，页尾永远没有半行；标题不孤立。
 * 2026-12-01 起设置页用它替代 verticalScroll 伪翻页。
 */
class PagedColumnTest {

    @Test
    fun packsCompleteItemsOnly() {
        // 视口 250，行高 100：一页两条（200），第三条整体去下一页。
        val heights = List(5) { 100 }
        assertEquals(listOf(0, 2, 4), packPages(heights, viewport = 250))
    }

    @Test
    fun itemThatFitsExactlyStaysOnPage() {
        // 100+100+50 = 250 恰好等于视口：必须还在本页（边界是「超过」不是「达到」）。
        val heights = listOf(100, 100, 50, 100)
        assertEquals(listOf(0, 3), packPages(heights, viewport = 250))
    }

    @Test
    fun tallItemOwnsItsPage() {
        // 单项比视口高：独占一页（被裁切是物理下限，不是 bug）。
        val heights = listOf(100, 400, 100)
        assertEquals(listOf(0, 1, 2), packPages(heights, viewport = 250))
    }

    @Test
    fun neverOrphansSectionHeader() {
        // 200 + 标题50：标题放本页就孤立了，必须和它的第一行（100）整体挪去下一页。
        val heights = listOf(200, 50, 100)
        val headers = setOf(1)
        assertEquals(listOf(0, 1), packPages(heights, viewport = 250) { it in headers })
    }

    @Test
    fun headerWithFirstRowFitsTogether() {
        // 标题 + 第一行 = 150，本页已有 100：100+150 = 250 恰好装下，不用翻页；
        // 再一条 100 放不下，整体去下一页。
        val heights = listOf(100, 50, 100, 100)
        val headers = setOf(1)
        assertEquals(listOf(0, 3), packPages(heights, viewport = 250) { it in headers })
    }

    @Test
    fun emptyContentIsOnePage() {
        assertEquals(listOf(0), packPages(emptyList(), viewport = 250))
        assertEquals(listOf(0), packPages(listOf(100), viewport = 0))
    }

    @Test
    fun consecutiveHeadersPairWithTheRowBehindThem() {
        // 背靠背标题（200, 50, 50, 100）：第二个标题和行配对；第一个标题和「标题+行」
        // 放不进本页就一起下去——总之任何页尾不出现光杆标题。
        val heights = listOf(200, 50, 50, 100)
        val headers = setOf(1, 2)
        val starts = packPages(heights, viewport = 250) { it in headers }
        // 页尾项永远不是标题：每个边界的前一项必须不是孤立标题（边界前一项属于上一页）。
        for (s in starts.drop(1)) {
            assertEquals("item before page start $s must not be a header", false, (s - 1) in headers)
        }
    }
}
