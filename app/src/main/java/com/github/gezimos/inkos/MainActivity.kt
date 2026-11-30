package com.github.gezimos.inkos

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager.LayoutParams
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.navigation.NavController
import androidx.navigation.findNavController
import com.github.gezimos.common.CrashHandler
import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.data.Migration
import com.github.gezimos.inkos.data.Prefs
import com.github.gezimos.inkos.databinding.ActivityMainBinding
import com.github.gezimos.inkos.helper.AppLocale
import com.github.gezimos.inkos.helper.AudioWidgetHelper
import com.github.gezimos.inkos.helper.BigmeEink
import com.github.gezimos.inkos.helper.EditModeHelper
import com.github.gezimos.inkos.helper.EinkInteractionMode
import com.github.gezimos.inkos.helper.GestureBindings
import com.github.gezimos.inkos.helper.hideNavigationBar
import com.github.gezimos.inkos.helper.isTablet
import com.github.gezimos.inkos.helper.showNavigationBar
import com.github.gezimos.inkos.ui.dialogs.ComposeDialogManager
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import com.github.gezimos.inkos.helper.utils.VibrationHelper as VH

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var migration: Migration
    private lateinit var navController: NavController
    private lateinit var viewModel: MainViewModel
    private lateinit var binding: ActivityMainBinding
    private var einkHelper: EinkHelper? = null
    private var wasInBackground: Boolean = false
    var allowEdgeSwipeBack: Boolean = true
    private var backGesture: com.github.gezimos.inkos.helper.BackGesture? = null
    private var lastDestinationId: Int = -1

    // --- Activity Result Launchers ---

    val defaultHomeLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        }

    private fun showBackupError(title: String, message: String) {
        ComposeDialogManager(this, this).showErrorDialog(this, title, message)
    }

    val backupWriteLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val uri = result.data?.data ?: return@registerForActivityResult
            lifecycleScope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    com.github.gezimos.inkos.helper.BackupZipHelper.backupToUri(
                        applicationContext,
                        Prefs(applicationContext),
                        uri
                    )
                }
                if (!outcome.ok) {
                    Log.e("BackupExport", "Export failed: ${outcome.message}")
                    showBackupError(
                        getString(R.string.error_invalid_file_title),
                        outcome.message ?: "Export failed"
                    )
                }
            }
        }

    val backupReadLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val uri = result.data?.data ?: return@registerForActivityResult
            lifecycleScope.launch {
                val prefs = Prefs(applicationContext)
                // Reads the URI with a size cap, stages+validates, snapshots, applies with rollback.
                val outcome = withContext(Dispatchers.IO) {
                    com.github.gezimos.inkos.helper.BackupZipHelper.importFromUri(
                        applicationContext,
                        prefs,
                        uri
                    )
                }
                if (!outcome.ok) {
                    showBackupError(
                        getString(R.string.error_invalid_file_title),
                        outcome.message ?: getString(R.string.error_invalid_file_message)
                    )
                    return@launch
                }
                startActivity(Intent.makeRestartActivityTask(this@MainActivity.intent?.component))
            }
        }

    val themeBackupWriteLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val uri = result.data?.data ?: return@registerForActivityResult
            lifecycleScope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    com.github.gezimos.inkos.helper.BackupZipHelper.exportThemeToUri(
                        applicationContext,
                        Prefs(applicationContext),
                        uri
                    )
                }
                if (!outcome.ok) {
                    Log.e("ThemeExport", "Export failed: ${outcome.message}")
                    showBackupError("Export failed", outcome.message ?: "Export failed")
                    return@launch
                }
                android.widget.Toast.makeText(
                    this@MainActivity,
                    getString(R.string.theme_exported),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }

    val themeBackupReadLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val uri = result.data?.data ?: return@registerForActivityResult
            lifecycleScope.launch {
                val prefs = Prefs(applicationContext)
                val outcome = withContext(Dispatchers.IO) {
                    com.github.gezimos.inkos.helper.BackupZipHelper.importThemeFromUri(
                        applicationContext,
                        prefs,
                        uri
                    )
                }
                if (!outcome.ok) {
                    Log.e("ThemeImport", "Import failed: ${outcome.message}")
                    showBackupError("Import failed", outcome.message ?: "Import failed")
                    return@launch
                }
                android.widget.Toast.makeText(
                    this@MainActivity,
                    getString(R.string.theme_imported),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                startActivity(Intent.makeRestartActivityTask(this@MainActivity.intent?.component))
            }
        }

    companion object {
        private const val TAG = "MainActivity"

        /**
         * 自动化入口（无手势）。给 AI agent / 脚本用：
         *
         *   adb shell am start -n app.binkos/com.github.gezimos.inkos.MainActivity \
         *       --es dest settings --ez skip_onboarding true
         *
         * dest 取值见 [handleAutomationIntent]。
         */
        const val EXTRA_AUTOMATION_DEST = "dest"
        const val EXTRA_AUTOMATION_SKIP_ONBOARDING = "skip_onboarding"
        const val EXTRA_AUTOMATION_REFRESH = "refresh_eink"
    }

    private fun isOnboarding(): Boolean {
        if (!::navController.isInitialized) return false
        val destId = navController.currentDestination?.id
        return destId == R.id.onboardingFragment
    }

    /**
     * 音量键要不要让位给系统音量：正在放音频时让位。
     * 这条例外原来长在 dispatchKeyEvent 的音量分支里，现在由 PageKeyRouter 统一判断，
     * 所以抽出来给两处（Activity 分发 + Hub/Tray 的 zone 模型）共用同一条规则。
     */
    internal fun isAudioPlayingNow(): Boolean = try {
        AudioWidgetHelper.getInstance(this).getCurrentMediaPlayer()?.isPlaying == true
    } catch (_: Exception) {
        false
    }

    /**
     * 无手势入口：把「只挂在手势上的界面」变成可以用 adb 直接打开的。
     *
     * 支持的 dest：
     *   home / drawer / recents / tray / hub / letters / settings /
     *   lookfeel / about / wallpaper / colors / themes / guide / onboarding / language
     *
     * 额外开关：
     *    --ez skip_onboarding true   清掉首启标记（不再卡在引导）
     *    --ez refresh_eink true      打开界面后强制一次 GC16 全刷
     *    --ei onboarding_page N     仅 dest=onboarding，直接打开第 N 页（0..7，需 confirm_write）
     *    --es language system|en|zh-CN   仅 dest=language，写语言偏好并重建界面（需 confirm_write）
     *
     * @return true 表示这条 intent 已被自动化入口处理，调用方不必再走普通分支。
     */
    private fun findHomeFragment(): com.github.gezimos.inkos.ui.HomeFragmentCompose? {
        fun walk(f: androidx.fragment.app.Fragment?): com.github.gezimos.inkos.ui.HomeFragmentCompose? {
            if (f == null) return null
            if (f is com.github.gezimos.inkos.ui.HomeFragmentCompose) return f
            for (child in f.childFragmentManager.fragments) {
                walk(child)?.let { return it }
            }
            return null
        }
        return walk(supportFragmentManager.findFragmentById(R.id.nav_host_fragment))
    }

    private val automationHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingAutomation: Runnable? = null
    private var pendingAutomationCancelled: (() -> Unit)? = null
    /** 某些命令（备份/恢复）要把文件信息回给调用方，而不是通用状态 JSON。 */
    private var automationExtraMessage: String? = null
    /** dest=language 要在 automation_result 写进日志之后再重建界面，否则结果容易丢。 */
    private var automationRecreateAfterResult = false

    private fun automationResult(requestId: String, dest: String, status: String, message: String) {
        val result = org.json.JSONObject()
            .put("requestId", requestId).put("dest", dest).put("status", status).put("message", message)
        Log.i(TAG, "automation_result: $result")
    }

    private fun cancelPendingAutomation() {
        pendingAutomation?.let { automationHandler.removeCallbacks(it) }
        pendingAutomation = null
        val cancelled = pendingAutomationCancelled
        pendingAutomationCancelled = null
        cancelled?.invoke()
    }

    private fun automationState(): String {
        val state = viewModel.homeUiState.value
        return org.json.JSONObject()
            .put("page", state.currentPage).put("pageCount", state.homePagesNum)
            .put("editMode", EditModeHelper.isEditMode()).put("bottomWidget", state.bottomWidgetType)
            .put("pagerVisible", prefs.homePager).put("pagerMargin", prefs.pageIndicatorMargin)
            .put("homeReset", prefs.homeReset).put("currentDestination", navController.currentDestination?.id?.let {
                resources.getResourceEntryName(it)
            })
            .put("language", AppLocale.currentTag(this).ifEmpty { "system" })
            // 键盘/交互取证用的画面状态：导航 dest 只回 dispatched，不代表目标画面真的可见。
            // sheetOpen=true 时按键会打在盖着的面板上，不是新页面；onboarding=true 时
            // onKeyDown 会吞掉所有按键（BACK/ESC/音量都到不了系统），别拿它当"键没反应"。
            .put("sheetOpen", com.github.gezimos.inkos.ui.dialogs.ComposeBottomSheetHost.anyVisible())
            .put("zoneEditor", EditModeHelper.zoneEditorVisible.value)
            .put("onboarding", isOnboarding())
            .put("windowFocus", hasWindowFocus())
            .put("volumeKeys", prefs.useVolumeKeysForPages)
            .put("pageUpKeys", org.json.JSONArray(prefs.pageUpKeys.toList().sorted()))
            .put("pageDownKeys", org.json.JSONArray(prefs.pageDownKeys.toList().sorted()))
            // 主页底部事件行的排除带：进程级静态，离开主页必须清零。
            // 不清的话抽屉/最近任务/设置上会有一条幽灵带吞掉双击与横向滑动，
            // 用户读成「点这里却触发那里」。做成可观测是为了能断言而不是靠手感。
            .put("exclusionY", com.github.gezimos.inkos.ui.compose.GestureHelper.exclusionY)
            .put("exclusionHeight", com.github.gezimos.inkos.ui.compose.GestureHelper.exclusionHeight)
            .put("notifListener", isNotificationServiceEnabled())
            .toString()
    }

    private fun handleAutomationIntent(intent: Intent?): Boolean {
        intent ?: return false
        val keys = listOf(EXTRA_AUTOMATION_DEST, EXTRA_AUTOMATION_SKIP_ONBOARDING, EXTRA_AUTOMATION_REFRESH,
            "onboarding_page", "guide", "tab", "value", "type", "language", "pkg", "path", "confirm_write", "confirm_clear", "request_id")
        // Ordinary launcher intents are not automation requests. Never consume their product extras.
        if (!listOf(EXTRA_AUTOMATION_DEST, EXTRA_AUTOMATION_SKIP_ONBOARDING, EXTRA_AUTOMATION_REFRESH,
                "request_id").any { intent.hasExtra(it) }) return false
        val extras = try {
            keys.filter { intent.hasExtra(it) }.associateWith { key ->
                @Suppress("DEPRECATION")
                intent.extras?.get(key)
            }
        } catch (_: Exception) {
            keys.forEach { intent.removeExtra(it) }
            automationResult("", "", "rejected", "Unreadable extras")
            return true
        }
        // Consume before dispatch: recreate must not replay writes or editor requests.
        keys.forEach { intent.removeExtra(it) }
        setIntent(intent)
        val rawId = extras["request_id"]
        val requestId = rawId as? String ?: java.util.UUID.randomUUID().toString()
        val rawDest = (extras["dest"] as? String).orEmpty()
        if (rawId != null && (rawId !is String || rawId.length > 128 || rawId.any { it.isISOControl() })) {
            automationResult("", rawDest.take(64), "rejected", "request_id must be a short printable string")
            return true
        }
        val validation = com.github.gezimos.inkos.helper.AutomationContract.validate(extras, BuildConfig.DEBUG)
        if (validation is com.github.gezimos.inkos.helper.AutomationContract.Validation.Rejected) {
            automationResult(requestId, rawDest.take(64), "rejected", validation.message)
            return true
        }
        val request = (validation as com.github.gezimos.inkos.helper.AutomationContract.Validation.Accepted).request
        if (!::navController.isInitialized || !::viewModel.isInitialized) {
            automationResult(requestId, request.dest, "rejected", "Activity is not ready")
            return true
        }
        if (request.dest == "status") {
            automationResult(requestId, request.dest, "applied", automationState())
            return true
        }
        cancelPendingAutomation()
        if (request.needsHome || request.dest == "home") {
            // Navigation is not user dismissal: suppress parent-reopen callbacks.
            com.github.gezimos.inkos.ui.dialogs.ComposeBottomSheetHost.dismissAllSheets()
            navController.popBackStack(R.id.mainFragment, false)
        } else if (!request.writesPreferences && request.dest != "back") {
            // back 要自己判断「关面板还是返回上一级」，不能被预清理吃掉那一层
            com.github.gezimos.inkos.ui.dialogs.ComposeBottomSheetHost.dismissAllSheets()
        }
        val startedAt = android.os.SystemClock.uptimeMillis()
        val task = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) {
                    cancelPendingAutomation()
                    return
                }
                val active = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
                val homeReady = !request.needsHome ||
                    (navController.currentDestination?.id == R.id.mainFragment &&
                        findHomeFragment()?.let { it.isAdded && it.view != null && it.isResumed } == true)
                val editorDelayReady = request.dest != "editmode_on" ||
                    android.os.SystemClock.uptimeMillis() - startedAt >= 600L
                if (!active || !homeReady || !editorDelayReady) {
                    if (android.os.SystemClock.uptimeMillis() - startedAt > 3_000L) {
                        pendingAutomation = null
                        pendingAutomationCancelled = null
                        automationResult(requestId, request.dest, "rejected", "Timed out waiting for resumed Activity/Home")
                    } else automationHandler.postDelayed(this, 50L)
                    return
                }
                pendingAutomation = null
                pendingAutomationCancelled = null
                try {
                    automationExtraMessage = null
                    automationRecreateAfterResult = false
                    dispatchAutomation(request)
                    if (request.skipOnboarding) prefs.firstOpen = false
                    val applied = request.isStateCommand ||
                        request.dest in setOf("home", "editmode", "editmode_on", "editmode_off", "home_next", "home_prev", "back")
                    automationResult(requestId, request.dest,
                        if (applied) "applied" else "dispatched",
                        automationExtraMessage ?: if (applied) automationState()
                        else "Dispatched; verify the target UI (authentication/loading may still be pending)")
                    if (automationRecreateAfterResult) {
                        automationRecreateAfterResult = false
                        // 语言变更要重建 Activity 才生效；延后一拍保证 automation_result 先落日志。
                        automationHandler.postDelayed({ if (!isFinishing && !isDestroyed) recreate() }, 250L)
                    }
                } catch (e: Exception) {
                    automationResult(requestId, request.dest, "rejected", "Dispatch failed: ${e.javaClass.simpleName}")
                }
            }
        }
        pendingAutomation = task
        pendingAutomationCancelled = { automationResult(requestId, request.dest, "cancelled", "Superseded or Activity left foreground") }
        automationHandler.post(task)
        return true
    }

    private fun dispatchAutomation(request: com.github.gezimos.inkos.helper.AutomationContract.Request) {
        fun home() = requireNotNull(findHomeFragment()) { "Home is not available" }
        when (request.dest) {
            "home" -> backToHomeScreen()
            "drawer" -> navController.navigate(R.id.appListFragment)
            "recents" -> navController.navigate(R.id.recentsFragment)
            "tray" -> navController.navigate(R.id.simpleTrayFragment)
            "hub" -> navController.navigate(R.id.hubFragment)
            "letters" -> navController.navigate(R.id.lettersFragment)
            "settings" -> navController.navigate(R.id.settingsFragment)
            "lookfeel", "fonts", "gestures", "notifsettings", "advanced", "drawersettings", "about" -> {
                val route = when (request.dest) {
                    "lookfeel" -> "LookFeel"
                    "fonts" -> "Fonts"
                    "gestures" -> "Gestures"
                    "notifsettings" -> "Notifications"
                    "advanced" -> "Advanced"
                    "drawersettings" -> "Drawer"
                    else -> "Support"
                }
                navController.navigate(R.id.settingsFragment, androidx.core.os.bundleOf("initialRoute" to route))
            }
            "wallpaper" -> navController.navigate(R.id.wallpaperFragment)
            "colors" -> navController.navigate(R.id.colorEditorFragment)
            "themes" -> navController.navigate(R.id.themePresetsFragment)
            "guide" -> navController.navigate(R.id.guideFragment)
            "onboarding" -> {
                request.onboardingPage?.let { prefs.onboardingPage = it }
                navController.navigate(R.id.onboardingFragment)
            }
            "firsttime" -> {
                val guide = requireNotNull(request.guide) { "firsttime guide missing" }
                fun replayTooltip(key: String) {
                    com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedTooltipKey.value = key
                }
                when (guide) {
                    "home" -> com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedHomeStep.value = 1
                    "home_pinch" -> com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedHomeStep.value = 1
                    "home_swipe_pages" -> com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedHomeStep.value = 2
                    "home_long_swipe" -> com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedHomeStep.value = 3
                    "recents" -> {
                        replayTooltip("tooltip_recents_shown")
                        navController.navigate(R.id.recentsFragment)
                    }
                    "letters" -> {
                        replayTooltip("tooltip_letters_shown")
                        navController.navigate(R.id.lettersFragment)
                    }
                    "editfavorites" -> {
                        replayTooltip("tooltip_edit_favorites_shown")
                        navController.navigate(R.id.appsFragment, androidx.core.os.bundleOf("flag" to "EditFavorites", "n" to 0))
                    }
                    "hiddenapps" -> {
                        replayTooltip("tooltip_hidden_apps_shown")
                        navController.navigate(R.id.appsFragment, androidx.core.os.bundleOf("flag" to "HiddenApps", "n" to 0))
                    }
                    "edit_hiddenapps" -> {
                        replayTooltip("tooltip_edit_hidden_apps_shown")
                        navController.navigate(R.id.appsFragment, androidx.core.os.bundleOf("flag" to "EditHiddenApps", "n" to 0))
                    }
                    "editmode" -> {
                        if (!com.github.gezimos.inkos.helper.DebugFirstTimeGuide.debugOpenedEditMode) {
                            com.github.gezimos.inkos.helper.DebugFirstTimeGuide.editModeWasEnabled = EditModeHelper.isEditMode()
                            com.github.gezimos.inkos.helper.DebugFirstTimeGuide.debugOpenedEditMode = true
                        }
                        com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedEditModeGuide.value = true
                        EditModeHelper.setEditMode(true)
                    }
                    "refresh_animation" -> {
                        com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forcedOnboardingPage.value = 7
                        com.github.gezimos.inkos.helper.DebugFirstTimeGuide.forceRefreshAnimationScope.value = true
                        navController.navigate(R.id.onboardingFragment)
                    }
                    "close" -> {
                        com.github.gezimos.inkos.helper.DebugFirstTimeGuide.closeRequest.value = System.nanoTime()
                        if (com.github.gezimos.inkos.helper.DebugFirstTimeGuide.debugOpenedEditMode) {
                            EditModeHelper.setEditMode(com.github.gezimos.inkos.helper.DebugFirstTimeGuide.editModeWasEnabled)
                            com.github.gezimos.inkos.helper.DebugFirstTimeGuide.debugOpenedEditMode = false
                        }
                    }
                }
            }
            "editmode" -> EditModeHelper.toggleEditMode()
            "editmode_on" -> EditModeHelper.setEditMode(true)
            "editmode_off" -> EditModeHelper.setEditMode(false)
            "quick_menu" -> home().automationShowQuickMenu()
            "edit_bg" -> home().automationShowBackgroundSettings(request.tab)
            "edit_bg_theme" -> home().automationShowBackgroundSettings(0)
            "edit_bg_align" -> home().automationShowBackgroundSettings(1)
            "edit_bg_islands" -> home().automationShowBackgroundSettings(2)
            "edit_bg_gestures" -> home().automationShowBackgroundSettings(3)
            "edit_clock" -> home().automationShowClockSettings(request.tab)
            "edit_date" -> home().automationShowDateSettings(request.tab)
            "edit_apps" -> home().automationShowAppSettings(request.tab)
            "shortswipe" -> com.github.gezimos.inkos.ui.compose.showShortSwipeZoneEditor(this, prefs) {}
            "editfavorites" -> navController.navigate(R.id.appsFragment, androidx.core.os.bundleOf("flag" to "EditFavorites", "n" to 0))
            "shortcuticon" -> ComposeDialogManager(this, this).showShortcutIconPicker(prefs.shortcutLeftIcon) {}
            "badgeindicator" -> ComposeDialogManager(this, this).showBadgeIndicatorPicker(Constants.NotificationIndicator.fromOrdinal(prefs.notificationIndicatorStyle)) {}
            "privacy" -> ComposeDialogManager(this, this).showPrivacyPolicySheet()
            "fontlicense" -> ComposeDialogManager(this, this).showFontLicenseSheet()
            "home_next" -> viewModel.nextPage()
            "home_prev" -> viewModel.previousPage()
            "home_reset_off" -> viewModel.setHomeReset(false)
            "home_reset_on" -> viewModel.setHomeReset(true)
            "pager_margin" -> viewModel.setPageIndicatorMargin(requireNotNull(request.value))
            "pager_on" -> viewModel.setPageIndicatorVisible(true)
            "pager_off" -> viewModel.setPageIndicatorVisible(false)
            "bottomwidget", "bottom_android", "bottom_shortcuts", "bottom_quote", "bottom_events", "bottom_usage", "bottom_pagedots", "bottom_off" -> {
                val type = request.type ?: request.dest.removePrefix("bottom_")
                viewModel.setBottomWidgetType(when (type) {
                    "android" -> Constants.BottomWidgetType.AndroidWidget.value
                    "shortcuts" -> Constants.BottomWidgetType.Shortcuts.value
                    "quote" -> Constants.BottomWidgetType.Quote.value
                    "events" -> Constants.BottomWidgetType.Events.value
                    "usage" -> Constants.BottomWidgetType.TotalUsage.value
                    "pagedots" -> Constants.BottomWidgetType.PageDots.value
                    else -> Constants.BottomWidgetType.Disabled.value
                })
            }
            "allowlist_tray_clear" -> viewModel.setAllowedSimpleTrayApps(emptySet())
            "allowlist_hub_clear" -> viewModel.setAllowedHubApps(emptySet())
            "allowlist_clear" -> {
                viewModel.setAllowedSimpleTrayApps(emptySet())
                viewModel.setAllowedHubApps(emptySet())
            }
            // --- 刷新动画 / 极速刷新：测试时不用点设置页，也不用 run-as 灌 prefs ---
            "eink_anim_on" -> viewModel.setEinkPageTurnAnimation(true)
            "eink_anim_off" -> viewModel.setEinkPageTurnAnimation(false)
            "eink_style_directional" -> viewModel.setEinkPageTurnAnimationStyle(0)
            "eink_style_ripple" -> viewModel.setEinkPageTurnAnimationStyle(1)
            "eink_fast_on" -> viewModel.setEinkInteractionFastMode(true)
            "eink_fast_off" -> viewModel.setEinkInteractionFastMode(false)
            // --- 音量键翻页：键盘取证要反复开关这个偏好，点设置页既慢又不可靠 ---
            "volume_keys_on" -> viewModel.setUseVolumeKeysForPages(true)
            "volume_keys_off" -> viewModel.setUseVolumeKeysForPages(false)
            // --- 调试后门：无厂商固件（模拟器）时也显示厂商专属开关；只影响 UI 可见性 ---
            "vendor_switches_on", "vendor_switches_off" -> {
                val enabled = request.dest == "vendor_switches_on"
                prefs.debugForceVendorSwitches = enabled
                com.github.gezimos.inkos.helper.EinkCapabilities.setDebugForceAll(enabled)
                automationExtraMessage = org.json.JSONObject()
                    .put("vendor_switches", enabled)
                    .toString()
                Log.i(TAG, "automation vendor switches: forced=${enabled}")
            }
            // --- 应用内语言：写自管偏好并重建界面，等价于设置页的语言选择器 ---
            "language" -> {
                val tag = requireNotNull(request.language) { "language requires a value" }
                AppLocale.setTag(this, tag)
                automationExtraMessage = org.json.JSONObject()
                    .put("language", tag.ifEmpty { "system" })
                    .toString()
                automationRecreateAfterResult = true
            }
            "back" -> {
                // 先关掉最上层可见的面板；没有面板才当作「返回上一级」。
                val closedSheet = try {
                    com.github.gezimos.inkos.ui.dialogs.ComposeBottomSheetHost.dismissAllSheets()
                } catch (_: Exception) {
                    false
                }
                Log.i(TAG, "automation back: sheet=$closedSheet dest=${navController.currentDestination?.id}")
                if (!closedSheet) {
                    val dest = navController.currentDestination?.id
                    if (dest != null && dest != R.id.mainFragment) navController.popBackStack()
                }
            }
            "external" -> {
                val pkg = requireNotNull(request.pkg) { "external requires pkg" }
                val intent = packageManager.getLaunchIntentForPackage(pkg)
                    ?: Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setPackage(pkg)
                if (intent.resolveActivity(packageManager) == null) {
                    error("no launchable activity for $pkg")
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                Log.i(TAG, "automation external: launched $pkg")
            }
            // --- 备份 / 恢复（debug）：给验收流程一个标准入口，产物放 filesDir/backups ---
            "backup" -> {
                val temp = com.github.gezimos.inkos.helper.BackupZipHelper.createBackupZip(this, prefs)
                val dir = java.io.File(filesDir, "backups").apply { mkdirs() }
                val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                    .format(java.util.Date())
                val target = java.io.File(dir, "backup-$stamp.zip")
                temp.copyTo(target, overwrite = true)
                temp.delete()
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                target.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                val sha = digest.digest().joinToString("") { "%02x".format(it) }
                automationExtraMessage =
                    """{"file":"backups/${target.name}","bytes":${target.length()},"sha256":"$sha"}"""
                Log.i(TAG, "automation backup: backups/${target.name} ${target.length()}B sha256=$sha")
            }
            "restore" -> {
                val raw = requireNotNull(request.path) { "restore requires path" }
                val file = if (java.io.File(raw).isAbsolute) java.io.File(raw) else java.io.File(filesDir, raw)
                // 只允许从应用自己的目录恢复（契约已挡 ..，这里再兜一层）
                val canonical = file.canonicalPath
                val allowedRoots = listOf(filesDir.canonicalPath, cacheDir.canonicalPath)
                if (allowedRoots.none { canonical == it || canonical.startsWith(it + java.io.File.separator) }) {
                    Log.w(TAG, "automation restore: path outside app dirs $canonical")
                    error("path must stay inside filesDir or cacheDir")
                }
                if (!file.isFile) {
                    Log.w(TAG, "automation restore: missing ${file.absolutePath}")
                    error("backup not found: ${file.absolutePath}")
                }
                val ok = com.github.gezimos.inkos.helper.BackupZipHelper.restore(this, prefs, file)
                if (!ok) {
                    Log.w(TAG, "automation restore failed: ${file.absolutePath}")
                    error("restore failed: ${file.name}")
                }
                automationExtraMessage = """{"restored":true,"file":"${file.name}","restart":"required"}"""
                Log.i(TAG, "automation restore: ${file.name} ok=true (restart required)")
            }
            else -> error("No dispatcher for validated dest")
        }
        if (request.refreshEink) {
            com.github.gezimos.inkos.helper.utils.EinkRefreshHelper.refreshEinkForced(this, prefs, null, 100, useActivityRoot = true)
        }
    }

    private val onBackPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (!::navController.isInitialized) return
            val destId = navController.currentDestination?.id
            if (destId == R.id.onboardingFragment) return
            if (destId != R.id.mainFragment) {
                navController.popBackStack()
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isOnboarding()) {
            // 首启引导期间只放行 BACK/ESC：引导页自己有 BackHandler -> onboardingPrev()，
            // 第 0 页它会拦住，不会把用户踢出桌面。其余按键（MENU / HOME /
            // 音量）继续吞掉，免得在引导中途被当成桌面快捷键用掉。
            // 以前这里是无条件 return true，连 BACK 都吃——键盘用户进了引导就退不出去，
            // 只能靠 D-pad 走到「返回」按钮。
            if (keyCode == KeyEvent.KEYCODE_ESCAPE) { escapeAsBack(); return true }
            return keyCode == KeyEvent.KEYCODE_BACK && super.onKeyDown(keyCode, event)
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_MENU -> {
                when (navController.currentDestination?.id) {
                    R.id.mainFragment -> {
                        this.findNavController(R.id.nav_host_fragment)
                            .navigate(R.id.action_mainFragment_to_appListFragment)
                        true
                    }

                    else -> false
                }
            }

            KeyEvent.KEYCODE_ESCAPE -> {
                // ESC = 系统 BACK（2026-11-30 Merc 定案，逐级返回）：子页退一级、桌面根不动作。
                // 上游「一键跳回桌面」语义退役，跳桌面仍归 HOME 键。sheet 窗口收不到
                // Activity 的 onKeyDown，那边由 ComposeBottomSheet 的 decor 监听做同款。
                escapeAsBack()
                true
            }

            KeyEvent.KEYCODE_HOME -> {
                com.github.gezimos.inkos.ui.HomeFragmentCompose.sendGoToFirstPageSignal()
                backToHomeScreen()
                true
            }

            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                return super.onKeyDown(keyCode, event)
            }

            else -> {
                return super.onKeyDown(keyCode, event)
            }
        }
    }

    interface PageNavigationHandler {
        val handleDpadAsPage: Boolean
        fun pageUp()
        fun pageDown()
    }

    var pageNavigationHandler: PageNavigationHandler? = null

    interface FragmentKeyHandler {
        fun handleKeyEvent(keyCode: Int, event: KeyEvent): Boolean
    }

    var fragmentKeyHandler: FragmentKeyHandler? = null

    var suppressKeyForwarding: Boolean = false

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // 自定义翻页键：在**入口**把绑定的键改写成 PAGE_UP / PAGE_DOWN。
        // 后面所有已经认 Page 键的地方（主页 zone 模型、抽屉、最近任务、Hub、Tray、
        // Letters、Modifier.onPageKeys 覆盖的设置页/sheet/引导页/指南）就自动支持自定义键，
        // 不必每加一个分页界面再补一遍。放在 onboarding 闸门之前，是因为引导页现在也吃 Page 键。
        val keyEvent = com.github.gezimos.inkos.helper.PageKeyRouter.rewrittenEvent(
            event = event,
            pageUpKeys = prefs.pageUpKeys,
            pageDownKeys = prefs.pageDownKeys,
            volumeKeysForPages = prefs.useVolumeKeysForPages,
            audioPlaying = isAudioPlayingNow()
        ) ?: event
        if (isOnboarding()) return super.dispatchKeyEvent(keyEvent)

        // --- Fragment key handler ---
        val fragHandler = fragmentKeyHandler
        if (keyEvent.action == KeyEvent.ACTION_DOWN && fragHandler != null) {
            try {
                if (fragHandler.handleKeyEvent(keyEvent.keyCode, keyEvent)) return true
            } catch (_: Exception) {}
        }

        val handler = pageNavigationHandler
        if (handler != null) {
            // 音量键翻页已经由上面的 rewrittenEvent 统一处理（连同「播放中让位系统音量」
            // 这条例外），这里只保留 Letters 那类把方向键当翻页的屏幕。
            if (keyEvent.action == KeyEvent.ACTION_DOWN && handler.handleDpadAsPage) {
                when (keyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                        handler.pageUp()
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                        handler.pageDown()
                        return true
                    }
                }
            }
        }

        val superHandled = super.dispatchKeyEvent(keyEvent)
        if (superHandled) return true

        // --- Forward unhandled keys to app drawer search ---
        try {
            if (keyEvent.action == KeyEvent.ACTION_DOWN && !suppressKeyForwarding && prefs.appDrawerSearchEnabled) {
                try {
                    val ch = com.github.gezimos.inkos.helper.SearchHelper.keyEventToChar(keyEvent)
                    if (ch != null) {
                        try { viewModel.emitTypedChar(ch) } catch (_: Exception) {}
                        try {
                            if (::navController.isInitialized && navController.currentDestination?.id == R.id.mainFragment) {
                                navController.navigate(
                                    R.id.action_mainFragment_to_appListFragment,
                                    androidx.core.os.bundleOf("searchMode" to 0)
                                )
                            }
                        } catch (_: Exception) {}
                        return true
                    }
                } catch (_: Exception) {}

                if (keyEvent.keyCode == KeyEvent.KEYCODE_DEL) {
                    try { viewModel.emitBackspaceEvent() } catch (_: Exception) {}
                    try {
                        if (::navController.isInitialized && navController.currentDestination?.id == R.id.mainFragment) {
                            navController.navigate(R.id.action_mainFragment_to_appListFragment)
                        }
                    } catch (_: Exception) {}
                    return true
                }
            }
        } catch (_: Exception) {}

        return false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleAutomationIntent(intent)) return
        if (isOnboarding()) return
        if (intent.getBooleanExtra("OPEN_SIMPLE_TRAY", false)) {
            navigateToSimpleTray()
            return
        }
        if (!::navController.isInitialized) return
        when (intent.action) {
            Constants.ACTION_OPEN_APP_DRAWER -> {
                try { navController.navigate(R.id.appListFragment) } catch (_: Exception) {}
                return
            }
            Constants.ACTION_OPEN_NOTIFICATIONS -> {
                try { navController.navigate(R.id.lettersFragment) } catch (_: Exception) {}
                return
            }
            Constants.ACTION_OPEN_SIMPLE_TRAY -> {
                try { navController.navigate(R.id.simpleTrayFragment) } catch (_: Exception) {}
                return
            }
            Constants.ACTION_OPEN_HUB -> {
                try { navController.navigate(R.id.hubFragment) } catch (_: Exception) {}
                return
            }
            Constants.ACTION_OPEN_RECENTS -> {
                try { navController.navigate(R.id.recentsFragment) } catch (_: Exception) {}
                return
            }
            Constants.ACTION_OPEN_SETTINGS -> {
                try { navController.navigate(R.id.settingsFragment) } catch (_: Exception) {}
                return
            }
        }
        if (intent.action == Intent.ACTION_MAIN) {
            backToHomeScreen()
        }
    }

    private fun navigateToSimpleTray() {
        if (!::navController.isInitialized) return
        try {
            navController.popBackStack(R.id.mainFragment, false)
            navController.navigate(R.id.simpleTrayFragment)
        } catch (_: Exception) {}
    }

    /**
     * ESC 的系统 BACK 等价物（2026-11-30 定案）：软键盘在挡前面时先收键盘
     * （与系统 BACK 的 IME 优先一致），否则走 onBackPressedDispatcher——
     * 逐级返回：sheet 关一层、子页退一级、桌面根不动作（launcher 不退出）。
     */
    private fun escapeAsBack() {
        val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
            as? android.view.inputmethod.InputMethodManager
        if (imm?.isAcceptingText == true) {
            try { imm.hideSoftInputFromWindow(window.decorView.windowToken, 0) } catch (_: Exception) {}
        } else {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun backToHomeScreen() {
        cancelPendingAutomation()
        if (!::navController.isInitialized) return
        // Home 手势/按键回主页时，先关掉仍打开的底部弹窗（如 App Shortcuts 选择器）
        try {
            com.github.gezimos.inkos.ui.dialogs.ComposeBottomSheetHost.dismissAllSheets()
        } catch (_: Exception) {}
        val alreadyAtHome = navController.currentDestination?.id == R.id.mainFragment
        val returningFromBackground = wasInBackground
        navController.popBackStack(R.id.mainFragment, false)
        // 已经在主屏时 pop 不会产生导航变化（例如从其它 App 回来）：这里**故意不补任何动画**。
        // 那次整屏刷新是厂商在顶层应用切换时自己做的（本应用没有触发，自动刷新关时更没有），
        // 之前在这里补一次 Ripple 9，波纹样式下就会让厂商的基础全刷带上波纹；方向式不补，
        // 两种样式的行为于是不一致。保持「返回主屏的基础全刷不带动画」。
        if (alreadyAtHome && returningFromBackground) {
            Log.i(TAG, "return to home from another app: keep the vendor refresh plain (no animation)")
        }
        try {
            com.github.gezimos.inkos.helper.utils.EinkRefreshHelper.refreshEink(
                this,
                prefs,
                null,
                prefs.einkRefreshDelay,
                useActivityRoot = true
            )
        } catch (_: Exception) {}
    }

    /** 首页长滑可绑定的界面 → 对应的 Action。 */
    private fun gestureActionFor(destinationId: Int): Constants.Action? = when (destinationId) {
        R.id.appListFragment, R.id.appDrawerListFragment, R.id.appsFragment -> Constants.Action.OpenAppDrawer
        R.id.lettersFragment -> Constants.Action.OpenLettersScreen
        R.id.recentsFragment -> Constants.Action.OpenRecentsScreen
        R.id.simpleTrayFragment -> Constants.Action.OpenSimpleTray
        R.id.hubFragment -> Constants.Action.OpenHub
        R.id.settingsFragment -> Constants.Action.OpenSettings
        else -> null
    }

    /** 当前界面的「打开方向」；未绑定长滑打开方向的界面为 null，不播放翻页动画。 */
    private var currentScreenOpenDirection: BigmeEink.Direction? = null

    /**
     * 打开 / 关闭界面时播放对应方向的大我动画：
     * 打开用该功能绑定的手势方向，关闭用它的反向（也就是关闭手势的方向）。
     * 设置页允许从图标/齿轮直接点入：没有绑定 OpenSettings 长滑时，用默认 R2L 打开、
     * 关闭 L2R，避免“直接点进去没有动画”；其它界面仍要求绑定方向。
     *
     * Ripple 样式只有一种规则：**除主页翻页外，进入下一级 = 10、返回上一级/回主页 = 9**，
     * 与长滑绑定无关，也绝不回退 Directional。前进/返回由 `previousBackStackEntry`
     * 判断，所以壁纸/指南这类没有长滑入口的界面也能正确播放。
     */
    private fun handleScreenAnimation(currentId: Int, previousId: Int) {
        if (!prefs.einkPageTurnAnimation) return
        val currentAction = gestureActionFor(currentId)
        val previousAction = gestureActionFor(previousId)
        val bound = currentAction?.let { GestureBindings.directionFor(it, prefs) }
        val openDirection = bound ?: if (currentAction == Constants.Action.OpenSettings) {
            BigmeEink.Direction.R2L
        } else null

        if (prefs.einkPageTurnAnimationStyle == 1) {
            if (previousId == -1) return
            // 「前进」= 当前界面的上一层就是刚才那个界面；否则是返回（pop）。
            // 用 previousBackStackEntry 而不是数栈深度，避免连图(nested graph)与
            // 回调时序造成的误判。
            val previousEntryId = try {
                navController.previousBackStackEntry?.destination?.id ?: -1
            } catch (_: Exception) {
                -1
            }
            val opened = when {
                previousEntryId == previousId -> true
                previousEntryId == -1 -> currentId != R.id.mainFragment
                else -> false
            }
            Log.i(TAG, "ripple ${if (opened) "open" else "close"} $previousId->$currentId prevEntry=$previousEntryId")
            if (opened) {
                currentScreenOpenDirection = openDirection
                BigmeEink.onScreenOpened(this, openDirection)
            } else {
                BigmeEink.onScreenClosed(this, currentScreenOpenDirection?.let { GestureBindings.opposite(it) })
                currentScreenOpenDirection = null
            }
            return
        }

        when {
            currentAction != null -> {
                currentScreenOpenDirection = openDirection
                if (previousAction == null && openDirection != null) {
                    BigmeEink.onScreenOpened(this, openDirection)
                }
            }
            previousAction != null -> {
                val direction = currentScreenOpenDirection
                if (direction != null) {
                    BigmeEink.onScreenClosed(this, GestureBindings.opposite(direction))
                }
                currentScreenOpenDirection = null
            }
        }
    }

    /** 应用内语言（见 AppLocale）：套上当前选择的 locale，切语言后 rebuild 即生效。 */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrapContext(newBase))
    }

    @RequiresPermission(anyOf = ["android.permission.READ_WALLPAPER_INTERNAL", Manifest.permission.MANAGE_EXTERNAL_STORAGE])
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 主线程看门狗：user 版拿不到 ANR 栈（kill -3 无输出、debuggerd 要 root、
        // /data/anr 是 system 私有），只能进程内自取。见 helper/MainThreadWatchdog.kt。
        try { com.github.gezimos.inkos.helper.MainThreadWatchdog.start() } catch (_: Exception) {}

        // --- Crash loop detection ---
        try {
            val crashPrefs = getSharedPreferences(CrashHandler.CRASH_LOOP_PREFS, MODE_PRIVATE)
            if (crashPrefs.getBoolean(CrashHandler.KEY_SAFE_MODE, false)) {
                crashPrefs.edit().remove(CrashHandler.KEY_SAFE_MODE).remove(CrashHandler.KEY_CRASH_TIMESTAMPS).apply()
                val intent = Intent(this, CrashReportActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
                finish()
                return
            }
        } catch (_: Exception) {}

        // Register back pressed callback
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        // ZIP 恢复/换包后绝对路径可能失效，启动时按自定义壁纸条目自愈
        prefs.repairWallpaperPath()
        // 同一原因：字体路径失效时按实际文件自愈，避免只有某个槽位（如日期）回落系统字体
        prefs.repairFontPaths()

        // --- Bigme (大我) e-ink animation: resolve the vendor DisplayPolicyManager once ---
        try {
            BigmeEink.init(this)
            EinkInteractionMode.init(this)
            com.github.gezimos.inkos.helper.EinkCapabilities.init(this)
        } catch (_: Exception) {}

        try {
            VH.init(applicationContext, prefs)
        } catch (_: Exception) {}
        migration = Migration(this)
        migration.migratePreferencesOnVersionUpdate(prefs)

        if (EinkHelper.isMuditaKompakt()) {
            einkHelper = EinkHelper(packageName)
            lifecycle.addObserver(einkHelper!!)
            if (prefs.einkHelperMode != EinkHelper.MEINK_MODE_DISABLED) {
                einkHelper!!.setMeinkMode(prefs.einkHelperMode)
            }
        }

        // --- Centralized insets listener ---
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            if (EinkHelper.isMuditaKompakt()) {
                val imeVisible = insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
                einkHelper?.let { helper ->
                    val userMode = prefs.einkHelperMode
                    if (imeVisible && userMode != EinkHelper.MEINK_MODE_DISABLED && userMode != EinkHelper.MEINK_MODE_CONTRAST) {
                        helper.setMeinkMode(EinkHelper.MEINK_MODE_CONTRAST)
                    } else if (!imeVisible) {
                        helper.setMeinkMode(userMode)
                    }
                }
            }

            androidx.core.view.WindowInsetsCompat.Builder(insets).apply {
                if (!prefs.showStatusBar) {
                    setInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars(), androidx.core.graphics.Insets.NONE)
                }
                if (!prefs.showNavigationBar) {
                    setInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars(), androidx.core.graphics.Insets.NONE)
                }
            }.build()
        }

        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(applicationContext))

        val themeMode = when (prefs.appTheme) {
            Constants.Theme.Light -> AppCompatDelegate.MODE_NIGHT_NO
            Constants.Theme.Dark -> AppCompatDelegate.MODE_NIGHT_YES
            Constants.Theme.System -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(themeMode)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        val isDarkTheme = prefs.getResolvedTheme() == Constants.Theme.Dark
        windowInsetsController.isAppearanceLightNavigationBars = !isDarkTheme
        windowInsetsController.isAppearanceLightStatusBars = !isDarkTheme

        // --- System bar colors ---
        try {
            val rawBg = try { com.github.gezimos.inkos.style.resolveThemeColors(this).second } catch (_: Exception) { prefs.backgroundColor }
            val opaqueBg = if ((rawBg ushr 24) == 0) rawBg or (0xFF shl 24) else rawBg

            try {
                @Suppress("DEPRECATION")
                try {
                    window.statusBarColor = opaqueBg
                    window.navigationBarColor = opaqueBg
                } catch (_: Exception) {}

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    @Suppress("DEPRECATION")
                    try { window.navigationBarDividerColor = opaqueBg } catch (_: Exception) {}
                }

            } catch (_: Exception) {}
        } catch (_: Exception) {}

        if (prefs.showNavigationBar) {
            showNavigationBar(this)
        } else {
            hideNavigationBar(this)
        }

        if (prefs.showStatusBar) {
            com.github.gezimos.inkos.helper.showStatusBar(this)
        } else {
            com.github.gezimos.inkos.helper.hideStatusBar(this)
        }


        navController = this.findNavController(R.id.nav_host_fragment)

        if (prefs.firstOpen) {
            if (com.github.gezimos.inkos.helper.device.DeviceHelper.isEinkDevice()) {
                prefs.appTheme = Constants.Theme.Light
            }
            navController.navigate(R.id.onboardingFragment)
        }

        // 无手势入口：adb --es dest <name> 直接打开目标界面（见 handleAutomationIntent）
        // 仅在首次创建时消费，避免 Activity 重建（如切换语言）时重复执行
        if (savedInstanceState == null) {
            handleAutomationIntent(intent)
        }

        try {
            backGesture = com.github.gezimos.inkos.helper.BackGesture(
                binding.root,
                navController,
                prefs
            ) { allowEdgeSwipeBack && prefs.edgeSwipeBackEnabled }
        } catch (_: Exception) {}
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        viewModel.getAppList(includeHiddenApps = true)
        
        try {
            val appsRepository = com.github.gezimos.inkos.data.repository.AppsRepository.getInstance(application)
            appsRepository.registerPackageReceiver(this)
        } catch (_: Exception) {
            // Silently ignore registration errors
        }
        
        setupOrientation()
        // --- E-Ink refresh on navigation ---
        try {
            val skipIds = emptySet<Int>()
            navController.addOnDestinationChangedListener { _: NavController, destination: androidx.navigation.NavDestination, _: Bundle? ->
                try {
                    com.github.gezimos.inkos.helper.MainThreadWatchdog.screenHint = destination.id.toString()
                    val previousId = lastDestinationId
                    lastDestinationId = destination.id
                    // 大我墨水屏动画：只在打开 / 关闭手势绑定界面时触发，且必须先于重绘
                    handleScreenAnimation(destination.id, previousId)
                    if (destination.id in skipIds) return@addOnDestinationChangedListener
                    if (prefs.einkRefreshEnabled && !prefs.einkRefreshHomeButtonOnly) {
                        com.github.gezimos.inkos.helper.utils.EinkRefreshHelper.refreshEink(
                            this,
                            prefs,
                            null,
                            prefs.einkRefreshDelay,
                            useActivityRoot = true
                        )
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}

    }

    override fun onResume() {
        super.onResume()
        // 长缺失标记：日志里由此定位「长时间待机后解锁」那个窗口，探针的偏移记录都挂在它后面
        try { com.github.gezimos.inkos.helper.TouchOffsetProbe.onActivityResume() } catch (_: Exception) {}

        // --- Home-only E-Ink refresh on resume ---
        try {
            if (wasInBackground) {
                wasInBackground = false
                try {
                    if (prefs.einkRefreshHomeButtonOnly) {
                        if (::navController.isInitialized && navController.currentDestination?.id == R.id.mainFragment) {
                            com.github.gezimos.inkos.helper.utils.EinkRefreshHelper.refreshEink(
                                this,
                                prefs,
                                null,
                                prefs.einkRefreshDelay,
                                useActivityRoot = true
                            )
                        }
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}

        if (prefs.showNavigationBar) {
            showNavigationBar(this)
        } else {
            hideNavigationBar(this)
        }

        // 从后台/解锁回来时重新确认本包波形：厂商 display-policy 服务可能在休眠中重启过，
        // 缓存的反射句柄会一直静默失败。不在这儿自愈，就只能靠用户重启手机或手动换刷新模式
        // ——那正是「锁屏一段时间后概率性触摸异常」现场能自愈的两条路径。
        try {
            com.github.gezimos.inkos.helper.BigmeEink.reassertBaseline(this)
        } catch (_: Exception) {}

        if (prefs.showStatusBar) {
            com.github.gezimos.inkos.helper.showStatusBar(this)
        } else {
            com.github.gezimos.inkos.helper.hideStatusBar(this)
        }

        window.decorView.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            try {
                window.decorView.requestFocus()
                val imm =
                    getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
                currentFocus?.let { view ->
                    imm?.hideSoftInputFromWindow(view.windowToken, 0)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Ignored exception during onResume UI operations", e)
            }

            einkHelper?.let {
                val currentMode = it.getCurrentMeinkMode()
                if (currentMode != -1) {
                    it.setMeinkMode(currentMode)
                }
            }
        }, 100)
    }

    override fun onPause() {
        cancelPendingAutomation()
        super.onPause()
        try { com.github.gezimos.inkos.helper.TouchOffsetProbe.onActivityPause() } catch (_: Exception) {}
        try {
            wasInBackground = true
            EditModeHelper.exitEditMode()
        } catch (_: Exception) {}
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // 常驻落点探针：只在 rawX-x / rawY-y 超过 1px 时输出，正常情况一行都不打。
        // 见 helper/TouchOffsetProbe.kt —— 这个异常是偶发的，协作式抓取窗口采不到。
        try { com.github.gezimos.inkos.helper.TouchOffsetProbe.onTouch(ev, window?.decorView) } catch (_: Exception) {}
        try {
            if (backGesture?.onTouchEvent(ev) == true) return true
        } catch (_: Exception) {}
        return super.dispatchTouchEvent(ev)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.d(TAG, "Configuration changed, reinitializing MeInk service")
        einkHelper?.reinitializeMeinkService()

        prefs.onSystemThemeChanged()

        // --- Update AppCompat night mode for System theme ---
        if (prefs.appTheme == Constants.Theme.System) {
            val resolvedTheme = prefs.getResolvedTheme()
            val themeMode = when (resolvedTheme) {
                Constants.Theme.Light -> AppCompatDelegate.MODE_NIGHT_NO
                Constants.Theme.Dark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppCompatDelegate.setDefaultNightMode(themeMode)
            
            val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
            val isDarkTheme = resolvedTheme == Constants.Theme.Dark
            windowInsetsController.isAppearanceLightNavigationBars = !isDarkTheme
            windowInsetsController.isAppearanceLightStatusBars = !isDarkTheme
            
            try {
                val rawBg = try { com.github.gezimos.inkos.style.resolveThemeColors(this).second } catch (_: Exception) { prefs.backgroundColor }
                val opaqueBg = if ((rawBg ushr 24) == 0) rawBg or (0xFF shl 24) else rawBg
                window.statusBarColor = opaqueBg
                window.navigationBarColor = opaqueBg
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    @Suppress("DEPRECATION")
                    try { window.navigationBarDividerColor = opaqueBg } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
        }

        // --- Update fragment backgrounds ---
        try {
            val fragments = supportFragmentManager.fragments
            for (frag in fragments) {
                if (frag is com.github.gezimos.inkos.ui.HomeFragmentCompose) continue

                if (frag !is androidx.navigation.fragment.NavHostFragment) {
                    try {
                        val fview = frag.view
                        if (fview != null) {
                            val bg = try { com.github.gezimos.inkos.style.resolveThemeColors(frag.requireContext()).second } catch (_: Exception) { null }
                            if (bg != null) {
                                try { fview.setBackgroundColor(bg) } catch (_: Exception) {}
                            }
                        }
                    } catch (_: Exception) {}
                }

                // Also update any child fragments
                try {
                    val childFrags = frag.childFragmentManager.fragments
                    for (cf in childFrags) {
                        if (cf is com.github.gezimos.inkos.ui.HomeFragmentCompose) continue

                        val cv = cf.view
                        if (cv != null) {
                            val cbg = try { com.github.gezimos.inkos.style.resolveThemeColors(cf.requireContext()).second } catch (_: Exception) { null }
                            if (cbg != null) try { cv.setBackgroundColor(cbg) } catch (_: Exception) {}
                        }
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)

        if (hasFocus) {
            val fragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment)
            val homeFragment =
                fragment?.childFragmentManager?.fragments?.find { it is com.github.gezimos.inkos.ui.HomeFragmentCompose } as? com.github.gezimos.inkos.ui.HomeFragmentCompose
            if (homeFragment != null && com.github.gezimos.inkos.ui.HomeFragmentCompose.isHomeVisible) {
                homeFragment.onWindowFocusGained()
            }
            einkHelper?.let {
                val currentMode = it.getCurrentMeinkMode()
                if (currentMode != -1) {
                    window.decorView.postDelayed({
                        it.setMeinkMode(currentMode)
                    }, 200)
                }
            }

            // --- Re-apply bar visibility ---
            window.decorView.postDelayed({
                try {
                    if (prefs.showNavigationBar) {
                        showNavigationBar(this)
                    } else {
                        hideNavigationBar(this)
                    }

                    if (prefs.showStatusBar) {
                        com.github.gezimos.inkos.helper.showStatusBar(this)
                    } else {
                        com.github.gezimos.inkos.helper.hideStatusBar(this)
                    }
                } catch (_: Exception) {}
            }, 150)
            
        }
    }

    override fun onDestroy() {
        cancelPendingAutomation()
        // 交互极速模式不能跨 Activity 生命周期残留：否则下次进来一直是极速波形。
        try { EinkInteractionMode.reset() } catch (_: Exception) {}
        // 编辑器覆盖层挂在 decorView 上，随 Activity 一起销毁；顺手清掉标志位，避免下次进来还隐藏拖动条
        com.github.gezimos.inkos.helper.EditModeHelper.zoneEditorVisible.value = false
        super.onDestroy()
        einkHelper?.let {
            lifecycle.removeObserver(it)
        }
        try {
            val appsRepository = com.github.gezimos.inkos.data.repository.AppsRepository.getInstance(application)
            appsRepository.unregisterPackageReceiver(this)
        } catch (_: Exception) {
            // Silently ignore unregistration errors
        }
    }

    @Suppress("unused")
    fun setMeinkMode(mode: Int) {
        einkHelper?.setMeinkMode(mode)
    }

    private fun isNotificationServiceEnabled(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
    }


    @SuppressLint("SourceLockedOrientationActivity")
    private fun setupOrientation() {
        if (isTablet(this)) return
        if (Build.VERSION.SDK_INT != Build.VERSION_CODES.O)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}
