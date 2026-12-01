# 滚动 UI vs 翻页 UI（清单 + 截图）

墨水屏上「跟手滚动」会让内容反复局部刷新，容易留下残影；整页切换（分页）刷新区域更可控。
这份清单把当前所有可滚动界面列出来，标注实现位置、截图，以及建议方向。

截图目录：`docs/images/scroll-audit/`。所有截图都用文末的自动化 `dest` 直接打开后截取（B651，824×1648）。

## 一、仍是自由滚动

| 界面 | 实现 | 截图 | 备注 |
|---|---|---|---|
| 单选列表（语言等） | `LazyColumn`，`SingleChoiceSheet` | [single-choice-language.png](images/scroll-audit/single-choice-language.png) | 项数少，滚动压力低 |
| ~~多选列表（标注通知应用等）~~ | 已改为按可用高度分页 + 搜索（`MultiChoiceSheet`，v0.2.6） | [multi-choice.png](images/scroll-audit/multi-choice.png) | 见下方「已翻页」 |
| 分组多选 / 分组快捷方式 | `LazyColumn`，`GroupedMultiChoiceSheet` / `TabbedShortcutsSheet` | — | 分组头 + 子项，暂未单独截图 |
| 字体选择（分 Tab） | `LazyColumn`，`TabbedFontPickerSheet` | [font-picker.png](images/scroll-audit/font-picker.png) | 字体预览行较高，滚动观感尚可 |
| 手势动作选择 | 3 段 `LazyColumn`，`GestureActionPickerSheet` | [gesture-action-picker.png](images/scroll-audit/gesture-action-picker.png) | 分区列表，项目多 |
| 隐私政策 | `LazyColumn`，`PrivacyPolicySheet` | [privacy-policy.png](images/scroll-audit/privacy-policy.png) | 长文本，适合连续滚动 |
| 开放字体许可 | `LazyColumn`，`FontLicenseSheet` | [font-license.png](images/scroll-audit/font-license.png) | 同上 |
| 颜色编辑器整页 | `verticalScroll`，`ColorEditorUI.kt` | [color-editor.png](images/scroll-audit/color-editor.png) | 长表单页面 |
| 通知展开详情 | `verticalScroll`，`NotificationsUI.kt` | — | Hub / 托盘里展开后的长内容 |

> **2026-12-01：设置各页容器已从「伪翻页」改为真分页**（`ui/compose/PagedColumn.kt`）。
> 原来是一整条连续 `Column` + `verticalScroll(enabled = false)`，翻页只是把滚动偏移瞬移到页边界。
> 两个症状因此改不掉，Merc 都报过：
>  - 跨页边界的行被视口切成半行，页底文字显示不完整；
>  - 按键走行时 Compose 的焦点自动 bringIntoView 动画跟滚，翻页观感露馅成滚动列表。
>
> 现在整棵内容树**测量**一遍取每个顶层项的真实高度，按完整项贪心装页，只**放置**当前页；
> 切页 = 换一个 `currentPage` 状态，触摸长滑 / PAGE 键 / 按键跨页走的是同一条路。
> 分组标题（`SettingsTitle` 带 `layoutId`）会和紧随的第一行绑成整体，页尾不留孤立标题。
> 页外的项也照常 place，只是放到视口上方极远处（保证坐标每轮都是新鲜值）；
> 焦点遍历靠 `PageFocusEdges` 的视口几何判断跳过它们。
> 单项比视口高时独占一页并被裁切——这是物理下限，任何分页方案都救不了。
> 交互模型与小部件选择器第一级（`chunked(rowsPerPage)`）一致；装页纯函数有 JVM 单测
> （`PagedColumnTest`，7 条）。

### 有意保留滚动：小部件列表（选具体小部件，第二级）

| 界面 | 实现 | 截图 |
|---|---|---|
| 小部件列表（第二级） | `LazyColumn`，`EditModeHelper.kt` `WidgetListContent` | [widget-list-scroll.png](images/scroll-audit/widget-list-scroll.png) |

**这是设计选择，不是待办**（2026-11-16 确认）。两级列表形态不同，故意不一致：

- 第二级每行是「小部件名 + 120dp 预览图 + `minWidth×minHeight`」，**行高很大且不等高**。按整页切会把一页压成
  1–2 个小部件，翻页跳变比滚动更碎；预览图正是用户挑小部件的主要依据，一屏能同时看到多少个比“整页对齐”更重要。
- 同一应用暴露的小部件通常只有 1–4 个（实测 Chrome 4、Maps / YouTube 2），列表本身就短，
  滚动距离不足以在墨水屏上刷出明显残影。
- 第一级（应用列表）是等高的小行、数量可达十几条，才适合整页分页。

结论：**不要为了「两级一致」把第二级改成翻页**。这一级只要求「内部下滑由列表自己消费」，
不能被父级 sheet 无条件吞掉（见 [testing-playbook.md](testing-playbook.md) 小部件一节）。

## 二、已经是翻页 / 不可手滚

| 界面 | 机制 |
|---|---|
| 设置各页（根 / Home / Features / Drawer / LookFeel / Gestures / Fonts / Notifications / Advanced / Extras / Support） | `PagedColumn`：整棵测量、按完整项装页、当前页正常放置、页外项放到视口上方（2026-12-01 起，替代原 `verticalScroll(enabled=false)` 伪翻页） |
| 主屏常用应用、App 抽屉、最近任务 | 分页状态 + 滑动切页（`userScrollEnabled = false` 的 `LazyColumn` 只负责每页布局） |
| Letters `LettersFragment` | `VerticalPager`，一屏一条 |
| Simple Tray | `SimplePagerState` 分页，每页条数按可用高度动态计算（原「每页数量」设置已移除）；单条消息用行右侧小叉删除（系统 ongoing/不可清除通知不显示小叉）；`OpenSimpleTray` 绑定时上滑长滑关闭；媒体 transport 通知仍以媒体卡显示（受白名单控制），但**不计入主页全局通知数，也不计入 Tray 顶部数字** |
| 通知中心 Hub | 分类 Tab + 每页条数按可用高度动态分页；整页任意位置左右短滑切换分类（48dp，或 ≥32dp 的快滑；与竖向翻页共用一套「总位移主导轴」判定，见 `ui/compose/AxisSwipeGestures.kt`），单条消息用行右侧小叉删除（系统 ongoing/不可清除通知不显示小叉）；清除全部按钮固定在“满页消息框底边与屏幕底边”的中点（锚点行高只测一次并持久化，翻页/增删通知/重启都不移动），点击后清空并回主页；侧边页码点在屏幕边缘与消息框之间水平居中 |
| 壁纸画廊 | 按页切换 |
| Onboarding | 分页 |
| 小部件选择·应用列表（第一级） | 按可用高度分页（`chunked(rowsPerPage)` + 左右滑），[paged-app-list.png](images/scroll-audit/paged-app-list.png) |
| 图标样式选择 sheet | `BoxWithConstraints` 计算每页卡片数 |
| 多选列表（标注通知应用） | 按可用高度分页 + 搜索框（`MultiChoiceSheet`） |
| 角标样式选择 | 按宽度分页 + 页码圆点（`BadgeIndicatorPickerSheet`） |
| 快捷方式图标选择 | 按宽度分页 + 页码圆点（`ShortcutIconPickerSheet`） |

## 三、分页指示器约定（2026-11 增补）

弹窗里点搜索框弹出键盘后，可视高度变小 → 每页行数变少 → 页数暴涨（实测同一列表从 2 页变 4 页），
把每一页都画成一个点会把列表挤没。统一用 `SettingsComposable.PagedNavRow`：

- **页码点最多 8 个**，当前页始终在窗口内，窗口随当前页滑动（滑动窗口算法在
  `ui/compose/PagedDots.kt` 的 `pagedDotWindowStart`，有 JVM 单测覆盖 >8 页的情况）。
- **箭头只在真的有对应方向的页面时出现**：第一页没有 `‹`，最后一页没有 `›`。
  用"箭头在不在"表达边界，不要靠把箭头画灰（墨水屏上灰箭头仍然像可点）。
- **左右箭头各占一个固定槽位**（28dp，无箭头时留空），页码点因此始终固定居中，不会因为
  翻到第二页时左侧突然多出 `‹` 而整体位移。
- 已接入：多选白名单（`MultiChoiceSheet`）、选择应用（`WidgetAppListContent`）。
  其余分页 sheet 仍是旧样式，改动时沿用这个组件。
- **单页不发射节点**：`PagedNavRow` 在 `pageCount <= 1` 时直接 `return`，一个布局节点都不画
  （单页列表不该出现翻页条）。它被 `SubcomposeLayout` 的槽位包着时，`subcompose()` 因此返回
  **空列表**——`subcompose(...).single()` 会抛 `NoSuchElementException: List is empty.`
  （0.2.6 的「选择应用」在只有一页时必崩）。所有 `subcompose()` 结果必须
  `firstOrNull()` 兜底并按高度 0 处理；不要把“内容一定有节点”当成前提。

## 四、建议顺序

1. ~~小部件列表（第二级）改分页~~ —— **不做**：已定为设计选择，见上方「有意保留滚动」。
2. ~~两个 `LazyRow`（快捷方式图标、角标样式）改整页左右切换~~ —— 均已完成。
3. 多选/分组列表 —— 条目多，可考虑「每页 N 项 + 页码」。
4. 长文本 sheet（隐私政策、字体许可）、颜色编辑器、通知详情 —— 保留滚动更自然。

## 五、复现截图的自动化入口

```bash
# 字体页 / 手势页 / 通知页 / 抽屉页 / 高级
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest fonts
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest gestures
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest notifsettings
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest drawersettings
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest advanced

# 弹窗/选择器
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest shortcuticon
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest badgeindicator
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest privacy
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest fontlicense
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest colors

# 小部件选择（先确保设置里底部小部件为 Android 小部件）
adb shell am start -n app.binkos.debug/com.github.gezimos.inkos.MainActivity --es dest settings
# 再进「主屏 → 底部小部件 → 选择小部件」
```

完整 dest 列表见 [automation-entry.md](automation-entry.md)。
