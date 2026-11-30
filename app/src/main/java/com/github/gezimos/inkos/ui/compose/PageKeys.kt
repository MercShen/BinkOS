package com.github.gezimos.inkos.ui.compose

import android.view.KeyEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * 把 PAGE_UP / PAGE_DOWN 变成「上一页 / 下一页」。
 *
 * 为什么这两颗键要无条件响应：墨水屏键盘机上它们是侧键映射的目标（上游 issue #125：
 * Bigme B7 可以把侧键设成发送 Page Up/Down 而不是音量，好跟浏览器之类的第三方 App
 * 自动兼容），而且它们没有别的消费者。音量键不一样——它同时是系统音量，所以才需要
 * `useVolumeKeysForPages` 这种开关和「播放中让位」的例外。
 *
 * Page 键挂在 `onPreviewKeyEvent`：这些界面的根节点本来就在 preview 层拦截方向键做
 * zone 导航，Page 键不在 zone 模型的语义里，挂在同一层最省事。KeyUp 也一并消费，避免
 * 长按重复触发时被算成两次。
 *
 * 注意：返回 true 表示吃掉这两颗键。若某个页面根本没有分页（pageCount == 1），
 * 调用方在回调里自己不动作即可，不要为了「让键传下去」而返回 false——那样按键会
 * 掉进 MainActivity 的兜底分支，产生看不见的副作用。
 *
 * ## `arrowsPage`：左右方向键也翻页，但挂在 **bubble 层**
 *
 * 为什么需要：墨水屏键盘机上 **Page Up/Down 经常不存在**——issue #125 的原始场景就是
 * 侧键发出 F1/F2 这类键而不是 Page 键，T9 机也没有整页键。于是纵向长列表在这些机器上
 * 「翻页条看得见、按什么都翻不动」，只能靠手指滑。
 *
 * 为什么必须用 `onKeyEvent`（bubble）而不是 preview：
 *  - `SettingsStepper` / `StepperSlider` 用左右键**调数值**。挂在 preview 的容器会先于
 *    子节点收到按键，等于把数值调节的方向键抢走；
 *  - 挂在 bubble 层，子节点链先处理，没人要才轮到容器翻页。
 *
 * 为什么仍然**不给横向卡片选择器**开这个开关（图标样式、快捷图标、角标样式、主题范围）：
 * 那里左右键是卡片之间的焦点遍历，属于「没人显式消费但系统要用」的键，bubble 层一旦
 * 消费就会堵死选卡这条路。所以那些面板保持只认 Page 键。
 *
 * 已知前提：Compose 的按键分发从**焦点节点**开始。面板刚打开、还没有任何焦点时，
 * 方向键和 Page 键都到不了这里（实测「刚进设置页按 PAGE_DOWN 没反应，先按一次
 * DPAD_DOWN 才生效」），PageHeader 主动抓焦点就是为了绕开这点。
 */
fun Modifier.onPageKeys(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    arrowsPage: Boolean = false
): Modifier {
    var modifier = this.onPreviewKeyEvent { event ->
        val code = event.nativeKeyEvent.keyCode
        if (code != KeyEvent.KEYCODE_PAGE_UP && code != KeyEvent.KEYCODE_PAGE_DOWN) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            if (code == KeyEvent.KEYCODE_PAGE_UP) onPrevious() else onNext()
        }
        true
    }
    if (arrowsPage) {
        modifier = modifier.onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (event.key.nativeKeyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { onPrevious(); true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { onNext(); true }
                else -> false
            }
        }
    }
    return modifier
}
