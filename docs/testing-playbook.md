# Bink OS AI agent 测试 Playbook

接口、全部 dest、参数闸门及四种结果见 [automation-entry.md](<automation-entry.md>)。本文只讲执行和验收，不再复制接口表。所有例子从仓库根运行，以 debug 包为被测对象。

## 1. 每轮准备

1. 先读用户要求，记录基线 `git status`/版本；不要把既有问题当本轮回归，也不要以“已知问题”跳过验收。
2. `adb devices` 选目标；多设备显式 Serial。命令默认不要碰正式包、其它应用或其它设备。
3. 装新的 debug 后：**先记录当前默认 HOME**（`resolve-activity` + `role get-role-holders`）→ install 成功 → force-stop → `tools/home.ps1 debug` 设置并校验默认桌面 → 启动 → 核对版本、lastUpdateTime、PID。`install -r` 可能把 HOME 解析重置成 `android` resolver，`roleHolders` 仍显示 debug 也不代表正常；必须以 `isDefault=true` / `resolve-activity` 指向 debug 为准。
4. 请求 `status` 保存 page/pageCount/editMode/bottomWidget/pagerVisible/pagerMargin/homeReset/currentDestination。需修改白名单等未暴露字段时，另外安全保存原值；不要顺手清空。
5. 不跑用户数据恢复/pm clear。必须做破坏测试时先获得具体授权、保存且验证prefs+filesDir完整快照，在隔离测试数据上进行。

```powershell
$ADB = 'C:\AndroidSDK\sdk\platform-tools\adb.exe'  # 改为实际路径
$SERIAL = 'B651D2W2GAPA006000108'                   # 改为实际目标
$PKG = 'app.binkos.debug'
$MAIN = 'com.github.gezimos.inkos.MainActivity'
& $ADB devices
# 先记录安装前默认桌面，测试后要恢复时用
& $ADB -s $SERIAL shell cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME
& $ADB -s $SERIAL shell cmd role get-role-holders android.app.role.HOME
# 安装产物按「最新的 debug APK」取，不要把版本号写死（写死会在每次 bump 后卡住复制粘贴）
$APK = (Get-ChildItem '.\app\build\outputs\apk\debug\*.apk' | Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
& $ADB -s $SERIAL install -r -t "$APK"
if ($LASTEXITCODE -ne 0) { throw 'install failed' }
& $ADB -s $SERIAL shell am force-stop $PKG
pwsh -NoProfile -File ./tools/home.ps1 debug -Serial $SERIAL -AdbPath $ADB
if ($LASTEXITCODE -ne 0) { throw 'default HOME failed' }
pwsh -NoProfile -File ./tools/automate.ps1 -Dest status -Serial $SERIAL -AdbPath $ADB
& $ADB -s $SERIAL shell pidof $PKG
& $ADB -s $SERIAL shell dumpsys package $PKG | Select-String 'versionName=|lastUpdateTime='
```

脚本支持自动唯一设备/adb发现，仓库外脚本不再是依赖。版本字符串未变不意味着运行了新代码，还要核对install与进程/更新时间。


### 1.1 设备测试产物管理

自动化/调试只要会在设备上生成文件，就必须统一收纳，不得散落在 `/sdcard` 根目录。

- 主目录：`/sdcard/BinkOS-Test/`
- 版本目录：`/sdcard/BinkOS-Test/v<versionName>/`（版本名从 `app/build.gradle.kts` 现取，别抄文档里的示例；版本未知用 `unversioned`）
- 子目录：
  - `screenshots/`：截图
  - `ui/`：`uiautomator dump` XML
  - `tmp/`：本轮临时文件，结束删除
  - `evidence/`：需要复用的证据/基准
- 文件名：`<简短目的>-<yyyyMMdd-HHmmss>.<ext>`，例如 `onboarding-refresh-demo-20261117-032500.png`。
- 不用 `/sdcard/*.png`、`/sdcard/*.xml` 这种根目录落盘；脚本必须 `mkdir -p` 目标目录。
- 设备产物需要带回仓库时，落到工作区的版本化目录（如 `emulator/artifacts/<version>/`），不要把设备根目录文件直接拷散。

```powershell
$VER = (Select-String -Path 'app\build.gradle.kts' -Pattern 'versionName\s*=\s*"([^"]+)"').Matches[0].Groups[1].Value
$ROOT = "/sdcard/BinkOS-Test/v$VER"          # 现取，不写死版本号
& $ADB -s $SERIAL shell mkdir -p "$ROOT/screenshots" "$ROOT/ui" "$ROOT/tmp" "$ROOT/evidence"
& $ADB -s $SERIAL shell screencap -p "$ROOT/screenshots/onboarding-refresh-demo-20261117-032500.png"
& $ADB -s $SERIAL shell uiautomator dump "$ROOT/ui/settings-extras-20261117-032500.xml"
```

历史遗留的 `/sdcard` 根文件不自动清理；由设备所有者决定是否删除。新调试一律按上述路径。

## 2. 每个 UI 场景的黄金流程

**发请求 → 看该requestId结果 → 等目标UI锚点 → 读UI树/看截图 → 核对状态与副作用。**

```powershell
pwsh -NoProfile -File ./tools/automate.ps1 -Dest home -Serial $SERIAL -AdbPath $ADB
pwsh -NoProfile -File ./tools/automate.ps1 -Dest settings -ExpectedText 'SETTINGS' -Serial $SERIAL -AdbPath $ADB
if ($LASTEXITCODE -ne 0) { throw 'settings target not verified' }
pwsh -NoProfile -File ./tools/automate.ps1 -Dest edit_apps -Tab 2 -ExpectedText 'Apps per page' -Serial $SERIAL -AdbPath $ADB
if ($LASTEXITCODE -ne 0) { throw 'function tab not verified' }
pwsh -NoProfile -File ./tools/automate.ps1 -Dest status -Serial $SERIAL -AdbPath $ADB
```

- UI请求只有一次 `dispatched`，**不会再发 applied**；需要ExpectedText/UI树证明目标，标题匹配不能证明整个布局正常。
- applied用于status/写状态/home/编辑模式/翻页；message二次JSON解析。home applied只代表程序化回主页完成，帧可能未画完。
- 当前导航字段只有Fragment entry name，不含设置内部route或sheet；不能用`currentDestination=mainFragment`证明打开了哪个编辑面板。
- rejected/cancelled/超时都不是成功；不能为了绕过闸门反复发写操作。
- UI锚点使用当前语言和真正页面里的文本；比如edit_apps Tab2“Apps per page”、Tab3“Badges and labels”，不能使用旧tab映射。
- UI树bounds与package仅初筛。截图还要看底部遮罩是否到底、边框是否连续、手柄是否居中、最后一行/翻页条是否裁切——这些都用眼睛看，不要写像素探测器（见下面两条）。
- 不把截图大小/哈希作为正确性证明。哈希相同只说明没有像素变化；分钟跳变/通知新增也能改变哈希而与目标无关。
- **精细 UI（焦点块尺寸、圆角、反色、对齐、间距）一律靠人眼看截图判定，不要写像素扫描脚本代替眼睛。**
  理由（2026-11-30 实测踩实）：自写的"整行深色像素计数 / 最长深色连续段"这类探测器会被图标（黑色菱形、Chrome 蓝圆）、
  面板边框、编辑模式虚线安全框、占位文本反色等误命中，出现"未按键也报有焦点块""岛宽 705px 高 3px"这种荒唐读数；
  我因此反复得出错误结论，还有一次把探测阈值调松后差点把假阳性当证据。
  正确做法：`adb exec-out screencap -p > 名字.png` 每步存一张，用读图工具**看**，汇报时把图贴出来。
  脚本只用来做**客观计数**类判据（`/proc` 的 utime ticks、logcat 行数、`dumpsys input_method` 的 `mInputShown`），
  不用来判观感。
- 不清logcat；保存requestId、当前PID、目标tag和本次结果。没有明确完成日志的调试探针不能只按am start退出码判定。
- **贴文字的焦点块（岛）不用 `pillHighlight` 画在行容器上**（长期决策，2026-12-01 定稿）。
  岛画在**行内容节点自己身上**：`drawBehind`，高度 = 该节点实测高度，**不写任何高度常量**；
  左右各扩 8.dp；圆角走 `ShapeHelper.getCornerRadius(textIslandsShape, …)`。官方实现是
  `SettingsComposable.rowFocusIsland(active)`，主页收藏、应用抽屉、小部件选择器行、编辑面板四种行、
  设置页五种行都走它。
  为什么：`pillHighlight` 的 `outerVertical` 扩展在整行外面再加 20dp，墨水屏上观感就是「药丸太胖」，
  而且顶行的岛会被视口上沿裁掉（Merc 2026-12-01 两次反馈）。
  **不要**用「给 pillHighlight 加一个 hugHeight 开关、调常量把扩展抵消」来修——那是用一个常量去取消另一个常量，
  形状就错了（2026-12-01 试过并回退）。`pillHighlight` 保留原默认值，给仍然想要留白观感的表面用
  （页头返回箭头是图标岛，不算贴文字）。
- Windows后台读取adb的XML/log必须显式UTF-8；系统代码页可能把◆/中文变成乱码并破坏XML引号。脚本已在父/子进程设置UTF-8，若锚点超时但手工UI树正确，检查编码而不是盲增sleep。

截图（PowerShell7.4+支持原生字节重定向；旧环境走cmd）：

```powershell
$SHOT = Join-Path $PWD 'test-output.png'
cmd /c "`"$ADB`" -s $SERIAL exec-out screencap -p > `"$SHOT`""
& $ADB -s $SERIAL shell uiautomator dump /sdcard/binkos-inspect.xml
& $ADB -s $SERIAL pull /sdcard/binkos-inspect.xml './test-output.xml'
```

必须打开PNG核验；UI树可能含通知等隐私文本，报告只摘必要节点，别全量贴出。

## 3. 状态修改：最小化且可恢复

`pager_*`、`home_reset_*`、`bottom*`、`allowlist*` 会写设置，必须具体获授权；脚本不加AllowStateChanges本地拒绝，App无confirm_write也拒绝。不能把清白名单作为必跑准备。

获准后记录旧值，改目标、status/UI验证，再恢复旧值。输入type别名与存储字符串不同：android→android_widget，shortcuts→search，usage→total_usage，pagedots→page_dots，off→disabled。

```powershell
# 仅在用户允许修改页码留白时运行，原值先从status记录
pwsh -NoProfile -File ./tools/automate.ps1 -Dest pager_margin -Value 4 -AllowStateChanges -Serial $SERIAL -AdbPath $ADB
pwsh -NoProfile -File ./tools/automate.ps1 -Dest status -Serial $SERIAL -AdbPath $ADB
# 验收完成后，用同一命令 -Value <原值> 恢复
```

空通知白名单表示不过滤应用，不代表“零通知”，也不取消系统通知。状态读取不会取消挂起的editmode_on；有效非status请求/HOME/离开前台才取消。不要以中途false判失败。

## 4. 场景回归

### 编辑面板

- editmode_on/off是幂等置位，editmode是取反，自动测试优先on/off；on等待至少600ms。
- edit_bg四Tab：主题/对齐/岛屿圆角/手势；clock/date：样式/功能/手势；apps：样式/图标/功能/通知。
- HOME依赖入口会先回主屏并等待；“设置→edit_apps”不能静默无效，应打开正确Tab或报告rejected。
- 返回、HOME、快速两请求、离开Activity分别回归；不以随意post延迟证明旧窗口销毁。
- 子页面返回可能保留或重置Tab，按实际契约记录，不泛化所有sheet。
- **子 sheet 的 BACK/ESC = 退一级**（2026-12-01 定）：从设置行打开的选择器（徽标指示符、快捷方式图标、字体选择器等）按 BACK 回到**原面板**（同 tab），面板本身再按 BACK 才关闭。实现靠 `ComposeDialogManager.onAfterDismiss` → 重开父面板；注意 `ComposeBottomSheetHost.dismiss` 只在**真的关掉一层可见 sheet** 时才清回调，否则面板 show() 预清理未显示的 host 时会把回调抹掉（2026-12-01 踩过：选完指示符按返回直接回桌面）。

**药丸行的键盘语义（2026-12-01 定，全部编辑面板统一）**：

- 打开面板焦点就落在当前药丸上；**左右键直接切 tab**，不用按确认键，焦点块跟选中项一起走。上下键只在下面的设置行之间移动。
- 实现分两层：药丸自己的 `onPreviewKeyEvent` 吃掉左右键并切 tab（`SheetTabRow(arrowSwitches = true)`）；面板根再挂 `onKeyEvent`（**冒泡**）兜底，焦点停在设置行上按左右也切 tab。
- **当前页含「靠左右键导航的横向控件」时必须关掉根兜底**（现只有应用面板的 Icons 页：内联图标样式/形状卡片）。Compose 的方向键焦点遍历发生在「没人消费」之后，根节点一消费卡片就走不动了；实测对照：旧版在形状卡片上按右会在卡片间移动，加根兜底后变成切 tab。药丸的 preview 不受影响，所以那页从药丸上按左右照样切 tab。
- 回归：① 打开 edit_bg 直接按右 → tab 变、内容变绿；② DOWN 两下到行上按右 → 仍然切 tab；③ edit_apps tab1 里 DOWN 到图标形状卡片按右 → 焦点在卡片间移动、tab 不变；同一页 UP 回药丸再按右 → 切 tab。
- **分页卡片行的方向键翻页（2026-12-01 定）**：焦点在本页**最后一张**卡上再按右 → 翻到下一页、焦点落到新页第一张；在**第一张**上按左 → 翻回上一页、焦点落到上一页最后一张。页内左右仍是焦点遍历，不需要确认键。用于所有「超过一页」的卡片行：应用面板 ICON STYLE、快捷方式图标选择器（`dest shortcuticon`）、通知指示符选择器（`dest badgeindicator`）。翻页后靠逐帧重试把焦点搬过去（新页卡片要下一帧才组合出来）。字体选择器是滚动列表，不适用也不改。

### 小部件：两处产品入口

| 入口 | 进入路径 | 小部件列表箭头目标 |
|---|---|---|
| 编辑模式 | 已有 Android 小部件本体→WIDGET→Choose App/Choose Widget | WIDGET面板 |
| 设置 | SETTINGS根→Home（Widgets分组）→Choose Widget | CHOOSE APP应用列表 |

没有直达 WIDGET 或小部件选择器 dest，不杜撰。bottom_android只改类型，不绑定小部件、不直接打开选择器。已有小部件时设置入口优先显示该 App 小部件；没有绑定时可能先显示App列表。需要授权/配置 Activity 的小部件可能跳到系统UI，不能只验证列表点击。

点击 App 列表与小部件列表的下滑、横向翻页、搜索、空结果、末页、大字号，检查底部不露主页/截翻页条。编辑模式App列表内部下滑不应关闭；小部件预览仍是可滚列表，不能无条件吞其下滑回滚（**第二级小部件列表的滚动是设计选择，不是缺陷**，见 [ui-scroll-vs-paged.md](ui-scroll-vs-paged.md)「有意保留滚动」，不要把它当分页改造的 TODO 提）。字体等已有单向滚问题另记。

**必测边界：应用列表只剩一页。** 在应用列表搜索框里过滤到只剩 1 个应用（如 `Maps`）、或设备上带小部件的应用本来就少，列表 `pageCount == 1`，`PagedNavRow` 不发射节点；此处曾崩在 `WidgetPickerContent.kt` 的 `subcompose("footer").single()`。验收以“搜索到单页仍能选中应用”为准，不只验收多页翻页。Bink OS issue #2 即此场景。

**选应用 sheet 的键盘焦点通路（2026-11-30 实测重写）**：

- 设计原则：**搜索药丸不画任何焦点色块**（触摸路径不出现焦点视觉；墨水屏上「焦点短暂经过
  并变色」不可接受）。打开 sheet 后**第一次 DOWN 直接把焦点岛落在当前页首行**，药丸全程
  零视觉、软键盘不弹。机理：无焦点时 Compose 的初始焦点搜索拿几何上第一个可聚焦节点
  （药丸的 Row，`clickable` 自带可聚焦），这条搜索**不经过任何 preview 按键处理器**
  （旧注释「preview 收得到」只对焦点已在子树内的按键成立）；`focusProperties.enter` 实测
  不参与初始焦点搜索；本 Compose（1.10.4）没有 `defaultFocusRequester`/`traversalBefore`。
  落地方式是药丸 Row 的 `onFocusEvent` 认出「自己 isFocused」后经 `onKeyboardFocus` 把焦点
  转交给首行登记的 `FocusRequester`（行内创建、`scope.launch` 错开——同步调会被这次 DOWN
  自己的遍历再往下带一格）。**Row 上 `canFocus=false` 是死路**：实测初始焦点照样进组落到
  文本框（DOWN 弹软键盘），点按的 `requestFocus()` 反而静默失效。
- 点按药丸：光标 + 软键盘（`dumpsys input_method` 的 `mInputShown=true`），**无任何色块**。
  文本框持焦后 DOWN 被单行文本框吃掉属正常 TextField 语义；键盘用户不需要进药丸（打字即搜索）。
- 回归断言（**逐张看截图**，别信 uiautomator 的 `focused`）：① 开 sheet 按一次 DOWN → 岛在首行、
  药丸零视觉、`mInputShown=false`；② 再 DOWN → 岛下移一条；③ 首行按 UP → 回环到末页末条；
  ④ 点药丸 → 光标 + IME、无块；⑤ 行焦点下逐键 `chrome`（keyevent 31,36,46,43,41,33）→
  过滤到 Chrome 且岛跟到该行；⑥ DEL 删尾一个字符；⑦ CENTER 激活进二级列表；
  ⑧ 过滤到只剩 1 条不崩、footer 翻页条消失。

### 卡片/页码

- shortcuticon/badgeindicator的dest是**预览**：预选当前配置、空onSelect回调不保存；点击只改选择器局部选中态。
- 持久化验证走真正设置入口，重新打开并验证保存值。
- 自适应每页卡片数，不硬断言固定四个；首/中/末页不留半卡，手势与箭头可翻页。
- 页码点当前12dp、其它10dp，大小随screenScale；圆角半径=size/3，固定槽同心。检查形状、圆心与文字岛设置，不仅看数量。
- 主页翻页用home_next/home_prev，读取page；页边界/回主页重置选项可能导致不变；其它区域按其真实分页方向测试。

### 键盘 / T9（无触摸可达性）

上游 inkOS 的卖点之一是 T9 键盘机可用，fork 的新功能多数只在触摸下验过。**取证方法、keycode 表、判据优先级见 [automation-entry.md 的 7.5 节](<automation-entry.md#75-键盘--无触摸取证注入按键>)**，这里只记场景断言。2026-11-26 在模拟器（824×1648、API 34、debug 包）实测的基线：

**键盘确实可用（别再当成缺陷）**

- 设置树：页头返回键进页即持焦，DOWN 落到列表行，CENTER/ENTER 进子页；长页由 `PagedColumn` **真分页**（2026-12-01 起，不再是 `verticalScroll` 伪翻页）——连按 DOWN 走到本页末行再按一次，整页切到下一页并聚焦新页首行，**全程没有逐像素滚动动画**。
- 滑块 sheet：←/→ 真改值（实测 时钟字号 48 → ←×3 → 46 → →×5 → 51），不依赖触摸轨道。
- 快捷菜单 → 编辑模式：`dest quick_menu` + DOWN + CENTER 能进（弹五步引导）。
- 卡片选择器（shortcuticon/badgeindicator）：DOWN/RIGHT/CENTER 能换页选中；`PagedNavRow` 的可点 ‹ › 是键盘唯一出路，**新增分页 sheet 必须带箭头，不能只留页码点**。
- 颜色编辑器、主题预设：手写 zone 状态机完整；`←/→` 切 tab/卡片，`↑/↓` 换区，CENTER 激活。
- 壁纸页：←/→ 切条目。
- PAGE_UP/PAGE_DOWN：主页、抽屉、最近任务、Hub、Tray、Letters 都认（实测 Hub 12 条两页可翻）。
- **自定义翻页键（2026-11-26 新增，实测通过）**：设置 → 更多 → 「上一页按键 / 下一页按键」，打开捕获面板后**第一颗键就要生效**（这里曾经丢过第一次按键，因为 sheet 组合内没有焦点节点，现在由 `LaunchedEffect` 主动 `requestFocus`）。断言：
  - 绑 `KEYCODE_BOOKMARK`(174) 到下一页 → 行值变「Page Down、书签键」→ `dest hub` 按 174 翻到第二页、`dest drawer` 按 174 也翻页；
  - 按 `MENU`(82) 被拒绝并说明原因（黑名单）；
  - 按 `DPAD_RIGHT`(22) 第一次只警告「还有别的用途」，第二次才绑上（软警告）；
  - `BACK` 取消捕获，不改绑定；
  - 「恢复默认翻页键」独立一行，按下去绑定回到只剩 Page Up/Down；
  - 用 `dest status` 的 `pageUpKeys/pageDownKeys` 自证，别靠读界面猜。
  - 纯规则（无条件 Page 键、音量键看开关、黑名单、软警告）在 `PageKeyRouterTest` 里钉死，不需要真机。

**实测确认的缺口（回归时按这些断言，别重新发现一遍）**

1. **Hub：DOWN×1 + CENTER = 清空当前分类全部通知，无确认**（实测 12→0，复现两次）。默认区是 `CATEGORY_TABS`，一步 DOWN 就进 `CLEAR_ALL`。触摸至少看得见目标，键盘看不见。
2. **Hub / Tray 的单条删除键（2026-11-26 已修）**：原先挂在 View 级 `setOnKeyListener` + `setTag(0xdeadbeef)` 桥上，实测在 Hub/Tray **完全不生效**，而且删除目标写死 `currentPage * pageSize`（页首那条，不是高亮那条）。现在 `Del` / `MENU` / `#1` 在 Compose 键模型里删除**高亮那条**、`#3` 打开高亮那条，可清除性判定与行内小叉共用同一个 `isNotificationDismissible` / `dismissibleNotificationKeys` 门槛（ongoing、媒体卡不吃这些键）。回归断言（12 条探针通知）：进 Hub → `DOWN`×2 → `DEL` → 12→11 且消失的是高亮那条；再 `#1` → 11→10 且消失的是下一条；`DOWN`×3/4/5 各删掉的条目应依次移动，**不能总是页首**。`长按 Del 清空全部` 随桥接一起下线（它从未生效过），清空全部仍走页底「清除全部」行；那句写死的英文 toast 提示一并删除。
3. **音量键翻页（2026-11-26 已修）**：以前 Hub / Tray 把 `pageNavigationHandler` 置 null，MainActivity 的音量分支整块跳过，所以偏好开着也翻不动。现在音量键在 `handleHubKeyEvent` / `handleSimpleTrayKeyEvent` 里翻页，且沿用同一条例外规则：**播放中不翻页、让位给系统音量**。回归：`dest volume_keys_on --ez confirm_write true` → 铺 12 条 → `dest hub` → `VOL_DOWN` 出现第二页标题、`VOL_UP` 回第一页；`dest tray` 同样；再 `volume_keys_off` → `VOL_DOWN` **不能**翻页（交还系统音量）。用 `status.volumeKeys` 自证偏好值。
4. **短滑区域编辑器：键盘不可达 —— 已决定不改（2026-11-26，Merc 拍板）**。
   - 已做（保留）：面板里加了「上边界 / 下边界」两行 ± 步进（8dp 一格，复用 `zone_top_boundary` / `zone_bottom_boundary` / `zone_stepper_hint` 文案）。**触摸实测有效**：点 `+` 让下边界 48 → 56 → 64。
   - 未做（不再做）：键盘到不了这个面板。它是挂在 decorView 上的 ComposeView，和主页同窗口；`isFocusable` + `requestFocus()` + 根节点 `onKeyEvent` 全加上了，实测按键**仍由主页的 ComposeView 收到**——DPAD_LEFT 照样触发 `swipeLeftAction` 打开最近任务，± 按钮收不到 CENTER。结论：**同窗口覆盖层靠 requestFocus 抢不到键盘焦点**，要键盘可用必须把编辑器改成 Dialog 窗口（sheet 之所以能收键就是因为 M3 `ModalBottomSheet` 自带窗口）。
   - **不改的理由**：短滑区配置的是**触摸手势**的生效范围。纯按键设备根本没有短滑手势，这个界面不需要设置，默认值就是最终值——为一个用不到的界面引入 Dialog 窗口（还牵扯墨水屏刷新波形与过渡）不划算。
   - **重新评估的触发条件**：出现「既有物理键盘又保留触摸」的设备用户反馈进不去这个界面、或按方向键时按键穿透到主页手势造成误操作。届时按上面的结论走 Dialog 改造，回归断言：`dest shortswipe` → 编辑器在 → `DOWN`×N + `CENTER` 让数值按 8dp 变化；期间 `LEFT/RIGHT` **不能**打开最近任务或切页；`BACK` 关闭编辑器。
   - 现状下的已知表现（别再当成新 bug 报）：编辑器开着时按方向键会穿透到主页手势；`BACK` 关不掉编辑器（同窗口，键归主页），只能点页面上的完成/取消。
5. **引导页 BACK/ESC（2026-11-26 修 BACK，2026-11-30 补 ESC）**：`MainActivity.onKeyDown` 以前在 `isOnboarding()` 时无条件 `return true`，连 BACK 都吞，键盘用户只能 D-pad 走到页底「返回」。现在放行 BACK 与 ESC 给引导页自己的 `BackHandler -> onboardingPrev()`，其余键（MENU / HOME / 音量）继续吞。回归：`dest onboarding --ei onboarding_page 3 --ez confirm_write true` → 页码 4 → `BACK` → 3 → 再三次 → 1 → 再按四次**仍停在 1**（不能被踢出引导）；`ESC` 走同一条路（页码 4 → ESC → 3）。`status.onboarding` 用来判当前是否处于引导态。
5a. **ESC 全局返回（2026-11-30 定案，Merc 选 A：完全等同系统 BACK）**：逐级返回——sheet 里关当前层、子页退一级、桌面根不动作；软键盘在挡前面时先收键盘（与 BACK 的 IME 优先一致）。上游「ESC 一键跳回桌面」语义退役，跳桌面归 HOME 键（回主页+第一页）。实现两处：Activity 窗口走 `MainActivity.escapeAsBack()`；sheet 是独立弹窗窗口、Activity 收不到它的按键，由 `ComposeBottomSheet` 在 dialog 窗口 decor 的 `OnKeyListener` 做同款（挂 decor 而非内容 preview：无焦点节点时 preview 链收不到键，见小部件选择器一节）。回归断言：① 桌面根 `ESC` 截图逐字节不变；② `dest fonts` → ESC → 设置根 → ESC → 桌面；③ 打开 sheet → ESC 关闭，**与同流程 BACK 的截图逐字节一致**；④ 点搜索药丸弹 IME → ESC 只收键盘（`mInputShown` true→false、sheet 仍在）→ 再 ESC 才关 sheet；⑤ MENU 开抽屉 → ESC 关抽屉。
6. **壁纸页（2026-11-26 已改）**：`CENTER` 仍按产品决定**直接应用壁纸**（实测应用后回主页）；删除入口不再藏在长按后面——只要当前条目是自定义壁纸，右下角**常驻垃圾桶图标**（`content-desc` = `删除`），可触摸点、也可方向键选中后 CENTER，点了弹「从画廊中移除？／取消／移除」确认框（复用 `wallpaper_delete_title/message`）。长按路径与 `removalMode` 状态已删除。
   - 关键实现点：壁纸页的按键处理从 `onPreviewKeyEvent`（先于子节点）改成 `onKeyEvent`（后于子节点）。否则焦点在垃圾桶上时 CENTER 会被页面级处理器抢去**应用壁纸**，键盘用户永远按不到删除。
   - 回归断言：`dest wallpaper` → `RIGHT`/`LEFT` 切条目（WHITE↔BLACK）→ 焦点不在图标上时 `CENTER` 应用并回主页；导入一张自定义壁纸后 `desc: 删除` 必须出现在树里，方向键选中它 + `CENTER` 出确认框，`移除` 后条目消失。
7. **PAGE_UP / PAGE_DOWN 覆盖（2026-11-26 已补齐）**：主页、抽屉、最近任务、Hub、Tray、Letters 本来就认；现在**设置各页、分页 sheet（多选/角标/快捷方式图标/图标样式/主题配置/小部件选应用）、引导页、使用指南**也认。统一走 `ui/compose/PageKeys.kt` 的 `Modifier.onPageKeys(onPrevious, onNext)`——新增分页界面请用它，别再只留横拖。
   - **关键坑（实测踩到）**：设置页的页头是**另一个 ComposeView**，进页就 `requestFocus()`；正文根节点上的按键处理器在焦点还在页头时**收不到键**。表现为「刚进设置页按 PAGE_DOWN 没反应，先按一次 DPAD_DOWN 才生效」。因此页头 `PageHeader` 也挂了同一套键，翻页动作由正文通过 `settingsPageMove` 交出来（`SideEffect` 赋值、`DisposableEffect` 置空）。回归时必须**进页后立刻按 PAGE_DOWN**，不能先按方向键。
   - 断言：`dest fonts` → `PAGE_DOWN` 一次，文本从「• 通用字体 | 全部重置…」变成「时钟小部件字体 | 时钟字号 | 48…」；`PAGE_UP` ×2 回第 1 页；再验一次触摸长滑仍能翻页（两条路共用 `pageBy`）。
   - 图标样式 sheet 的第 2 页要**装了第三方图标包**才会出现（模拟器上 5 个选项 = 1 页，测不出翻页）；同一接线已在角标 sheet 上验过（`PAGE_DOWN` 翻出「实心方块」那页）。
8. **引导页焦点是可见的（此前误判）**：`阅读完整政策` / `我同意隐私政策` / 页底 `返回` / `下一步` 都带 `collectIsFocusedAsState` + 反色或 `pillHighlight`，截图里被选中的那一项会变成黑底白字。判读截图时注意：**页底两个按钮本来就一个是黑底**（`下一步` 的默认强调样式），别把默认样式当成焦点、也别把焦点当成默认样式——用「按一次 DOWN 换一项反色」来确认，而不是看单张静态图。
9. **设置页 UP/DOWN 边界（2026-11-26 实现，2026-11-28 重写回环，2026-12-01 接上真分页跨页）**：Compose 只在**向前**遍历（DOWN/Next）时给初始焦点，向后（UP）没有「从末尾进入」这条规则——实测刚进设置页按 UP 是 **0 像素变化**，键盘用户既看不到焦点、也永远够不到列表最后一条。现在：
   - 实现走 `ui/compose/PageFocusEdges.kt`：本页行组件（`SettingsHomeItem` / `SettingsSwitch` / `SettingsSelect` / `SettingsStepper` / `SettingsSelectWithDualColorPreview`）用 `Modifier.pageEdge(canFocus = …)` 自己登记，注册顺序=视觉顺序；正文根节点**只在没有任何一条被聚焦时**接管 UP→最后一条、DOWN→第一条。页头是独立 ComposeView（焦点不能跨 view 遍历），所以它的 UP 通过 `PageHeader(onMoveToEnd=…)` 转交回正文。
   - **不要用不可见焦点锚点**（试过）：1.dp 的 Box 抢不到焦点，还会顶掉 DOWN 原有的默认初始焦点，把「进页面按 DOWN 聚焦第一条」弄坏。
   - **不要在进页面时主动抢焦点**（试过）：实测**触摸点击本来不会留下任何焦点色块**，无条件抢焦点会让纯触摸设备每次进设置凭空多出一个反色块。现在的机制只响应按键事件，触摸路径完全不变。
   - 回归断言（**逐张看截图**，别信 uiautomator 的 `focused`——它对 Compose 虚拟节点不可靠）：① 进设置页未按键 → 截图里**没有**任何反色块；② `DOWN` → 反色块在第一条；③ 再 `DOWN` → 块下移一条；④ 重新进页直接 `UP` → 块落在**最后一条**；⑤ 触摸点进设置页 → 无块。每一步存一张图，人眼看图判定。
   - **边界与回环（2026-11-28 重写）**：上下键完全由 `PageFocusEdges` 解释，不交回 Compose 遍历——交回去会落在禁用行上（`clickable(enabled=false)` 的节点在 Compose 里**仍然可聚焦**，`requestFocus()` 不抛异常、焦点真的会停上去，而禁用行是灰的，观感就是"焦点消失了一拍"）。语义：无焦点时 DOWN→第一条、UP→最后一条；已在最后一条继续 DOWN→回环到第一条；已在第一条继续 UP→回环到最后一条；中间行逐条移动。**禁用行不参与遍历**（行组件用 `pageEdge(canFocus = enabled)` 上报）。
   - 回报机制：`pageEdge` 在挂 `focusRequester` 的**同一个节点**上用 `onFocusEvent` 同步回报，不再由调用方传 `isFocused`（第一版那么做，回报滞后且依赖 interactionSource，实测高级页 DOWN 会在「第一条」和「无焦点」之间来回摆、UP 一次跳到最后一条）。
   - **跨页语义（2026-12-01，随 `PagedColumn` 真分页落地）**：登记表里还有第三条过滤——**当前不在视口里的行不参与遍历**。`PagedColumn` 整棵测量，页外的行仍然可聚焦，`requestFocus()` 照样成功，焦点会落到一页根本看不见的行上（岛不画、CENTER 却激活它）。探测方式：Compose 没有公开的 `isPlaced`，也没有 `boundsIn(ancestor)`，只有 `localBoundingBoxOf`；`pageEdge` 用 `onGloballyPositioned` 存下行节点的**活坐标**，遍历时用视口坐标做 `localBoundingBoxOf` 判「与视口有交集」（不是「完全包含」——单项比视口高时它独占一页并被裁切，看得见就必须能聚焦）。视口坐标由正文 `Box.onGloballyPositioned` 注入 `PageFocusEdges.viewport`；没注入（sheet 等复用行组件但不分页的界面）就不过滤。
      **别改回「有没有被 place」这种判法**（同日踩过）：Compose 不会在新一轮布局里重置「这一轮没被放置」的节点坐标，任何坐标探测都退化成「这行**曾经**被放置过吗」，用户走过一遍所有页之后所有行都算可达、焦点照样走进空行。`PagedColumn` 因此每轮把页外的项也 `place` 到视口上方极远处（各自不同偏移），坐标永远是新鲜值，几何判断才成立。
     上下键的解释顺序（`SettingsFragment` 正文的 `onPreviewKeyEvent`）：
     - 无焦点：`DOWN` → 本页首行；`UP` → **末页**末行（要先切页）。
     - 本页末行按 `DOWN` / 本页首行按 `UP` → 切页并把焦点排到新页对应端（`focusOnNewPage`，见下条）。
     - 已经是最后一页还继续 `DOWN`（或第一页继续 `UP`）→ 整列表回环。
     - 其余情况 → 页内逐条走。
    - **切页之后不能立刻聚焦**（2026-12-01 踩过；症状即 Merc 报的「页面进入下一页了，但焦点色块迟迟不出现，连按很多次才亮」）：新页要等**布局跑完**才进视口，而 `focusFirst()` 在切页那一帧照样「成功」——它成功聚焦到马上就不显示的旧页首行，**返回值判断不出问题**。所以 `focusOnNewPage` 先用 `placedSignature()` 记下可见集合，逐帧等到它真的变了再聚焦；没换页（单页回环）时签名永远不变，走 `pageChanged=false` 直接聚焦，不白等帧。实测一次跨页只等 1 帧，肉眼无感。
      这段重试**不能**写成「以某个自己会写的状态为 key 的 `LaunchedEffect`」：写那个状态会改掉 key、取消当前协程，第一次 `withFrameNanos` 挂起就把自己杀了。现在用 `rememberCoroutineScope()` + 代际号（连按两次时旧协程自动作废）。
   - **页码点必须每次测量都上报**（2026-12-01 踩过）：`PagedColumn` 里缓存「上一次的页数」只在变化时上报，会在换子页时把更新吞掉——`resetScroll()` 已把 `pageCount` 置 1，而新旧子页页数恰好相同（通知页与外观页都是 2 页），缓存认为没变化，页码点就永远停在 1。改成每次 measure 都回调、由调用方 `if (pages != pageCount)` 去重。
   - `currentPage` 越界**不要**在 `onPageCountChanged` 里夹：那个回调跑在布局阶段，写 `currentPage` 会弄脏同一次 measure 刚读到的值、白多走一次布局；放在 `LaunchedEffect(pageCount)` 里。
   - 实测（模拟器，逐张截图判定）：通知页页 0 末行 `DOWN` → 整页切页 1、岛在新页首行、页码点跟着走；页 1 首行 `UP` → 回页 0 末行；进页未聚焦直接 `UP` → 落到**末页**末行；页头持焦时 `PAGE_DOWN` 切页且**不**产生焦点块；字体页 DOWN 逐条并跳过灰置的禁用行（Settings Font / Apps Font / Clock Font / Date Font）；设置根页（单页）末行 `DOWN` 回环到首行；`Support` 单页不画页码点；触摸长滑正反两向仍能翻页（与按键共用 `pageBy`）。
10. **小部件布局编辑模式：键盘不可达，属上游既有边界，已决定暂缓（2026-11-28 核实）**。
    - 不是 fork 引入的退化。分叉点 `4aeb4e9` 的原版 `EditModeHelper.kt`（2805 行）里 `KeyEvent`/`onKeyEvent`/`onPreviewKeyEvent`/`FocusRequester`/`focusable`/`isDpadMode` **全为 0 处**，只有 6 处 `collectIsFocusedAsState()`（视觉高亮，不是按键通路）；当前版本同样只有 5 处 `collectIsFocusedAsState`，我们也没加。
    - 上游键盘模型的实际覆盖面（原版 `NavHelper` 里 DPAD/Direction 命中 30 处）：主页分页、时钟/日期/引言、收藏区、应用抽屉、Tray、Hub、主题预设、颜色编辑器，以及**编辑收藏**（`isEditFavoritesMode`）。**小部件布局编辑不在其中。**
    - 按键在编辑模式失效有两条同时成立的原因：① 根节点 `onPreviewKeyEvent` 吃掉方向键做 zone 导航，Compose 自身的焦点遍历拿不到键，编辑模式控件虽"可聚焦"却永远轮不到焦点；② 编辑模式的目标（小部件选择、缩放、移除、Done）没有任何按键分支指向。
    - 因此这**不是补丁级修复**：要做等于给编辑模式单独设计一套按键语义，还要让根节点在编辑模式下放行方向键，而放行本身与 zone 模型冲突。Merc 决定：暂缓纯键盘支持。
    - 再审计时不要把它当新发现的缺口重复查证；要重启这件事，先按"独立特性"评估工作量与交互设计。

**模拟器盲区**：没有 T9 数字键盘 IME（仓内无 multi-tap，`SearchHelper` 只认 `a..z`）、没有厂商物理侧键、没有墨水屏波形。数字→字母、侧键真实 keycode、刷新观感只能真机验。

**键盘手工回归用虚拟 T9 面板**：`ws3\emulator\t9pad.ps1`（独立窗口，每个按钮发一次 `adb shell input keyevent`，所以是**真 KeyEvent**，与物理键盘同一条分发路径；支持长按 `--longpress`、连发次数、设备切换，`-Probe` 可无窗口自检通路）。脚本化取证仍走本文档上面的 `input keyevent` + `dest status` 组合。注意面板能覆盖的只有「按键逻辑」：数字→字母与侧键真实 keycode 依旧必须真机（见上）。

**取证纪律（本轮踩实）**：导航必须带 `-ExpectedText` 或按完后读 `status` 的 `currentDestination/sheetOpen/onboarding/windowFocus`；本轮有三轮结论因为「dest 分发成功但画面没落地」而作废（应用一直停在 onboardingFragment）。整帧截图 md5 会被状态栏时钟污染，不能单独当判据。

## 4.9 键盘验证：不要用 scrcpy 的键盘注入（假阴性来源）

2026-11-28 实测：同一台 B651、同一个构建，用 scrcpy 镜像 + 键盘测「抽屉里选中条目按回车」时，
容器 `onPreviewKeyEvent` **从未收到 KEYCODE_ENTER(66)**，而激活的是 Compose 的当前焦点行；
换成 adb 注入按键，ENTER 正常到达并被抽屉键盘链消费，激活的就是高亮那一行：

```powershell
$adb='C:\AndroidSDK\sdk\platform-tools\adb.exe'; $ser='B651D2W2GAPA006000108'
# 开抽屉有两条正规路径，都不要用手势：
#   1) 产品 action（release/debug 都可用，契约见 automation-entry.md 第 7 节）
adb -s $ser shell am start -n app.binkos/com.github.gezimos.inkos.MainActivity -a com.github.gezimos.inkos.action.OPEN_APP_DRAWER
#   2) MENU 键（仅 mainFragment，见同文档键码表）
adb -s $ser shell input keyevent 82
adb -s $ser shell input keyevent 20        # DPAD_DOWN，选中下一条
adb -s $ser shell input keyevent 66        # ENTER
adb -s $ser shell "logcat -d -v time | grep -E 'AppDrawerKey|AppDrawerActivate'"
# 期望：handled=true 且 keyboard index=N label=<高亮那一行>，随后 START 到该应用
```

要点：

- **判定"现在在哪个界面"要用内容签名，不要用控件名猜。** 主页签名是日期/电量（`周六, 11月 28`、`100%`、`充电`），
  抽屉签名是应用名（`Reeden|小红书|闲鱼|FlClash` 这类）。本次先用「搜索」字样当判据，
  而搜索框不暴露 `text`，把一次**成功**的 MENU 误判成了失败。
- **界面跳转一律走 [automation-entry.md](automation-entry.md) 里已有的契约，不要自己拼手势。**
  `--es dest` 只在 **debug 包**生效（正式包按契约拒绝）；要在 release 上跳界面就用产品 action，
  或者用键码表里的入口键。两条都已在 B651（release `app.binkos`）实测：`keyevent 82` 与
  `-a …OPEN_APP_DRAWER` 都能从主页打开抽屉。**手势是用户输入，不是测试接口**——真机上上滑还可能被当成翻页，
  本次就是因此白绕了好几轮。
- **判据是日志里的 `keyboard index=N label=…` 与屏幕上高亮行是否同一条**，不是"看起来进了哪个界面"。
- `input keyevent` 的按下时长为 0，而抽屉的激活条件是 `KeyUp` 且 `duration > 0`；需要真实按下间隔时用
  `input keyevent --action DOWN 66` + 延时 + `--action UP 66`。
- `${keyEvent.key}` 打出来是 Compose 内部值（`keyCode shl 32`，如 `253403070464`），要按 `shr 32` 换算才可读；
  日志现在直接打 `nativeKeyEvent.keyCode`（20=DOWN、66=ENTER、23=CENTER）。
- 诊断日志（`AppDrawerKey` / `AppDrawerActivate`）只在 **debug 构建**输出；release 上抓不到，别据此判断功能坏了。
- 用 uiautomator dump 比对列表顺序时**不要加 y 下限过滤**，否则会截掉最上面几行，误判成"列表错位"（本次就这么误判过一次）。

## 5. 通知探针

完整构建/安装/权限命令见 [探针说明](<../tools/notifprobe/README.md>)，路径是仓库内tools/notifprobe。Android13+探针需要POST_NOTIFICATIONS；Bink OS需要通知访问权，脚本不静默帮用户授予。

- alpha/beta/gamma每次发5/4/3条；发前cancelAll自己的旧通知，再用1000+i固定ID发送。重复启动应保持每包条数，不残留旧ID。
- 先数探针自己的消息ID 1001..1005，再打开tray/hub检验分类/过滤/分页。Android可能额外生成ranker_group汇总，计数应排除summary。用户同时新增通知会影响全局总数，不断言“系统总通知恰好12”。
- 脚本不得用Clear All清所有用户通知。清场只清探针自己的通知，且获得必要授权。
- 托盘和Hub白名单独立；媒体、summary通知过滤不同，数据源可能不同，按产品契约比较而非硬要求屏幕计数相等。
- Hub 分类 tab 支持整页任意位置左右短滑切换（48dp；「≥32dp 且够快」的 flick 也切），与竖向翻页共用一套「总位移主导轴」判定（`ui/compose/AxisSwipeGestures.kt`）。回归点：斜向 30–40° 的左右短滑必须切 tab、不能变成翻页（横竖两套探测器抢 slop 时就是这个症状，末页上表现为“划了没反应”）；竖向快短滑（<48dp）不翻页。单条消息删除用行右侧小叉，行上横滑也切 tab，不再触发消除。旧 commit `cdd943c` 曾随反向长滑一起删除，2026-11-16 恢复。
- Hub 的反向长滑关闭同样依赖 `OpenHub` 已绑定打开方向；当前绑定下滑打开，所以上滑关闭。未绑定时不关闭，也不播动画。
- Hub 侧边页码点验收：点在屏幕边缘与消息框边框之间的水平中点；左右两种 `homePagerAlign` 都要量一下两段间距是否一致。
- Hub 清除全部按钮固定在“满页消息框底边与屏幕底边”的中点，不随每页消息数量上下移动；点击后清空并自动回主页。锚点行高只测一次并持久化（`HUB_CLEAR_ANCHOR_ROW_HEIGHT`，换字号/缩放/图标/密度才重测）：通知行高受字体度量影响（同列表 CJK 行 140px、纯拉丁/系统行 136px），用“当前页首行”实测值会让末页按钮上移 14px。回归验收：翻到最后一页、把通知清到只剩 1 页、`force-stop` 后重开，三次截图里按钮文字的 y 必须一致；改通知行内部布局时把 HubScreen 锚点 key 的 `v1` 前缀加一。
- Hub 行右侧小叉只对可清除通知显示；`FLAG_NO_CLEAR` / `FLAG_ONGOING_EVENT` / `isOngoing` 的系统通知不显示小叉（USB 调试通知是最方便的回归样本）。
- Hub / Tray / 主页通知计数可整体隐藏系统通知：设置 → 通知 → 底部「高级」板块 → 「隐藏系统通知」（默认关；英文 `Advanced` / `Hide System Notification`）。隐藏发件包是系统应用（`ApplicationInfo.FLAG_SYSTEM`）的**全部**通知，不再要求不可清除——2026-11-26 起放宽，覆盖大我快霸「限制信息」这类**可清除**的 OEM 通知（B651 实测 `flags=0x10` AUTO_CANCEL）；电话类（`CATEGORY_CALL` / `CATEGORY_MISSED_CALL`）永不隐藏，第三方通知（下载/录音/导航/IM）保留。只过滤 Bink OS 自己的视图与计数（Hub、Tray、主页计数、通知组件、Letters 入会话），系统通知栏不受影响、照常显示与清除（`NotificationFilter.shouldHideFromViews`）。开关打开时还会清掉已记进 Letters 的同类会话。
- 回归样本（模拟器 824×1648）：① 包 `android` 的 `Serial console enabled`（ongoing）——开→Hub 全部 4→3、主页计数 4→3，关→恢复；② 去电（`am start -a android.intent.action.CALL -d tel:10086`，拨号器通知 `flags=0x206a`、`CATEGORY_CALL`）——**Hub 不显示**、**Tray 仍显示**、Tray 顶部数字与主页计数都不含它、不进 Letters；挂断后消失；③ **第三方**可清除通知（notifprobe alpha/beta/gamma）开/关都始终显示；`cmd notification post`（发件包 `com.android.shell`，系统应用）开→隐藏、关→恢复——B651 用真挂着的快霸「限制信息」通知做同一断言；④ 未接来电（可清除）→ Hub「电话」tab 显示、计入计数（模拟器造不出来，真机回归）。模拟器**没有** NFC 服务（`NfcAdapter=null`）、也不产生 USB 调试/USB 连接通知（`svc usb setFunctions mtp`、`setprop sys.usb.config adb` 均无通知），这两类要真机回归；来电/未接来电需要模拟器 console（本机 console 无响应），也放真机。
- 通话状态行的本地化（`CallStatusText`）：正文是拨号器写进 `android.text` 的，Bink OS 只在「文案为空」或「等于已知英文短语（Ongoing call / Calling… / Missed call）」时替换成本地化串 `call_status_ongoing/calling/missed`，其余原样显示，避免吞掉联系人/时长。模拟器两种环境都验过：英文系统 + Bink OS 中文界面 → 显示「通话中」（替换生效）；系统切到 zh-CN 重启后，拨号器自己写「正在通话」，原样显示。
- 通知没有正文时的分类兜底文案统一走 `NotificationFallbackText`（`notif_fallback_*` 字符串资源），跟随 App 语言；`CATEGORY_CALL` 不在兜底表里，由 `CallStatusText` 区分「通话中 / 未接来电」。回归：切语言后兜底文案要跟着变（英文 UI 显示 New message，中文 UI 显示 新消息）。
- Letters 没有独立「启用」总开关：`OpenLettersScreen` 动作与 Letters 快捷方式始终可用，没绑手势自然没有入口；`Letters` 文案里不再带「窗口」。
- Hub 分类 tab 的映射：**消息** = `CATEGORY_MESSAGE`/`CATEGORY_SOCIAL` 或包名在硬编码 `messagingPackages` 名单里（兜住不发 category 的 IM）；**电话** = `CATEGORY_CALL`/`CATEGORY_MISSED_CALL`，或发件包是默认拨号器（`TelecomManager.defaultDialerPackage` + 常见包名集合；部分 ROM 的通话/未接来电通知不打 category）；**邮件/日程** = `CATEGORY_EMAIL`/`CATEGORY_EVENT`；**其他** = 不属于消息、也不属于电话且 category 不在已知集合的补集。回归：去电时电话 tab 计数为 0（通话中不进 Hub）、未接来电进电话 tab。
- Simple Tray 行右侧同样有小叉（仅可清除通知）；点击删除单条，长按仍保留媒体停止/删除行为。
- Extra → Page Turn Animation Style 只在翻页动画开关启用时出现：**两种样式都只走 `setEinkAnimationTimeout` 一个临时接口**——`Directional` 用方向值 1–4；`Ripple` 打开下发 10、关闭下发 9、窗口 800ms，到期厂商服务自己恢复。**不要用 `setEinkAnimationForPackage`/`appEinkAnimation`**：那是 e-ink center 里「每应用动画」的持久字段，写它等于替用户常开（开屏、时钟、角标都会播），还会覆盖用户自己选的值。**Ripple 的规则是「只有主页翻页留 Directional，其它一律 Ripple」**：靠 `navController.previousBackStackEntry` 判断前进/返回（进入下一级 10、返回上一级/回主页 9），与长滑绑定无关，所以壁纸/指南这类没绑手势的页面也会播；Ripple 下发失败只记日志，**不再回退 Directional**（回退会表现为「返回突然变成方向式擦除」）。从其它 App 回主屏（没有导航变化）时**两种样式都不补动画**：那次整屏刷新是厂商在顶层应用切换时做的，补 Ripple 9 会让基础全刷带上波纹（2026-11-24 起移除该补偿）。
- 主屏「主屏页重置 / HOME 键回第一页」是自动归位，`setCurrentPage(0, animate = false)` 不播翻页动画：否则 Ripple 样式下返回主屏会看到一次方向式翻页（B651 实测：开了页重置 + 停在非首页时必现）。只有用户手动翻页才播 Directional。
- 方向动画的保持窗口统一 **350ms**（`BigmeEink.DURATION_MS`）。擦除只在下一次 **Regal 全屏刷新（hwcomposer `mode=b4`）** 的提交上可见；面板上一条提交还在跑时，下一次 b4 要排队——2026-11-24 真机（`hwcomposer` 的 `[DRMDEV] eink animation mode` 行）实测 b4 相对下发延迟 +0.31s/+0.35s/+0.65s/+0.68s，100ms/280ms 会漏、**300ms 实测开始偶发丢**；325/420/800ms 当时稳定取 325ms，2026-11-26 日常使用反馈 325ms 仍偶发漏，上调到 350ms（仍取稳定值中最短）。验证：`logcat -b all | grep -E "eink animation mode|normal commit"`，看每次导航后第一条 `mode=b4` 提交的 animation mode 是否非 0、日志里 `duration=350ms`。
- Settings → Extras 的「智能刷新模式」（默认关）：**编辑模式、短滑区域编辑器**打开时把本包波形切到大我的 **Extreme** `179`，退出时把**开启前记住的原波形**还回去（默认 Regal `180`；开启前是别的模式就还那个；读不到原波形就不写，见 5.1）。底部面板不参与——面板多是点击型分页列表，且每次切波形都会触发一次策略 apply（观感是一次全刷），「开快捷菜单 → 进设置」这种流程会白闪。回归看 `logcat -s EinkInteractionMode BigmeEink`：进入 `enter fast mode token=edit_mode` + `refreshMode=179`，退出 `leave fast mode … -> baseline <N>`，其中 N 是记住的原波形；读不到时是 `leave fast mode …: current mode unreadable, leaving the vendor mode alone`、用户手动改过时是 `vendor mode changed externally to <N>, adopting it as baseline`。大我 Refresh mode 菜单对应：HD 256 = `0x800000B1`、**Regal = 180**、Fast = 178、**Extreme = 179**、Hyper = 183（2026-11-18 截图核对）。嵌套（编辑模式里开面板）不能卡在 179；打开面板本身不应出现任何 `refreshMode=` 日志。
- 厂商增强开关（系统全刷 / 刷新动画 / 智能刷新模式）的显示只看 `EinkCapabilities` 的能力位，不直接判断 `BigmeEink.isAvailable`；换品牌时实现后端 + 声明能力位即可，界面不改。回归：非大我设备（x86_64 模拟器）装 debug 包，设置 →「更多功能」只剩「自动墨水屏刷新 / 刷新延迟 / 音量键翻页」，onboarding 指示器是 **1/7**（没有厂商页）；B651 上三项仍在，指示器 1/8。 调试后门（仅 debug）：`--es dest vendor_switches_on --ez confirm_write true` 可在模拟器上强行显示三项专属开关（只改可见性，不伪造接口），`vendor_switches_off` 还原；关掉 App 重进仍生效（写在 `DEBUG_FORCE_VENDOR_SWITCHES`）。
- 设置页允许从图标/齿轮直接点入：`OpenSettings` 未绑定长滑时也会用默认 R2L 打开、L2R 关闭；但反向长滑仍然不关闭（仍需显式绑定）。
- Simple Tray 的反向长滑关闭与 Hub 同规则：`OpenSimpleTray` 绑定时（当前下滑开→上滑关）才关闭；未绑定不关闭，也不播动画。
- 媒体通知（Spotify/网易云/Audible 等 `CATEGORY_TRANSPORT`）不计入主页全局通知数量，也不计入 Tray 顶部数字；Tray 是否显示媒体卡由 Simple Tray 白名单决定；Letters 永不显示 transport/媒体持续通知。

### Regal/HD256 刷新动画引导

Debug 构建可直接用后门打开，不需要清数据/改开关（见 [automation-entry.md](<automation-entry.md#firsttime首次引导后门debug>)）：

```powershell
& $ADB -s $SERIAL shell am start -n $PKG/com.github.gezimos.inkos.MainActivity `
  --es dest firsttime --es guide refresh_animation
# 关闭弹窗，不写任何已读状态：
& $ADB -s $SERIAL shell am start -n $PKG/com.github.gezimos.inkos.MainActivity `
  --es dest firsttime --es guide close
```

需要验证真实页面点击路径时再用下面的清数据流程（会清掉本包设置；仅在测试机/获得授权时用）：

```powershell
& $ADB -s $SERIAL shell pm clear $PKG
& $ADB -s $SERIAL shell am start -n $PKG/com.github.gezimos.inkos.MainActivity `
  --es dest onboarding --ei onboarding_page 7 --ez confirm_write true
if ($LASTEXITCODE -ne 0) { throw 'onboarding page 7 failed' }
# 5/8 页显示「刷新动画」开关；开启后底部出现「刷新动画样式」（默认方向式）；
# 首次开启会弹出标题「刷新动画」的预览：
# 只有在刷新模式设为 Regal 或 HD256 时才能看到刷新动画。
```

- `onboarding_page 7` 的契约见 [automation-entry.md](<automation-entry.md>)；也可用 `firsttime refresh_animation` 直接调出预览。
- 开关默认 false；点击开关才写 `EINK_PAGE_TURN_ANIMATION`，点击样式行只切 `EINK_PAGE_TURN_ANIMATION_STYLE`（默认 0=方向式）。
- 演示只在**首次开启开关**时弹出，onboarding 和 Settings 共用 `tooltip_refresh_animation_demo_shown`；onboarding 跳过 Extra 后，首次在 Settings 打开仍会弹。
- Settings → More/More Features 的开关与样式交互与 onboarding 相同；动效是手动 60ms 帧计时器，不依赖 `animator_duration_scale`。

### 5.1 智能刷新模式的波形归属（2026-11-27 重做，必须按这些断言验）

规范：**Regal 的归属权在智能刷新开关上**。开启时记住当时的厂商波形并把基线设为 Regal；拖动/编辑期间切极速；关闭时把记住的那个波形还回去。读不到原波形就**拒绝开启**（宁可功能不生效，也不留下改不回来的状态）。

- 记忆必须是**持久**的：`SMART_REFRESH_MODE_BEFORE` / `SMART_REFRESH_MODE_BASELINE`（哨兵 `-1` = 未记录，不能用 0，0 是合法波形编号）。厂商那份策略本身是持久的，只在内存里记的话进程一重启就还不回去。
- 读取靠 **`getRefreshMode()` 方法**，不是公开字段：B651 实测 `getPolicyByPackage()` 返回的对象**没有名为 `refreshMode` 的字段**（`NoSuchFieldException`）。旧代码用 `getField("refreshMode")` 且把失败包在 `runCatching` 里，拿到 null 后照样「无条件写 Regal」——**这就是本包被静默搬到 Regal 且再也回不去的原因**。成功读取时会打一条 `refresh mode read via <策略> = <值>`，策略来源必须确认是 `field:` / `method:` 而不是 `toString:`（后者脆弱）。
- 已经是 Regal/HD256 时开启**不写策略**：省掉一次「其实没变化」的 apply（观感上是一次全刷）。
- 关闭时先比对当前值：等于基线、或等于我们自己写的极速（在编辑模式里直接关开关）才还原；否则视为用户在厂商菜单里自己改过，**不覆盖**，只清记忆。
- **每次拖动结束的写回同样要先比对**（`SmartRefreshPolicy.interactionRestoreTarget`）。此前这条路径是无条件写基线的，于是「智能刷新开着 + 用户在 e-ink 中心手动改过本包模式」会被下一次拖动悄悄覆盖回去，并与厂商策略引擎反复抢同一张持久表（`setRefreshModeForPackage` 是持久写入）。现在：当前值既不是基线也不是我们自己写的极速 ⇒ 不写，并把基线**改写成用户的新值**，之后不再抢；读不到当前值也按不动处理（此时日志打 `current mode unreadable, leaving the vendor mode alone`）。
- 交互结束（`EinkInteractionMode.end`）只在开关开着时写基线；没有记录时兜底回 Regal（否则会永久停在极速 179，比改动前更糟）。开关已关则一律不动，避免和还原抢着写。

真机回归（B651，debug 包）：

```powershell
# 开启：应记到 before/baseline，且日志显示读取策略
adb shell "logcat -d -v brief" | grep -E 'BigmeEink|MainViewModel'
pwsh -File tools/automate.ps1 -Dest eink_fast_on  -AllowStateChanges -Serial $SERIAL -AdbPath $ADB
pwsh -File tools/automate.ps1 -Dest eink_fast_off -AllowStateChanges -Serial $SERIAL -AdbPath $ADB
# 断言 1：开启后 prefs 里 BEFORE/BASELINE 是真实波形编号（本机为 180），不是 -1
# 断言 2：关闭后二者回到 -1，且出现 `refreshMode=<before> ... result=true`
# 断言 3：升级路径（开关已开但没有记忆）关闭时**不写任何波形**，日志为
#         `smart refresh off: leaving the vendor mode alone (before=-1 baseline=-1)`
# 断言 4：读不到时开启被拒绝：`smart refresh refused: cannot read the current vendor refresh mode`，
#         且 EINK_INTERACTION_FAST_MODE 保持 false
```

纯规则在 `SmartRefreshPolicyTest`（14 条）里钉死，不需要真机；真机只验反射读写通道确实工作。

### 5.2 动画窗口下发节奏（2026-11-28 重做，事故驱动）

**事故**：`DURATION_MS=350` 而 `THROTTLE_MS=300`——节流比窗口还短，第二次下发落在第一个窗口到期**之前**（真机抓到 340ms 间隔的两次 `home page prev`）。厂商那个槽是单槽语义，后一次直接覆盖前一次，整屏提交带着上一次手势的方向播出 ⇒ 画面与手指错相位。改窗口之前是 280ms（300 > 280，每轮有 20ms 空档，窗口能自然落地），所以这事故是**调参数调出来的**。

现在的规则在 `helper/AnimationWindowPolicy.kt`（纯函数，`AnimationWindowPolicyTest` 12 条钉死），三种结果必须分开表达：

| 情况 | 结果 | 为什么 |
|---|---|---|
| 距上次下发 > 窗口+余量 | **Arm**（下发） | 正常的一次操作 |
| 窗口内、同样式、间隔 ≤ 150ms | **Drop**（去重，状态不变） | 同一次回调被送两遍，不是连续操作 |
| 窗口内、其他情形 | **EnterBurst**（本次不下发 + 进冷却） | 撞窗口 = 连续动作，覆盖单槽就是事故本身 |
| 冷却中又来任何操作 | **EnterBurst**（把静默期往后推） | 等冷却自然过期再擦，一次长拖动里仍会每 (窗口+余量+冷却) 漏一次，观感照样是来回抽 |

两条容易踩反的边界，务必保留断言：

- **同方向连续翻页不是重复下发**。一路往同一个方向拖，样式一直是同一个，若拿「方向相同」当重复证据，整个拖动过程就会每 410ms 擦一次。所以去重只看 `DUPLICATE_MS=150` 这个极短窗口。
- **慢慢翻页必须每次都擦**。间隔 500ms（> 410）时 6 次要下发 6 次；突发抑制只能吃掉真正的连续动作，不能把正常用法阉掉。

时钟一律 `elapsedRealtime`，不用 `uptimeMillis`：后者不计深度睡眠，锁屏几分钟回来上一个窗口会显得「刚刚发生」，解锁后第一次正常下发会被误吞——这正是「锁屏一段时间后才发作」的那类概率性形态。

量化验收（B651，采样方法 `ws3\tools\touch-forensics.ps1 -Mode Watch`，设备侧 20Hz 读 `vendor.xrz.eink_animation_mode`）：

```
相同采样条件（10s，交替 PAGE 键，260ms 间隔）：
  修复前：非零占比 14%（200 次采样 29 条非零）
  修复后：非零占比 6%（200 次采样 11 条非零），日志形态为 arm → burst detected → arm → …
```

注意这个 6% 是**合成按键**造出来的（每轮 3 次后有停顿，冷却过期后重新下发，属正常行为）；真人手指连续拖动应当逼近「一次擦除」，那条只有单测覆盖，需要真机复现时再采一次。

### 5.3 Hub / Tray 分页：inset 抖动不许跳页（2026-11-28 修复）

**症状**：锁屏一段时间后解锁，手指按在 Hub/Tray 列表上时画面自己跑、点击落点与看到的不一致。

**机制（代码级）**：`MainActivity.onResume` 会在约 +150ms 重新下发状态栏/导航栏可见性，容器高度跟着抖一下；
Hub/Tray 的每页条数是**直接用容器高度算的**，于是 `itemsPerPage` 变 → `pages` 变 →
旧代码 `if (pages != oldPages) pagerState.currentPage = 0` ⇒ **列表自己跳回第 1 页**。
手指按着时这就是「抽搐」，同时条目整体换位，点击也就落到别的地方。

**现在的规则**：
1. 容器高度带**迟滞**：与上次接受的差小于一个条目高度（Hub 96dp / Tray 104dp）一律忽略。真旋转、真改窗口尺寸会超过这个阈值，仍然生效。
2. 页数变化时**保留正在看的那一条**：`currentPage = oldFirstItem / newPageSize` 再夹到合法范围，不再无条件归零。
3. Tray 的 `pointerInput` key 去掉 `isDpadMode`——它在 `onVerticalDrag` 第一帧就被写成 false，留在 key 里会让探测器在手势中途销毁重建、`dragSum` 丢失、`onDragEnd` 不执行（该值在探测器内只写不读，去掉无副作用）。

**回归配方**（模拟器，12 条探针通知，每页 7 条）：

```powershell
# 进 Hub → 记下第 1 页与最后一页的可见标题 → 到最后一页 → DOWN×2 进列表区 → DEL×3
# 期望：删完仍显示尾部剩余条目（如 Alpha 消息 2 / 1），不得等于第 1 页内容
```
注意 `DEL` 只在**通知区**生效（默认区是分类页签，按 Del 删不动——踩过两次）；
`DOWN×2` 才是进列表并让某条高亮。

### 5.4 反向长滑探测器：未绑定的界面绝不能启动它（2026-11-28 事故与复现法）

**事故**：B651 上「一进设置就永久卡死」。看门狗取到的栈（模拟器 debug 包，符号完整）：

```
LongSwipeCloseKt$closeOnReverseLongSwipe$1$1$1.invokeSuspend(LongSwipeClose.kt:62)
ForEachGestureKt$awaitEachGesture$2.invokeSuspend(ForEachGesture.kt:102)
```

**机制**：`2c113c0` 把 `closeDirection` 的 null 早退从 `awaitEachGesture` **外面**挪到**里面**。
`return@awaitEachGesture` 不终止 `awaitEachGesture` —— 它会对同一个活动手势**立刻重跑这个块**。
于是设置页（没有绑定反向长滑关闭）也开始跑指针循环，一旦触摸流给出「永不抬手」的幻影指针，
每轮只做一次快照读取就重新进入，主线程 92% 单核、90 秒以上不退出，输入 ANR 永不恢复。
`GestureBindings.closeDirectionOrNull` 的注释本来就写明契约：**未绑定就不得启用退出探测**。

**现在的规则**（`GestureBindings.isBoundToAnySwipe` + `LongSwipeClose`）：

- 闸门只看**偏好**（四个滑动方向有没有绑到这个功能），不看「最近滑动方向」——后者每滑一次都可能变，不能当闸门，也不能当 `pointerInput` 的 key（那会让探测器在手势中途重建、丢掉前半段位移）。
- 未绑定 ⇒ `return@pointerInput`，循环一次都不跑。
- 已绑定 ⇒ 方向每轮现读；那一刻取不到方向只是本轮不判定，循环照常走到抬手为止（**不许用 `return@awaitEachGesture` 当早退**）。

**可复现环境（以后改手势必须跑）**：

```powershell
# 模拟器：注入「永不抬手」的指针 = 幻影指针
adb -s emulator-5554 shell am start -n app.binkos.debug/...MainActivity --es dest settings
adb -s emulator-5554 shell input motionevent DOWN 412 900   # 故意不发 UP
adb -s emulator-5554 shell input motionevent UP 412 900     # 或补上，两种都要试
# 判据：主线程 utime 增量（100 ticks = 1 秒 CPU）
adb -s emulator-5554 shell "cut -d' ' -f14 /proc/<pid>/task/<pid>/stat"
# 正常：10 秒 < 50 ticks；自转：10 秒 ~900 ticks 且永不回落
# 同时看 logcat -s MainThreadWatchdog：自转时会连续报 MAIN THREAD STALLED 且时长单调递增
```

**功能回归（别把闸门修成把功能关掉）**：把「向左滑」绑成打开设置后——

| 动作 | 期望 |
|---|---|
| 进设置，在列表空白处**向右**快速长滑 | 退出设置回主页 |
| 进设置，**向左**（同向）长滑 | 仍停在设置 |
| 空白处注入 DOWN+UP | 10 秒 ticks 接近 0、看门狗不报 |

注意手势起点要选**空白区域**（如 y=1500）；打在列表行上会被当成点击而跳进子页，测不出东西。

**写 `awaitEachGesture` 块的硬规则（这次事故的真正形状）**：块里的**任何早退都必须发生在至少一次 await 之后**。
`awaitEachGesture` 的语义是"块返回后若手势未结束就继续跑这个块"，所以一个从未 await 过任何东西的块
= 没有任何挂起点的忙循环。仓库里三处 `awaitEachGesture` 对照：

| 位置 | 块首条语句 | 结论 |
|---|---|---|
| `AxisSwipeGestures.kt:109` | `awaitFirstDown(...)` | 安全 |
| `GestureHelper.kt:599` | `awaitFirstDown(...)` | 安全 |
| `LongSwipeClose.kt`（2c113c0 版） | `currentCloseDirection.value ?: return@awaitEachGesture` | **忙循环**，就是本次事故 |

新增第四处时，先确认块的第一条语句是 await；否则就把早退提到 `pointerInput` 块层级（`return@pointerInput`），
像现在的修法一样。

## 6. 构建与离线回归

```powershell
$env:JAVA_HOME = 'C:\Users\ms120\AppData\Local\Programs\jdk-17' # 实际JDK17路径
$env:ANDROID_HOME = 'C:\AndroidSDK\sdk'                       # 实际SDK
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain
if ($LASTEXITCODE -ne 0) { throw 'build/test failed' }
pwsh -NoProfile -File ./tools/tests/run-tests.ps1
if ($LASTEXITCODE -ne 0) { throw 'script tests failed' }
```

- JVM测试覆盖参数/别名/debug限制/确认闸门，fake-adb覆盖脚本结果/设备选择/锚点；不能替代真正的生命周期/渲染测试。
- 检查测试报告里的tests/failures/errors；NO-SOURCE不是测试通过。
- 如跑lint，查看报告分类：目前abortOnError=false，任务退出0也可含Error；不能宣称全项目lint已清。
- 相关改动审查diff，不git add -A夹带其它任务；不要顺便发布、改tag或升级依赖。

## 7. 已知风险与收尾
已修复：字体/长文双向滚动、ⓘ许可页跳转、小部件后台单飞/图片加载、自适应分页、通知合并原子写、托盘对称注销与手电筒真值、时钟分钟对齐、恢复校验与普通异常回滚。
仍需验证边界：相机/蓝牙权限未授权设备的开关链、旧系统API、现代PinItemRequest OEM确认流程、大字号/键盘布局、恢复中进程强杀/断电。首次自定义字体解析仍可能同步；没有Profiler量化的耗时/内存数字不能写成改善百分比。

**待办（已确认，暂不动代码）**

- **自定义翻页键的绑定界面还要调**（Merc 2026-11-28）。真机已验证：大我实体侧键实际发出 **F1 / F2**（`KEYCODE_F1=131`、`KEYCODE_F2=132`），用「上一页按键 / 下一页按键」捕获框能成功绑定并使用，learn-key 路线成立。UI 的具体形态待定，先不改代码，改之前先对齐设计。
- **release 包缺 baseline profile：暂缓，等实测数据**（Merc 2026-11-28 决定）。release 首次进入每个界面要在运行时 JIT 编译巨型 Compose 方法（真机记录过一次 `Compiler allocated 6657KB` 编译单个 28 参数 @Composable）。**但收益未证实**：模拟器给不出可信数字（`status=run-from-apk`、帧样本只有 5 帧、冷启动 0 个编译事件 vs 热态 2 个），而这台机器的可感延迟主要来自面板提交（实测整屏提交相对下发 `+0.31 ~ +0.68 秒`），JIT 不在这条路径上；ART 本身也会后台攒 profile 做 speed-profile，受影响的只有每次更新后那一小段。
  要重启这件事，先在 B651 上量：正常用一天，抓 `dumpsys gfxinfo` 的 jank 率 + `Compiler allocated` 事件数 + `dumpsys package` 编译状态，对比「刚更新后」与「用了几小时后」两组。没有这两组数，不要写成百分比收益，也不要动手加 `:baseline-profile` 模块（约 1 人日，代价含安装期 dexpreopt 变慢与 profile 过期需长期重新生成）。
- **T9 数字→字母无法在本机验证**：测试机无 T9 输入法，模拟器也没有；该路径仍需带 T9 IME 的设备。

收尾：退出编辑模式→home关sheet→恢复获准写的旧状态→记录版本/PID/测试证据→保留用户可人工验收的环境。

**默认桌面必须收尾**（`adb install -r` debug 后经常出现 role 仍在、HOME 解析落到 `android` 的半坏状态）：

- 继续用 debug：`tools/home.ps1 ensure debug`；
- 回到正式包：`tools/home.ps1 release`；
- 回到第三方桌面：`cmd package set-home-activity <pkg>/<activity>`，必要时先 `cmd role add-role-holders android.app.role.HOME <pkg>`；
- 卸载 debug 前先切到目标桌面，卸载后再校验一次；
- 只认 `resolve-activity` 解析到目标且 `isDefault=true`；`role get-role-holders` 单独显示目标包不算正常。
- 自动化测试结束的汇报必须明确写出当前默认 launcher 是否是 debug 包（给出 `package=... isDefault=... roleHolders=...`）；不要只写“已校验”。

```powershell
# 安装前记录的原桌面；按需选择下面一种恢复
pwsh -NoProfile -File ./tools/home.ps1 ensure debug -Serial $SERIAL -AdbPath $ADB
pwsh -NoProfile -File ./tools/home.ps1 release -Serial $SERIAL -AdbPath $ADB
# 第三方桌面示例（把 pkg/activity 换成实际值）：
# & $ADB -s $SERIAL shell cmd role add-role-holders android.app.role.HOME com.example.launcher
# & $ADB -s $SERIAL shell cmd package set-home-activity com.example.launcher/.MainActivity
# 最后必须重新 resolve + role 校验
```

```powershell
pwsh -NoProfile -File ./tools/automate.ps1 -Dest editmode_off -Serial $SERIAL -AdbPath $ADB
pwsh -NoProfile -File ./tools/automate.ps1 -Dest home -Serial $SERIAL -AdbPath $ADB
pwsh -NoProfile -File ./tools/home.ps1 ensure debug -Serial $SERIAL -AdbPath $ADB
git status --short
```

本项目当前发布准备：版本 **0.3.0 / versionCode 13**（以 `app/build.gradle.kts` 为准，别抄这一行）；开发/测试完提交 push，Release/tag/资产发布仍需用户明确确认。
