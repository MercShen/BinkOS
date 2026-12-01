package com.github.gezimos.inkos.ui.dialogs

import android.app.Activity
import com.github.gezimos.inkos.ui.compose.toImageVector
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import com.github.gezimos.inkos.ui.compose.SettingsComposable.PageIndicator
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.rounded.FileOpen
import com.github.gezimos.inkos.helper.IconUtility
import com.github.gezimos.inkos.helper.IconShape
import com.github.gezimos.inkos.helper.IconShapeUtility
import com.github.gezimos.inkos.ui.compose.AppIconBox
import com.github.gezimos.inkos.ui.compose.onPageKeys
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.rounded.Restore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import android.net.Uri
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface as AndroidTypeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.gezimos.inkos.R

import com.github.gezimos.inkos.MainViewModel
import com.github.gezimos.inkos.data.AppListItem
import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.data.Constants.Action
import com.github.gezimos.inkos.data.Constants.AppDrawerFlag
import com.github.gezimos.inkos.data.Prefs
import com.github.gezimos.inkos.helper.ShapeHelper
import com.github.gezimos.inkos.helper.hideNavigationBar
import com.github.gezimos.inkos.helper.hideStatusBar
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale
import com.github.gezimos.inkos.style.scaled
import com.github.gezimos.inkos.ui.compose.SettingsComposable
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
class ComposeBottomSheetHost(private val activity: Activity) {
    private var composeView: ComposeView? = null
    private val showHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingShow: Runnable? = null
    private var insetsListener: View.OnApplyWindowInsetsListener? = null

    /** Fired once after a visible sheet is dismissed (Back, swipe, or explicit). */
    var onDismissed: (() -> Unit)? = null

    companion object {
        private val presentationSlot = com.github.gezimos.inkos.helper.LatestTaskSlot<ComposeBottomSheetHost>()
        private val activeHosts = java.util.Collections.synchronizedList(
            mutableListOf<java.lang.ref.WeakReference<ComposeBottomSheetHost>>()
        )

        /** 关闭所有仍显示的底部弹窗（回到主页/系统 HOME 时用）；返回是否真的有面板被关掉。 */
        fun dismissAllSheets(): Boolean {
            presentationSlot.cancelAll()
            val snapshot = synchronized(activeHosts) { activeHosts.toList() }
            activeHosts.clear()
            var hadSheet = false
            snapshot.forEach { ref ->
                val host = try { ref.get() } catch (_: Exception) { null } ?: return@forEach
                if (host.hasVisibleOrPending()) hadSheet = true
                try { host.dismiss(suppressCallback = true) } catch (_: Exception) {}
            }
            return hadSheet
        }

        /**
         * 是否还有面板显示或在排队显示。只读取证用：导航 dest 报 `dispatched` 不等于目标画面
         * 真的可见——上一层 sheet 还盖着时，按键会打在 sheet 上而不是新页面上。
         */
        fun anyVisible(): Boolean {
            val snapshot = synchronized(activeHosts) { activeHosts.toList() }
            return snapshot.any { ref ->
                val host = try { ref.get() } catch (_: Exception) { null }
                host?.hasVisibleOrPending() == true
            }
        }
    }

    init {
        activeHosts.add(java.lang.ref.WeakReference(this))
        (activity as? LifecycleOwner)?.lifecycle?.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) {
                try { dismiss(suppressCallback = true) } catch (_: Exception) { composeView = null }
            }
        })
    }

    /** 面板是否正在显示或已排队显示（`dest=back` 判断这一层关的是不是面板）。 */
    fun hasVisibleOrPending(): Boolean = composeView != null || pendingShow != null

    fun dismiss(suppressCallback: Boolean = false) {
        pendingShow?.let { showHandler.removeCallbacks(it) }
        pendingShow = null
        activeHosts.removeAll { it.get() == this || it.get() == null }
        val wasShowing = composeView != null
        // 只有**真的关掉一层正在显示的 sheet** 时才清回调。面板 show() 会把所有 host
        // （含尚未显示的）dismiss(suppress=true) 一遍；若这里无条件清，dialogManager 为
        // 「子 sheet 关掉后重开父面板」设的 onDismissed 会在父面板弹出时就被抹掉，
        // 子 sheet 再按返回就什么都不重开（2026-12-01 实测：徽标指示符选择器返回直接回桌面）。
        if (suppressCallback && wasShowing) onDismissed = null
        presentationSlot.cancel(this)
        if (insetsListener != null) {
            try { activity.window.decorView.setOnApplyWindowInsetsListener(null) } catch (_: Exception) {}
            insetsListener = null
        }
        composeView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        composeView = null
        if (wasShowing) {
            onDismissed?.let { cb ->
                onDismissed = null
                cb()
            }
        }
    }

    /** Queue a cancellable presentation on the main loop; this is not a frame/detach guarantee. */
    fun show(
        skipPartiallyExpanded: Boolean = true,
        content: @Composable () -> Unit
    ) {
        // Latest explicit show wins; replacement never fires the old parent's reopen callback.
        val callback = onDismissed
        val snapshot = synchronized(activeHosts) { activeHosts.toList() }
        snapshot.forEach { it.get()?.dismiss(suppressCallback = true) }
        onDismissed = callback // same-host child replacement keeps its parent return, without firing it now
        val token = presentationSlot.replace(this)
        activeHosts.add(java.lang.ref.WeakReference(this))
        val task = Runnable {
            pendingShow = null
            if (presentationSlot.owns(this, token) && !activity.isFinishing && !activity.isDestroyed &&
                ((activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != false)) {
                present(token, skipPartiallyExpanded, content)
            } else dismiss(suppressCallback = true)
        }
        pendingShow = task
        showHandler.post(task)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun present(
        token: Long,
        skipPartiallyExpanded: Boolean = true,
        content: @Composable () -> Unit
    ) {
        if (!presentationSlot.owns(this, token)) return
        val root = activity.window.decorView.findViewById<ViewGroup>(android.R.id.content) ?: run {
            dismiss(suppressCallback = true)
            return
        }
        activeHosts.removeAll { it.get() == null || it.get() === this }
        activeHosts.add(java.lang.ref.WeakReference(this))
        val prefs = Prefs(activity)
        val isDark = prefs.appTheme == Constants.Theme.Dark
        val shouldHideStatusBar = !prefs.showStatusBar
        val shouldHideNavBar = !prefs.showNavigationBar
        val navBarHeightPx = if (prefs.showNavigationBar) {
            val rootView = activity.window.decorView
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                rootView.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.navigationBars())?.bottom ?: 0
            } else {
                androidx.core.view.ViewCompat.getRootWindowInsets(rootView)
                    ?.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
            }
        } else 0

        if (shouldHideStatusBar) {
            try { hideStatusBar(activity) } catch (_: Exception) {}
        }
        if (shouldHideNavBar) {
            try { hideNavigationBar(activity) } catch (_: Exception) {}
        }

        if (shouldHideStatusBar && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val decorView = activity.window.decorView
            insetsListener = View.OnApplyWindowInsetsListener { v, insets ->
                val builder = android.view.WindowInsets.Builder(insets)
                builder.setInsets(android.view.WindowInsets.Type.statusBars(), android.graphics.Insets.NONE)
                v.onApplyWindowInsets(builder.build())
            }
            decorView.setOnApplyWindowInsetsListener(insetsListener)
        }

        val hostView = ComposeView(activity).apply {
            setContent {
                SettingsTheme(isDark) {
                    var open by remember { mutableStateOf(true) }
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded)
                    val scope = rememberCoroutineScope()

                    LaunchedEffect(Unit) { sheetState.show() }

                    val sheetCornerRadius = 12.dp // 带拖拽条的弹窗统一圆角，不跟随文字岛形状

                    if (open) {
                        ModalBottomSheet(
                            onDismissRequest = { open = false },
                            sheetState = sheetState,
                            dragHandle = null,
                            shape = RoundedCornerShape(topStart = sheetCornerRadius, topEnd = sheetCornerRadius),
                            containerColor = Color.Transparent,
                            scrimColor = Color.Transparent,
                            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
                        ) {
                            // Android 16+ when status bar is hidden).
                            run {
                                val sheetView = androidx.compose.ui.platform.LocalView.current
                                DisposableEffect(Unit) {
                                    fun configureDialogWindow(v: View) {
                                        val dialogWindow = v.findDialogWindow() ?: return
                                        // Draw behind system bars to prevent content jump
                                        dialogWindow.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                                        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                                        try {
                                            dialogWindow.setLayout(
                                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                                android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        } catch (_: Exception) {}
                                        // Match bar appearance
                                        val controller = androidx.core.view.WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView)
                                        val activityController = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                                        controller.isAppearanceLightStatusBars = activityController.isAppearanceLightStatusBars
                                        controller.isAppearanceLightNavigationBars = activityController.isAppearanceLightNavigationBars
                                        // Hide bars on the dialog window itself
                                        if (shouldHideStatusBar) {
                                            dialogWindow.hideStatusBarOnWindow()
                                            try { hideStatusBar(activity) } catch (_: Exception) {}
                                        }
                                        if (shouldHideNavBar) {
                                            dialogWindow.hideNavBarOnWindow()
                                            try { hideNavigationBar(activity) } catch (_: Exception) {}
                                        }
                                        // ESC = 系统 BACK（2026-11-30 定案）。sheet 是独立弹窗窗口，
                                        // Activity 的 onKeyDown 收不到这里的按键；挂在 decor 的
                                        // OnKeyListener 上是因为它先于内容树分发，子树里没有焦点节点
                                        // 时也照样收键（widget 选择器实测：无焦点时按键根本不进内容
                                        // 树的 preview 链）。IME 在挡前面时先收键盘，否则关这一层 sheet。
                                        dialogWindow.decorView.setOnKeyListener { _, keyCode, ev ->
                                            if (ev.action == android.view.KeyEvent.ACTION_DOWN &&
                                                keyCode == android.view.KeyEvent.KEYCODE_ESCAPE
                                            ) {
                                                val imm = activity.getSystemService(
                                                    android.content.Context.INPUT_METHOD_SERVICE
                                                ) as? android.view.inputmethod.InputMethodManager
                                                if (imm?.isAcceptingText == true) {
                                                    try {
                                                        imm.hideSoftInputFromWindow(
                                                            dialogWindow.decorView.windowToken, 0
                                                        )
                                                    } catch (_: Exception) {}
                                                } else {
                                                    open = false
                                                }
                                                true
                                            } else false
                                        }
                                    }
                                    val listener = object : View.OnAttachStateChangeListener {
                                        override fun onViewAttachedToWindow(v: View) { configureDialogWindow(v) }
                                        override fun onViewDetachedFromWindow(v: View) {}
                                    }
                                    sheetView.addOnAttachStateChangeListener(listener)
                                    if (sheetView.isAttachedToWindow) configureDialogWindow(sheetView)
                                    onDispose { sheetView.removeOnAttachStateChangeListener(listener) }
                                }
                            }
                            val sheetShape = RoundedCornerShape(topStart = sheetCornerRadius, topEnd = sheetCornerRadius)
                            val borderColor = Theme.colors.text
                            val backgroundColor = Theme.colors.background
                            val screenScale = rememberScreenScale()
                            val swallowDragConnection = remember {
                                object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
                                    ): Offset {
                                        return if (available.y > 0) available else Offset.Zero
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nestedScroll(swallowDragConnection)
.padding(start = 24.dp.scaled(screenScale), end = 24.dp.scaled(screenScale), top = 6.dp.scaled(screenScale))
                            ) {
                                val sheetOpenTime = remember { System.currentTimeMillis() }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight()
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.type == KeyEventType.KeyUp &&
                                                (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter) &&
                                                System.currentTimeMillis() - sheetOpenTime < 500L
                                            ) {
                                                return@onPreviewKeyEvent true // swallow leaked KeyUp
                                            }
                                            false
                                        }
                                        .background(backgroundColor, sheetShape)
                                        .drawBehind {
                                            val borderWidth = 2.dp.toPx()
                                            val cornerRadius = sheetCornerRadius.toPx()
                                            val halfBorder = borderWidth / 2
                                            
                                            val path = Path().apply {
                                                // Start at bottom left
                                                moveTo(halfBorder, size.height)
                                                // Left side going up
                                                lineTo(halfBorder, cornerRadius)
                                                // Top left rounded corner
                                                arcTo(
                                                    rect = androidx.compose.ui.geometry.Rect(
                                                        left = halfBorder,
                                                        top = halfBorder,
                                                        right = cornerRadius * 2 + halfBorder,
                                                        bottom = cornerRadius * 2 + halfBorder
                                                    ),
                                                    startAngleDegrees = 180f,
                                                    sweepAngleDegrees = 90f,
                                                    forceMoveTo = false
                                                )
                                                // Top side
                                                lineTo(size.width - cornerRadius, halfBorder)
                                                // Top right rounded corner
                                                arcTo(
                                                    rect = androidx.compose.ui.geometry.Rect(
                                                        left = size.width - cornerRadius * 2 - halfBorder,
                                                        top = halfBorder,
                                                        right = size.width - halfBorder,
                                                        bottom = cornerRadius * 2 + halfBorder
                                                    ),
                                                    startAngleDegrees = 270f,
                                                    sweepAngleDegrees = 90f,
                                                    forceMoveTo = false
                                                )
                                                // Right side going down
                                                lineTo(size.width - halfBorder, size.height)
                                            }
                                            
                                            drawPath(
                                                path = path,
                                                color = borderColor,
                                                style = Stroke(width = borderWidth)
                                            )
                                        }
                                        .padding(horizontal = SettingsTheme.color.horizontalPadding)
                                        .padding(top = 24.dp.scaled(screenScale)),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                        Column(modifier = Modifier.padding(bottom = 24.dp.scaled(screenScale) + with(LocalDensity.current) { navBarHeightPx.toDp() })) { content() }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-2).dp.scaled(screenScale))
                                        .size(width = 80.dp.scaled(screenScale), height = 6.dp.scaled(screenScale))
                                        .background(
                                            Theme.colors.text,
                                            RoundedCornerShape(3.dp.scaled(screenScale))
                                        )
                                        )
                            }
                        }
                    }

                    LaunchedEffect(open) {
                        if (!open) {
                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                dismiss()
                            }
                        }
                    }
                }
            }
        }

        root.addView(
            hostView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        composeView = hostView
    }

}

private fun View.findDialogWindow(): android.view.Window? {
    var viewParent: android.view.ViewParent? = parent
    while (viewParent != null) {
        if (viewParent is androidx.compose.ui.window.DialogWindowProvider) {
            return viewParent.window
        }
        viewParent = (viewParent as? View)?.parent
    }
    return null
}

private fun android.view.Window.hideStatusBarOnWindow() {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        insetsController?.let { controller ->
            controller.systemBarsBehavior =
                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(android.view.WindowInsets.Type.statusBars())
        }
    } else {
        @Suppress("DEPRECATION")
        decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
}

private fun android.view.Window.hideNavBarOnWindow() {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        insetsController?.let { controller ->
            controller.systemBarsBehavior =
                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(android.view.WindowInsets.Type.navigationBars())
        }
    } else {
        @Suppress("DEPRECATION")
        decorView.systemUiVisibility = decorView.systemUiVisibility or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
}

@Composable
fun StepperSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    minValue: Int,
    maxValue: Int,
    step: Int = 1,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (maxValue < minValue) return
    val screenScale = rememberScreenScale()
    val valueFloat = value.toFloat()

    // 长按 +/- 连续调节：按下立即 +1 步，按住约 380ms 后开始重复，
    // 间隔从 260ms 逐渐缩短到约 45ms（ramp up），松手立即停。
    val holdTarget = remember { mutableIntStateOf(value) }
    LaunchedEffect(value) {
        if (holdTarget.intValue != value) holdTarget.intValue = value
    }

    fun stepBy(delta: Int) {
        val nv = (holdTarget.intValue + delta).coerceIn(minValue, maxValue)
        if (nv != holdTarget.intValue) {
            holdTarget.intValue = nv
            onValueChange(nv)
        }
    }

    fun holdPressModifier(delta: Int): Modifier = Modifier.pointerInput(enabled, minValue, maxValue, step) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            stepBy(delta)
            var interval = 380L
            while (true) {
                val event = withTimeoutOrNull(interval) { awaitPointerEvent() }
                if (event == null) {
                    stepBy(delta)
                    interval = (interval * 0.72f).toLong().coerceAtLeast(45L)
                } else if (event.changes.none { it.pressed }) {
                    break
                }
            }
        }
    }

    val sliderInteraction = remember { MutableInteractionSource() }
    val sliderFocused = sliderInteraction.collectIsFocusedAsState().value
    Row(
        modifier = modifier
            .fillMaxWidth()
            .focusable(interactionSource = sliderInteraction)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.DirectionLeft -> {
                        val nv = (value - step).coerceIn(minValue, maxValue)
                        if (nv != value) onValueChange(nv)
                        true
                    }
                    Key.DirectionRight -> {
                        val nv = (value + step).coerceIn(minValue, maxValue)
                        if (nv != value) onValueChange(nv)
                        true
                    }
                    else -> false
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp.scaled(screenScale))
                .then(holdPressModifier(-step)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Default.Remove, contentDescription = stringResource(R.string.cd_decrease), tint = Theme.colors.text, modifier = Modifier.size(20.dp.scaled(screenScale)))
        }

        val trackColor = Theme.colors.text
        val bgColor = Theme.colors.background
        val thumbRadius = 7.dp.scaled(screenScale)
        val trackHeight = 2.dp.scaled(screenScale)
        val borderWidth = 1.5.dp.scaled(screenScale)
        val range = maxValue.toFloat() - minValue.toFloat()
        Box(
            modifier = Modifier
                .weight(1f)
                .height(thumbRadius * 2 + 4.dp.scaled(screenScale))
                .pointerInput(minValue, maxValue, step) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            val raw = ((fraction * range + minValue) / step).roundToInt() * step
                            val nv = raw.coerceIn(minValue, maxValue)
                            if (nv != value) onValueChange(nv)
                        }
                    ) { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        val raw = ((fraction * range + minValue) / step).roundToInt() * step
                        val nv = raw.coerceIn(minValue, maxValue)
                        if (nv != value) onValueChange(nv)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val trackY = size.height / 2f
                val trackHeightPx = trackHeight.toPx()
                val thumbR = thumbRadius.toPx()
                val borderPx = borderWidth.toPx()
                val fraction = if (range > 0f) (valueFloat - minValue) / range else 0f
                val thumbX = fraction * size.width

                // Track
                drawRect(
                    color = trackColor,
                    topLeft = Offset(0f, trackY - trackHeightPx / 2f),
                    size = Size(size.width, trackHeightPx)
                )
                // Thumb: filled when focused, outlined when not
                val thumbFill = if (sliderFocused) trackColor else bgColor
                drawCircle(color = thumbFill, radius = thumbR, center = Offset(thumbX, trackY))
                drawCircle(color = trackColor, radius = thumbR, center = Offset(thumbX, trackY), style = Stroke(width = borderPx))
            }
        }

        Box(
            modifier = Modifier
                .size(32.dp.scaled(screenScale))
                .then(holdPressModifier(step)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = stringResource(R.string.cd_increase), tint = Theme.colors.text, modifier = Modifier.size(20.dp.scaled(screenScale)))
        }
    }

}

@Composable
fun StepperSheet(
    title: String,
    minValue: Int,
    maxValue: Int,
    currentValue: Int,
    valueFormatter: (Int) -> String = { it.toString() },
    onValueChanged: (Int) -> Unit
) {
    var stepValue by remember { mutableIntStateOf(currentValue) }

    SheetTitle(title)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "−",
            style = SettingsTheme.typography.title,
            color = if (stepValue > minValue) Theme.colors.text else Theme.colors.text.copy(alpha = 0.3f),
            modifier = Modifier
                .clickable(enabled = stepValue > minValue) {
                    stepValue = (stepValue - 1).coerceAtLeast(minValue)
                    onValueChanged(stepValue)
                }
                .padding(horizontal = 24.dp, vertical = 8.dp)
        )
        Text(
            text = valueFormatter(stepValue),
            style = SettingsTheme.typography.item,
            color = Theme.colors.text
        )
        Text(
            text = "+",
            style = SettingsTheme.typography.title,
            color = if (stepValue < maxValue) Theme.colors.text else Theme.colors.text.copy(alpha = 0.3f),
            modifier = Modifier
                .clickable(enabled = stepValue < maxValue) {
                    stepValue = (stepValue + 1).coerceAtMost(maxValue)
                    onValueChanged(stepValue)
                }
                .padding(horizontal = 24.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun SliderSheet(
    title: String,
    minValue: Int,
    maxValue: Int,
    currentValue: Int,
    liveUpdate: Boolean = false,
    step: Int = 1,
    valueFormatter: (Int) -> String = { it.toString() },
    onValueSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var sliderValue by remember { mutableIntStateOf(currentValue) }

    SheetTitle(title)
    Text(
        text = valueFormatter(sliderValue),
        style = SettingsTheme.typography.item,
        color = Theme.colors.text,
        textAlign = TextAlign.Start,
        modifier = Modifier.padding(vertical = 8.dp)
    )

    StepperSlider(
        value = sliderValue,
        onValueChange = {
            sliderValue = it
            if (liveUpdate) onValueSelected(sliderValue)
        },
        minValue = minValue,
        maxValue = maxValue,
        step = step,
        modifier = Modifier.padding(vertical = 8.dp)
    )

    if (!liveUpdate) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Theme.colors.text, style = SettingsTheme.typography.button) }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { onValueSelected(sliderValue); onDismiss() }) {
                Text(stringResource(R.string.btn_save), color = Theme.colors.text, style = SettingsTheme.typography.button)
            }
        }
    }
}

@Composable
fun <T> SingleChoiceSheet(
    title: String,
    options: List<T>,
    selectedIndex: Int?,
    optionLabel: (T) -> String = { it.toString() },
    fonts: List<AndroidTypeface>? = null,
    fontSize: Float = 18f,
    nonSelectable: (T) -> Boolean = { false },
    onItemDeleted: ((T, () -> Unit) -> Unit)? = null,
    isCustomFont: (T) -> Boolean = { false },
    isBuiltInFont: (T) -> Boolean = { false },
    onInfoClick: (() -> Unit)? = null,
    onSelect: (T, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var currentSelection by remember { mutableStateOf(selectedIndex) }
    LocalContext.current
    val textColor = Theme.colors.text
    Theme.colors.background

    SheetTitle(title)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        itemsIndexed(options) { index, option ->
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused = interactionSource.collectIsFocusedAsState().value
            val prefTextColor = Theme.colors.text
            val prefBackgroundColor = Theme.colors.background
            val controlColor = if (isFocused) prefBackgroundColor else Theme.colors.text
            val isNonSelectable = nonSelectable(option)
            val showDelete = onItemDeleted != null && isCustomFont(option)
            val label = optionLabel(option)
            val typeface = if (fonts != null && index < fonts.size) fonts[index] else null

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .then(with(SettingsComposable) {
                        Modifier.pillHighlight(isFocused, 6.dp, prefTextColor)
                    })
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            if (isNonSelectable) {
                                onSelect(option, index)
                            } else {
                                currentSelection = index
                                onSelect(option, index)
                                onDismiss()
                            }
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = !isNonSelectable && currentSelection == index,
                    onClick = null, // Handled by Row clickable
                    colors = RadioButtonDefaults.colors(
                        selectedColor = controlColor,
                        unselectedColor = controlColor
                    )
                )
                Spacer(Modifier.width(12.dp))
                if (typeface != null) {
                    val labelColor = if (isFocused) prefBackgroundColor else textColor
                    AndroidView(
                        factory = { ctx ->
                            TextView(ctx).apply {
                                this.typeface = typeface
                                textSize = fontSize
                            }
                        },
                        update = { tv ->
                            tv.text = label
                            tv.setTextColor(android.graphics.Color.argb(
                                (labelColor.alpha * 255).toInt().coerceIn(0, 255),
                                (labelColor.red * 255).toInt().coerceIn(0, 255),
                                (labelColor.green * 255).toInt().coerceIn(0, 255),
                                (labelColor.blue * 255).toInt().coerceIn(0, 255)
                            ))
                        },
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Text(
                        label,
                        style = SettingsTheme.typography.item,
                        color = if (isFocused) prefBackgroundColor else Theme.colors.text,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (showDelete) {
                    Box(
                        modifier = Modifier
                            .size(32.dp.scaled(rememberScreenScale()))
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {
                                    onItemDeleted?.invoke(option, onDismiss)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.cd_delete_font),
                            tint = Theme.colors.text,
                            modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))
                        )
                    }
                }
                if (!isNonSelectable && isBuiltInFont(option) && onInfoClick != null) {
                    Box(
                        modifier = Modifier
                            .size(32.dp.scaled(rememberScreenScale()))
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = { onInfoClick() }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.cd_font_license),
                            tint = Theme.colors.text,
                            modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TabbedFontPickerSheet(
    title: String,
    builtInOptions: List<String>,
    builtInFonts: List<AndroidTypeface>,
    customOptions: List<String>,
    customFonts: List<AndroidTypeface>,
    selectedIndex: Int?,
    isBuiltInFont: (String) -> Boolean = { false },
    onInfoClick: (() -> Unit)? = null,
    addCustomFontLabel: String? = null,
    onAddCustomFont: (() -> Unit)? = null,
    onSelect: (String, Boolean) -> Unit,
    onDelete: ((String, () -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var currentSelection by remember { mutableStateOf(selectedIndex) }
    val textColor = Theme.colors.text
    val initialTab = if (selectedIndex != null && selectedIndex >= builtInOptions.size) 1 else 0
    val selectedTab = remember { mutableIntStateOf(initialTab) }

    val tabTitle = when (selectedTab.intValue) {
        1 -> stringResource(R.string.custom_fonts)
        else -> title
    }
    SheetTitle(tabTitle)
    Column(modifier = Modifier.fillMaxWidth()) {
        SheetTabRow(
            selectedIndex = selectedTab.intValue,
            tabs = listOf(
                { Text(stringResource(R.string.tab_fonts), style = SettingsTheme.typography.item, color = LocalContentColor.current) },
                { Text(stringResource(R.string.tab_custom), style = SettingsTheme.typography.item, color = LocalContentColor.current) }
            ),
            onTabSelected = { selectedTab.intValue = it }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().height(280.dp)) {
            when (selectedTab.intValue) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    itemsIndexed(builtInOptions) { index, option ->
                        val typeface = if (index < builtInFonts.size) builtInFonts[index] else null
                        FontPickerRow(
                            label = option,
                            typeface = typeface,
                            isSelected = currentSelection == index,
                            textColor = textColor,
                            showInfoIcon = isBuiltInFont(option) && onInfoClick != null,
                            onInfoClick = onInfoClick,
                            onClick = {
                                currentSelection = index
                                onSelect(option, false)
                                onDismiss()
                            }
                        )
                    }
                }
                1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    if (addCustomFontLabel != null && onAddCustomFont != null) {
                        item {
                            val interactionSource = remember { MutableInteractionSource() }
                            val isFocused = interactionSource.collectIsFocusedAsState().value
                                            val prefTextColor = Theme.colors.text
                            val prefBackgroundColor = Theme.colors.background
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .then(with(SettingsComposable) {
                                        Modifier.pillHighlight(isFocused, 6.dp, prefTextColor)
                                    })
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = { onAddCustomFont() }
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Match RadioButton sizing for alignment
                                Box(contentAlignment = Alignment.Center) {
                                    RadioButton(
                                        selected = false,
                                        onClick = null,
                                        modifier = Modifier.alpha(0f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = stringResource(R.string.cd_add),
                                        tint = if (isFocused) prefBackgroundColor else textColor,
                                        modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    addCustomFontLabel,
                                    style = SettingsTheme.typography.item,
                                    color = if (isFocused) prefBackgroundColor else textColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    itemsIndexed(customOptions) { index, option ->
                        val globalIndex = builtInOptions.size + index
                        val typeface = if (index < customFonts.size) customFonts[index] else null
                        FontPickerRow(
                            label = option,
                            typeface = typeface,
                            isSelected = currentSelection == globalIndex,
                            textColor = textColor,
                            showDelete = onDelete != null,
                            onDelete = if (onDelete != null) { { onDelete(option, onDismiss) } } else null,
                            onClick = {
                                currentSelection = globalIndex
                                onSelect(option, true)
                                onDismiss()
                            }
                        )
                    }
                    if (customOptions.isEmpty() && (addCustomFontLabel == null || onAddCustomFont == null)) {
                        item {
                            Text(
                                stringResource(R.string.no_custom_fonts),
                                style = SettingsTheme.typography.item,
                                color = Theme.colors.text.copy(alpha = 0.5f),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontPickerRow(
    label: String,
    typeface: AndroidTypeface?,
    isSelected: Boolean,
    textColor: Color,
    showInfoIcon: Boolean = false,
    onInfoClick: (() -> Unit)? = null,
    showDelete: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val prefTextColor = Theme.colors.text
    val prefBackgroundColor = Theme.colors.background
    val controlColor = if (isFocused) prefBackgroundColor else Theme.colors.text

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .then(with(SettingsComposable) {
                    Modifier.pillHighlight(isFocused, 6.dp, prefTextColor)
                })
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = isSelected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = controlColor,
                    unselectedColor = controlColor
                )
            )
            Spacer(Modifier.width(12.dp))
            if (typeface != null) {
                val labelColor = if (isFocused) prefBackgroundColor else textColor
                AndroidView(
                    factory = { ctx ->
                        TextView(ctx).apply {
                            this.typeface = typeface
                            textSize = 18f
                            maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            includeFontPadding = false
                            gravity = android.view.Gravity.CENTER_VERTICAL
                        }
                    },
                    update = { tv ->
                        tv.text = label
                        tv.setTextColor(android.graphics.Color.argb(
                            (labelColor.alpha * 255).toInt().coerceIn(0, 255),
                            (labelColor.red * 255).toInt().coerceIn(0, 255),
                            (labelColor.green * 255).toInt().coerceIn(0, 255),
                            (labelColor.blue * 255).toInt().coerceIn(0, 255)
                        ))
                    },
                    modifier = Modifier.weight(1f).height(28.dp)
                )
            } else {
                Text(
                    label,
                    style = SettingsTheme.typography.item,
                    color = if (isFocused) prefBackgroundColor else Theme.colors.text,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (showDelete && onDelete != null) {
            Spacer(Modifier.width(8.dp))
            val deleteInteractionSource = remember { MutableInteractionSource() }
            val deleteIsFocused = deleteInteractionSource.collectIsFocusedAsState().value
            val deleteIconColor = if (deleteIsFocused) prefBackgroundColor else prefTextColor
            Box(
                modifier = Modifier
                    .size(28.dp.scaled(rememberScreenScale()))
                    .then(with(SettingsComposable) {
                        Modifier.pillHighlight(deleteIsFocused, 4.dp, prefTextColor)
                    })
                    .focusable(interactionSource = deleteInteractionSource)
                    .clickable(
                        indication = null,
                        interactionSource = deleteInteractionSource,
                        onClick = onDelete
                    )
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                        ) {
                            onDelete()
                            true
                        } else false
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.cd_delete_font),
                    tint = deleteIconColor,
                    modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))
                )
            }
        }
        if (showInfoIcon && onInfoClick != null) {
            Spacer(Modifier.width(8.dp))
            val infoInteractionSource = remember { MutableInteractionSource() }
            val infoIsFocused = infoInteractionSource.collectIsFocusedAsState().value
            val infoIconColor = if (infoIsFocused) prefBackgroundColor else prefTextColor
            Box(
                modifier = Modifier
                    .size(28.dp.scaled(rememberScreenScale()))
                    .then(with(SettingsComposable) {
                        Modifier.pillHighlight(infoIsFocused, 4.dp, prefTextColor)
                    })
                    .focusable(interactionSource = infoInteractionSource)
                    .clickable(
                        indication = null,
                        interactionSource = infoInteractionSource,
                        onClick = { onInfoClick() }
                    )
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                        ) {
                            onInfoClick()
                            true
                        } else false
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.cd_font_license),
                    tint = infoIconColor,
                    modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))
                )
            }
        }
    }
}

@Composable
fun GestureActionPickerSheet(
    title: String,
    @Suppress("UNUSED_PARAMETER") flag: AppDrawerFlag,
    allowedActions: List<Action>,
    currentAction: Action,
    currentAppLabel: String,
    viewModel: MainViewModel,
    onSelect: (Action, AppListItem?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val selectedTabIndex = remember { mutableIntStateOf(0) }
    val showOpenAppTab = Action.OpenApp in allowedActions

    val inkosActions = buildList {
        if (Action.Disabled in allowedActions) add(Action.Disabled)
        addAll(Action.INKOS_ACTIONS.filter { it in allowedActions })
    }
    val systemActions = buildList {
        if (Action.Disabled in allowedActions) add(Action.Disabled)
        addAll(Action.SYSTEM_ACTIONS.filter { it != Action.Disabled && it in allowedActions })
    }

    val appList by viewModel.getAppList(includeHiddenApps = true, flag = null).collectAsState(initial = emptyList())
    val filteredApps = remember(appList) {
        appList.filter {
            val pkg = it.activityPackage
            pkg.isNotBlank() &&
                !pkg.startsWith("com.inkos.internal.") &&
                !(pkg == context.packageName && !it.shortcutId.isNullOrEmpty())
        }.sortedWith(
            compareBy(java.text.Collator.getInstance().apply { strength = java.text.Collator.PRIMARY }) {
                it.customLabel.takeIf { l -> l.isNotEmpty() } ?: it.activityLabel
            }
        )
    }

    val gestureTabTitle = when (selectedTabIndex.intValue) {
        0 -> if (showOpenAppTab) context.getString(R.string.open_app) else context.getString(R.string.gesture_tab_inkos)
        1 -> if (showOpenAppTab) context.getString(R.string.gesture_tab_inkos) else context.getString(R.string.gesture_tab_android)
        2 -> context.getString(R.string.gesture_tab_android)
        else -> title
    }
    SheetTitle(gestureTabTitle)
    Column(modifier = Modifier.fillMaxWidth()) {
        SheetTabRow(
            selectedIndex = selectedTabIndex.intValue,
            tabs = buildList {
                if (showOpenAppTab) add(@Composable { Text(context.getString(R.string.open_app), style = SettingsTheme.typography.item, color = LocalContentColor.current) })
                add(@Composable { Icon(painter = painterResource(R.drawable.ic_foreground), contentDescription = context.getString(R.string.gesture_tab_inkos), modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))) })
                add(@Composable { Icon(painter = painterResource(R.drawable.ic_system_shortcut), contentDescription = context.getString(R.string.gesture_tab_system), modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))) })
            },
            onTabSelected = { selectedTabIndex.intValue = it }
        )
        Spacer(modifier = Modifier.height(16.dp))

        val currentTab = selectedTabIndex.intValue
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
        ) {
            when {
                showOpenAppTab && currentTab == 0 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        if (Action.Disabled in allowedActions) {
                            item {
                                GesturePickerRow(
                                    label = context.getString(R.string.disabled),
                                    isSelected = currentAction == Action.Disabled
                                ) {
                                    onSelect(Action.Disabled, null)
                                    onDismiss()
                                }
                            }
                        }
                        items(filteredApps) { app ->
                            val label = app.customLabel.takeIf { it.isNotEmpty() } ?: app.activityLabel
                            GesturePickerRow(
                                label = label,
                                isSelected = currentAction == Action.OpenApp && currentAppLabel == label
                            ) {
                                onSelect(Action.OpenApp, app)
                                onDismiss()
                            }
                        }
                    }
                }
                (showOpenAppTab && currentTab == 1) || (!showOpenAppTab && currentTab == 0) -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        items(inkosActions) { action ->
                            val label = if (action == Action.OpenAppDrawer) {
                                context.getString(R.string.app_drawer)
                            } else {
                                action.getString(context)
                            }
                            GesturePickerRow(
                                label = label,
                                isSelected = currentAction == action
                            ) {
                                onSelect(action, null)
                                onDismiss()
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        items(systemActions) { action ->
                            val label = if (action == Action.OpenAppDrawer) {
                                context.getString(R.string.app_drawer)
                            } else {
                                action.getString(context)
                            }
                            GesturePickerRow(
                                label = label,
                                isSelected = currentAction == action
                            ) {
                                onSelect(action, null)
                                onDismiss()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GesturePickerRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val prefTextColor = Theme.colors.text
    val prefBackgroundColor = Theme.colors.background
    val controlColor = if (isFocused) prefBackgroundColor else Theme.colors.text

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .then(with(SettingsComposable) { Modifier.pillHighlight(isFocused, 6.dp, prefTextColor) })
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = controlColor,
                unselectedColor = controlColor
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            style = SettingsTheme.typography.item,
            color = if (isFocused) prefBackgroundColor else Theme.colors.text,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
fun MultiChoiceSheet(
    title: String,
    items: List<String>,
    initialChecked: BooleanArray,
    onConfirm: (List<Int>) -> Unit,
    onDismiss: () -> Unit,
    showSelectAll: Boolean = false,
    iconPackages: Array<out String?>? = null
) {
    val checkedList = remember {
        mutableStateListOf<Boolean>().apply { addAll(initialChecked.toList()) }
    }
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val context = LocalContext.current
    val checkShape = remember { ShapeHelper.getRoundedCornerShape(Prefs(context).textIslandsShape, pillRadius = 50.dp, roundedRadius = 4.dp) }

    DisposableEffect(Unit) {
        onDispose {
            onConfirm(checkedList.indices.filter { checkedList[it] })
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val screenScale = rememberScreenScale()
        val reserved = 190.dp.scaled(screenScale)
        val rowHeight = 56.dp.scaled(screenScale)
        val rowsPerPage = ((maxHeight - reserved) / rowHeight).toInt().coerceIn(4, 16)
        var query by remember { mutableStateOf("") }
        val visibleIndices = remember(items, query) {
            val q = query.trim()
            items.indices.filter { q.isEmpty() || items[it].contains(q, ignoreCase = true) }
        }
        val pages = remember(visibleIndices, rowsPerPage) { visibleIndices.chunked(rowsPerPage) }
        val pageCount = pages.size.coerceAtLeast(1)
        var pageIndex by remember { mutableStateOf(0) }
        LaunchedEffect(query, visibleIndices.size, rowsPerPage) {
            pageIndex = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            if (query.isNotEmpty()) pageIndex = 0
        }
        var dragX by remember { mutableStateOf(0f) }

        Column(modifier = Modifier.fillMaxWidth()) {
            SheetTitle(title)
            if (showSelectAll) {
                val buttonShape = remember { ShapeHelper.getRoundedCornerShape(Prefs(context).textIslandsShape, pillRadius = 50.dp, roundedRadius = 4.dp) }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectAllToggleButton(
                        label = stringResource(R.string.select_all),
                        textColor = textColor,
                        bgColor = bgColor,
                        shape = buttonShape,
                        screenScale = screenScale,
                        onClick = {
                            for (i in checkedList.indices) checkedList[i] = true
                            try { com.github.gezimos.inkos.helper.utils.VibrationHelper.trigger(com.github.gezimos.inkos.helper.utils.VibrationHelper.Effect.SELECT) } catch (_: Exception) {}
                        }
                    )
                    SelectAllToggleButton(
                        label = stringResource(R.string.deselect_all),
                        textColor = textColor,
                        bgColor = bgColor,
                        shape = buttonShape,
                        screenScale = screenScale,
                        onClick = {
                            for (i in checkedList.indices) checkedList[i] = false
                            try { com.github.gezimos.inkos.helper.utils.VibrationHelper.trigger(com.github.gezimos.inkos.helper.utils.VibrationHelper.Effect.SELECT) } catch (_: Exception) {}
                        }
                    )
                }
            }
            // 与其他搜索入口共用同一个组件（药丸 + 居中半透明「搜索」+ 输入后右侧清除叉）。
            com.github.gezimos.inkos.ui.compose.InkSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.search_placeholder),
                fontSize = 16.sp.scaled(screenScale)
            )

            if (visibleIndices.isEmpty()) {
                Spacer(modifier = Modifier.height(rowHeight * rowsPerPage))
                Text(
                    text = stringResource(R.string.no_matching_items),
                    style = SettingsTheme.typography.item,
                    color = textColor.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 纵向清单：左右键翻页（侧键发 F1/F2 的机器没有 Page 键）
                        .onPageKeys(
                            onPrevious = { if (pageIndex > 0) pageIndex-- },
                            onNext = { if (pageIndex < pageCount - 1) pageIndex++ },
                            arrowsPage = true
                        )
                        .pointerInput(pageCount) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dragAmount -> dragX += dragAmount },
                                onDragEnd = {
                                    if (dragX > 48f && pageIndex > 0) pageIndex--
                                    else if (dragX < -48f && pageIndex < pageCount - 1) pageIndex++
                                    dragX = 0f
                                },
                                onDragCancel = { dragX = 0f }
                            )
                        }
                ) {
                    val pageIndices = pages.getOrNull(pageIndex).orEmpty()
                    pageIndices.forEach { index ->
                        MultiChoiceRow(
                            label = items[index],
                            checked = checkedList[index],
                            textColor = textColor,
                            bgColor = bgColor,
                            checkShape = checkShape,
                            minHeight = rowHeight,
                            iconPackage = iconPackages?.getOrNull(index),
                            onToggle = { checkedList[index] = it }
                        )
                    }
                    repeat(rowsPerPage - pageIndices.size) {
                        Spacer(modifier = Modifier.height(rowHeight))
                    }
                    if (pageCount > 1) {
                        // 最多 8 个点 + 有页才显示的箭头：弹出键盘后可视行数变少、页数会暴涨，
                        // 之前每页一个点会画出十几二十个点，把列表挤没了。
                        SettingsComposable.PagedNavRow(
                            currentPage = pageIndex,
                            pageCount = pageCount,
                            onPrev = { if (pageIndex > 0) pageIndex-- },
                            onNext = { if (pageIndex < pageCount - 1) pageIndex++ },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            maxDots = 8,
                            prevLabel = stringResource(R.string.btn_back),
                            nextLabel = stringResource(R.string.home_tooltip_next)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectAllToggleButton(
    label: String,
    textColor: Color,
    bgColor: Color,
    shape: androidx.compose.ui.graphics.Shape,
    screenScale: Float,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val fg = if (isFocused) bgColor else textColor
    val bg = if (isFocused) textColor else Color.Transparent
    val baseFontSize = SettingsTheme.typography.button.fontSize
    val scaledFontSize = if (baseFontSize != androidx.compose.ui.unit.TextUnit.Unspecified) (baseFontSize.value * 0.65f).sp else 11.sp
    Box(
        modifier = Modifier
            .border(2.dp.scaled(screenScale), textColor, shape)
            .background(bg, shape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            style = SettingsTheme.typography.button,
            fontSize = scaledFontSize
        )
    }
}

@Composable
private fun MultiChoiceRow(
    label: String,
    checked: Boolean,
    textColor: Color,
    bgColor: Color,
    checkShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(4.dp),
    minHeight: androidx.compose.ui.unit.Dp = 0.dp,
    iconPackage: String? = null,
    onToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val appIcon = remember(iconPackage) {
        iconPackage?.let { pkg ->
            try { context.packageManager.getApplicationIcon(pkg) } catch (_: Exception) { null }
        }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val rowTextColor = if (isFocused) bgColor else textColor
    val rowBgColor = if (isFocused) textColor else bgColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(vertical = 8.dp)
            .then(with(SettingsComposable) { Modifier.pillHighlight(isFocused, 6.dp, textColor, outerVertical = 6.dp) })
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                onToggle(!checked)
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = checked,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = rowTextColor,
                unselectedColor = rowTextColor
            )
        )
        Spacer(Modifier.width(12.dp))
        if (appIcon != null) {
            val bmp = remember(appIcon) {
                com.github.gezimos.inkos.helper.IconUtility.drawableToBitmap(appIcon, 96).asImageBitmap()
            }
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.graphics.painter.BitmapPainter(bmp),
                contentDescription = null,
                modifier = Modifier.height(28.dp).padding(end = 10.dp)
            )
        }
        Text(label, style = SettingsTheme.typography.item, color = rowTextColor)
    }
}
data class ShortcutGroup(
    val groupName: String,
    val items: List<ShortcutItem>
)

data class ShortcutItem(
    val key: String,
    val label: String
)

@Composable
fun GroupedMultiChoiceSheet(
    title: String,
    pinnedGroup: ShortcutGroup?,
    appGroups: List<ShortcutGroup>,
    selectedKeys: Set<String>,
    onSelectionChanged: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val currentSelection = remember { mutableStateOf(selectedKeys.toMutableSet()) }
    val checkShapeContext = LocalContext.current
    val checkShape = remember { ShapeHelper.getRoundedCornerShape(Prefs(checkShapeContext).textIslandsShape, pillRadius = 50.dp, roundedRadius = 4.dp) }

    fun toggleItem(key: String) {
        val newSelection = currentSelection.value.toMutableSet()
        if (newSelection.contains(key)) {
            newSelection.remove(key)
        } else {
            newSelection.add(key)
        }
        currentSelection.value = newSelection
        onSelectionChanged(newSelection)
    }

    fun toggleGroup(group: ShortcutGroup) {
        val groupKeys = group.items.map { it.key }.toSet()
        val allSelected = groupKeys.all { currentSelection.value.contains(it) }
        val newSelection = currentSelection.value.toMutableSet()
        if (allSelected) {
            // Deselect all in group
            newSelection.removeAll(groupKeys)
        } else {
            // Select all in group
            newSelection.addAll(groupKeys)
        }
        currentSelection.value = newSelection
        onSelectionChanged(newSelection)
    }
    
    fun isGroupFullySelected(group: ShortcutGroup): Boolean {
        return group.items.all { currentSelection.value.contains(it.key) }
    }
    
    fun isGroupPartiallySelected(group: ShortcutGroup): Boolean {
        val selectedCount = group.items.count { currentSelection.value.contains(it.key) }
        return selectedCount > 0 && selectedCount < group.items.size
    }

    SheetTitle(title)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        // Pinned shortcuts section
        if (pinnedGroup != null && pinnedGroup.items.isNotEmpty()) {
            item {
                GroupHeader(
                    groupName = pinnedGroup.groupName,
                    isFullySelected = isGroupFullySelected(pinnedGroup),
                    isPartiallySelected = isGroupPartiallySelected(pinnedGroup),
                    checkShape = checkShape,
                    onClick = { toggleGroup(pinnedGroup) }
                )
            }
            items(pinnedGroup.items) { item ->
                ShortcutItemRow(
                    item = item,
                    isSelected = currentSelection.value.contains(item.key),
                    onToggle = { toggleItem(item.key) },
                    indented = true,
                    checkShape = checkShape
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
            }
        }
        
        // App groups
        appGroups.forEach { group ->
            item {
                GroupHeader(
                    groupName = group.groupName,
                    isFullySelected = isGroupFullySelected(group),
                    isPartiallySelected = isGroupPartiallySelected(group),
                    checkShape = checkShape,
                    onClick = { toggleGroup(group) }
                )
            }
            items(group.items) { item ->
                ShortcutItemRow(
                    item = item,
                    isSelected = currentSelection.value.contains(item.key),
                    onToggle = { toggleItem(item.key) },
                    indented = true,
                    checkShape = checkShape
                )
            }
        }
    }
}

@Composable
private fun GroupHeader(
    groupName: String,
    isFullySelected: Boolean,
    @Suppress("UNUSED_PARAMETER") isPartiallySelected: Boolean,
    checkShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(4.dp),
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val rowTextColor = if (isFocused) bgColor else textColor
    val rowBgColor = if (isFocused) textColor else bgColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .then(with(SettingsComposable) {
                Modifier.pillHighlight(isFocused, 6.dp, textColor)
            })
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = isFullySelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = rowTextColor,
                unselectedColor = rowTextColor
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(
            groupName,
            style = SettingsTheme.typography.item.copy(fontWeight = FontWeight.Bold),
            color = rowTextColor
        )
    }
}

@Composable
private fun ShortcutItemRow(
    item: ShortcutItem,
    isSelected: Boolean,
    onToggle: () -> Unit,
    @Suppress("UNUSED_PARAMETER") indented: Boolean = false,
    checkShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(4.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val rowTextColor = if (isFocused) bgColor else textColor
    val rowBgColor = if (isFocused) textColor else bgColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .then(with(SettingsComposable) {
                Modifier.pillHighlight(isFocused, 6.dp, textColor)
            })
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = rowTextColor,
                unselectedColor = rowTextColor
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(
            "• ${item.label}",
            style = SettingsTheme.typography.item,
            color = rowTextColor
        )
    }
}

@Composable
private fun AppGroupLabelRow(groupName: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            groupName,
            style = SettingsTheme.typography.item.copy(fontWeight = FontWeight.Bold),
            color = Theme.colors.text
        )
    }
}

@Composable
fun TabbedShortcutsSheet(
    title: String,
    appGroups: List<ShortcutGroup>,
    inkosItems: List<ShortcutItem>,
    pinnedItems: List<ShortcutItem>,
    selectedKeys: Set<String>,
    onSelectionChanged: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentSelection = remember { mutableStateOf(selectedKeys.toMutableSet()) }
    val checkShapeContext = LocalContext.current
    val checkShape = remember { ShapeHelper.getRoundedCornerShape(Prefs(checkShapeContext).textIslandsShape, pillRadius = 50.dp, roundedRadius = 4.dp) }
    val selectedTabIndex = remember { mutableIntStateOf(0) }

    fun toggleItem(key: String) {
        val newSelection = currentSelection.value.toMutableSet()
        if (newSelection.contains(key)) newSelection.remove(key) else newSelection.add(key)
        currentSelection.value = newSelection
        onSelectionChanged(newSelection)
    }

    val tabTitle = when (selectedTabIndex.intValue) {
        1 -> context.getString(R.string.gesture_tab_inkos)
        2 -> context.getString(R.string.gesture_tab_android)
        3 -> context.getString(R.string.shortcut_tab_pinned)
        else -> title
    }
    SheetTitle(tabTitle)
    Column(modifier = Modifier.fillMaxWidth()) {
        SheetTabRow(
            selectedIndex = selectedTabIndex.intValue,
            tabs = listOf(
                { Icon(imageVector = Icons.Rounded.Apps, contentDescription = context.getString(R.string.shortcut_tab_apps), modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))) },
                { Icon(painter = painterResource(R.drawable.ic_foreground), contentDescription = context.getString(R.string.gesture_tab_inkos), modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))) },
                { Icon(imageVector = Icons.Rounded.Android, contentDescription = context.getString(R.string.gesture_tab_system), modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))) },
                { Icon(imageVector = Icons.Rounded.PushPin, contentDescription = context.getString(R.string.shortcut_tab_pinned), modifier = Modifier.size(24.dp.scaled(rememberScreenScale()))) }
            ),
            onTabSelected = { selectedTabIndex.intValue = it }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().height(280.dp)) {
            when (selectedTabIndex.intValue) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    appGroups.forEach { group ->
                        item { AppGroupLabelRow(group.groupName) }
                        items(group.items) { item ->
                            ShortcutItemRow(
                                item = item,
                                isSelected = currentSelection.value.contains(item.key),
                                onToggle = { toggleItem(item.key) },
                                indented = true,
                                checkShape = checkShape
                            )
                        }
                    }
                    if (appGroups.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.no_app_shortcuts),
                                style = SettingsTheme.typography.item,
                                color = Theme.colors.text,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
                1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    items(inkosItems) { item ->
                        ShortcutItemRow(
                            item = item,
                            isSelected = currentSelection.value.contains(item.key),
                            onToggle = { toggleItem(item.key) },
                            indented = false,
                            checkShape = checkShape
                        )
                    }
                    if (inkosItems.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.no_inkos_shortcuts),
                                style = SettingsTheme.typography.item,
                                color = Theme.colors.text,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
                2 -> Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.system_shortcuts_search_hint),
                        style = SettingsTheme.typography.item,
                        color = Theme.colors.text
                    )
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    items(pinnedItems) { item ->
                        ShortcutItemRow(
                            item = item,
                            isSelected = currentSelection.value.contains(item.key),
                            onToggle = { toggleItem(item.key) },
                            indented = false,
                            checkShape = checkShape
                        )
                    }
                    if (pinnedItems.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.no_pinned_shortcuts),
                                style = SettingsTheme.typography.item,
                                color = Theme.colors.text,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InputSheet(
    title: String,
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var textValue by remember { mutableStateOf(initialValue) }

    fun saveAndDismiss() {
        onConfirm(textValue)
        onDismiss()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && (keyEvent.key == Key.Enter || keyEvent.key == Key.DirectionCenter)) {
                    saveAndDismiss()
                    true
                } else false
            }
    ) {
        SheetTitle(title)
        OutlinedTextField(
            value = textValue,
            onValueChange = { textValue = it.replace("\n", "") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            textStyle = SettingsTheme.typography.item.copy(color = Theme.colors.text),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { saveAndDismiss() })
        )
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Theme.colors.text, style = SettingsTheme.typography.button) }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { saveAndDismiss() }) {
                Text(stringResource(R.string.btn_save), color = Theme.colors.text, style = SettingsTheme.typography.button)
            }
        }
    }
}

private fun colorToHsv(c: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (c.red * 255).roundToInt().coerceIn(0, 255),
        (c.green * 255).roundToInt().coerceIn(0, 255),
        (c.blue * 255).roundToInt().coerceIn(0, 255),
        hsv
    )
    return hsv
}

private fun hsvToColor(hue: Float, saturation: Float, value: Float, alpha: Float): Color {
    val androidColor = android.graphics.Color.HSVToColor(
        (alpha * 255).roundToInt().coerceIn(0, 255),
        floatArrayOf(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
    )
    return Color(androidColor)
}

private fun colorToHex(c: Color): String {
    val r = (c.red * 255).roundToInt().coerceIn(0, 255)
    val g = (c.green * 255).roundToInt().coerceIn(0, 255)
    val b = (c.blue * 255).roundToInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}

private fun parseHex(hex: String): Color? {
    val s = hex.trim().removePrefix("#")
    if (s.length != 6) return null
    val r = s.substring(0, 2).toIntOrNull(16) ?: return null
    val g = s.substring(2, 4).toIntOrNull(16) ?: return null
    val b = s.substring(4, 6).toIntOrNull(16) ?: return null
    return Color(r / 255f, g / 255f, b / 255f, 1f)
}

@Composable
fun ColorPickerSheet(
    title: String,
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialHsv = remember(initialColor) { colorToHsv(initialColor) }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val color = remember(hue, saturation, value) {
        hsvToColor(hue, saturation, value, 1f)
    }
    val hueColor = remember(hue) { hsvToColor(hue, 1f, 1f, 1f) }
    val hexString = remember(color) { colorToHex(color) }
    val onColorSelectedState = rememberUpdatedState(onColorSelected)
    LaunchedEffect(color) { onColorSelectedState.value(color) }
    val screenScale = rememberScreenScale()
    val pickerHeight = 120.dp.scaled(screenScale)
    val boxShape = RoundedCornerShape(8.dp.scaled(screenScale))
    var boxSize by remember { mutableStateOf(Offset.Zero) }
    val focusManager = LocalFocusManager.current

    SheetTitle(title)
    Spacer(Modifier.height(4.dp.scaled(screenScale)))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(pickerHeight)
            .clip(boxShape)
            .border(1.5.dp.scaled(screenScale), Theme.colors.text, boxShape)
            .onSizeChanged { boxSize = Offset(it.width.toFloat(), it.height.toFloat()) }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Enter, Key.DirectionCenter -> {
                        focusManager.moveFocus(FocusDirection.Next)
                        true
                    }
                    Key.DirectionLeft -> { saturation = (saturation - 0.03f).coerceIn(0f, 1f); true }
                    Key.DirectionRight -> { saturation = (saturation + 0.03f).coerceIn(0f, 1f); true }
                    Key.DirectionUp -> { value = (value + 0.03f).coerceIn(0f, 1f); true }
                    Key.DirectionDown -> { value = (value - 0.03f).coerceIn(0f, 1f); true }
                    else -> false
                }
            }
            .pointerInput(boxSize) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val w = boxSize.x.coerceAtLeast(1f)
                        val h = boxSize.y.coerceAtLeast(1f)
                        saturation = (offset.x / w).coerceIn(0f, 1f)
                        value = 1f - (offset.y / h).coerceIn(0f, 1f)
                    }
                ) { change, _ ->
                    change.consume()
                    val w = boxSize.x.coerceAtLeast(1f)
                    val h = boxSize.y.coerceAtLeast(1f)
                    saturation = (change.position.x / w).coerceIn(0f, 1f)
                    value = 1f - (change.position.y / h).coerceIn(0f, 1f)
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, hueColor),
                    startX = 0f,
                    endX = w
                ),
                size = size
            )
            // Layer 2: vertical transparent -> black (value)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = h
                ),
                size = size
            )
            // Handle circle at (saturation * w, (1-value) * h)
            val px = saturation * size.width
            val py = (1f - value) * size.height
            val r = 8.dp.toPx()
            drawCircle(Color.White, radius = r, center = Offset(px, py))
            drawCircle(Color.Black.copy(alpha = 0.3f), radius = r + 1.5.dp.toPx(), center = Offset(px, py), style = Stroke(width = 1.5.dp.toPx()))
        }
    }

    // Hue slider: rainbow gradient track
    Spacer(Modifier.height(12.dp.scaled(screenScale)))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp.scaled(screenScale))
            .clip(boxShape)
            .border(1.5.dp.scaled(screenScale), Theme.colors.text, boxShape)
    ) {
        val hueThumbR = 7.dp.scaled(screenScale)
        val hueBorderPx = 1.5.dp.scaled(screenScale)
        val hueBgColor = Theme.colors.background
        val hueTextColor = Theme.colors.text
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.Enter, Key.DirectionCenter -> {
                            focusManager.moveFocus(FocusDirection.Next)
                            true
                        }
                        Key.DirectionLeft -> { hue = (hue - 5f).coerceIn(0f, 360f); true }
                        Key.DirectionRight -> { hue = (hue + 5f).coerceIn(0f, 360f); true }
                        else -> false
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            hue = ((offset.x / size.width).coerceIn(0f, 1f) * 360f)
                        }
                    ) { change, _ ->
                        change.consume()
                        hue = ((change.position.x / size.width).coerceIn(0f, 1f) * 360f)
                    }
                }
        ) {
            val centerY = size.height / 2f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFF0000.toInt()), Color(0xFFFF7F00.toInt()),
                        Color(0xFFFFFF00.toInt()), Color(0xFF00FF00.toInt()),
                        Color(0xFF00FFFF.toInt()), Color(0xFF0000FF.toInt()),
                        Color(0xFF8B00FF.toInt()), Color(0xFFFF0000.toInt())
                    ),
                    startX = 0f, endX = size.width
                )
            )
            val thumbX = (hue / 360f) * size.width
            val thumbRPx = hueThumbR.toPx()
            val borderPx = hueBorderPx.toPx()
            drawCircle(color = hueBgColor, radius = thumbRPx, center = Offset(thumbX, centerY))
            drawCircle(color = hueTextColor, radius = thumbRPx, center = Offset(thumbX, centerY), style = Stroke(width = borderPx))
        }
    }

    // Hex color bar with swatch, hex code, copy/paste
    Spacer(Modifier.height(12.dp.scaled(screenScale)))
    val colorHexBarHeight = 28.dp.scaled(screenScale)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(colorHexBarHeight)
            .clip(boxShape)
            .border(1.5.dp.scaled(screenScale), Theme.colors.text, boxShape)
    ) {
        Box(
            modifier = Modifier
                .width(colorHexBarHeight)
                .fillMaxHeight()
                .background(color)
        )
        Box(
            modifier = Modifier
                .width(1.5.dp.scaled(screenScale))
                .fillMaxHeight()
                .background(Theme.colors.text)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 8.dp.scaled(screenScale)),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = hexString,
                style = SettingsTheme.typography.item,
                fontSize = SettingsTheme.typography.item.fontSize * 0.7f,
                color = Theme.colors.text,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .width(1.5.dp.scaled(screenScale))
                .fillMaxHeight()
                .background(Theme.colors.text)
        )
        Text(
            text = stringResource(R.string.btn_copy),
            style = SettingsTheme.typography.item,
            fontSize = SettingsTheme.typography.item.fontSize * 0.7f,
            color = Theme.colors.text,
            maxLines = 1,
            modifier = Modifier
                .fillMaxHeight()
                .clickable {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(
                        ClipData.newPlainText("color", hexString)
                    )
                    android.widget.Toast.makeText(context, context.getString(R.string.toast_copied), android.widget.Toast.LENGTH_SHORT).show()
                }
                .padding(horizontal = 8.dp.scaled(screenScale))
                .wrapContentHeight(Alignment.CenterVertically)
        )
        Box(
            modifier = Modifier
                .width(1.5.dp.scaled(screenScale))
                .fillMaxHeight()
                .background(Theme.colors.text)
        )
        Text(
            text = stringResource(R.string.btn_paste),
            style = SettingsTheme.typography.item,
            fontSize = SettingsTheme.typography.item.fontSize * 0.7f,
            color = Theme.colors.text,
            maxLines = 1,
            modifier = Modifier
                .fillMaxHeight()
                .clickable {
                    val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip
                    val pasted = clip?.getItemAt(0)?.text?.toString() ?: return@clickable
                    parseHex(pasted)?.let { parsed ->
                        val hsv = colorToHsv(parsed)
                        hue = hsv[0]
                        saturation = hsv[1]
                        value = hsv[2]
                        android.widget.Toast.makeText(context, context.getString(R.string.toast_pasted), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(horizontal = 8.dp.scaled(screenScale))
                .wrapContentHeight(Alignment.CenterVertically)
        )
    }

}

@Composable
fun PrivacyPolicySheet(onDismiss: () -> Unit) {
    SheetTitle(stringResource(R.string.privacy_policy))
    Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
        LazyColumn {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(stringResource(R.string.privacy_updated), style = SettingsTheme.typography.item, color = Theme.colors.text)

                    Text(stringResource(R.string.privacy_no_data_title), style = SettingsTheme.typography.title, color = Theme.colors.text, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.privacy_no_data_body), style = SettingsTheme.typography.item, color = Theme.colors.text)

                    Text(stringResource(R.string.privacy_no_server_title), style = SettingsTheme.typography.title, color = Theme.colors.text, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.privacy_no_server_body), style = SettingsTheme.typography.item, color = Theme.colors.text)

                    Text(stringResource(R.string.privacy_local_title), style = SettingsTheme.typography.title, color = Theme.colors.text, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.privacy_local_body), style = SettingsTheme.typography.item, color = Theme.colors.text)

                    Text(stringResource(R.string.privacy_open_source_title), style = SettingsTheme.typography.title, color = Theme.colors.text, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.privacy_open_source_body), style = SettingsTheme.typography.item, color = Theme.colors.text)
                }
            }
        }
    }
}

@Composable
fun FontLicenseSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val licenseText = remember {
        context.resources.openRawResource(R.raw.ofl_license).bufferedReader().use { it.readText() }
    }
    SheetTitle(stringResource(R.string.ofl_title))
    Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
        LazyColumn {
            item {
                Text(
                    text = licenseText,
                    style = SettingsTheme.typography.item,
                    color = Theme.colors.text,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun GestureVsPageConflictSheet(onDismiss: () -> Unit) {
    SheetTitle(stringResource(R.string.gesture_vs_page_conflict_title))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.gesture_vs_page_conflict_line1),
            style = SettingsTheme.typography.item,
            color = Theme.colors.text
        )
        Text(
            text = stringResource(R.string.gesture_vs_page_conflict_line2),
            style = SettingsTheme.typography.item,
            color = Theme.colors.text
        )
        Text(
            text = stringResource(R.string.gesture_vs_page_conflict_line3),
            style = SettingsTheme.typography.item,
            color = Theme.colors.text
        )
    }
}

@Composable
fun ErrorSheet(title: String, message: String, onDismiss: () -> Unit) {
    SheetTitle(title)
    Text(text = message, style = SettingsTheme.typography.item, color = Theme.colors.text, modifier = Modifier.padding(vertical = 8.dp))
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_ok), color = Theme.colors.text, style = SettingsTheme.typography.button) }
    }
}

@Composable
fun BackupRestoreSheet(
    onBackupAllData: () -> Unit,
    onRestoreData: () -> Unit,
    onClearAllData: () -> Unit,
    onDismiss: () -> Unit
) {
    SheetTitle(stringResource(R.string.backup_restore_title))

    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.backup_all_data),
            imageVector = Icons.Rounded.Smartphone,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = { onBackupAllData(); onDismiss() }
        )
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.restore_data),
            imageVector = Icons.Rounded.Restore,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = { onRestoreData(); onDismiss() }
        )
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.clear_all_data),
            imageVector = Icons.Filled.Delete,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = {
                onDismiss()
                onClearAllData()
            }
        )
    }
}

@Composable
fun ThemeSheet(
    onExportTheme: () -> Unit,
    onImportTheme: () -> Unit,
    onDismiss: () -> Unit
) {
    SheetPanelTitle(stringResource(R.string.theme_export_import))
    SheetPanelDescription(
        text = stringResource(R.string.theme_scope_hint),
        modifier = Modifier.padding(bottom = 8.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.export_theme),
            imageVector = Icons.Rounded.Edit,
            fillWidth = false,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = { onExportTheme(); onDismiss() }
        )
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.import_theme),
            imageVector = Icons.Rounded.FileOpen,
            fillWidth = false,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = { onImportTheme(); onDismiss() }
        )
    }
}

@Composable
fun ConfirmSheet(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    SheetTitle(title)
    Text(
        text = message,
        style = SettingsTheme.typography.item,
        color = Theme.colors.text,
        modifier = Modifier.padding(vertical = 8.dp)
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) { Text(cancelText, color = Theme.colors.text, style = SettingsTheme.typography.button) }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirmText, color = Theme.colors.text, style = SettingsTheme.typography.button) }
    }
}

@Composable
fun InkosWallpaperInfoSheet(onDismiss: () -> Unit) {
    SheetTitle(stringResource(R.string.what_is_inkos_wallpaper))
    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.inkos_wallpaper_explanation),
            style = SettingsTheme.typography.item,
            color = Theme.colors.text,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    }
}

@Composable
fun IconStylePickerSheet(
    currentMode: Int,
    currentIconPack: String,
    iconPacks: List<Pair<String, String>>,
    showIcons: Boolean = true,
    currentIconShape: Int = 0,
    onSelect: (mode: Int, packPackage: String?) -> Unit,
    onShapeSelect: ((Int) -> Unit)? = null,
    unavailableHint: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val prefs = remember { Prefs(context) }
    var liveIconShape by remember { mutableIntStateOf(currentIconShape) }
    val islandsShape = remember { prefs.textIslandsShape }
    remember(islandsShape) { ShapeHelper.getRoundedCornerShape(islandsShape, pillRadius = 50.dp, roundedRadius = 4.dp) }
    val cardShape = remember(islandsShape) { ShapeHelper.getRoundedCornerShape(islandsShape, pillRadius = 12.dp, roundedRadius = 6.dp) }
    val iconPreviewShape = remember(liveIconShape) { ShapeHelper.getRoundedCornerShape(liveIconShape, pillRadius = 50.dp, roundedRadius = 8.dp) }
    val iconSizePx = remember { (48 * context.resources.displayMetrics.density).toInt() }

    // Android system icon for System preview
    val androidBitmap = remember {
        try {
            val drawable = context.packageManager.getApplicationIcon("com.android.settings")
            IconUtility.drawableToBitmap(drawable, iconSizePx)
        } catch (_: Exception) { null }
    }

    data class IconOption(val label: String, val mode: Int, val packPkg: String? = null)
    val options = remember(iconPacks, unavailableHint) {
        if (!unavailableHint.isNullOrBlank()) {
            listOf(IconOption(context.getString(R.string.icon_none), -1))
        } else buildList {
            add(IconOption(context.getString(R.string.icon_none), -1))
            add(IconOption(context.getString(R.string.icon_letters), 0))
            add(IconOption(context.getString(R.string.icon_inkos), 4))
            add(IconOption(context.getString(R.string.icon_minimal), 5))
            add(IconOption(context.getString(R.string.icon_filled), 6))
            add(IconOption(context.getString(R.string.icon_system), 2))
            iconPacks.forEach { (pkg, name) -> add(IconOption(name, 3, pkg)) }
        }
    }
    var selectedIdx by remember(currentMode, currentIconPack, showIcons, unavailableHint) {
        mutableIntStateOf(if (!showIcons || !unavailableHint.isNullOrBlank()) 0 else when (currentMode) {
            0 -> 1
            4 -> 2
            5 -> 3
            6 -> 4
            2 -> 5
            3 -> {
                val packIdx = iconPacks.indexOfFirst { it.first == currentIconPack }
                if (packIdx >= 0) 6 + packIdx else 1
            }
            else -> 1
        })
    }

    val sampleFavorite = remember {
        runCatching {
            (0 until prefs.homeAppsNum)
                .map { prefs.getHomeAppModel(it) }
                .firstOrNull { it.activityPackage.isNotBlank() && it.activityLabel.isNotBlank() }
        }.getOrNull()
    }
    val selectedOption = options.getOrNull(selectedIdx)
    val previewMode = selectedOption?.mode ?: currentMode
    val previewPack = selectedOption?.packPkg ?: currentIconPack
    val previewSizePx = remember { (40 * context.resources.displayMetrics.density).toInt() }
    val previewBitmap = remember(sampleFavorite, previewMode, previewPack, liveIconShape) {
        val app = sampleFavorite ?: return@remember null
        if (previewMode < 0) return@remember null
        runCatching {
            IconUtility.loadAppIcon(
                context = context,
                packageName = app.activityPackage,
                iconSourceMode = previewMode,
                selectedIconPackPackage = previewPack,
                sizePx = previewSizePx,
                activityClass = app.activityClass,
                userHandle = app.user,
                shortcutId = app.shortcutId,
                tintArgb = if (previewMode == 4 || previewMode == 5 || previewMode == 6) textColor.toArgb() else 0,
                iconShapeId = liveIconShape,
                bgArgb = if (previewMode == 6) bgColor.toArgb() else 0
            ).second
        }.getOrNull()
    }

    val spacing = 12.dp.scaled(screenScale)
    val minCardWidth = 70.dp.scaled(screenScale)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val visibleCount = ((maxWidth + spacing) / (minCardWidth + spacing)).toInt().coerceIn(3, 5).coerceAtMost(options.size)
        val totalSpacing = spacing * (visibleCount - 1)
        val cardWidth = (maxWidth - totalSpacing) / visibleCount
        val pageCount = ((options.size + visibleCount - 1) / visibleCount).coerceAtLeast(1)
        val initialPage = (selectedIdx / visibleCount).coerceIn(0, pageCount - 1)
        var currentPage by remember(pageCount) { mutableIntStateOf(initialPage) }
        // 方向键翻页：焦点在当前页**最后一张**卡上再按右 → 翻到下一页并把焦点放到新页第一张；
        // 在每页**第一张**上按左 → 翻回上一页、焦点落在上一页最后一张（2026-12-01 Merc）。
        // 页内其它位置放行给 Compose 的焦点遍历，所以页内左右移动、页间翻页都不需要确认键。
        val cardRequesters = remember { options.map { FocusRequester() } }
        var pendingFocusIndex by remember { mutableIntStateOf(-1) }
        LaunchedEffect(pendingFocusIndex, currentPage) {
            val target = pendingFocusIndex
            if (target < 0) return@LaunchedEffect
            var tries = 0
            // 翻页后新页的卡片要等一帧才组合出来，逐帧重试到成功或超时
            while (tries < 60) {
                if (runCatching { cardRequesters[target].requestFocus() }.isSuccess) break
                androidx.compose.runtime.withFrameNanos { }
                tries++
            }
            pendingFocusIndex = -1
        }
        Column(modifier = Modifier.fillMaxWidth()) {
        if (sampleFavorite != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp.scaled(screenScale)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconBox(
                    iconSourceMode = if (previewMode < 0) 0 else previewMode,
                    iconShape = IconShape.fromPreference(liveIconShape),
                    size = 40.dp.scaled(screenScale),
                    showBackground = false,
                    backgroundColor = bgColor,
                    showBorder = previewMode >= 0 && IconShapeUtility.borderWidthForMode(previewMode) != null,
                    borderColor = textColor
                ) {
                    when {
                        previewMode < 0 -> Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.icon_none),
                            tint = textColor,
                            modifier = Modifier.size(20.dp.scaled(screenScale))
                        )
                        previewBitmap != null -> Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> Text(
                            text = IconUtility.generateCodeForLabel(sampleFavorite.normalizedLabel),
                            color = textColor,
                            style = SettingsTheme.typography.title,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp.scaled(screenScale)))
                Text(
                    text = sampleFavorite.label,
                    color = textColor,
                    style = SettingsTheme.typography.title,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (!unavailableHint.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp.scaled(screenScale)))
                    Text(
                        text = unavailableHint,
                        color = textColor.copy(alpha = 0.7f),
                        style = SettingsTheme.typography.body,
                        fontSize = 12.sp.scaled(screenScale),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (!unavailableHint.isNullOrBlank() && sampleFavorite == null) {
            Text(
                text = unavailableHint,
                color = textColor.copy(alpha = 0.7f),
                style = SettingsTheme.typography.body,
                fontSize = 12.sp.scaled(screenScale),
                modifier = Modifier.padding(bottom = 12.dp.scaled(screenScale))
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp.scaled(screenScale)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.icon_style_header),
                style = SettingsTheme.typography.header,
                fontWeight = FontWeight.Bold,
                color = textColor,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )
            if (pageCount > 1) {
                PageIndicator(currentPage = currentPage, pageCount = pageCount)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp.scaled(screenScale))
                .onPageKeys(
                    onPrevious = { if (currentPage > 0) currentPage-- },
                    onNext = { if (currentPage < pageCount - 1) currentPage++ }
                )
                .pointerInput(pageCount) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onDragEnd = {
                            val threshold = 50f
                            if (totalDrag < -threshold && currentPage < pageCount - 1) currentPage++
                            else if (totalDrag > threshold && currentPage > 0) currentPage--
                        }
                    ) { _, dragAmount -> totalDrag += dragAmount }
                }
        ) {
            val start = currentPage * visibleCount
            val end = minOf(start + visibleCount, options.size)
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                for (index in start until end) {
                    val option = options[index]
                    val isSelected = index == selectedIdx
                    val cardInteraction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .focusRequester(cardRequesters[index])
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionRight -> {
                                    if (index < end - 1) {
                                        false // 本页还有下一张：交给焦点遍历
                                    } else {
                                        if (currentPage < pageCount - 1) {
                                            val nextPage = currentPage + 1
                                            currentPage = nextPage
                                            pendingFocusIndex = (nextPage * visibleCount).coerceAtMost(options.size - 1)
                                        }
                                        true // 最后一页也吃掉，别把键漏出去切 tab
                                    }
                                }
                                Key.DirectionLeft -> {
                                    if (index > start) {
                                        false
                                    } else {
                                        if (currentPage > 0) {
                                            val prevPage = currentPage - 1
                                            currentPage = prevPage
                                            pendingFocusIndex = (prevPage * visibleCount + visibleCount - 1)
                                                .coerceAtMost(options.size - 1)
                                        }
                                        true
                                    }
                                }
                                else -> false
                            }
                        }
                        .focusHalo(cardInteraction, cardShape)
                        .clip(cardShape)
                    .border(1.5.dp.scaled(screenScale), textColor, cardShape)
                    .background(if (isSelected) textColor else Color.Transparent)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null
                    ) {
                        selectedIdx = index
                        onSelect(option.mode, option.packPkg)
                    }
                    .padding(12.dp.scaled(screenScale)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val itemFg = if (isSelected) bgColor else textColor
                val itemBg = if (isSelected) textColor else bgColor
                val previewSize = 40.dp.scaled(screenScale)
                Box(
                    modifier = Modifier.size(previewSize),
                    contentAlignment = Alignment.Center
                ) {
                    when (option.mode) {
                        -1 -> {
                            // None: crossed-out icon
                            Box(
                                modifier = Modifier
                                    .size(previewSize)
                                    .border(1.5.dp.scaled(screenScale), itemFg, iconPreviewShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = stringResource(R.string.icon_none),
                                    tint = itemFg,
                                    modifier = Modifier.size(previewSize * 0.5f)
                                )
                            }
                        }
                        0 -> {
                            Box(
                                modifier = Modifier
                                    .size(previewSize)
                                    .border(1.5.dp.scaled(screenScale), itemFg, iconPreviewShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.icon_preview_text),
                                    style = SettingsTheme.typography.title,
                                    fontSize = with(LocalDensity.current) { (previewSize * 0.4f).toSp() },
                                    fontWeight = FontWeight.Bold,
                                    color = itemFg
                                )
                            }
                        }
                        2 -> {
                            // System: Android settings icon (full color)
                            androidBitmap?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = stringResource(R.string.icon_system),
                                    modifier = Modifier.size(previewSize).clip(iconPreviewShape)
                                )
                            }
                        }
                        4 -> {
                            Box(
                                modifier = Modifier
                                    .size(previewSize)
                                    .clip(iconPreviewShape)
                                    .background(itemBg)
                                    .border(1.5.dp.scaled(screenScale), itemFg, iconPreviewShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_foreground),
                                    contentDescription = stringResource(R.string.icon_inkos),
                                    tint = itemFg,
                                    modifier = Modifier.size(previewSize * 0.55f)
                                )
                            }
                        }
                        6 -> {
                            // Filled: tinted tile clipped to iconShape with glyph carved out as bgColor.
                            Box(
                                modifier = Modifier
                                    .size(previewSize)
                                    .clip(iconPreviewShape)
                                    .background(itemFg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_foreground),
                                    contentDescription = stringResource(R.string.icon_filled),
                                    tint = itemBg,
                                    modifier = Modifier.size(previewSize * 0.6f)
                                )
                            }
                        }
                        5 -> {
                            Box(
                                modifier = Modifier.size(previewSize),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_foreground),
                                    contentDescription = stringResource(R.string.icon_minimal),
                                    tint = itemFg,
                                    modifier = Modifier.size(previewSize * 0.8f)
                                )
                            }
                        }
                        3 -> {
                            // Icon pack: show the icon pack app's own icon
                            val packAppBitmap = remember(option.packPkg) {
                                option.packPkg?.let { pkg ->
                                    try {
                                        val drawable = context.packageManager.getApplicationIcon(pkg)
                                        IconUtility.drawableToBitmap(drawable, iconSizePx)
                                    } catch (_: Exception) { null }
                                }
                            }
                            packAppBitmap?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = option.label,
                                    modifier = Modifier.size(previewSize).clip(iconPreviewShape)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp.scaled(screenScale)))
                Text(
                    text = option.label,
                    style = SettingsTheme.typography.item,
                    fontSize = (13.5f * screenScale).sp,
                    color = itemFg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                )
            }
                }
            }
        }
        }
    }

    // Icon Shape picker — Minimal (mode 5) clips Type 3 output (composite + bg-context)
    // to this shape, so it's relevant for that mode too.
    if (onShapeSelect != null) {
        Spacer(Modifier.height(12.dp.scaled(screenScale)))
        SheetTitle(context.getString(R.string.icon_shape))
        var shapeIdx by remember(currentIconShape) { mutableIntStateOf(currentIconShape) }
        val shapeOptions = listOf(context.getString(R.string.option_pill) to RoundedCornerShape(50), context.getString(R.string.option_rounded) to RoundedCornerShape(4.dp.scaled(screenScale)), context.getString(R.string.option_square) to RoundedCornerShape(0.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            shapeOptions.forEachIndexed { index, (label, shape) ->
                val isShapeSelected = index == shapeIdx
                val shapeFg = if (isShapeSelected) bgColor else textColor
                val shapeInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .focusHalo(shapeInteraction, cardShape)
                        .clip(cardShape)
                        .border(1.5.dp.scaled(screenScale), textColor, cardShape)
                        .background(if (isShapeSelected) textColor else Color.Transparent)
                        .clickable(
                            interactionSource = shapeInteraction,
                            indication = null
                        ) {
                            shapeIdx = index
                            liveIconShape = index
                            onShapeSelect(index)
                        }
                        .padding(horizontal = 10.dp.scaled(screenScale), vertical = 12.dp.scaled(screenScale)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp.scaled(screenScale))
                            .border(1.5.dp.scaled(screenScale), shapeFg, shape),
                    )
                    Spacer(Modifier.width(8.dp.scaled(screenScale)))
                    Text(
                        text = label,
                        style = SettingsTheme.typography.item,
                        fontSize = (15 * screenScale).sp,
                        color = shapeFg,
                        maxLines = 1
                    )
                }
            }
        }
    }

}

@Composable
fun ShortcutIconPickerSheet(
    currentIcon: Constants.ShortcutIcon,
    onSelect: (Constants.ShortcutIcon) -> Unit
) {
    val screenScale = rememberScreenScale()
    val context = LocalContext.current
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val islandsShape = remember { Prefs(context).textIslandsShape }
    val cardShape = remember(islandsShape) { ShapeHelper.getRoundedCornerShape(islandsShape, pillRadius = 12.dp, roundedRadius = 6.dp) }

    val icons = Constants.ShortcutIcon.entries
    var selectedIdx by remember { mutableIntStateOf(icons.indexOf(currentIcon).coerceAtLeast(0)) }

    SheetTitle(context.getString(R.string.shortcut_icon))
    val spacing = 12.dp.scaled(screenScale)
    val minCardWidth = 70.dp.scaled(screenScale)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val visibleCount = ((maxWidth + spacing) / (minCardWidth + spacing)).toInt().coerceIn(3, 6)
        val perPage = visibleCount.coerceAtMost(icons.size)
        val pages = remember(icons.size, perPage) { icons.toList().chunked(perPage) }
        val pageCount = pages.size
        var pageIndex by remember { mutableIntStateOf((selectedIdx / perPage).coerceIn(0, (pageCount - 1).coerceAtLeast(0))) }
        LaunchedEffect(perPage) {
            pageIndex = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        }
        var dragX by remember { mutableStateOf(0f) }
        val totalSpacing = spacing * (perPage - 1)
        val cardWidth = (maxWidth - totalSpacing) / perPage
        val pageItems = pages.getOrNull(pageIndex).orEmpty()
        // 方向键翻页：与图标样式卡片行一致（2026-12-01）——焦点在本页最后一张按右翻到下一页
        // 并落到新页第一张；在本页第一张按左翻回上一页并落到上一页最后一张。页内交给焦点遍历。
        val cardRequesters = remember { icons.map { FocusRequester() } }
        var pendingFocusIndex by remember { mutableIntStateOf(-1) }
        LaunchedEffect(pendingFocusIndex, pageIndex) {
            val target = pendingFocusIndex
            if (target < 0) return@LaunchedEffect
            var tries = 0
            // 翻页后新页卡片要等一帧才组合出来，逐帧重试到成功或超时
            while (tries < 60) {
                if (runCatching { cardRequesters[target].requestFocus() }.isSuccess) break
                androidx.compose.runtime.withFrameNanos { }
                tries++
            }
            pendingFocusIndex = -1
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPageKeys(
                        onPrevious = { if (pageIndex > 0) pageIndex-- },
                        onNext = { if (pageIndex < pageCount - 1) pageIndex++ }
                    )
                    .pointerInput(pageCount) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount -> dragX += dragAmount },
                            onDragEnd = {
                                if (dragX > 48f && pageIndex > 0) pageIndex--
                                else if (dragX < -48f && pageIndex < pageCount - 1) pageIndex++
                                dragX = 0f
                            },
                            onDragCancel = { dragX = 0f }
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                pageItems.forEachIndexed { pagePos, icon ->
                    val index = icons.indexOf(icon)
                    val isSelected = index == selectedIdx
                    val fg = if (isSelected) bgColor else textColor
                    val cardInteraction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .width(cardWidth)
                            .focusRequester(cardRequesters[index])
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionRight -> {
                                        if (pagePos < pageItems.size - 1) {
                                            false // 本页还有下一张：交给焦点遍历
                                        } else {
                                            if (pageIndex < pageCount - 1) {
                                                val nextPage = pageIndex + 1
                                                pageIndex = nextPage
                                                pendingFocusIndex = (nextPage * perPage).coerceAtMost(icons.size - 1)
                                            }
                                            true // 最后一页也吃掉，别把键漏出去切 tab
                                        }
                                    }
                                    Key.DirectionLeft -> {
                                        if (pagePos > 0) {
                                            false
                                        } else {
                                            if (pageIndex > 0) {
                                                val prevPage = pageIndex - 1
                                                pageIndex = prevPage
                                                pendingFocusIndex = (prevPage * perPage + perPage - 1)
                                                    .coerceAtMost(icons.size - 1)
                                            }
                                            true
                                        }
                                    }
                                    else -> false
                                }
                            }
                            .focusHalo(cardInteraction, cardShape)
                            .clip(cardShape)
                            .border(1.5.dp.scaled(screenScale), textColor, cardShape)
                            .background(if (isSelected) textColor else Color.Transparent)
                            .clickable(
                                interactionSource = cardInteraction,
                                indication = null
                            ) {
                                selectedIdx = index
                                onSelect(icon)
                            }
                            .padding(
                                start = 12.dp.scaled(screenScale), end = 12.dp.scaled(screenScale),
                                top = 12.dp.scaled(screenScale), bottom = 6.dp.scaled(screenScale)
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.height(28.dp.scaled(screenScale)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (icon == Constants.ShortcutIcon.Disabled) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = stringResource(R.string.disabled),
                                    tint = fg,
                                    modifier = Modifier.size(28.dp.scaled(screenScale))
                                )
                            } else {
                                Icon(
                                    imageVector = icon.toImageVector(),
                                    contentDescription = icon.name,
                                    tint = fg,
                                    modifier = Modifier.size(28.dp.scaled(screenScale))
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp.scaled(screenScale)))
                        Text(
                            text = stringResource(com.github.gezimos.inkos.helper.shortcutIconLabelRes(icon)),
                            style = SettingsTheme.typography.item,
                            color = fg,
                            fontSize = (11 * screenScale).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            minLines = 2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                repeat(perPage - pageItems.size) {
                    Spacer(Modifier.width(cardWidth))
                }
            }
            if (pageCount > 1) {
                val dotSize = 12.dp.scaled(screenScale)
                val dotSpacing = (12f * 0.8f).dp.scaled(screenScale)
                val dotBorder = (12f / 6f).dp.scaled(screenScale)
                val dotShape = ShapeHelper.getPageDotShape(islandsShape, dotSize)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp.scaled(screenScale)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = if (pageIndex > 0) textColor else textColor.copy(alpha = 0.3f),
                        modifier = Modifier
                            .size(28.dp.scaled(screenScale))
                            .clickable { if (pageIndex > 0) pageIndex-- }
                    )
                    Spacer(Modifier.width(12.dp.scaled(screenScale)))
                    for (i in 0 until pageCount) {
                        val selected = i == pageIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = dotSpacing / 2)
                                .size(if (selected) dotSize else dotSize * (10f / 12f))
                                .background(if (selected) textColor else bgColor, dotShape)
                                .then(
                                    if (!selected) Modifier.border(dotBorder, textColor, dotShape)
                                    else Modifier
                                )
                        )
                    }
                    Spacer(Modifier.width(12.dp.scaled(screenScale)))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.home_tooltip_next),
                        tint = if (pageIndex < pageCount - 1) textColor else textColor.copy(alpha = 0.3f),
                        modifier = Modifier
                            .size(28.dp.scaled(screenScale))
                            .clickable { if (pageIndex < pageCount - 1) pageIndex++ }
                    )
                }
            }
        }
    }
}



@Composable
fun SheetTitle(
    text: String,
    fontScale: Float = 1f,
    style: TextStyle = SettingsTheme.typography.header
) {
    val screenScale = rememberScreenScale()
    Text(
        text = text.uppercase(),
        style = style,
        fontSize = (style.fontSize.value * fontScale).sp,
        fontWeight = FontWeight.Bold,
        color = Theme.colors.text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp.scaled(screenScale)),
        textAlign = TextAlign.Start
    )
}

/**
 * Title/description pair used by the full-height "panel" sheets (home edit mode: clock/date/
 * widget/background/apps) and the Look & Feel entry sheets.
 *
 * Sizes come from the shared [SettingsTheme] typography tokens instead of per-sheet
 * `fontScale` literals, so every panel stays visually identical when the user changes
 * settings size or UI scale.
 */
@Composable
fun SheetPanelTitle(text: String) {
    SheetTitle(text = text, style = SettingsTheme.typography.title)
}

@Composable
fun SheetPanelDescription(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = SettingsTheme.typography.caption,
        color = Theme.colors.text,
        modifier = modifier
    )
}

@Composable
fun Modifier.focusHalo(
    interactionSource: MutableInteractionSource,
    shape: androidx.compose.ui.graphics.Shape
): Modifier {
    val highlightColor = Theme.colors.text.copy(alpha = 0.3f)
    val isFocused = interactionSource.collectIsFocusedAsState().value
    return if (isFocused) this.background(highlightColor, shape) else this
}

@Composable
fun SheetTabRow(
    selectedIndex: Int,
    tabs: List<@Composable () -> Unit>,
    onTabSelected: (Int) -> Unit,
    /**
     * 焦点始终跟着选中的药丸走（进面板就落在当前 tab 上，切 tab 时焦点块一起跳）。
     * 左右键**直接切 tab**的拦截由调用方在面板根做——那里能兜住"面板刚弹出、
     * 焦点还没落进药丸"的那一两帧，见 showBottomWidgetSettings。
     */
    arrowSwitches: Boolean = false
) {
    val screenScale = rememberScreenScale()
    val context = LocalContext.current
    val textIslandsShape = remember { Prefs(context).textIslandsShape }
    val tabShape = remember { ShapeHelper.getRoundedCornerShape(textIslandsShape, pillRadius = 50.dp, roundedRadius = 4.dp) }
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    // 每个药丸一个 requester：切 tab 时把焦点搬过去，视觉上就是"焦点块跟着选中项一起跳"。
    // 选中态本身就是黑底白字，焦点不再额外画灰块，两种状态不会打架。
    val requesters = remember { tabs.map { androidx.compose.ui.focus.FocusRequester() } }
    /** 正在持焦的药丸下标（-1 = 焦点不在药丸行上，例如用户已经是按 DOWN 走到设置项了）。 */
    var focusedTab by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(-1) }
    if (arrowSwitches) {
        // 选中项一变就把焦点搬过去（含进面板第一次）。
        // **逐帧重试**：面板刚弹出时 requestFocus 会连续落空（sheet 还在组合/动画），
        // 一放弃就会"一进来按左右没反应、得先按一下方向键"。这里一直试到成功或超时。
        androidx.compose.runtime.LaunchedEffect(selectedIndex) {
            var tries = 0
            while (tries < 300 && focusedTab != selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))) {
                val idx = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                runCatching { requesters[idx].requestFocus() }
                androidx.compose.runtime.withFrameNanos { }
                tries++
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp.scaled(screenScale), vertical = 4.dp.scaled(screenScale)),
        horizontalArrangement = Arrangement.spacedBy(6.dp.scaled(screenScale))
    ) {
        tabs.forEachIndexed { index, content ->
            val selected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp.scaled(screenScale))
                    .then(
                        if (arrowSwitches) Modifier
                            .focusRequester(requesters[index])
                            .onFocusEvent { state -> if (state.isFocused) focusedTab = index }
                            // 药丸行自己吃左右键切换 tab（preview，抢在焦点遍历前面）。
                            // 放在药丸上而不是整个面板：面板内容里可能有横向卡片行，根节点兜底
                            // 会堵住卡片之间的焦点移动（见 EditModeHelper.tabSwitchKeys 的 enabled 参数）。
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionLeft -> {
                                        if (index > 0) onTabSelected(index - 1)
                                        true // 到边界也吃掉，别让焦点横向跑出药丸行
                                    }
                                    Key.DirectionRight -> {
                                        if (index < tabs.size - 1) onTabSelected(index + 1)
                                        true
                                    }
                                    else -> false
                                }
                            }
                        else Modifier.focusHalo(interactionSource, tabShape)
                    )
                    .border(1.5.dp.scaled(screenScale), textColor, tabShape)
                    .background(if (selected) textColor else Color.Transparent, tabShape)
                    .clip(tabShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) { onTabSelected(index) },
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalContentColor provides if (selected) bgColor else textColor) {
                    content()
                }
            }
        }
    }
}

@Composable
fun SearchFoldersSheet(
    context: Context,
    onAddFolder: () -> Unit,
    onRemoveFolder: (Uri) -> Unit,
    onFolderCountChanged: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onDismiss: () -> Unit
) {
    var folders by remember {
        mutableStateOf(com.github.gezimos.inkos.helper.FileSearchHelper.getPersistedFolders(context))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp.scaled(rememberScreenScale()), vertical = 16.dp)
    ) {
        Text(
            stringResource(R.string.search_folders),
            style = SettingsTheme.typography.title,
            color = SettingsTheme.typography.title.color
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (folders.isEmpty()) {
            Text(
                stringResource(R.string.no_folders_selected),
                style = SettingsTheme.typography.title,
                color = SettingsTheme.typography.title.color.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        for ((uri, name) in folders) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    name,
                    style = SettingsTheme.typography.title,
                    color = SettingsTheme.typography.title.color,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier.size(32.dp.scaled(rememberScreenScale())).clickable {
                        onRemoveFolder(uri)
                        folders = com.github.gezimos.inkos.helper.FileSearchHelper.getPersistedFolders(context)
                        onFolderCountChanged(folders.size)
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_remove),
                        tint = SettingsTheme.typography.title.color
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            stringResource(R.string.search_folders_add_folder),
            style = SettingsTheme.typography.title,
            color = SettingsTheme.typography.title.color,
            modifier = Modifier
                .clickable {
                    onFolderCountChanged(folders.size)
                    onAddFolder()
                }
                .padding(vertical = 8.dp)
        )
    }
}

@Composable
fun ThemeConfigSheet(
    applyColors: MutableState<Boolean>,
    applyFont: MutableState<Boolean>,
    applyIcons: MutableState<Boolean>,
    applyLayout: MutableState<Boolean>,
    applyWallpaper: MutableState<Boolean> = remember { mutableStateOf(true) }
) {
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val context = LocalContext.current
    val islandsShape = remember { Prefs(context).textIslandsShape }
    val cardShape = remember(islandsShape) { ShapeHelper.getRoundedCornerShape(islandsShape, pillRadius = 12.dp, roundedRadius = 6.dp) }

    data class ConfigItem(val label: String, val state: MutableState<Boolean>)
    val items = listOf(
        ConfigItem(context.getString(R.string.config_colors), applyColors),
        ConfigItem(context.getString(R.string.config_font), applyFont),
        ConfigItem(context.getString(R.string.config_icons), applyIcons),
        ConfigItem(context.getString(R.string.config_layout), applyLayout),
        ConfigItem(context.getString(R.string.config_wallpaper), applyWallpaper)
    )

    val spacing = 12.dp.scaled(screenScale)
    val minCardWidth = 70.dp.scaled(screenScale)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val visibleCount = ((maxWidth + spacing) / (minCardWidth + spacing)).toInt().coerceIn(3, 6).coerceAtMost(items.size)
        val totalSpacing = spacing * (visibleCount - 1)
        val cardWidth = (maxWidth - totalSpacing) / visibleCount
        val pageCount = ((items.size + visibleCount - 1) / visibleCount).coerceAtLeast(1)
        var currentPage by remember(pageCount) { mutableIntStateOf(0) }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp.scaled(screenScale)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.theme_config_header),
                    style = SettingsTheme.typography.header,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
                if (pageCount > 1) {
                    PageIndicator(currentPage = currentPage, pageCount = pageCount)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp.scaled(screenScale))
                    .onPageKeys(
                        onPrevious = { if (currentPage > 0) currentPage-- },
                        onNext = { if (currentPage < pageCount - 1) currentPage++ }
                    )
                    .pointerInput(pageCount) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onDragEnd = {
                                val threshold = 50f
                                if (totalDrag < -threshold && currentPage < pageCount - 1) currentPage++
                                else if (totalDrag > threshold && currentPage > 0) currentPage--
                            }
                        ) { _, dragAmount -> totalDrag += dragAmount }
                    }
            ) {
                val start = currentPage * visibleCount
                val end = minOf(start + visibleCount, items.size)
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    for (index in start until end) {
                        val item = items[index]
                        val isActive = item.state.value
                        val fg = if (isActive) bgColor else textColor
                        Column(
                            modifier = Modifier
                                .width(cardWidth)
                                .clip(cardShape)
                                .border(1.5.dp.scaled(screenScale), textColor, cardShape)
                                .background(if (isActive) textColor else Color.Transparent)
                                .clickable { item.state.value = !item.state.value }
                                .padding(12.dp.scaled(screenScale)),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.height(28.dp.scaled(screenScale)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Check else Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(22.dp.scaled(screenScale))
                                )
                            }
                            Spacer(Modifier.height(6.dp.scaled(screenScale)))
                            Text(
                                text = item.label,
                                style = SettingsTheme.typography.item,
                                color = fg,
                                fontSize = (11 * screenScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp.scaled(screenScale)))
    Text(
        text = stringResource(R.string.theme_config_hint),
        style = SettingsTheme.typography.item,
        color = textColor.copy(alpha = 0.5f),
        fontSize = (11 * screenScale).sp
    )
}

@Composable
fun BadgeIndicatorPickerSheet(
    currentIndicator: Constants.NotificationIndicator,
    onSelect: (Constants.NotificationIndicator) -> Unit
) {
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val context = LocalContext.current
    val islandsShape = remember { Prefs(context).textIslandsShape }
    val cardShape = remember(islandsShape) { ShapeHelper.getRoundedCornerShape(islandsShape, pillRadius = 12.dp, roundedRadius = 6.dp) }

    val indicators = Constants.NotificationIndicator.entries
    var selectedIdx by remember { mutableIntStateOf(indicators.indexOf(currentIndicator).coerceAtLeast(0)) }

    SheetTitle(stringResource(R.string.badge_indicator))
    val spacing = 12.dp.scaled(screenScale)
    val minCardWidth = 70.dp.scaled(screenScale)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val visibleCount = ((maxWidth + spacing) / (minCardWidth + spacing)).toInt().coerceIn(3, 6)
        val perPage = visibleCount.coerceAtMost(indicators.size)
        val pages = remember(indicators.size, perPage) { indicators.toList().chunked(perPage) }
        val pageCount = pages.size
        var pageIndex by remember { mutableIntStateOf((selectedIdx / perPage).coerceIn(0, (pageCount - 1).coerceAtLeast(0))) }
        LaunchedEffect(perPage) {
            pageIndex = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        }
        var dragX by remember { mutableStateOf(0f) }
        val totalSpacing = spacing * (perPage - 1)
        val cardWidth = (maxWidth - totalSpacing) / perPage
        val pageItems = pages.getOrNull(pageIndex).orEmpty()
        // 方向键翻页：与图标样式卡片行一致（2026-12-01）——焦点在本页最后一张按右翻到下一页
        // 并落到新页第一张；在本页第一张按左翻回上一页并落到上一页最后一张。页内交给焦点遍历。
        val cardRequesters = remember { indicators.map { FocusRequester() } }
        var pendingFocusIndex by remember { mutableIntStateOf(-1) }
        LaunchedEffect(pendingFocusIndex, pageIndex) {
            val target = pendingFocusIndex
            if (target < 0) return@LaunchedEffect
            var tries = 0
            // 翻页后新页卡片要等一帧才组合出来，逐帧重试到成功或超时
            while (tries < 60) {
                if (runCatching { cardRequesters[target].requestFocus() }.isSuccess) break
                androidx.compose.runtime.withFrameNanos { }
                tries++
            }
            pendingFocusIndex = -1
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPageKeys(
                        onPrevious = { if (pageIndex > 0) pageIndex-- },
                        onNext = { if (pageIndex < pageCount - 1) pageIndex++ }
                    )
                    .pointerInput(pageCount) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount -> dragX += dragAmount },
                            onDragEnd = {
                                if (dragX > 48f && pageIndex > 0) pageIndex--
                                else if (dragX < -48f && pageIndex < pageCount - 1) pageIndex++
                                dragX = 0f
                            },
                            onDragCancel = { dragX = 0f }
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                pageItems.forEachIndexed { pagePos, indicator ->
                    val index = indicators.indexOf(indicator)
                    val isSelected = index == selectedIdx
                    val fg = if (isSelected) bgColor else textColor
                    val cardInteraction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .width(cardWidth)
                            .focusRequester(cardRequesters[index])
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionRight -> {
                                        if (pagePos < pageItems.size - 1) {
                                            false // 本页还有下一张：交给焦点遍历
                                        } else {
                                            if (pageIndex < pageCount - 1) {
                                                val nextPage = pageIndex + 1
                                                pageIndex = nextPage
                                                pendingFocusIndex = (nextPage * perPage).coerceAtMost(indicators.size - 1)
                                            }
                                            true // 最后一页也吃掉，别把键漏出去切 tab
                                        }
                                    }
                                    Key.DirectionLeft -> {
                                        if (pagePos > 0) {
                                            false
                                        } else {
                                            if (pageIndex > 0) {
                                                val prevPage = pageIndex - 1
                                                pageIndex = prevPage
                                                pendingFocusIndex = (prevPage * perPage + perPage - 1)
                                                    .coerceAtMost(indicators.size - 1)
                                            }
                                            true
                                        }
                                    }
                                    else -> false
                                }
                            }
                            .focusHalo(cardInteraction, cardShape)
                            .clip(cardShape)
                            .border(1.5.dp.scaled(screenScale), textColor, cardShape)
                            .background(if (isSelected) textColor else Color.Transparent)
                            .clickable(
                                interactionSource = cardInteraction,
                                indication = null
                            ) {
                                selectedIdx = index
                                onSelect(indicator)
                            }
                            .padding(12.dp.scaled(screenScale)),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.height(28.dp.scaled(screenScale)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = indicator.symbol,
                                color = fg,
                                fontSize = (22 * screenScale).sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(Modifier.height(6.dp.scaled(screenScale)))
                        Text(
                            text = stringResource(com.github.gezimos.inkos.helper.notificationIndicatorLabelRes(indicator)),
                            style = SettingsTheme.typography.item,
                            color = fg,
                            fontSize = (11 * screenScale).sp,
                            maxLines = 2,
                            minLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                repeat(perPage - pageItems.size) {
                    Spacer(Modifier.width(cardWidth))
                }
            }
            if (pageCount > 1) {
                val dotSize = 12.dp.scaled(screenScale)
                val dotSpacing = (12f * 0.8f).dp.scaled(screenScale)
                val dotBorder = (12f / 6f).dp.scaled(screenScale)
                val dotShape = if (islandsShape == 0) CircleShape
                    else ShapeHelper.getRoundedCornerShape(islandsShape, roundedRadius = 4.dp.scaled(screenScale))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp.scaled(screenScale)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = if (pageIndex > 0) textColor else textColor.copy(alpha = 0.3f),
                        modifier = Modifier
                            .size(28.dp.scaled(screenScale))
                            .clickable { if (pageIndex > 0) pageIndex-- }
                    )
                    Spacer(Modifier.width(12.dp.scaled(screenScale)))
                    for (i in 0 until pageCount) {
                        val selected = i == pageIndex
                        val thisSize = if (selected) dotSize else dotSize * (10f / 12f)
                        val thisShape = ShapeHelper.getPageDotShape(islandsShape, thisSize)
                        Box(
                            modifier = Modifier.padding(horizontal = dotSpacing / 2).size(dotSize),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(thisSize)
                                    .background(if (selected) textColor else bgColor, thisShape)
                                    .then(
                                        if (!selected) Modifier.border(thisSize * (1f / 6f), textColor, thisShape) else Modifier
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp.scaled(screenScale)))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.home_tooltip_next),
                        tint = if (pageIndex < pageCount - 1) textColor else textColor.copy(alpha = 0.3f),
                        modifier = Modifier
                            .size(28.dp.scaled(screenScale))
                            .clickable { if (pageIndex < pageCount - 1) pageIndex++ }
                    )
                }
            }
        }
    }
}


/**
 * 翻页键设置面板（设置 → 更多 → 翻页按键）。
 *
 * 形态（Merc 2026-11-30 定）：入口行只显示「设置」；面板里上翻页 / 下翻页各一行，值列显示
 * 该方向当前绑定的**自定义**键（没有就显示「无」）。**每个方向只允许一颗键** —— 重新选中
 * 该行就重新进入捕获，新键直接覆盖旧键：没有列表，也没有删除图标。
 * 内置 Page Up / Page Down 由 PageKeyRouter.resolve 硬编码兜底，界面不展示也无法移除，
 * 所以这里把它们从集合里滤掉再显示。
 *
 * 捕获规则沿用旧面板：捕获期间根节点 preview 吞掉除返回键外的所有按键；黑名单键直接拒绝
 * 并说明原因；方向键/音量键这类另有职责的键、以及另一方向已用的键，要同一颗键再按一次
 * 确认。返回键在捕获期间只退出捕获，不关面板。
 *
 * 两条实现约束（都踩过，别改回去）：
 *  - 已绑键必须读 [uiState] 这个 State，不能传点击时的快照 —— 快照会让绑定后面板不动；
 *  - 捕获期间**不能隐藏行**：行被移出组合会带走焦点节点，preview 链随之断开，要捕获的那颗
 *    键和返回键都到不了处理器。行保留、onClick 空转即可。
 */
@Composable
fun PageKeysSheet(
    uiState: androidx.compose.runtime.State<com.github.gezimos.inkos.HomeUiState>,
    labelOf: (Int) -> String,
    blockedText: (String) -> String,
    confirmSharedText: (String) -> String,
    emptyText: String,
    captureHint: String,
    resetText: String,
    resetDescription: String,
    onSet: (Boolean, Int) -> Unit,
    onReset: () -> Unit
) {
    val textColor = Theme.colors.text
    val state = uiState.value
    // 每方向至多一颗自定义键；老数据里若残留多颗，显示排序后的第一颗，
    // 一旦重新绑定就自动收敛成一颗（见 MainViewModel.setPageUpKey）
    val upCustom = (state.pageUpKeys - com.github.gezimos.inkos.helper.PageKeyRouter.defaultUpKeys)
        .toList().sorted().firstOrNull()
    val downCustom = (state.pageDownKeys - com.github.gezimos.inkos.helper.PageKeyRouter.defaultDownKeys)
        .toList().sorted().firstOrNull()
    /** 正在捕获哪个方向；null = 没在捕获。 */
    var capturingUp by remember { mutableStateOf<Boolean?>(null) }
    var pendingConfirmCode by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val captureRequester = remember { androidx.compose.ui.focus.FocusRequester() }

    // 进入捕获时把焦点要到根节点上。
    // 为什么必须显式要：触摸点行进入捕获时，焦点不会自己进到面板里，
    // 而 preview 只在「焦点节点的祖先链」上跑 —— 没焦点就等于收不到任何键，
    // 表现就是「捕获卡住、按什么都没反应、也退不出来」（触摸路径实测踩过）。
    // 但**打开面板时不能抢焦点**：那样第一次 DOWN 会停在根上，要多按一次才走到第一行。
    LaunchedEffect(capturingUp) {
        if (capturingUp != null) {
            try { captureRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            // 只在**捕获期间**让根节点可聚焦：平时它若可聚焦，第一次 DOWN 会停在根上，
            // 用户要多按一次才走到第一行；捕获时又必须有人持有焦点，preview 才收得到键。
            .then(
                if (capturingUp != null) {
                    Modifier.focusRequester(captureRequester).focusable()
                } else {
                    Modifier
                }
            )
            .onPreviewKeyEvent { event ->
                val capturing = capturingUp ?: return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                if (code == android.view.KeyEvent.KEYCODE_BACK) {
                    if (event.type == KeyEventType.KeyDown) {
                        capturingUp = null
                        pendingConfirmCode = null
                        message = null
                    }
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                val otherKeys = if (capturing) state.pageDownKeys else state.pageUpKeys
                when {
                    code in com.github.gezimos.inkos.helper.PageKeyRouter.blockedKeys -> {
                        pendingConfirmCode = null
                        message = blockedText(labelOf(code))
                    }
                    pendingConfirmCode == code -> {
                        onSet(capturing, code)
                        pendingConfirmCode = null
                        capturingUp = null
                        message = null
                    }
                    code in com.github.gezimos.inkos.helper.PageKeyRouter.sharedKeys ||
                        code in otherKeys -> {
                        pendingConfirmCode = code
                        message = confirmSharedText(labelOf(code))
                    }
                    else -> {
                        onSet(capturing, code)
                        capturingUp = null
                        message = null
                    }
                }
                true
            }
    ) {
        SheetTitle(stringResource(R.string.page_keys_title))
        if (capturingUp != null) {
            Text(
                text = captureHint,
                style = SettingsTheme.typography.item,
                color = textColor.copy(alpha = 0.8f)
            )
        }
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.page_keys_up),
            value = upCustom?.let { labelOf(it) } ?: emptyText,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = {
                if (capturingUp == null) {
                    capturingUp = true
                    pendingConfirmCode = null
                    message = null
                }
            }
        )
        SettingsComposable.SettingsHomeItem(
            title = stringResource(R.string.page_keys_down),
            value = downCustom?.let { labelOf(it) } ?: emptyText,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = {
                if (capturingUp == null) {
                    capturingUp = false
                    pendingConfirmCode = null
                    message = null
                }
            }
        )
        if (capturingUp != null) {
            message?.let { text ->
                Text(text = text, style = SettingsTheme.typography.item, color = textColor)
            }
        }
        SettingsComposable.SettingsHomeItem(
            title = resetText,
            description = resetDescription,
            imageVector = Icons.Rounded.Restore,
            horizontalPadding = 0.dp,
            verticalPadding = 8.dp,
            onClick = {
                if (capturingUp == null) {
                    message = null
                    onReset()
                }
            }
        )
    }
}
