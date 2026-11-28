package com.github.gezimos.inkos.helper

import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View

/**
 * 触摸落点常驻探针。
 *
 * 为什么做成常驻而不是"开窗口等人复现"：这个异常是**日常使用中偶然撞上**的
 * （长时间锁屏待机后解锁进主页，过一会儿自己好）。2026-11-28 试过三轮"我开抓取窗口、
 * 你再去操作"，30 分钟里手机全程 `Asleep`、0 条触摸事件 —— 协作式采样在这种
 * 低频偶发问题上一律落空。所以改成让 App 自己把证据记下来，撞上就有。
 *
 * 记什么：`MotionEvent.rawX - x` / `rawY - y`，也就是**窗口偏移**。
 * 用户报告的"点击的位置跟实际触发的位置对不上"如果真实存在，这个差值必然不为 0，
 * 而且能直接量出偏了多少像素；同时 `getLocationOnScreen` 给出窗口自身的落点，
 * 可以区分「窗口位置错了」和「事件坐标错了」。
 *
 * 判读：
 *  - 差值非 0 且窗口落点不是 (0,0) ⇒ 窗口/布局侧的问题（我们可修）
 *  - 差值恒 0，但用户仍觉得落点不对 ⇒ 事件在到达我们之前就已经偏了（驱动/系统侧）
 *
 * 开销控制：只在差值超过 1px 时输出，且每 3 秒最多一条；正常情况下一行都不打。
 */
object TouchOffsetProbe {

    private const val TAG = "TouchOffsetProbe"
    private const val THROTTLE_MS = 3_000L

    /** 超过 1px 才算偏移：整数化本身会带来 ±1 的抖动，别把噪声当故障。 */
    private const val TOLERANCE_PX = 1f

    @Volatile private var lastLogAt = 0L

    /** 一次长缺失的起点（elapsedRealtime，跨深睡仍然单调，不用 uptimeMillis）。 */
    @Volatile private var pausedAt = 0L

    fun onActivityPause() {
        pausedAt = SystemClock.elapsedRealtime()
    }

    /**
     * 回到前台时打一条标记，用来在日志里定位「长时间待机后解锁」这个窗口。
     * 只在缺失超过 2 分钟时打，避免每次切应用都刷屏。
     */
    fun onActivityResume() {
        val started = pausedAt
        if (started == 0L) return
        val absentMs = SystemClock.elapsedRealtime() - started
        pausedAt = 0L
        if (absentMs < 120_000L) return
        Log.i(TAG, "resumed after ${absentMs / 1000}s absent (long-idle window starts here)")
    }

    /**
     * @param root 用于取窗口自身落点的视图，传 decorView 即可
     */
    fun onTouch(ev: MotionEvent?, root: View?) {
        if (ev == null) return
        val dx = ev.rawX - ev.x
        val dy = ev.rawY - ev.y
        if (kotlin.math.abs(dx) <= TOLERANCE_PX && kotlin.math.abs(dy) <= TOLERANCE_PX) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastLogAt < THROTTLE_MS) return
        lastLogAt = now

        val loc = IntArray(2)
        try { root?.getLocationOnScreen(loc) } catch (_: Exception) {}
        Log.w(
            TAG,
            "touch offset delta=(" + dx.toInt() + "," + dy.toInt() + ") " +
                "raw=(" + ev.rawX.toInt() + "," + ev.rawY.toInt() + ") " +
                "local=(" + ev.x.toInt() + "," + ev.y.toInt() + ") " +
                "action=" + actionName(ev.actionMasked) +
                " windowLoc=(" + loc[0] + "," + loc[1] + ")"
        )
    }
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
