# Geolace UX 推进记录

本文记录 2026-12-31 这一轮针对编辑器工具栏、底栏沉浸和全局界面/文案/UX 的连续改造，供后续在其他 IDE 或新会话中继续推进时参考。实现细节、约束和未完成项以本文与 `PARITY.md` 为准。

当前基线：`a7baf99`（`main`，2026-12-31）。技术栈为 Kotlin 2.1.20、Jetpack Compose（BOM 2024.12.01）、Material 3、minSdk 24 / targetSdk 36。

## 设计方向

- 设计人格定位为“安静、精确的绘图台”，落在 Casual + Reserved 区间：界面基底保持纸感中性色，让作品颜色成为画面主角。
- 青色（`primary` 系）是唯一功能性强调色，负责选中、打开、确认；琥珀色（`secondary` 系）只保留为辅助点缀或历史资产，不再承担通用选中态。
- 内容卡片使用平面表面色差，不用阴影堆叠；阴影仅用于底栏、侧板、下拉浮层等真正浮在画布之上的层。
- 所有主要操作保持 44–48dp 触控区，图标操作必须有文字标签或明确无障碍描述。
- 用户已建立的绘制手势、控制器架构、工具顺序和操作习惯不被破坏；文案与测试同步演进。

## 推进时间线

| 提交 | 内容 |
|---|---|
| `6221d0f` | 编辑器底栏从“工具/参数混排单行”重构为“底部固定工具轨 + 上下文选项区 + 内联检查器托盘” |
| `5c39a7d` | 修复底栏底部与手势导航栏不沉浸问题，并让系统栏图标明暗跟随应用内主题 |
| `2a954ed` | P0：相机模式、可见标签、设置视觉与分组、回收站、示例错误态、首页日期、空白绘图丢弃、导出分组、调色板触控区、文案清理 |
| `a7baf99` | P1：设计令牌与平面卡片、首页信息架构重排、调色板色系快选、教程分组与暂停控制、关于/隐私/许可优化 |

## 1. 编辑器底栏重构（`6221d0f`）

原问题：模式、参数、面板管理混在同一行；展开面板把工具行向上推离拇指区；主操作仅 28–36dp 且缺少文字。

当前结构自下而上（`ui/EditorScreen.kt`）：

1. **工具轨**：Draw / Ink / Fill / Pick / Erase 顺序、名称、切换语义不变；图标 + 文字标签；按钮高 52dp、宽度均分；选中态 `primary`。工具组最大宽度 360dp，按单手设置左/中/右对齐；偏右时收起按钮同步镜像。
2. **选项区**：仅显示当前工具所需参数。Ink 先显示“直线 / 圆弧 / 曲线”三段式选择器，再显示选项 chip；Draw 只显示对应选项。chip 高 44dp，`FlowRow` 自动换行；横滑条 `widthIn(max = 360.dp)` 保证内容不拉伸。
3. **内联面板**：线宽、端点/连接、Generator 面板放在独立的 `InspectorTray`（`surfaceContainer`、最大高度 340dp、可滚动），位于选项区之上，不再挤压工具轨。
4. **上下文操作栏**：存在未完成点、选区或剪贴板时，选项区替换为操作栏。未完成状态显示带文字的“完成 / 清除顶点”；选区变换与对象操作在窄屏分两行，宽度达到 460dp 时并回一行。

关键约束：

- 工具切换、厚度面板、端点/连接面板和 Generator 面板的所有测试语义（`tool_*`、`thickness_chip_value`、`ink_style_chip`、`generator_chip`、`generator_done`、`action_*` 等）必须保留。
- 线宽 chip 现在显示“线宽 15 / Width 15”，与面板标题文字相同，因此测试关闭面板要检查面板专属控件是否存在，或使用 `cd_width_chip`。
- 选中态的碳色/蓝色必须保持只有主色系；设置页滑杆与编辑器共用 `geolaceSliderColors()`（位于 `ui/Theme.kt`）。

## 2. 底栏沉浸与系统栏对比度（`5c39a7d`）

根因：编辑页 `Scaffold` 默认会按底部系统栏裁切内容区，而 `EditorControls` 内部又调用了一次 `navigationBarsPadding()`，形成双重 inset，底栏表面在导航栏上方结束，透明导航栏露出应用纸白背景和阴影。

修复：

- `EditorContent` 的 `Scaffold` 设置 `contentWindowInsets = WindowInsets(0, 0, 0, 0)`，内容延伸到屏幕底部；`navigationBarsPadding()` 只在底栏内部保留一次。底栏 `Surface` 连续铺到屏幕最底部，手势导航 Pill 浮在底栏表面上。
- `ui/Theme.kt` 在 `GeolaceTheme` 中用 `SideEffect` 与 `WindowCompat.getInsetsController` 设置 `isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars = !dark`，因此“系统浅色 + 应用深色”时导航栏图标也会正确变白。
- 编辑页其他悬浮控件（隐藏工具栏后的恢复按钮、相机模式退出与拍照按钮）都继续使用 `navigationBarsPadding()` / `statusBarsPadding()`。

相关但未完全统一的页面：`SampleScreen` 画布在导航栏上方结束，导航栏区域使用应用底色，存在轻微色差接缝；若要全屏沉浸，需要同时按画布背景亮度处理系统栏图标对比度（见待办）。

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

尚未完成：折叠自选颜色后侧板下方仍大面积留白；色系下拉与色带功能重叠；104 色仍按族展示；当前色未在顶栏/工具轨常驻显示；色系圆点直径 40dp 仍小于 44dp 建议值。

### 4.4 教程分组与播放控制

`ui/TutorialsScreen.kt`、`ui/TutorialVideo.kt`：

- 教程按 `Drawing basics` / `Ink and style` / `Editing and capture` 分组并添加章节标题。
- 标题行不再重复播放徽章；无视频的“调整图形层级”不再显示伪播放按钮。
- 视频播放时右下角显示暂停图标；整块视频仍可点击切换播放/暂停。
- 注意：当前播放器仍无进度条、时长、拖动与自动收起；教程仍为完整 16:9 卡片长列表。

### 4.5 关于、隐私、许可

- 关于页删去与欢迎页、README 重复的功能清单，保留品牌、版本、简洁定位、许可/隐私入口与致谢；法律链接行高提升到约 52dp，图标底块改为主色。
- 隐私页增加 `privacy_updated`“最后更新：2026年12月”，外层分组间距 24dp，标题正文间距 4dp；隐私政策标题统一为句首大写。
- 开源许可卡片增加尾部箭头，明确可点击查看全文。

## 测试与验证

- 单元/JVM 与 Robolectric/Compose：**82 项**通过（`./gradlew :app:testDebugUnitTest`）。
  - 新增：`pristineUntitledDrawingIsDiscardedOnBack` 烟雾测试；`DrawingRepositoryTest` 对 `archivedAt` 的断言；欢迎页直达编辑器、回收站显式恢复、相机模式隐藏顶栏等断言。
- 设备手势测试：**15 项**通过（`app/src/androidTest/.../EditorGestureTest.kt`），在 `22127RK46C`（Android 17，1440×3200）上实跑。
- 构建：`:app:assembleDebug` 成功；调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。
- 真机/模拟截图检查覆盖：空首页、已有绘图首页、编辑器亮/暗主题底栏、Ink 底栏与重命名 chip、未完成操作按钮、隐藏界面模式、设置页亮色、调色板、分组教程、回收站等。

环境注意：

- 构建需要 JDK 17。
- 在受限沙箱中 Gradle 的 `connectedDebugAndroidTest` 可能因 UTP 临时证书文件写入被拦截而失败；可改用同一测试 APK 直接执行：
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb shell am instrument -w io.github.monstorix.geolace.test/androidx.test.runner.AndroidJUnitRunner
  ```
- 修改字符串资源后，设备测试 APK 需要随应用资源重新构建；测试代码中引用的字符串通过运行时资源解析。

## 当前覆盖度与后续待办

按此前审计报告的六个大分块估算（按用户可见影响加权，非代码行数）：

| 分块 | 覆盖度 | 主要剩余 |
|---|---:|---|
| 视觉系统 | ~85% | 间距令牌、欢迎页琥珀底块、局部圆角值 |
| 首页与导航 | ~80% | 空白缩略图占位、图库搜索/排序/批量操作 |
| 编辑器/调色板/导出 | ~65% | 调色板深度重排、当前色常驻反馈、Generator 命名、自动保存反馈、面板切换动效 |
| 其余页面 | ~75% | 教程主视频+折叠章节/进度、示例“复制为可编辑”、示例画布沉浸接缝、隐私联系方式 |
| 文案与术语 | ~60% | Draw/Ink、英文 Fill/Filled、Generator、Tones/Tonal scale、lattice/dot grid、欢迎页文案 |
| 无障碍/响应式/健壮性 | ~45% | 大字体/横屏/平板/RTL、色块语义命名、模态焦点隔离、缩略图缓存、保存失败提示、截图回归 |

推荐下一轮顺序：

1. **P1 收尾**：调色板真正重排（去掉重复色系选择、解决留白、当前色始终高亮）；教程主视频/折叠分组/时长进度；编辑器当前色点与自动保存提示；150–200ms 面板/上下文切换过渡。
2. **P2 专项**：TalkBack 与色块可读命名、大字体与平板/横屏限宽、示例/隐藏工具栏画布的系统栏对比度自适应、缩略图缓存与图库性能、视觉回归测试。

## 参考文件

- `ui/EditorScreen.kt`：编辑器画布、底栏、上下文操作、内联面板、调色板
- `ui/EditorController.kt`：编辑器状态、撤销重做、保存与 `discardPristine()`、`isPristineUntitled()`
- `ui/Theme.kt`：颜色令牌、圆角令牌、滑杆/分段按钮样式、系统栏图标明暗
- `ui/HomeScreen.kt`：首页顶栏、更多菜单、LearnStrip、相对日期、空状态
- `ui/TrashScreen.kt`：回收站排序、删除时间、恢复/永久删除、空状态
- `ui/SampleScreen.kt`、`ui/TutorialsScreen.kt`、`ui/TutorialVideo.kt`、`ui/AboutScreen.kt`、`ui/LegalScreens.kt`、`ui/SettingsScreen.kt`
- `data/DrawingRepository.kt`：`archivedAt` 读写与回收站排序
- `docs/DEVELOPMENT.md`、`docs/PARITY.md`：构建、测试数量与验证记录
