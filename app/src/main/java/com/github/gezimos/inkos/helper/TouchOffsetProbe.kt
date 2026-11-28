package com.github.gezimos.inkos.helper

import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View

/**
 * 触摸现场常驻探针。
 *
 * 为什么做成常驻而不是"开窗口等人复现"：这个异常只在日常使用中偶然发生
 * （长时间锁屏待机后解锁进主页，滚动抽搐 + 落点不对，过一会儿自己好）。
 * 2026-11-28 试过三轮"我开抓取窗口、你再去操作"，累计 70 多分钟里手机全程 `Asleep`、
 * 0 条触摸事件 —— 协作式采样对低频偶发问题结构性失效。
 *
 * **重要教训**：2026-11-29 那次我拿"异常发生后 8 分钟"采到的数据下了结论
 * （坐标忠实、无幽灵触点），而那会儿用户已经说"都已经正常了"。
 * ⇒ 那批数据只能当**正常态基线**，不能当异常期证据。要判异常必须在异常**当中**。
 *
 * 记四类东西，正常时一行都不打：
 *
 * 1. **窗口偏移**：`rawX - x` / `rawY - y` 超过 1px。用来判"点击位置跟实际触发位置对不上"
 *    是不是坐标/布局错位（非 0 且窗口落点不是 (0,0) ⇒ 我们侧；恒 0 ⇒ 上游）。
 * 2. **悬空手势**：一次手势没收到 UP/CANCEL 就离开前台，或回来后又收到没有收尾的 DOWN。
 *    熄屏会打断在途手势（上滑解锁时屏幕熄灭 ⇒ 永远等不到 UP），唤醒后第一次真实触摸
 *    可能与它冲突 ⇒ 观感就是滚动抽搐 + 命中错位，且一次完整手势后自愈。
 * 3. **跨深睡的过期时间戳**：唤醒后第一个 DOWN 的 `downTime` 早于唤醒时刻，
 *    或 `eventTime` 相对上一个事件倒退。
 *    注意时间基：`MotionEvent` 的时间戳是 **uptimeMillis**（不含深睡），所以与唤醒时刻比较
 *    必须也用 uptimeMillis；而"距上次触摸多久"必须用 **elapsedRealtime**（含深睡）。混用会算出荒谬值。
 * 4. **一次手势里出现多指**：记录该手势见过的最大 `pointerCount`。双指缩放是合法的，
 *    所以这条只作对照用（配合用户"我当时只用了一根手指"的陈述），不单独定性。
 *
 * 开销：每条都有阈值/节流，正常会话不产生日志。不做 debug 门控 —— 需要捕获它的正是日常机上的 release 包。
 */
object TouchOffsetProbe {

    private const val TAG = "TouchOffsetProbe"

    /** 偏移判定容差：整数化本身带 ±1 抖动，别把噪声当故障。 */
    private const val TOLERANCE_PX = 1f

    /** 同一类日志的最小间隔。 */
    private const val THROTTLE_MS = 3_000L

    /** 回前台时，离开超过这个时长就打一条「长缺失窗口开始」。 */
    private const val ABSENT_MARK_MS = 120_000L

    /** 单次手势在途超过这个时长就值得记一条（正常长按也远小于它）。 */
    private const val LONG_INFLIGHT_MS = 8_000L

    @Volatile private var lastOffsetAt = 0L
    @Volatile private var lastDanglingAt = 0L
    @Volatile private var lastStampAt = 0L
    @Volatile private var lastMultiAt = 0L

    /** 手势是否还开着（收到过 DOWN 但还没 UP/CANCEL）。 */
    @Volatile private var gestureOpen = false

    /** 本次手势见过的最大指针数。 */
    @Volatile private var maxPointers = 0

    /** 本次手势的 downTime，用于收尾时算在途时长。 */
    @Volatile private var gestureDownTime = 0L

    @Volatile private var lastEventTime = 0L
    @Volatile private var pausedAtElapsed = 0L

    /** 唤醒时刻，用 uptimeMillis —— 与 MotionEvent 时间戳同基，才能比较。 */
    @Volatile private var resumedAtUptime = 0L

    fun onActivityPause() {
        pausedAtElapsed = SystemClock.elapsedRealtime()
        // 离开前台时手势还开着：这就是「熄屏打断在途手势」的直接记录
        if (gestureOpen) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastDanglingAt >= THROTTLE_MS) {
                lastDanglingAt = now
                Log.w(TAG, "gesture still open when leaving foreground downTime=$gestureDownTime pointers=$maxPointers")
            }
        }
    }

    fun onActivityResume() {
        val started = pausedAtElapsed
        resumedAtUptime = SystemClock.uptimeMillis()
        if (started == 0L) return
        val absentMs = SystemClock.elapsedRealtime() - started
        pausedAtElapsed = 0L
        if (absentMs < ABSENT_MARK_MS) return
        Log.i(
            TAG,
            "resumed after ${absentMs / 1000}s absent (long-idle window starts here)" +
                if (gestureOpen) " **gesture left open across the break**" else ""
        )
    }

    /**
     * @param root 用于取窗口自身落点的视图，传 decorView 即可
     */
    fun onTouch(ev: MotionEvent?, root: View?) {
        if (ev == null) return
        val action = ev.actionMasked

        checkOffset(ev, root)
        checkTimestamps(ev, action)
        trackGesture(ev, action)
    }

    // ---------------------------------------------------------------- 1. 窗口偏移

    private fun checkOffset(ev: MotionEvent, root: View?) {
        val dx = ev.rawX - ev.x
        val dy = ev.rawY - ev.y
        if (kotlin.math.abs(dx) <= TOLERANCE_PX && kotlin.math.abs(dy) <= TOLERANCE_PX) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastOffsetAt < THROTTLE_MS) return
        lastOffsetAt = now

        val loc = IntArray(2)
        try { root?.getLocationOnScreen(loc) } catch (_: Exception) {}
        Log.w(
            TAG,
            "touch offset delta=(" + dx.toInt() + "," + dy.toInt() + ") " +
                "raw=(" + ev.rawX.toInt() + "," + ev.rawY.toInt() + ") " +
                "local=(" + ev.x.toInt() + "," + ev.y.toInt() + ") " +
                "action=" + actionName(actionOf(ev)) +
                " windowLoc=(" + loc[0] + "," + loc[1] + ")"
        )
    }

    private fun actionOf(ev: MotionEvent): Int = ev.actionMasked

    // ---------------------------------------------------------------- 2/3. 悬空与时间戳

    private fun checkTimestamps(ev: MotionEvent, action: Int) {
        val now = SystemClock.elapsedRealtime()

        // 时间戳倒退：同一窗口内 MotionEvent 的 eventTime 应当单调不减
        if (lastEventTime != 0L && ev.eventTime < lastEventTime) {
            if (now - lastStampAt >= THROTTLE_MS) {
                lastStampAt = now
                Log.w(
                    TAG,
                    "eventTime went backwards prev=$lastEventTime cur=${ev.eventTime} " +
                        "action=" + actionName(action)
                )
            }
        }
        lastEventTime = ev.eventTime

        // 唤醒后的第一个 DOWN：downTime 早于唤醒时刻 ⇒ 深睡前遗留的在途手势被带回来了
        if (action == MotionEvent.ACTION_DOWN && resumedAtUptime != 0L) {
            if (ev.downTime < resumedAtUptime) {
                if (now - lastStampAt >= THROTTLE_MS) {
                    lastStampAt = now
                    Log.w(
                        TAG,
                        "stale gesture after resume: downTime=${ev.downTime} predates resume=${resumedAtUptime} " +
                            "age=${resumedAtUptime - ev.downTime}ms"
                    )
                }
            }
            resumedAtUptime = 0L
        }

        // 在途时长异常：一次手势开着太久（正常长按也远达不到）
        if (gestureOpen && action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
            val inFlight = ev.eventTime - ev.downTime
            if (inFlight > LONG_INFLIGHT_MS && now - lastDanglingAt >= THROTTLE_MS) {
                lastDanglingAt = now
                Log.w(TAG, "gesture in flight ${inFlight}ms pointers=${ev.pointerCount} action=" + actionName(action))
            }
        }

        // DOWN 时上一手势还没收尾
        if (action == MotionEvent.ACTION_DOWN && gestureOpen && maxPointers <= 1) {
            if (now - lastDanglingAt >= THROTTLE_MS) {
                lastDanglingAt = now
                Log.w(TAG, "DOWN while previous gesture never ended (dangling) prevDownTime=$gestureDownTime")
            }
        }
    }

    // ---------------------------------------------------------------- 4. 手势生命周期

    private fun trackGesture(ev: MotionEvent, action: Int) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                gestureOpen = true
                gestureDownTime = ev.downTime
                maxPointers = ev.pointerCount
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.pointerCount > maxPointers) {
                    maxPointers = ev.pointerCount
                    val now = SystemClock.elapsedRealtime()
                    if (maxPointers > 1 && now - lastMultiAt >= 10_000L) {
                        lastMultiAt = now
                        Log.i(TAG, "second pointer joined mid-gesture count=${ev.pointerCount} (legit for pinch; note if user used one finger)")
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val inFlight = ev.eventTime - ev.downTime
                if (maxPointers > 1) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastMultiAt >= 10_000L) {
                        lastMultiAt = now
                        Log.i(TAG, "gesture ended inFlight=${inFlight}ms maxPointers=$maxPointers")
                    }
                }
                gestureOpen = false
                maxPointers = 0
                gestureDownTime = 0L
            }
        }
    }

    /** 供自动化状态读取：当前是否有一个未收尾的手势。 */
    val gestureLeftOpen: Boolean get() = gestureOpen
}

/** `MotionEvent.toString()` 在部分 ROM 上不可靠，这里只要动作名。 */
private fun actionName(action: Int): String = when (action) {
    MotionEvent.ACTION_DOWN -> "DOWN"
    MotionEvent.ACTION_UP -> "UP"
    MotionEvent.ACTION_MOVE -> "MOVE"
    MotionEvent.ACTION_CANCEL -> "CANCEL"
    MotionEvent.ACTION_OUTSIDE -> "OUTSIDE"
    MotionEvent.ACTION_POINTER_DOWN -> "POINTER_DOWN"
    MotionEvent.ACTION_POINTER_UP -> "POINTER_UP"
    else -> "code$action"
}
