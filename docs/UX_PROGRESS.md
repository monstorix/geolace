# Geolace UX 推进记录

本文记录 2026-12-31 这一轮针对编辑器工具栏、底栏沉浸和全局界面/文案/UX 的连续改造，供后续在其他 IDE 或新会话中继续推进时参考。实现细节、约束和未完成项以本文与 `PARITY.md` 为准。

本轮起点：`a7baf99`（`main`，2026-12-31）；第一梯队完成后提交为 `dfc9462`（2026-12-31），第二梯队第 6 项提交为 `75bb21d`（2026-12-31）。技术栈为 Kotlin 2.1.20、Jetpack Compose（BOM 2024.12.01）、Material 3、minSdk 24 / targetSdk 36。

## 设计方向

- 设计人格定位为“安静、精确的绘图台”，落在 Casual + Reserved 区间：界面基底保持纸感中性色，让作品颜色成为画面主角。
- 青色（`primary` 系）是唯一功能性强调色，负责选中、打开、确认；琥珀色（`secondary` 系）只保留为辅助点缀或历史资产，不再承担通用选中态。
- 内容卡片使用平面表面色差，不用阴影堆叠；阴影仅用于底栏、侧板、下拉浮层等真正浮在画布之上的层。
- 所有主要操作保持 44–48dp 触控区，图标操作必须有文字标签或明确无障碍描述。
- **核心前提**：本软件旨在复活 Geomme / Dotgrid 以点阵手势绘画为核心的精髓操作和创意体验。已经开发出来的绘制流程默认保留，不因纯视觉迭代随意改动手势语义；只有在能明确改善绘制体验或修复可用性问题时才调整，并同步更新教程、测试和本记录。需要保护的核心流程包括：点选点阵构造图形与笔画、拖拽弧/弓形、点起点闭合与“完成/清除”、双指平移缩放、长按选择与拖拽/顶点编辑、Transform copy 变换副本、撤销重做。
- 本软件尚未公开发布，只是预备性开源，不存在需要保留的存量用户习惯（Geomme 作为老软件已没有太多存量用户）。UI 外壳、工具命名、文案、布局和视觉层级不受“习惯”约束，可按清晰度与体验目标直接优化，测试、教程和文档同步演进。仍需遵守的是技术约束：`.gmm` 兼容、数据安全、手势几何正确性和真机可验证性。
- 三层冲突裁决顺序：**核心绘制流程与创意玩法 > 明确的 UI/UX 收益 > 既有界面/文案习惯**。当 UI 优化与绘制流程冲突时，优先保住绘制流程，再寻找不改手势语义的界面方案。

## 推进时间线

| 提交 | 内容 |
|---|---|
| `6221d0f` | 编辑器底栏从“工具/参数混排单行”重构为“底部固定工具轨 + 上下文选项区 + 内联检查器托盘” |
| `5c39a7d` | 修复底栏底部与手势导航栏不沉浸问题，并让系统栏图标明暗跟随应用内主题 |
| `2a954ed` | P0：相机模式、可见标签、设置视觉与分组、回收站、示例错误态、首页日期、空白绘图丢弃、导出分组、调色板触控区、文案清理 |
| `a7baf99` | P1：设计令牌与平面卡片、首页信息架构重排、调色板色系快选、教程分组与暂停控制、关于/隐私/许可优化 |
| `dfc9462` | UX 第一梯队：调色板深度重排/带色值语义与焦点隔离、术语统一、保存反馈与 180ms 过渡、空白缩略图/欢迎页/圆角收尾 |

## 1. 编辑器底栏重构（`6221d0f`）

原问题：模式、参数、面板管理混在同一行；展开面板把工具行向上推离拇指区；主操作仅 28–36dp 且缺少文字。

当前结构自下而上（`ui/EditorScreen.kt`）：

1. **工具轨**：Draw / Ink / Fill / Pick / Erase 顺序、名称、切换语义不变；图标 + 文字标签；按钮高 52dp、宽度均分；选中态 `primary`。工具组最大宽度 360dp，按单手设置左/中/右对齐；偏右时收起按钮同步镜像。
2. **选项区**：仅显示当前工具所需参数。Ink 先显示“直线 / 圆弧 / 曲线”三段式选择器，再显示选项 chip；Draw 只显示对应选项。chip 高 44dp，`FlowRow` 自动换行；横滑条 `widthIn(max = 360.dp)` 保证内容不拉伸。
3. **内联面板**：线宽、端点/连接、Transform copy 面板放在独立的 `InspectorTray`（`surfaceContainer`、最大高度 340dp、可滚动），位于选项区之上，不再挤压工具轨。
4. **上下文操作栏**：存在未完成点、选区或剪贴板时，选项区替换为操作栏。未完成状态显示带文字的“完成 / 清除顶点”；选区变换与对象操作在窄屏分两行，宽度达到 460dp 时并回一行。

关键约束：

- 工具切换、厚度面板、端点/连接面板和 Transform copy 面板的所有测试语义（`tool_*`、`thickness_chip_value`、`ink_style_chip`、`generator_chip`、`generator_done`、`action_*` 等）必须保留。
- 线宽 chip 现在显示“线宽 15 / Width 15”，与面板标题文字相同，因此测试关闭面板要检查面板专属控件是否存在，或使用 `cd_width_chip`。
- 选中态的碳色/蓝色必须保持只有主色系；设置页滑杆与编辑器共用 `geolaceSliderColors()`（位于 `ui/Theme.kt`）。

## 2. 底栏沉浸与系统栏对比度（`5c39a7d`）

根因：编辑页 `Scaffold` 默认会按底部系统栏裁切内容区，而 `EditorControls` 内部又调用了一次 `navigationBarsPadding()`，形成双重 inset，底栏表面在导航栏上方结束，透明导航栏露出应用纸白背景和阴影。

修复：

- `EditorContent` 的 `Scaffold` 设置 `contentWindowInsets = WindowInsets(0, 0, 0, 0)`，内容延伸到屏幕底部；`navigationBarsPadding()` 只在底栏内部保留一次。底栏 `Surface` 连续铺到屏幕最底部，手势导航 Pill 浮在底栏表面上。
- `ui/Theme.kt` 在 `GeolaceTheme` 中用 `SideEffect` 与 `WindowCompat.getInsetsController` 设置 `isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars = !dark`，因此“系统浅色 + 应用深色”时导航栏图标也会正确变白。
- 编辑页其他悬浮控件（隐藏工具栏后的恢复按钮、相机模式退出与拍照按钮）都继续使用 `navigationBarsPadding()` / `statusBarsPadding()`。

相关页面最初在 `SampleScreen` 画布与导航栏之间存在色差接缝；已在第二梯队第 7 项收口：示例画布通过 `contentWindowInsets=0` 延伸到导航栏下，`Theme.kt` 新增可叠加的系统栏外观覆盖控制器（`SystemBarAppearanceController` / `SystemBarIconAppearance`），示例导航栏与编辑器隐藏工具栏/相机模式按 `Color(bgColor).luminance()` 切换图标明暗，离开页面恢复主题默认值。

## 3. P0 清单（`2a954ed`）

- 相机/隐藏界面模式：进入后顶栏与工具轨隐藏，只保留左上退出按钮和右下拍照按钮；系统返回、退出按钮、画布点击退出语义一致。截图说明与教程文案改为“隐藏界面截图”语义。
- 编辑器标签：未完成状态可见“完成 / 清除顶点”；线宽 chip 带“线宽”；Style 改为“端点/连接”；补充 `cd_width_chip`、`cd_exit_camera_mode` 等字符串。
- 单手工具栏三档真实生效并修正设置文案。
- 导出菜单分组为“保存与导出 / 分享”；打开调色板时禁用撤销、重做、标题编辑；导出会先关闭调色板，避免浮层叠加。
- 设置页：分段按钮选中态改用 `primaryContainer`；滑杆统一主色；合并单手工具栏与工具栏显示为“编辑器”卡片；修正“在画布底部显示工具栏”。
- 回收站：`DrawingMeta` 新增向后兼容的 `archivedAt`；卡片显示相对删除时间并按其排序；清空回收站提示“回收站已清空”，永久删除提示“已永久删除”；顶栏清空操作移入“回收站选项”菜单；空状态中性化并加“返回绘图”；卡片点击不再报错，改为显式恢复按钮 + 更多删除。
- 首页与导入：日期改为本地化相对时间（刚刚 / 今天 HH:mm / 昨天 HH:mm / 更早日期）；无效 `.gmm` 导入有独立错误提示；未编辑、未缩放平移的未命名绘图返回时自动丢弃；卡片更多按钮描述带标题。
- 示例页：加载改为显式 loading / failed / loaded 状态，失败提供重试；加载背景使用主题背景。
- 调色板触控区：关闭按钮 48dp、最近使用与明暗色阶色块 44dp、自选颜色折叠行至少 48dp。
- 欢迎页：主按钮“开始绘图”直接创建并进入新绘图，不再先落到空首页（提前完成的 P1 项）。

## 4. P1 清单（`a7baf99`）

### 4.1 设计令牌与卡片统一

`ui/Theme.kt` 新增：

- `GeolaceCardShape = RoundedCornerShape(20.dp)`
- `GeolaceControlShape = RoundedCornerShape(12.dp)`
- `GeolaceMediaShape = RoundedCornerShape(16.dp)`
- `geolaceSliderColors()`：主色滑块，轨道使用主色透明度，去掉默认琥珀色。
- `geolaceSegmentColors()`：分段按钮选中态使用 `primaryContainer` / `onPrimaryContainer`，未选中透明 + 细边框。

首页、回收站、教程、关于、许可、设置卡片统一 20dp 圆角并改为平面 `Card`；缩略图/媒体区使用 16dp 圆角；首页数量徽章、关于版本标签、空首页导入按钮改为中性色。

### 4.2 首页信息架构

`ui/HomeScreen.kt`：

- 顶栏只保留“主页更多（`cd_home_options`）+ 设置”；导入绘图和打开回收站进入更多菜单。
- 新增 `LearnStrip`：正文中两个带文字入口“教程 / 示例”，空首页与已有绘图列表都显示；语义节点 `cd_tutorials`、`cd_sample_drawing` 保留。
- 空首页可垂直滚动，并为右下角 FAB 预留 88dp 底部空间，修复紧凑屏幕下 LearnStrip 与 FAB 重叠导致点击失效的问题。
- 品牌标题使用 `titleLarge`，页面只保留“你的绘图”一个主标题。

测试影响：`MainActivitySmokeTest` 通过 `cd_home_options` 打开菜单再点 `cd_trash`；`EditorGestureTest` 用 `cd_home_options` 判断回到首页。

### 4.3 调色板增量优化

`ui/EditorScreen.kt` 的 `PaletteSheet`：

- 新增横向色系圆点色带（13 个色系，选中项带勾选与描边），可直接切换色系并同步 `PalettePrefs.hue`；石墨色系自动切回明暗色阶。
- 移除解释性长句 `palette_final_colors_hint`，改为“色系 + 色调”结构；中文“配色族/配色”统一为“色系”。
- 保留原有的配色族 / 配色方案下拉、明暗色阶网格、近期颜色、字符色值语义与自选颜色，以兼容既有测试与外部习惯。

基线时的缺口（已由下方 4.3.1 落地）：折叠自选颜色后侧板下方仍大面积留白；色系下拉与色带功能重叠；104 色仍按族展示；当前色未在顶栏/工具轨常驻显示；色系圆点直径 40dp 仍小于 44dp 建议值。

### 4.3.1 第一梯队第 1、2 项落地（2026-12-31，`dfc9462`）

- 去掉重复的“配色族”下拉，只保留配色方案下拉；色系切换使用 44dp 触控、32dp 视觉的圆点，并带选中描边与读屏选中态。
- 侧板标题行显示当前色圆点与十六进制值；顶栏调色板入口（绘制/笔画/填充/取色/擦除等无上下文操作时）常驻 10dp 当前色圆点与 `onSurface` 外环。
- 当前色即使不在默认方案或中性色里也会注入显示（追加或替换首格），确保网格里永远能看到当前选中色块。
- 自选颜色收起后侧板采用内容包裹高度，不再留下固定全高死区；打开色板时背景用 `clearAndSetSemantics {}` 隔离读屏与点击，侧板关闭按钮获得初始焦点，关闭后焦点回到顶栏触发按钮。
- 色块读屏描述统一为“色系 · 明暗 N · #HEX”（最近使用与明暗色阶同样带语义），并保留 `contentDescription` 中的完整十六进制串供既有测试使用；选中时额外附加 `selected` 与“已选中”状态描述。

### 4.4 教程信息架构与播放控制（2026-12-31 完成）

`ui/TutorialsScreen.kt`、`ui/TutorialVideo.kt`：

- 顶部以推荐卡片展示首条主视频（`tutorial_featured` 标签），其余教程按 `Drawing basics` / `Ink and style` / `Editing and capture` 分组并默认折叠；组头显示短片数量、旋转箭头与展开/收起状态语义，展开动画 180ms。
- 标题行不再重复播放徽章；无视频的“调整图形层级”使用 `tutorial_depth.xml` 静态矢量图示与无障碍描述，不再显示伪播放按钮。
- `TutorialVideoView` 每 250ms 发布媒体进度；视频底部显示当前时间/总时长、可拖动进度条（拖动时暂停跟随，松手 seek 到目标位置），进度条带 `tutorial_progress_desc` 与时间状态语义；暂停图标位于右上角，整块视频仍可点击切换播放/暂停。
- 视频继续使用 `TextureView` 以适配裁剪，媒体区域统一使用 `GeolaceMediaShape`；保留静音循环、懒加载与宿主页面生命周期暂停/恢复。
- 新增 `MainActivitySmokeTest.tutorialsFeatureMainVideoAndCollapsibleGroups` 覆盖推荐卡片、分组默认折叠/展开收起与无视频静态图示；真机复核主视频时长/进度、暂停后时间、拖动 seek 与分组展开。

### 4.5 关于、隐私、许可

- 关于页删去与欢迎页、README 重复的功能清单，保留品牌、版本、简洁定位、许可/隐私入口与致谢；法律链接行高提升到约 52dp，图标底块改为主色。
- 隐私页增加 `privacy_updated`“最后更新：2026年12月”，外层分组间距 24dp，标题正文间距 4dp；隐私政策标题统一为句首大写。
- 开源许可卡片增加尾部箭头，明确可点击查看全文。

## 测试与验证

- 单元/JVM 与 Robolectric/Compose：**96 项**通过（2026-12-31 第三梯队第 12 项改动后的 `./gradlew :app:testDebugUnitTest`）。
  - 新增：`pristineUntitledDrawingIsDiscardedOnBack` 烟雾测试；`DrawingRepositoryTest` 对 `archivedAt` 的断言；欢迎页直达编辑器、回收站显式恢复、相机模式隐藏顶栏等断言。
  - 第二梯队第 6 项新增：`tutorialsFeatureMainVideoAndCollapsibleGroups`（推荐教程、分组折叠/展开、无视频静态图示）。
  - 第二梯队第 7 项新增：`sampleCanBeCopiedToEditableDrawing`（示例复制为可编辑绘图并回到首页看到副本）与 `SystemBarAppearanceTest`（系统栏外观覆盖的叠加、过期 token 忽略与恢复）。
  - 第三梯队第 11 项新增：`ThemeContrastTest`（品牌亮/暗方案的正文、按钮、容器与轮廓对比度，以及 `CanvasContrast.adaptiveColor` 叠加态非文本对比度）与 `MainActivitySmokeTest.primaryActionsExposeOneLabelAndSelectedToolsReportState`（首页入口与编辑器工具的唯一语义标签、工具选中状态），并扩展调色板 smoke test 对方案描述与自定义颜色折叠状态语义的断言。
  - 第三梯队第 12 项新增：`UiRegressionTest`（3 项配置化 Compose UI 回归：320dp 亮色、360dp 暗色+2.0× 字体、横屏相机模式；覆盖首页入口、编辑器工具、底栏展开的 Transform copy、调色板可达与横向不越界）。
- 设备手势测试：**15 项**于 2026-12-31 21:03 在第一梯队改动后的构建上全部通过（54 秒，`app/src/androidTest/.../EditorGestureTest.kt`，`22127RK46C`，Android 17，1440×3200）；第二梯队第 6 项改动后再次运行仍为 **15/15** 通过；第 7 项改动后再次运行仍为 **15/15** 通过（53 秒）。
- 第三梯队第 10 项改动后再次运行仍为 **15/15** 通过（2026-12-31，`./gradlew :app:connectedDebugAndroidTest`）。
- 第三梯队第 11 项改动后再次运行仍为 **15/15** 通过（2026-12-31，设备 `6a6b6915`，22127RK46C/Android 17）。
- 第 12 项仅新增 JVM/Robolectric 回归测试、未改动应用代码，设备结果沿用第 11 项最近一次 **15/15**。
- 2026-12-31 第二轮全界面走查后，设备手势测试更新为 **18 项**并全部通过（新增 Generator 面板自动收起、调色板隐藏底栏、剪贴板一次性粘贴三项回归）。
- 构建：`:app:assembleDebug` 与 `:app:assembleRelease` 均成功；调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。
- 真机/模拟截图检查覆盖：空首页、已有绘图首页、编辑器亮/暗主题底栏、Ink 底栏与重命名 chip、未完成操作按钮、隐藏界面模式、设置页亮色、调色板、分组教程、回收站等；第一梯队后已复核欢迎页中性图标、保存成功浮层、调色板当前色圆点与侧栏新布局；第二梯队第 6 项已复核推荐主视频、分组折叠/展开、静态层级图示与视频进度/暂停/拖动 seek。

环境注意：

- 构建需要 JDK 17。
- 在受限沙箱中 Gradle 的 `connectedDebugAndroidTest` 可能因 UTP 临时证书文件写入被拦截而失败；可改用同一测试 APK 直接执行：
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb shell am instrument -w io.github.monstorix.geolace.test/androidx.test.runner.AndroidJUnitRunner
  ```
- 修改字符串资源后，设备测试 APK 需要随应用资源重新构建；测试代码中引用的字符串通过运行时资源解析。

## 当前覆盖度与后续待办（第二轮结束时口径）

按此前审计报告的六个大分块估算（按用户可见影响加权，非代码行数）；第三轮走查发现并修复的实现缺陷见下文，覆盖度结论不变，但真机复测待设备可用后补齐。

| 分块 | 覆盖度 | 主要剩余 |
|---|---:|---|
| 视觉系统 | ~96% | 真机手动对比度走查、截图资产留档 |
| 首页与导航 | ~98% | 批量操作 |
| 编辑器/调色板/导出 | ~98% | 真机完整 TalkBack 走查 |
| 其余页面 | ~94% | 隐私联系方式、第 8 项文案收口 |
| 文案与术语 | ~94% | 示范性正文长句、隐私/欢迎页法务文案 |
| 无障碍/响应式/健壮性 | ~92% | 真机手动 TalkBack 全流程、动画缩放走查 |

### 第二轮覆盖度复盘（2026-12-31，进入第三梯队前）

- 第一梯队完成并真机复核后，调色板、术语、保存反馈、空缩略图与圆角问题已从“待办”转为已验证项，使视觉系统、编辑器/调色板、文案与术语各提升约 2–4 个百分点。
- 第二梯队第 6 项（教程主视频、折叠章节、进度拖动、静态图示）与第 7 项（示例复制为可编辑、全屏画布、系统栏亮暗自适应）补齐了“其余页面”的主要结构和对比度缺口；第 8 项隐私联系方式仍待产品提供真实信息，因此其余页面/文案未记满。
- 无障碍/响应式/健壮性仅因调色板焦点闭环、语义改进与系统栏对比度小幅提升；大字体、横屏、平板、RTL、完整 TalkBack、缩略图缓存与截图回归仍集中在第三梯队，是当前最低分块，故按既定顺序从第 9 项开始。

### 剩余工作优先级（重新排序）

排序原则：不再按覆盖率从低到高机械推进，而是按“使用频率 × 用户阻塞感 × 改动成本 × 对其他事项的依赖”排序。第 6 分块覆盖率最低，但其中跨端/无障碍体系工程量大，先抽出低成本高收益项提前做；术语与命名改动不再受“用户习惯”约束，作为低成本、高确定性的优化提前到第一梯队，与调色板、工具域一起定稿。涉及编辑器交互的条目须先确认不改变核心绘制流程，或在条目内单独列出流程调整及其收益。

**第一梯队：下一轮立即做（编辑器、命名与最高频路径）**

| 顺序 | 工作项 | 来源分块 | 理由 | 规模 | 验收要点 |
|---:|---|---|---|---|---|
| 1 | 调色板深度重排 + 当前色常驻反馈 | 3 编辑器/调色板；6 触控 | 绘制时最高频的辅助面板，当前仍留白大、色系下拉与色带重复、当前色不在工具栏常驻 | M | 去掉重复色系入口；收起自选颜色后侧板无大片死区；当前色在色块网格中有明确选中态且在顶栏调色板入口有颜色点；色系圆点 ≥44dp；调色板术语按第 3 项同步 |
| 2 | 调色板/通用无障碍语义与侧板焦点 | 6 无障碍 | 与第 1 项同一批文件，顺手完成成本最低；色块只读十六进制对读屏用户不可用 | S–M | 色块朗读“色系 + 明暗 + 已选中”；调色板打开时背景不可聚焦、关闭后焦点回到触发按钮；保留十六进制色值作为测试语义或提供兼容描述 |
| 3 | 工具命名与术语清理（不受习惯约束） | 5 文案；3 编辑器 | 预备开源阶段是改名的低成本窗口；Draw/Ink、Fill/Filled、Generator 等术语当前直接造成理解成本 | S–M | 默认执行而非可选：英文 Draw/Ink 改为 Shapes/Strokes（中文 绘制→图形、笔画保留）；样式 Filled/Outline 评估改为 Solid/Outline 以区别于 Fill 工具；Generator → Transform copy / 变换副本；统一 Tones/Shades/Tonal scale 与 lattice/dot grid；同步教程、测试、README 与字符串 |
| 4 | 编辑器反馈与过渡动效 | 3 编辑器 | 自动保存完全静默；面板和上下文栏瞬移，影响“是否保存成功”和操作连续感 | S–M | 保存成功出现短暂轻量提示，失败有可操作提示；面板展开/收起、选项与上下文栏切换使用 150–200ms 过渡且不移动工具轨；尊重减少动效设置 |
| 5 | 编辑页/首页低成本收尾 | 1 视觉；2 首页；4 页面 | 空白缩略图暗色下刺眼；欢迎页残留琥珀底块；都是小改动但观感明显 | S | 空白绘图显示点阵或“空白”占位；欢迎页功能图标底块统一主色/中性色；编辑器剩余 14/16 局部圆角对齐令牌或明确为例外 |

第一梯队执行记录（2026-12-31，提交 `dfc9462`）：

1. **第 1、2 项完成后**：`MainActivitySmokeTest` 覆盖当前色注入、关闭后焦点回触发器、色块包含十六进制兼容语义；`EditorGestureTest` 更新依赖色值语义的断言。
2. **第 3 项术语**：英文 Shapes/Strokes、Solid/Outline、Transform copy、Shades/Tonal scale、dot grid；中文 图形/笔画、实心/线框、变换副本、明暗色阶、点阵；教程、README、字符串同步，`palette_family_label` 保持不存在断言。
3. **第 4 项反馈与动效**：保存成功显示 1.5s 轻提示，失败显示错误条并可重试（`EditorController.saveEvent` 发布成功/失败代次）；内联面板与选项/上下文栏使用 180ms 展开/收起 + `SizeTransform`，工具轨固定不动；动画遵循系统动画缩放设置。
4. **第 5 项收尾**：空白绘图首页缩略图显示中性点阵 + “空白 / Blank”占位；欢迎页功能图标底块改中性表面色；编辑器及全 UI 的 10/12/14/18/22dp 圆角统一改用 `GeolaceControlShape=12dp`、`GeolaceMediaShape=16dp`、`GeolaceCardShape=20dp` 或 `MaterialTheme.shapes.medium`，仅 pill 50dp 与底部/侧栏 sheet 24dp 保留为例外。
5. **验证更新**：2026-12-31 真机恢复后重跑 15 项 `EditorGestureTest`，全部通过（54 秒，Android 17 / 22127RK46C）；手工复核保存成功浮层、调色板当前色圆点/侧栏布局与欢迎页中性图标。空白缩略图占位与保存失败条保留自动/代码级验证，全主题与单手模式矩阵仍待后续走查。

**第二梯队：随后做（学习路径与跨页面一致性）**

| 顺序 | 工作项 | 来源分块 | 理由 | 规模 | 验收要点 / 依赖 |
|---:|---|---|---|---|---|
| 6 | 教程信息架构收口 | 4 其余页面；5 文案 | 教程页仍然很长；分组和命名已在第一梯队完成，下一步减少滚动成本 | M–L | 顶部主视频 + 可折叠/紧凑章节；视频显示时长与进度，可拖动；无视频项有静态图示；依赖第 3 项术语定稿与第 4 项动效规范 |
| 7 | 示例页收口 + 画布系统栏对比度 | 4 页面；6 健壮性 | 只读示例无法继续创作；画布延伸到导航栏后若背景偏亮/偏暗，系统栏图标会不可见 | M | 示例支持“复制为可编辑绘图”；示例/隐藏工具栏画布可全屏延伸，并按画布亮度自适应状态栏/导航栏图标或加局部遮罩；在亮/暗画布下截图验证 |
| 8 | 关于/隐私/欢迎页文案与法务完整度 | 4 页面；5 文案 | 影响首次印象与上架合规，但不阻塞绘制 | S | 隐私政策补充联系渠道与更新说明（需产品提供真实联系方式）；关于/欢迎页去掉重复表述；教程说明压缩为动作句；首次使用提示与新手引导可按新命名重新组织，无需兼容旧称呼 |

第二梯队执行记录（2026-12-31）：

1. **第 6 项教程信息架构**（提交 `75bb21d`）：顶部推荐主视频 + 默认折叠的章节组 + 可折叠动画；播放器补时长/进度/可拖动 seek/时间语义；无视频“调整图形层级”改为静态矢量图示；新增 `tutorialsFeatureMainVideoAndCollapsibleGroups` 测试，83 项单测通过、真机验证通过。
2. **第 7 项示例页收口 + 画布系统栏对比度**：示例页顶栏新增“复制为可编辑”（`sample_copy_editable`，经 `DrawingRepository.create` 生成“湖畔习作 副本”等本地化标题并进入编辑器）；示例 `Scaffold` 使用零内容 inset 让画布延伸到导航栏下；`Theme.kt` 提供可叠加的 `SystemBarIconAppearance` 覆盖，示例按画布亮度设置导航栏图标，编辑器在相机模式（状态栏+导航栏）与隐藏工具栏（导航栏）按 `bgColor` 亮度覆盖系统栏图标，顶栏/底栏可见时保持应用主题默认；新增 85 项单测覆盖（含 `sampleCanBeCopiedToEditableDrawing`、`SystemBarAppearanceTest`）；15 项设备测试再次全部通过；真机截图复核浅色/深色画布下示例、隐藏工具栏与相机模式的系统栏图标对比度，全部正常。

**第三梯队：P2 工程化与规模化（核心路径稳定后）**

| 顺序 | 工作项 | 来源分块 | 理由 | 规模 | 验收要点 |
|---:|---|---|---|---|---|
| 9 | 大字体、横屏、平板与 RTL 适配 | 6 响应式；1；2 | 工程量大、涉及全局布局；核心页面稳定后再统一做 | M–L | 字体 1.3× / 2.0× 下工具轨、chip、分段按钮不截断；首页/设置/关于内容限宽或双栏；横屏编辑器底栏不溢出；RTL 下对齐与图标方向正确 |
| 10 | 首页图库可扩展性 | 2 首页；6 性能 | 当前图库规模小；搜索/排序/缓存属于规模问题 | M | 缩略图解码缓存与占位；绘图数量大时不重复读取完整文件；增加搜索/排序或最近使用分组 |
| 11 | 完整 TalkBack、对比度与动效偏好走查 | 6 无障碍 | 应在所有页面结构定型后统一验收，避免反复 | S–M | 完整读屏流程覆盖首页、编辑器、调色板、回收站、教程、设置；所有触控目标 ≥44dp；对比度与焦点可见性通过检查 |
| 12 | 视觉/行为回归资产 | 6 测试 | 防止后续布局再次退回“靠肉眼调” | M | 至少覆盖 320dp/360dp、亮暗主题、大字体、相机模式、调色板打开与底栏展开的截图或 Compose UI 回归测试；同步更新 DEVELOPMENT / PARITY 测试数量 |

第三梯队执行记录（2026-12-31）：

1. **第 9 项大字体、横屏、平板与 RTL 适配**：新增 `ui/Responsive.kt`（`ReadingMaxWidth=640.dp`、`GalleryMaxWidth=720.dp`、`LARGE_TEXT_THRESHOLD=1.3f`、`isLargeText()`、`CenteredContentFrame`、`Modifier.mirrorInRtl()`）。首页、设置、关于、隐私/许可、教程、回收站、示例打开内容限宽/居中；`CenteredContentFrame` 修正为 `widthIn(max).fillMaxWidth()` 顺序后横屏真正生效。设置分段控件在大字体下改为可换行 FilterChip，首页 LearnStrip 在大字体下纵向堆叠；编辑器工具轨标签、选项 chip、线宽/线型/Transform copy 面板与调色板 header 均支持大字体换行不截断；返回/前进/撤销/重做等方向图标在 RTL 下镜像。编辑器底栏与选项区在横屏不溢出，Palette 侧栏在横屏仍为右侧可滚动面板。
2. **第 9 项真机验证**：设备 `6a6b6915`（Android 17 / 22127RK46C）上以 `font_scale=2.0` 验证首页、设置、编辑器与调色板（`analysis/frames/r9_home_font2.png`、`r9_settings_font2.png`、`r9_editor_font2.png`、`r9_palette_font2.png`、修复后的 `r9_palette_font2_fixed.png`）；以 `user_rotation=1` + `accelerometer_rotation=0` 验证首页、设置、编辑器与调色板横屏（`r9_home_landscape2.png`、`r9_settings_landscape2.png`、`r9_editor_landscape.png`、`r9_palette_landscape.png`）；通过 per-app locale `ar-EG` 验证 RTL（`r9_home_rtl3.png`、`r9_settings_rtl3.png`、`r9_editor_rtl3.png`）。验证后已恢复 `font_scale=1.0`、`user_rotation=0`、清空 app locale，并删除 `debug_layout_rtl` / 关闭 `debug.force_rtl`。
3. **验证记录**：85 项单元/Robolectric 通过，15 项设备手势测试通过，`assembleRelease` 成功；大字体/横屏/RTL 使用真机截图与语义树复核（宽限 640dp/720dp、无省略号截断、方向图标镜像、触摸目标仍 ≥44dp）。完整 TalkBack、缩略图缓存与自动截图回归仍留待第 10–12 项。
4. **第 10 项首页图库可扩展性**（2026-12-31）：`DrawingRepository` 新增线程安全的有界 LRU `thumbnail(id)` 缓存（24 项），`save`/`delete`/`emptyTrash` 主动失效；首页与回收站缩略图改走缓存并按 `meta.editedAt` 触发刷新，加载中显示中性点阵占位，空白绘图继续显示“空白”占位；首页新增搜索与排序（最近编辑/名称）纯逻辑与 UI，大字体下搜索与排序纵向堆叠，查询时显示匹配/总数徽章，无匹配显示空状态与清除搜索入口；新增自绘 `ic_search`/`ic_sort`、EN/ZH 文案及中英文键同步。新增 `HomeScreenLogicTest`（2 项）、`DrawingRepositoryTest` 缓存复用/保存失效/删除与清空回收站失效测试；`MainActivitySmokeTest.homeSearchFiltersClearsAndSortMenuOpens` 覆盖搜索、清空与排序菜单。90 项单元/Robolectric 通过、15 项设备测试再次通过、`assembleRelease` 成功；真机截图复核搜索无结果态、清除搜索、排序菜单与按名称排序（`analysis/frames/item10_home_list.png`、`item10_search_after_space.png`、`item10_sort_menu.png`、`item10_sorted_name.png`）。
5. **第 11 项完整 TalkBack、对比度与动效偏好**（2026-12-31）：统一并去除重复语义标签（编辑器 `ToolButton`/`ThicknessStepButton` 父节点单一标签、`HomeScreen.LearnButton` 父节点单一入口描述、`ActionLabelButton` 使用可见文本语义、工具节点暴露 Selected 状态）；调色板方案 selector 朗读“配色方案：当前方案”，自定义颜色折叠行朗读十六进制色值与展开/折叠状态，`clearAndSetSemantics` 隐藏重复子文本；保留色块“色系 + 明暗 + 十六进制 + 选中”完整描述。对比度审计：品牌亮/暗主题正文、按钮、容器对比度均在 4.5:1 以上、outline 边界 ≥4:1，新增 `ThemeContrastTest` 守护；`CanvasContrast.adaptiveColor` 叠加态非文本对比度 ≥3:1 有测试覆盖。动效审计：现有面板/上下文切换/Tutorials 折叠均为有限时长 tween（120–180ms），无循环动画，`AnimatedVisibility`/`AnimatedContent` 遵循系统 animator duration scale，保存提示 1.5s 属阅读停留；关键自定义按钮触控高度/宽度保持 ≥44dp（工具按钮 52dp、隐藏按钮 48dp、色系圆点与色块 44dp、动作/线宽按钮 44dp 等）。验证：93 项单元/Robolectric 通过，15 项设备测试通过；真机复核 `animator_duration_scale=0` 下打开/关闭调色板与内部面板正常，`uiautomator` 审计首页/编辑器/调色板可点击目标均 ≥44dp；完整 TalkBack 手动逐页流程仍待人工走查。
6. **第 12 项视觉/行为回归资产**（2026-12-31）：新增 `UiRegressionTest`（3 项 Robolectric/Compose UI 回归，分别配置 `w320dp-h640dp-xhdpi` 亮色、`w360dp-h640dp-night-xhdpi` + `fontScale=2.0`、`w640dp-h360dp-land-xhdpi`）：320dp 下验证首页教程/示例入口、编辑器五个工具、底栏展开 Transform copy 与调色板可达且横向不越界；360dp 暗色 2.0× 字体下验证首页滚动、编辑器工具、侧栏调色板与生成器可达；横屏验证相机模式入口/退出按钮与调色板可达。单元/Robolectric 总数 **96 项**全部通过；应用代码未改，15 项设备测试沿用最近一次通过记录。

### 第二轮全界面走查（refactoring-ui，2026-12-31）

用户反馈 Generator 面板在连续作画后会重新弹出遮挡操作区，要求按 `refactoring-ui` 再走查所有界面。修复与优化：

- **变换副本面板**：紧凑化为两列滑杆布局（同一行显示旋转/缩放，下一行显示水平/垂直偏移，大字体下降级为纵向），不再显示重复标题与冗长提示；开始绘制、进入选区或切换工具时自动收起，上下文结束后不再弹回；重置/完成仍在面板顶部一行可点。
- **剪贴板**：复制/剪切后不再用剪贴板状态替换整个选项区；在选区操作栏保留粘贴入口，取消选择后在工具选项区显示紧凑粘贴 chip；执行粘贴后清空剪贴板，粘贴入口随之消失；剪切/置底/移除点等低频操作收入“更多”。
- **调色板**：右侧面板打开时隐藏底部工具栏，避免面板下方残留半截工具栏。
- **选择操作**：删除按钮改为透明/错误色（destructive）弱化，与复制/更多拉开层级；变换操作仍与对象操作分开。
- **其他界面**：复核首页/溢出菜单、回收站空态、设置、关于、开源许可、隐私政策；信息层级与间距保持一致，无新增阻断项。
- **首页搜索与排序**：搜索框与排序选择器都改为无边框 tonal 填充样式（`surfaceContainerLow`，搜索框聚焦时 `surfaceContainerHigh`），与绘图卡片、教程/示例按钮统一视觉语言；两者同为 56dp 高、圆角 `GeolaceControlShape`、20dp 图标与 `bodyLarge` 字形，搜索框改用占位文案避免浮动 label 额外顶边距；普通字号顶边/底边/高度实测完全一致，大字号下各自占满整行。
- **自动保存提示（2026-01-02 二次调整）**：最初尝试“停止编辑 1.4s 后显示 1.1s、6s 冷却”的轻量 pill，但间歇作画时仍约每 8 秒弹出一次“绘图已保存”，干扰视线。根据反馈已彻底移除自动保存成功提示：成功保存保持完全静默，仅保存失败时显示错误条与重试；同时用 `derivedStateOf` 只观察失败态，成功保存事件不再触发编辑器重组。
- **验证**：`./gradlew :app:testDebugUnitTest` 96 项通过；`./gradlew :app:connectedDebugAndroidTest` 18/18 通过（`6a6b6915`，22127RK46C / Android 17）；真机截图复核紧凑 Generator 面板（`analysis/frames/audit_gen_compact.png`）、完成后不弹回（`audit_gen_after_finish_fixed.png`）、剪贴板 chip（`audit_clipboard_options.png`）、调色板无底栏（`audit_palette_no_toolbar.png`）、搜索/排序无边框融合与等高（`analysis/frames/search_sort_tonal.png`）、延迟保存 pill 出现与消失（`save_notice_visible1.png`、`save_notice_hidden1.png`）。

执行提示：

- 涉及编辑器的每轮改动完成后，先跑 `EditorGestureTest`（18 项真机手势测试）确认核心绘制流程未回归，再检查 UI 截图；纯界面/布局调整不得改变画布点击、拖拽、缩放手势的语义与命中区域。
- 第 1、2 项应在同一轮完成，避免重复改 `PaletteSheet` 和调色板语义。
- 第 3 项工具/术语改名默认执行，不再需要“是否保留旧称呼”的决策；改名时同步 UI 标签、教程、测试、README 与 `UX_PROGRESS.md`，但不改动对应手势流程。
- 第 6、8 项完成后重新跑一次全量字符串对齐检查（中英文键一致、无未使用键）并更新教程文案。
- 每完成一档，回填上方六分块覆盖度表与 `PARITY.md` 的验证记录。

### 第三轮走查（refactoring-ui，2027-01-01，本地模拟）

设备暂不可用，采用“代码审计 + Robolectric 语义/单测 + Robolectric NATIVE 图形直接绘制 decorView 截图（360×800dp，亮色）”完成本地模拟走测；未把临时截图测试留在仓库。重点核对已完成体验是否完好、稳健，以及性能/实现缺陷和为动画生成打基础。

**发现并修复**

1. **数据丢失缺陷（阻断级）**：`EditorController.isPristineUntitled()` 未检查 `loaded`/`error`。在绘图尚未加载完成时按返回，控制器仍是默认空白状态，旧逻辑会 `discardPristine()` 删除文件，`close()` 还会用默认空白覆盖原文件。现在 `isPristineUntitled()` 要求 `loaded && error == null`；`discardPristine()` 改为 `suspend` 并在 IO 上等待 `saveMutex`，不再用 `runBlocking` 卡主线程造成潜在死锁；`requestSave()` 与 `close()` 在未加载/出错时直接放弃写入。新增 `pristineDiscardNeverDeletesBeforeDrawingLoads`、`closingBeforeLoadDoesNotOverwriteTheStoredDrawing`。
2. **首页搜索框被排序按钮挤成四行（360dp 真实截图发现）**：`GalleryTools` 在宽度 < 420dp 或大字体时改为纵向堆叠，搜索框占满整行，排序按钮右对齐放在下一行；占位文案单行省略。360dp 亮色本地截图确认搜索框 56dp 高、排序独立成行；冒烟测试基线改为 `w360dp-h800dp-xhdpi` 并修正小屏滚动，新增 `narrowHomeKeepsSearchFullWidthAndSortBelow`。
3. **调色板可用性**：标题行当前色 `Current color #E9…` 被截断，改为色块 + 完整十六进制（读屏仍保留完整“当前颜色 + hex”描述）；`Standard palette` 在 295dp 侧栏折成两行，文案缩短为 `Palette / 色板`；修复自选颜色展开时点击基础色块/近期色块后 HSV 滑块不跟随的问题（统一 `selectSwatch()` 同步），新增 `paletteSwatchSelectionRefreshesCustomSliders`；删除 3 个已无引用的调色板字符串。
4. **教程页性能与播放器健壮性**：展开分组原先在一个 LazyColumn item 里同时创建整组 6 个视频的 TextureView/MediaPlayer。改为真实 `items(...)` 懒加载，仅可见卡片准备播放器；`setVideoResource()` 对相同资源直接返回，避免重组或出错后反复 prepare；增加单实例播放协调（同一时间只播放一个教程），`releasePlayer`/surface 销毁同步 UI 播放态；进度 Slider 高度 32dp 提升到 44dp。
5. **导出/分享/截图阻塞主线程**：GMM/SVG/PNG 编码与 2× 画廊截图原先在点击回调或主线程同步执行，且相机截图的 `captureInProgress` 在渲染完成后才置位。现在都在主线程捕获不可变快照后放到 `Dispatchers.Default` 编码/渲染，截图 spinner 覆盖整个渲染过程；`shareBytes` 改为 suspend，在 IO 写缓存文件、Main 启动选择器。
6. **自动保存抖动**：拖拽/滑杆每帧调用 `scheduleSave()` 会排队大量整文件编码与写盘。`EditorController` 改为“进行中写入 + 仅保留最新待存快照”的合并队列，`close()` 始终落盘最终状态；新增 `rapidEditsPersistLatestSnapshotOnClose`。
7. **共享渲染与动画基础**：新增 `render/ComposeScene.kt`（`PreparedShape`、`prepareShape`、`drawPreparedShapes`），编辑器画布、示例页、首页缩略图共用同一绘制路径；编辑器按 `GeoShape` 缓存边界与 Path，拖拽更新时复用未变化形状；每帧缓存 `CanvasContrast.adaptiveColor` 结果，避免为成百上千网格点重复做二进制定点迭代。新增 `model/DrawingFrame.kt`（不可变视口帧：shapes、bgColor、像素尺寸、相机参数）与 `PngExporter.frameBytes(frame)`、`EditorController.captureFrame()`；后续动画导出可对形状/相机做插值后逐帧传入同一渲染器。新增 `captureFrameMatchesViewportAndRendersPng` 与 `immutableFrameRendersThroughSharedExportPath`。
8. **其他**：示例“复制为可编辑”增加 `copying` 状态与重复点击保护，副标题缩短为单行；`App` 的返回处理不再重复接管 Editor；首页筛选结果用 `remember(list, query, sortOrder)`；搜索框补充无障碍标签。

**本地模拟验证**

- `./gradlew :app:testDebugUnitTest`：**103 项全部通过**（96 → 103，新增 4 个控制器测试、1 个 PNG 帧测试、1 个调色板滑块同步测试、1 个窄屏首页回归配置）。
- `./gradlew :app:assembleDebug` 成功（使用项目内 `ANDROID_USER_HOME` 避开沙箱对 `~/.android/debug.keystore` 的写入限制）。
- 本地 Robolectric NATIVE 截图走查：欢迎页、空首页、已有绘图首页（搜索/排序/缩略图）、编辑器、调色板、教程主视频与分组、示例页、设置页；修复后复核调色板标题十六进制完整、示例副标题单行、首页搜索满宽与排序下置。
- 调色板“包含中性色”FilterChip 选中色此前仍为默认琥珀色，与本轮主色选中规范不一致；已改为 `primaryContainer` / `onPrimaryContainer`（与设置页自适应选项一致），18 项设备测试在改动后通过。

**留给下一步**

- 动画生成基础已具备：用 `DrawingFrame` 序列即可复用 PNG 导出；后续可增加时间线/轨道模型、按稳定形状 ID 做补间与笔画显露、视频/帧序列导出；若要稳定寻址，需在 `.gmm` 模型中考虑给 `GeoShape` 增加可选 `id`（向前兼容解码）。
- `TutorialVideo` 可进一步改为“首次点击播放才 prepare”，目前依靠 Lazy 列表把同时存在的播放器限制在可见卡片数量级。
- 设备侧仍待人工检查：完整 TalkBack 逐页走查、GMM/SVG 导出与分享、大字体/横屏真机截图复核、隐私联系方式文案；`EditorGestureTest` 仍以 427dp 原生宽度运行，建议补一组 360dp 真机手势基线。

**设备实测（2027-01-02）**

- `adb install` 最新 debug + androidTest APK 后直接运行 `am instrument`：`EditorGestureTest` **18/18 通过**（47 秒），覆盖核心点阵手势、内置调色板/面板、选区操作等；最后统一调色板“包含中性色”FilterChip 选中色为主色后再次 18/18 通过。
- 360dp 真机布局：临时 `wm size 1080x2400` + `wm density 480`（360×800dp）后，在暗色主题下确认已有绘图首页搜索框占满整行、排序按钮下置右对齐、卡片与缩略图正常；示例“复制为可编辑”创建副本并打开编辑器；调色板标题行显示色块与完整 `#284B63`，`色板 / 方案：开放色相` 同行不折行。检查后已恢复 `wm size reset` / `wm density reset`。
- 教程播放器：推荐视频正常加载时长 `0:03`，点击播放后显示暂停按钮与动画帧；再次点击暂停显示播放按钮；暂停后拖动进度 Slider 到约 80%，时间读数变为 `0:02 / 0:03`、进度与画面帧同步跳转，确认 seek 正常。
- 相机截图：编辑页长按进入隐藏界面模式，点击相机按钮后在 `/sdcard/Pictures/Geolace/2027-01-02-002050.png` 生成新 PNG（约 87 KB），确认离屏渲染与 MediaStore 保存正常。
- 分享：导出菜单 → 分享 PNG 打开系统分享面板（`com.android.intentresolver.ChooserActivityLauncher`），确认 suspend 写缓存 + 主线程启动选择器链路正常。
- 本轮未逐项点击验证：GMM/SVG 的分享/导出保存对话框与系统文件管理器交互、完整 TalkBack 逐页人工走查。

### 简易动画阶段 A（2027-01-02）

按 `ANIMATION_PLAN.md` 落地阶段 A（仅预览，不含视频导出），保持绘画逻辑与 `.gmm` 不变：

- **计划层** `animation/RevealPlan.kt`：每个未删除 `GeoShape` 为一个元素，按 z 序生成轮廓（多边形/圆/弧复用 `GeoMath` 与 `variants`，笔画复用 `StrokeMath.flat`）；按累计长度切片；90% 有效播放 + 10% 停留，多元素时间窗重叠 25%，单元素 ease-out cubic，前 78% 描线、60%–100% 填充淡入；`frameAt(progress)` 为预览与未来导出的唯一事实来源。
- **渲染层** `animation/RevealComposeRenderer.kt`：使用 `ComposeScene.prepare` 的共享 Path；未完成元素绘制切片路径与填充淡入，完成元素直接调用 `drawPreparedShape`，保证末帧与静态绘制一致（本地截图中段/末帧已核对）。
- **界面** `ui/AnimationPreview.kt`：全屏“动画预览”，按内容边界适配画布；打开自动播放一次，结束后可重播；画面/按钮支持暂停、继续、重播；时长滑杆 1.5–8 秒（默认 3 秒），播放中调整从头重播、暂停/完成时调整回到开头并保持暂停；时长写入 `AppSettings.animationDurationSeconds`；空绘图禁用入口。产品文案全部使用“动画/动画预览/预览动画/时长”，未出现临时概念“生长动画”。
- **入口与视觉**：编辑器导出/分享菜单底部新增“动画 → 预览动画”；播放按钮使用 `primaryContainer`（本地截图发现默认琥珀色后改为与 FAB/选中态一致）；画布在应用表面色上用 `GeolaceMediaShape` 边框区分绘图背景；不新增顶栏按钮。
- **本地加载占位**：Home/Editor/Sample/Trash 的瞬时本地加载 spinner 改为静态点阵占位，避免 Robolectric 在 IO 尚未完成时因无限动画死锁，同时减少无意义的闪烁与动效；回收站恢复/永久删除/清空在同一协程内刷新列表，消除一次测试竞态。
- **测试**：新增 `RevealPlanTest`（7 项，纯 JVM）、`AppSettingsTest` 时长默认/持久化/裁剪（+1）、`MainActivitySmokeTest` 预览界面测试（+2，覆盖示例复制→预览→自动播完→修改时长→持久化→关闭，以及空绘图菜单禁用）；全部 **113 项**本地单元/Robolectric 通过。Robolectric NATIVE 本地截图已复核示例绘图预览中段/末帧与控件布局；动画预览测试曾与手动 `mainClock` 控制及早期加载动画产生 Robolectric 跨类 idle 干扰，最终改为 `Animatable` + 静态加载占位 + smoke 类内测试后稳定。
- **阶段 A 后非目标复盘**：已更新 `ANIMATION_PLAN.md` 第 4 节——仍不做时间线/关键帧/音轨等专业复杂度；将“同时/依次播放、节奏档位、循环偏好、Generator 伴生变换、画幅/分辨率预设、背景来源”等列入后续按反馈评估的轻量预设，默认零配置并收进次级入口，不改变阶段 A 默认体验。
- **设备验证**：本轮测试机断开连接，`EditorGestureTest` 未复跑；待设备恢复后需验证预览播放/暂停/时长滑动、示例与手绘多元素动画效果，并回归 18 项手势测试。

### 简易动画阶段 B + 阶段 C 前期（2027-01-03）

**阶段 B：MP4 导出与分享**

- 渲染：`animation/RevealBitmapRenderer.kt` 提供 `AnimationVideoConfig` 与 `RevealFrameRenderer`；`ShapeRenderer`/`InkRenderer` 抽出 `drawPreparedShape` 与 `drawAndroidPath` 供静态与动画共享；导出时缓存每个元素的 Android Path，完成元素与静态位图走同一绘制函数，Robolectric NATIVE 像素测试证明 progress=1 与 `ShapeRenderer.drawBitmap` 完全一致。
- 视频编码：`animation/AnimationVideoExporter.kt` 用平台 `MediaCodec`（H.264、YUV420Flexible）与 `MediaMuxer` 输出静音 MP4；`AnimationVideoConfig` 统一 30fps、短边 720px、长边上限 1280px、偶数尺寸与帧数/进度；逐帧 ARGB→YUV420 使用 Image 平面并复用像素数组；进度回调节流，导出运行在 `Dispatchers.Default`，取消/失败清理 codec、muxer 与临时文件。
- 保存与分享：新增 `io/VideoSaver.kt`（Android 10+ 写 `MediaStore.Video` → `Movies/Geolace`，旧系统写公共 Movies 并扫描）；`ShareUtils` 新增 `shareFile`（复制到 `cacheDir/exports` 后 FileProvider chooser）并抽出共享 `safeTitle`。
- 预览控制：底部卡片加入“保存视频”（主按钮）/“分享”（中性 tonal 按钮）；导出中显示确定式 `LinearProgressIndicator`、百分比与“取消”，同时禁用播放与时长滑杆并自动暂停预览；Android 9 及以下申请存储权限；成功/失败/分享失败有明确 Toast（“视频已保存”）。
- 验证：新增 `AnimationVideoConfigTest`（5 项）、`RevealBitmapRendererTest`（3 项）、`MainActivitySmokeTest` 导出按钮断言与 `AnimationVideoExporterInstrumentedTest`（2 项）；本地 **122 项**通过，设备 **20 项**（18 手势 + 2 导出）通过。真机实测：示例导出为 `776×720 / 30fps / 3.000s / H.264 / 无音轨 / 78KB`；ffprobe 与抽帧确认中间帧逐层绘制、末帧与静态一致；保存文件落到 `Movies/Geolace`；分享弹出含 `湖畔习作 副本.mp4` 的系统面板；取消 8 秒导出后无新文件且 `cache/animation-export` 清空。

**阶段 C 前期：轻量预设**

- 新增 `animation/AnimationOptions.kt`：`AnimationOrder`（`SEQUENTIAL` 依次 / `SIMULTANEOUS` 同时）与 `AnimationAspect`（`ORIGINAL` / `SQUARE` 1:1 / `LANDSCAPE` 16:9 / `PORTRAIT` 9:16），默认值保持“依次 + 原始”。
- `RevealPlan.build(..., order)`：同时播放时所有元素共享 `[0, 0.90]` 时间窗；`AnimationVideoConfig.sizeFor(bounds, aspectPreset)` 与 `AnimationVideoExporter.encode(..., aspect)` 应用画幅预设；预览画布 aspect 同步切换，`fitCamera` 自动把绘图居中放入所选画幅并以绘图背景填边。
- 预览顶栏新增“动画选项”溢出图标（`ic_more`），打开紧凑 `AlertDialog`（播放方式、画幅两组主色 FilterChip + 完成）；选项修改立即写入 `AppSettings.animationOrder/animationAspect` 并从头重播预览；主控制卡仍保持简洁，不增加时间线或逐对象面板。
- 验证：`RevealPlanTest` 新增同时顺序 1 项、`AnimationVideoConfigTest` 新增画幅 1 项、`AppSettingsTest` 覆盖默认值/持久化；`MainActivitySmokeTest` 通过对话框切到“同时播放 + 1:1”，断言提示文本、方形画布比例、持久化值；真机验证选项对话框布局、方形预览画布与 720×720 方形 MP4 导出。

**阶段 C 仍待评估（不默认实现）**：节奏档位、循环预览偏好、Generator 伴生副本变换过渡、背景来源、分辨率/帧率档位、GIF/WebP；继续按“预设优先、默认零配置、次级面板收纳”的原则，根据反馈逐项决定。

**阶段 C 其余方向（2027-01-03）

- 行为预设：新增 `AnimationTempo`（舒缓/标准/利落，对应不同重叠比例、有效结束点与缓动曲线）并接入 `RevealPlan`；`animationCopyTransition` 通过 `RevealCompanion` 让 Generator 变换副本直接在最终镜像/旋转/缩放/偏移位置错峰显现（延迟 30% 后描线/填充），不再从原位飞向对称点；Compose 与 Android 渲染器共用该逻辑，完成态仍走静态 PreparedShape 保证末帧一致。
- 格式预设：`AnimationBackground`（绘图背景 / 应用背景，导出使用实际解析背景色）、`AnimationVideoQuality`（720p/1080p，短边 720/1080、长边 1280/1920）、`AnimationFrameRate`（30/60fps）；`AnimationVideoExporter` 接受画质、帧率、背景色参数，按 30/60fps 生成帧数并写入元数据；预览画布同步应用背景/画幅。
- 选项 UI：顶栏“更多（…）”图标打开可滚动“动画选项”对话框（播放方式、节奏、画幅、背景、分辨率、帧率、循环方式 FilterChip 与变换副本过渡 Switch），分组 FilterChip 使用主色选中态；对话框高度按屏幕 72% 自适应，常见竖屏可完整显示。主控制卡保持不变，不打断播放状态。
- 验证：`RevealPlanTest` 新增节奏/Generator 过渡（共 10 项）；`AnimationVideoConfigTest` 新增画质（共 6 项）；`RevealBitmapRendererTest` 新增自定义背景与 Generator 过渡末帧一致性（共 5 项）；`AppSettingsTest` 覆盖全部新字段；`MainActivitySmokeTest` 在预览选项对话框切换全部预设并断言持久化、提示文案与方形画布；设备 `AnimationVideoExporterInstrumentedTest` 新增 1080×1080 / 60fps / 自定义背景用例（首帧背景像素按 H.264 有损容差校验）。本机 **127 项**、设备 **21 项** 全部通过。
- 未实现并说明：GIF/WebP 动图（避免引入编码依赖与体积失控，MP4 为唯一视频格式）；专业时间线/关键帧/音频/相机轨迹仍不做。`

**循环形式与完整循环导出（2027-01-03）**

- 新增 `animation/RevealCycle.kt`：将一次播放拆为相位列表（DRAW / REVERSE / ERASE），把循环枚举变为 `AnimationLoopMode`：
  - `NONE`：不循环，预览一次后停留重播入口，导出单次正放。
  - `FORWARD`：预览反复正放；导出一组单次正放。
  - `PING_PONG`：预览正放后倒放交替；导出一组“正放 + 倒放”（2× 单次时长）。
  - `FORWARD_ERASE`：预览正放后按正序擦除再重播；导出一组“正放 + 正序擦除”（2× 单次时长）。`RevealPlan.eraseFrameAt` 让先画的元素先隐藏/缩回，未轮到或已擦除的元素保持完整或空白，切换相位时与正放末帧/首帧无缝衔接。
- 预览以 `Animatable` 在整个循环周期（单相位或双相位总时长）上线性推进，再通过 `RevealCycle.sampleAt` 映射为相位与相位内进度；预览和导出共用 `RevealPhase` 渲染（Compose/Android/导出器）。
- 设置迁移：`animationLoop` 布尔值替换为 `animationLoopMode`（保留旧布尔键读取：true→FORWARD，false→NONE）；选项对话框增加“循环”四选一 FilterChip，移除原“循环预览” Switch，对话框高度按屏幕 72% 自适应（最高约 680dp），手机竖屏可完整显示全部选项。
- 修复：`RevealSample` 同时保存反转后的 `progress` 时，`RevealPlan.statesAt(REVERSE, …)` 又做了一次 `1 - progress`，导致正倒放循环的倒放段实际按正放绘制（预览与导出均受影响）。现在 `RevealSample` 只携带相位内的 `phaseProgress`，由 `statesAt` 统一完成 DRAW/REVERSE/ERASE 映射；新增周期与计划集成测试验证倒放起点为完整帧、1/4 处对应 0.75 时间线、终点为空。
- 修复：变换副本过渡原先从恒等变换插值到最终变换，副本会从主体位置快速“飞”到镜像/旋转点，显得像被抛出。现在 `RevealCompanion` 始终按最终姿态绘制，`companionRevealAt` 在元素进度的 30% 之后才开始副本的描线/填充显现，副本直接在最终位置生成；正向擦除时副本也留在最终位置按相同方向擦除。新增渲染测试验证元素进度 0.1 时副本侧无像素、0.55 时最终镜像姿态显现，且末帧仍与静态一致。
- 修复：擦除循环原先按“尾部回缩”（trace 前缀 1→0）擦除，与正倒放倒放段视觉方向接近。新增 `RevealContour.sliceRange` / `RevealElement.eraseSlices` / `RevealElementState.erasing+eraseFraction`，擦除时从每条轮廓/笔画的起点向终点保留后缀，擦除前沿与绘制方向一致（填充同步淡出，先画的对象先擦）；Compose 与 Android 渲染器均实现正向擦除。新增切片方向测试与设备正向擦除循环导出测试（500ms pass → 约 1000ms 视频）。
- 验证：`RevealCycleTest`（4 项）覆盖相位、边界、循环包裹、双倍周期及倒放映射；`RevealPlanTest` 覆盖正序擦除顺序与相位映射；`RevealBitmapRendererTest` 验证 ERASE 起点等于静态末帧、终点只剩背景；设备导出测试覆盖 ping-pong 单循环时长（500ms pass → 约 1000ms 视频）。本机全套 **135 项**、设备 **23 项**（18 手势 + 5 导出）全部通过。GIF/WebP 动图仍未实现（避免引入编码依赖），MP4 单循环导出已覆盖“完整一组循环视频”的诉求，后续可把 `RevealCycle` 帧序列接入 GIF 编码器而不改动画核心。

**教程真实界面重录与播放器控制栏（2027-01-03）**

- 教程视频改由 `app/src/test/java/.../tutorial/TutorialRecorderTest.kt` 在 Robolectric NATIVE + `createAndroidComposeRule<MainActivity>` 下从真实应用界面录制：800×450dp 横屏视口（1600×900 @24fps）通过真实语义点击与低层 `MotionEvent` 驱动画布点击、弓形拖拽、双指缩放、工具栏/面板/滑杆与隐藏界面截图等完整交互，并在帧上叠加统一触控指示（悬停/按下圆点与涟漪）；不使用 Pillow 自绘示意图，也不使用真机截图。
- `tools/generate_tutorials.py` 改为两段式流水线：默认以 `GEOLACE_RECORD_TUTORIALS=1` 运行录制器生成 `build/tutorial-frames/`，再用 ffmpeg 编码为 1280×720 / 24fps / H.264 静音 MP4 写入 `res/raw/`，并以每段末帧生成 1280×720 JPEG 海报；支持 `--encode-only` 复用已有帧。11 个片段时长 2.4–5.9 秒，覆盖闭合多边形、圆心画圆、拉出弓形、双指缩放、移除最后顶点、延长/缩短、点最后一点闭合、曲线笔画、变换副本镜像、线宽步进/滑杆与隐藏界面截图。
- `ui/TutorialVideo.kt` 播放器重构：16:9 视频画面保持完整，播放/暂停按钮、当前/总时长与可拖动进度条移入视频下方独立控制栏（`surfaceContainerLowest` + 分隔线），不再遮挡画面底部；保留 44dp 触控目标、拖动 seek、时间状态语义、静音循环与单实例播放协调。视频区域仍可点击切换播放但以图像语义暴露（新增中英 `tutorial_video_desc`），控制按钮提供 `tutorial_play_desc` / `tutorial_pause_desc`。
- 测试与验证：扩展 `MainActivitySmokeTest.tutorialsFeatureMainVideoAndCollapsibleGroups` 断言视频语义区域、进度控件位于视频画面下方且高度 ≥44dp、播放按钮可点击；录制器仅在 `GEOLACE_RECORD_TUTORIALS=1` 时纳入 Gradle Test，常规套件仍为 **135 项** 且全部通过。录制器本地完整运行 **11/11** 通过并生成 11 个 MP4/海报（ffprobe 确认 1280×720 / 24fps / H.264），Robolectric NATIVE 截图复核新海报与下方控制栏布局。
- 真机复核（2027-01-03，`6a6b6915` / 22127RK46C，Android 17，1440×3200，中文暗色）：安装新 debug 包与测试包后直接运行 `am instrument`，**23/23** 通过（18 手势 + 5 导出）。教程页推荐卡片显示新真实界面海报，播放/暂停按钮、进度条与时间位于视频画面下方且有独立分隔，无遮挡；播放时显示暂停图标、进度推进与 `0:01 / 0:03`，点击视频画面可切换播放/暂停；拖动滑杆从 `0:02` seek 到 `0:01 / 0:03` 且画面同步；展开“基础绘制”后新海报正常，第二个视频“从圆心绘制圆”可独立播放（`0:00 / 0:02`）且触控指示在设备上清晰可见。

## 参考文件

- `ui/EditorScreen.kt`：编辑器画布、底栏、上下文操作、内联面板、调色板
- `ui/EditorController.kt`：编辑器状态、撤销重做、保存与 `discardPristine()`、`isPristineUntitled()`
- `ui/Theme.kt`：颜色令牌、圆角令牌、滑杆/分段按钮样式、系统栏图标明暗
- `ui/HomeScreen.kt`：首页顶栏、更多菜单、LearnStrip、相对日期、空状态、搜索/排序、缩略图缓存占位
- `ui/TrashScreen.kt`：回收站排序、删除时间、恢复/永久删除、空状态
- `ui/SampleScreen.kt`、`ui/TutorialsScreen.kt`、`ui/TutorialVideo.kt`、`ui/AboutScreen.kt`、`ui/LegalScreens.kt`、`ui/SettingsScreen.kt`
- `render/ComposeScene.kt`、`model/DrawingFrame.kt`、`render/PngExporter.kt`：共享 Compose 场景渲染、不可变帧快照与 PNG 帧导出
- `data/DrawingRepository.kt`：`archivedAt` 读写、回收站排序、缩略图 LRU 缓存
- `ui/ShareUtils.kt`：IO/Main 分离的导出缓存文件与系统分享
- `docs/DEVELOPMENT.md`、`docs/PARITY.md`：构建、测试数量与验证记录
