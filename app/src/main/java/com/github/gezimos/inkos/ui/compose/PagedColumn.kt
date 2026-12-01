package com.github.gezimos.inkos.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints

/**
 * 设置页分组标题（SettingsTitle）的标记。PagedColumn 靠它保证页尾不出现孤立标题：
 * 标题会和紧随的第一行绑成一个整体来装页。
 */
val SettingsSectionHeaderId = "settings_section_header"

/**
 * 真分页列——小部件选择器第一级（chunked 应用列表）的同一交互模型，2026-12-01 起设置页也用它。
 *
 * 存在的理由：设置页原来是连续长 Column + `verticalScroll(enabled = false)` 的**伪翻页**，
 * 两个症状都改不掉（Merc 2026-12-01 反馈）：
 *  - 跨页边界的行被视口切成半行，页底文字显示不完整；
 *  - 按键走行时 Compose 的焦点自动 bringIntoView 会动画跟滚，翻页观感露馅成滚动列表。
 *
 * 这里没有滚动容器：整棵内容树**测量**一遍拿到每个顶层项的真实高度，按完整项贪心装页，
 * 当前页的项正常放置、页外的项挪到视口上方极远处。页切换 = 换 currentPage 状态，
 * 整页一次性换掉，和触摸滑动翻页完全同一路径，按键遍历因此不可能再出现逐像素滚动。
 *
 * 注意：所有项每轮都会被组合、测量并放置——页外的项被放到视口上方极远处（不可见）。
 * 之所以不能干脆不放置它们，见下面 layout 块里的注释；焦点遍历靠 [PageFocusEdges] 的
 * 几何过滤跳过它们，宿主需要把视口坐标注入 `PageFocusEdges.viewport`。
 *
 * **内容末尾不要留 `Spacer` 之类的纯空白项**：滚动布局时代它是底部留白，换成真分页后
 * 会单独占掉一页，看起来就是"第二页全空"（2026-12-01 Gestures / Typography 页实测踩到）。
 * 需要底部留白时直接调整最后一项的 padding。
 *
 * @param currentPage 当前页（0 基）。越界值会被夹到合法范围。
 * @param onPageCountChanged 每次测量都会回调（调用方负责去重）；在布局阶段被调用，
 *   只适合写状态，不要在里面做副作用。
 */
@Composable
fun PagedColumn(
    currentPage: Int,
    onPageCountChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    SubcomposeLayout(modifier) { constraints ->
        val measurables = subcompose("content", content)
        val placeables = measurables.map {
            it.measure(Constraints(maxWidth = constraints.maxWidth))
        }
        val heights = placeables.map { it.height }
        val starts = packPages(heights, constraints.maxHeight) { index ->
            measurables[index].layoutId == SettingsSectionHeaderId
        }
        // 每次测量都上报，由调用方去重。这里**不能**自己缓存上一次的值：
        // 换子页时调用方会把 pageCount 重置为 1，若新旧页数恰好相同就会被缓存吞掉，页码点永远停在 1。
        onPageCountChanged(starts.size)
        val page = currentPage.coerceIn(0, starts.size - 1)
        val from = starts[page]
        val to = if (page + 1 < starts.size) starts[page + 1] else heights.size
        layout(constraints.maxWidth, constraints.maxHeight) {
            var y = 0
            for (i in from until to) {
                placeables[i].place(0, y)
                y += heights[i]
            }
            // 页外的项也**必须** place，只是放到视口上方极远处。
            // 不 place 的话它们的坐标会停在上一轮的残留值，PageFocusEdges 就没法靠几何
            // 判断「这一行在当前页吗」——2026-12-01 实测：焦点会走进看不见的行，
            // 切页后岛迟迟不亮，要连按很多次才出现。
            // 每行用不同的偏移，避免它们互相重叠成一坨命中同一块几何。
            var off = -100000
            for (i in 0 until from) {
                placeables[i].place(0, off)
                off -= heights[i].coerceAtLeast(1)
            }
            for (i in to until placeables.size) {
                placeables[i].place(0, off)
                off -= heights[i].coerceAtLeast(1)
            }
        }
    }
}

/**
 * 贪心装页：每页的项高之和不超过视口；放不下的项**整体**挪到下一页。
 * 返回每页第一个项的下标（至少一页，从 0 开始）。
 *
 * 标题规则（[isHeader]）：标题和紧随的下一个项绑成一个整体——要么一起在本页，
 * 要么一起挪去下一页，页尾永远不会只剩一个孤零零的分组标题。
 *
 * 单项比视口还高时独占一页并被裁切——这是物理下限，任何分页方案都救不了。
 *
 * 纯函数，JVM 单测覆盖（PagedColumnTest）。
 */
internal fun packPages(
    heights: List<Int>,
    viewport: Int,
    isHeader: (Int) -> Boolean = { false }
): List<Int> {
    if (heights.isEmpty() || viewport <= 0) return listOf(0)
    val starts = mutableListOf(0)
    var acc = 0
    var i = 0
    while (i < heights.size) {
        val paired = isHeader(i) && i + 1 < heights.size
        val block = if (paired) heights[i] + heights[i + 1] else heights[i]
        if (acc > 0 && acc + block > viewport) {
            starts += i
            acc = block
        } else {
            acc += block
        }
        i += if (paired) 2 else 1
    }
    return starts
}
