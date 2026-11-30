package com.github.gezimos.inkos.helper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.github.gezimos.inkos.ui.compose.onPageKeys
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.style.LocalPrefs
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale
import com.github.gezimos.inkos.style.scaled
import com.github.gezimos.inkos.ui.compose.SettingsComposable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun WidgetAppsLoadingContent() {
    Text(stringResource(R.string.choose_app), style = SettingsTheme.typography.header, color = Theme.colors.text)
    Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.loading_generic), style = SettingsTheme.typography.item, color = Theme.colors.text)
    }
}

/** Chrome is measured before the rows: no guessed 172dp reservation or clipped footer. */
@Composable
internal fun WidgetAppListContent(
    context: android.content.Context,
    widgetApps: List<AppWidgetHelper.WidgetApp>,
    onAppSelected: (AppWidgetHelper.WidgetApp) -> Unit,
    onClose: () -> Unit,
    textIslandsShape: Int = 0,
    onBack: (() -> Unit)? = null
) {
    val scale = rememberScreenScale()
    var query by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }
    val apps = remember(widgetApps, query) {
        val q = query.trim()
        widgetApps.filter { it.widgets.isNotEmpty() && (q.isEmpty() || it.appLabel.contains(q, true) ||
            it.packageName.contains(q, true) || it.widgets.any { w -> w.first.contains(q, true) }) }
    }
    val latestSelection by rememberUpdatedState(onAppSelected)
    val latestBack by rememberUpdatedState(onBack ?: onClose)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val textStyle = SettingsTheme.typography.item
    val textHeight = textMeasurer.measure(AnnotatedString("Ag中"), textStyle).size.height
    val rowHeightPx = maxOf(with(density) { 56.dp.scaled(scale).roundToPx() }, textHeight + with(density) { 20.dp.roundToPx() })
    val maximumHeightPx = with(density) { (LocalConfiguration.current.screenHeightDp - 72).coerceAtLeast(120).dp.roundToPx() }
    val swipeThreshold = with(density) { 32.dp.toPx() }
    val gesturePageCount = remember { java.util.concurrent.atomic.AtomicInteger(1) }
    val gesturePerPage = remember { java.util.concurrent.atomic.AtomicInteger(1) }
    /** 焦点在本页第几条（-1 = 还不知道）。边缘翻页要靠它判断是否到了页首/页尾。 */
    var focusedRow by remember { mutableIntStateOf(-1) }
    /** (序号, 目标行) —— 序号保证同一条目标行连续翻页两次也各触发一次。 */
    var focusRequest by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var focusSeq by remember { mutableIntStateOf(0) }
    // 「第一次 DOWN 就落到列表首条」仍未实现。三条路都试过：
    //  1) 改状态 + 行的 LaunchedEffect 里 requestFocus() —— 对已组合好的行不落地（翻页时是新组合才成功）；
    //  2) 把 FocusRequester 提到面板层、在按键处理器里同步 requestFocus() —— 同样不落地，
    //     而行在 subcompose 子组合里，从外面请求本就不生效；
    //  3) traversalBefore 声明首行排在页头/搜索框之前 —— 这个 Compose 版本没有该 API。
    // 拦 DOWN 更糟（吞键但焦点不落地），所以这里不留拦截代码。
    // 剩下的正解方向是遍历顺序：要么让行离开 subcompose 槽位，要么用 defaultFocusRequester
    // 一类的默认焦点 API（需先确认版本可用）。搜索框那条路已经被「打字即搜索」绕开了。
    /** 搜索框是否持有焦点：它拿着焦点时，可打印键要交回它自己处理（正常编辑）。 */
    var searchHasFocus by remember { mutableStateOf(false) }
    val emptyLabel = stringResource(R.string.widget_no_matching_app)
    val title = stringResource(R.string.choose_app)
    val searchPlaceholder = stringResource(R.string.search_placeholder)
    val backLabel = stringResource(R.string.btn_back)
    val nextLabel = stringResource(R.string.home_tooltip_next)

    SubcomposeLayout(Modifier.fillMaxWidth()
        // 键盘取证：这里以前只有横拖，Page 键不认
        // arrowsPage：纵向应用清单，左右键本来无人使用；侧键发 F1/F2 的机器没有 Page 键
        .onPageKeys(
            onPrevious = { page = (page - 1).coerceAtLeast(0) },
            onNext = { page = (page + 1).coerceAtMost(gesturePageCount.get() - 1) },
            arrowsPage = true
        )
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val code = event.key.nativeKeyCode
            // 打字即搜索：可打印键直接进搜索框。
            // 可打印性用事件自身的 unicodeChar 判断（KeyDown 上就有效，由 keyCode+metaState
            // 算出）；`KeyEvent.keyCodeHasUnicodeChar` 和 Compose 的 isPrintingKey 在这个
            // compileSdk/版本上都取不到，别指望它们。
            // 搜索框自己持有焦点时必须放行，否则光标定位、中间删改这些正常编辑就没了。
            val unicode = event.nativeKeyEvent.unicodeChar
            if (!searchHasFocus && unicode != 0) {
                query = query + unicode.toChar()
                page = 0
                focusedRow = -1
                true
            } else if (!searchHasFocus && code == android.view.KeyEvent.KEYCODE_DEL && query.isNotEmpty()) {
                // 退格删掉最后一个字符：打字即搜索没有光标概念，退格就该是删尾
                query = query.dropLast(1)
                page = 0
                focusedRow = -1
                true
            } else false
            // 注意这里**不再拦 DOWN**。
            // 试过两种抢焦点的写法都不落地：改状态后在行的 LaunchedEffect 里 requestFocus()
            // 对已组合好的行失败；把 FocusRequester 提到面板层、在按键处理器里同步
            // requestFocus() 也一样失败（行在 subcompose 子组合里，从外面请求不生效）。
            // 「第一次 DOWN 进列表」的真正解法是遍历顺序（见下面 traversalBefore），
            // 拦按键只会把键吞掉却不落地，比原来的三下更糟。
        }
        .pointerInput(apps.size, swipeThreshold) {
        var dragX = 0f
        detectDragGestures(
            onDragStart = { dragX = 0f },
            onDrag = { change, amount -> change.consume(); dragX += amount.x },
            onDragEnd = {
                if (dragX > swipeThreshold) page = (page - 1).coerceAtLeast(0)
                else if (dragX < -swipeThreshold) page = (page + 1).coerceAtMost(gesturePageCount.get() - 1)
            }
        )
    }) { constraints ->
        val width = constraints.maxWidth
        val maxHeight = minOf(constraints.maxHeight, maximumHeightPx).coerceAtLeast(1)
        val loose = Constraints(maxWidth = width, maxHeight = maxHeight)
        val header = subcompose("header") {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // 返回键不参与焦点遍历：键盘用户退出用 BACK 键，触摸点击不受影响。
                    // 它若留在遍历里，第一次 DOWN 就落在它身上。
                    Image(painterResource(R.drawable.ic_back), backLabel,
                        Modifier.size(24.dp)
                            .focusProperties { canFocus = false }
                            .clickable { latestBack() })
                    Spacer(Modifier.width(10.dp))
                    Text(title, style = SettingsTheme.typography.header, fontWeight = FontWeight.Bold,
                        color = Theme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                com.github.gezimos.inkos.ui.compose.InkSearchField(
                    value = query,
                    onValueChange = { query = it; page = 0 },
                    placeholder = searchPlaceholder,
                    fontSize = textStyle.fontSize,
                    fontFamily = textStyle.fontFamily,
                    // 搜索框自己有焦点时，可打印键交回它处理（正常编辑）
                    onFocusedChange = { searchHasFocus = it }
                )
            }
        }.firstOrNull()?.measure(loose)
        // Measure a footer with the maximum possible number of dots, then compute final row count.
        val footerReservedPx = with(density) { 40.dp.scaled(scale).roundToPx() }
        val headerHeight = header?.height ?: 0
        val perPage = ((maxHeight - headerHeight - footerReservedPx).coerceAtLeast(rowHeightPx) / rowHeightPx).coerceIn(1, 14)
        gesturePerPage.set(perPage)
        val pageCount = ((apps.size + perPage - 1) / perPage).coerceAtLeast(1)
        gesturePageCount.set(pageCount)
        val current = page.coerceIn(0, pageCount - 1)
        val rowsHeight = minOf(perPage * rowHeightPx, (maxHeight - headerHeight - footerReservedPx).coerceAtLeast(0))
        val body = subcompose("rows") {
            if (apps.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(emptyLabel, style = textStyle, color = Theme.colors.text.copy(alpha = 0.6f))
            } else Column(Modifier.fillMaxWidth()
                // 边缘翻页 + 跨页回环，挂在**行所在的那个 Column** 上、用 bubble（onKeyEvent）。
                // 为什么不挂外层：SubcomposeLayout 的 subcompose("rows") 是独立子组合，外层
                // modifier 的 bubble 不在行的祖先链上，实测完全收不到键（preview 收得到，
                // 所以"第一次 DOWN 进列表"和左右翻页都挂外层）。
                // 为什么用 bubble 而不是 preview：页内逐行移动是 Compose 的焦点遍历，它不是
                // 按键处理器，preview 无条件消费就会把正常逐行选择整条堵死；这里只在页边消费。
                // 到最后一页最后一条再按下 → 回第 0 页首条；在第 0 页首条再按上 → 去最后一页末条。
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val per = gesturePerPage.get().coerceAtLeast(1)
                    val pageCount = gesturePageCount.get().coerceAtLeast(1)
                    fun rowsOn(pageIndex: Int) = (apps.size - pageIndex * per).coerceIn(0, per)
                    fun lastPage() = pageCount - 1
                    when (event.key.nativeKeyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (focusedRow >= rowsOn(page) - 1) {
                                focusSeq += 1
                                if (page < lastPage()) {
                                    page += 1
                                    focusRequest = focusSeq to 0
                                } else {
                                    page = 0
                                    focusRequest = focusSeq to 0
                                }
                                focusedRow = 0
                                true
                            } else false
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                            if (focusedRow <= 0) {
                                focusSeq += 1
                                if (page > 0) {
                                    page -= 1
                                } else {
                                    page = lastPage()
                                }
                                val prevRows = rowsOn(page)
                                focusRequest = focusSeq to (prevRows - 1)
                                focusedRow = prevRows - 1
                                true
                            } else false
                        }
                        else -> false
                    }
                }) {
                apps.drop(current * perPage).take(perPage).forEachIndexed { rowIndex, app ->
                    key(app.packageName) {
                        WidgetAppRowAsync(
                            context = context,
                            app = app,
                            heightPx = rowHeightPx,
                            style = textStyle,
                            rowIndex = rowIndex,
                            focusRequest = focusRequest,
                            onFocused = { idx -> focusedRow = idx },
                            onSelect = { latestSelection(app) }
                        )
                    }
                }
            }
        }.firstOrNull()?.measure(Constraints.fixed(width, rowsHeight))
        val footer = subcompose("footer") {
            // 与多选白名单同一套：最多 8 个点 + 有页才出现的箭头（键盘弹出后页数会变多）。
            SettingsComposable.PagedNavRow(
                currentPage = current,
                pageCount = pageCount,
                onPrev = { page = (current - 1).coerceAtLeast(0) },
                onNext = { page = (current + 1).coerceAtMost(pageCount - 1) },
                modifier = Modifier.fillMaxWidth(),
                maxDots = 8,
                prevLabel = backLabel,
                nextLabel = nextLabel
            )
        }.firstOrNull()?.measure(Constraints.fixed(width, minOf(footerReservedPx, (maxHeight - headerHeight - (body?.height ?: 0)).coerceAtLeast(0))))
        // subcompose() 返回的是「该槽位这一轮真正发出来的可测量子节点」；内容一个节点都没发出来
        // 就是空列表，不是抛异常。PagedNavRow 在只有一页时直接 return（不画翻页条是设计），
        // 所以单页列表的 footer 槽位必然为空 —— 曾经对它调 .single() 直接
        // NoSuchElementException: List is empty.，小组件「选择应用」只有一页就必崩。
        // 三个槽位一律 firstOrNull() 兜底，谁哪天加个 if 提前 return 也不会再炸。
        val bodyHeight = body?.height ?: 0
        val footerHeight = footer?.height ?: 0
        layout(width, headerHeight + bodyHeight + footerHeight) {
            header?.placeRelative(0, 0)
            body?.placeRelative(0, headerHeight)
            footer?.placeRelative(0, headerHeight + bodyHeight)
        }
    }
}

@Composable
private fun WidgetAppRowAsync(
    context: android.content.Context,
    app: AppWidgetHelper.WidgetApp,
    heightPx: Int,
    style: androidx.compose.ui.text.TextStyle,
    rowIndex: Int,
    focusRequest: Pair<Int, Int>?,
    onFocused: (Int) -> Unit,
    onSelect: () -> Unit
) {
    var image by remember(app.packageName) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(app.packageName) {
        image = withContext(Dispatchers.IO) {
            try { drawableToBitmap(context.packageManager.getApplicationIcon(app.packageName)).asImageBitmap() } catch (_: Exception) { null }
        }
    }
    val height = with(LocalDensity.current) { heightPx.toDp() }
    // 焦点可见性：clickable 本身就带可聚焦，所以以前上下键**一直在移动焦点**，只是这里
    // 没挂 interactionSource、也没画任何高亮，键盘用户看到的就是「按了没反应」。
    //
    // 配色必须和主页/设置行成套：块用 Theme.colors.text，块上的文字反色成
    // Theme.colors.background。只画块不反色 = 黑底黑字，比不画更糟（实测就是这样只剩图标）。
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val requester = remember { androidx.compose.ui.focus.FocusRequester() }
    val inverse = Theme.colors.background
    val textColor = Theme.colors.text
    val density = LocalDensity.current
    // 文字岛形状跟随用户设置，和主页/抽屉用同一个来源
    val prefsShape = LocalPrefs.current?.textIslandsShape ?: 0
    LaunchedEffect(isFocused) { if (isFocused) onFocused(rowIndex) }
    // 翻页之后把焦点接到新页的指定行（序号变化才重新触发，否则连续翻两页会没反应）。
    // 必须先等一帧：对**已经存在**的行立刻 requestFocus() 会失败（实测第一次 DOWN 走这条时
    // 焦点根本没落地，而翻页后的同一段代码却成功——差别就在翻页时行是新组合）。
    LaunchedEffect(focusRequest) {
        if (focusRequest?.second == rowIndex) {
            try {
                withFrameNanos { }
                requester.requestFocus()
            } catch (_: Exception) {}
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 16.dp)
            .focusRequester(requester)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { image?.let { Image(it, null, Modifier.fillMaxSize()) } }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            Text(
                app.appLabel, style = style,
                color = if (isFocused) inverse else textColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                // 焦点岛尺寸照主页收藏与应用抽屉的同一套做法（HomeUI.kt:3965-3983、
                // AppsUI.kt:1124-1138）：高度就是标签节点自己量出来的高度，不写任何常量；
                // 只在左右各扩 pad，圆角走 ShapeHelper.getCornerRadius(textIslandsShape, …)，
                // 这样它跟随用户的文字岛形状设置，而不是被钉死成一个胶囊。
                modifier = Modifier
                    .graphicsLayer(clip = false)
                    .drawBehind {
                        if (isFocused) {
                            val pad = with(density) { 8.dp.toPx() }
                            drawRoundRect(
                                color = textColor,
                                topLeft = Offset(-pad, 0f),
                                size = Size(size.width + pad * 2f, size.height),
                                cornerRadius = ShapeHelper.getCornerRadius(
                                    textIslandsShape = prefsShape,
                                    height = size.height,
                                    density = density
                                )
                            )
                        }
                    }
            )
        }
        Text(
            "${app.widgets.size}", style = style,
            // 数字本来比标签淡（0.5），反色时也要保持"次要"层级，否则翻页时数字会抢焦点
            color = if (isFocused) inverse.copy(alpha = 0.7f) else textColor.copy(alpha = 0.5f)
        )
    }
}

@Composable
internal fun WidgetListContent(app: AppWidgetHelper.WidgetApp, appWidgetHelper: AppWidgetHelper,
    onBack: () -> Unit, onWidgetPicked: (android.appwidget.AppWidgetProviderInfo) -> Unit) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp - 160).coerceAtLeast(120).dp
    Box(Modifier.fillMaxWidth().heightIn(max = maxHeight)) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Image(painterResource(R.drawable.ic_back), stringResource(R.string.btn_back),
                    Modifier.offset(x = (-3).dp).size(24.dp).clickable(onClick = onBack))
                Text(app.appLabel.uppercase(), style = SettingsTheme.typography.item, fontWeight = FontWeight.Bold,
                    color = Theme.colors.text, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 40.dp))
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(app.widgets, key = { it.second.provider.flattenToString() }) { (label, provider) ->
                    var preview by remember(provider.provider) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                    LaunchedEffect(provider.provider) {
                        // Resource I/O and bitmap conversion are not composition work.
                        preview = withContext(Dispatchers.IO) {
                            appWidgetHelper.loadWidgetPreview(provider)?.let { drawableToBitmap(it).asImageBitmap() }
                        }
                    }
                    // 同上：小部件列表那一层也要让焦点可见，并且配色成套（块深色、内容反色）
                    val rowInteraction = remember(provider.provider) { MutableInteractionSource() }
                    val rowFocused by rowInteraction.collectIsFocusedAsState()
                    val rowTextColor = Theme.colors.text
                    val rowInverse = Theme.colors.background
                    // drawBehind 里不能读 CompositionLocal（那不是组合上下文），先取出来
                    val rowDensity = LocalDensity.current
                    val rowPadPx = with(rowDensity) { 8.dp.toPx() }
                    val rowShape = LocalPrefs.current?.textIslandsShape ?: 0
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable(interactionSource = rowInteraction, indication = null) { onWidgetPicked(provider) }
                            .padding(vertical = 8.dp)
                    ) {
                        Box {
                            Text(label, style = SettingsTheme.typography.header, fontWeight = FontWeight.Medium,
                                color = if (rowFocused) rowInverse else rowTextColor,
                                // 同上：高度取节点自身，圆角跟随文字岛设置
                                modifier = Modifier
                                    .graphicsLayer(clip = false)
                                    .drawBehind {
                                        if (rowFocused) {
                                            drawRoundRect(
                                                color = rowTextColor,
                                                topLeft = Offset(-rowPadPx, 0f),
                                                size = Size(size.width + rowPadPx * 2f, size.height),
                                                cornerRadius = ShapeHelper.getCornerRadius(
                                                    textIslandsShape = rowShape,
                                                    height = size.height,
                                                    density = rowDensity
                                                )
                                            )
                                        }
                                    })
                        }
                        Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                            preview?.let { Image(it, label, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                        }
                        Text("${provider.minWidth}×${provider.minHeight} dp", fontSize = 11.sp,
                            color = if (rowFocused) rowInverse.copy(alpha = 0.7f) else rowTextColor.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}
