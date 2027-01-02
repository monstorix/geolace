# 简易动画功能方案（v1 规划）

> **命名说明**：“生长动画”只是讨论阶段的临时概念，不是产品名称，也不作为 UI 字符串、README 功能名或商店文案。本文中的用户可见文案均为中性占位（如“动画”“动画预览”“保存视频”），最终命名另行确定；内部类名也使用中性代号。

目标：让已有的几何图形与点阵笔画逐笔呈现出来，为静态绘图增加一点活力；同时保持 Geolace 简单易用，不引入时间线、关键帧或专业动画编辑器的复杂度。动画是现有绘图的**只读投影**，不改变已有绘画流程与 `.gmm` 数据。

## 1. 产品形态

### 入口

- 编辑器右上角导出/分享菜单底部新增一组“动画”：
  - **预览动画**（有图形/笔画时可点；空画布禁用）
- 不新增常驻顶栏按钮、不加时间线、不加独立编辑模式；关闭预览即回到原编辑器。

### 预览界面

全屏预览对话框（覆盖编辑器，关闭后回到原画布）：

- 顶部：关闭、标题“动画预览”。
- 中央：按绘图内容边界适配的预览画布，隐藏网格、选区、顶点和所有编辑辅助层；打开后自动播放一次，结束后停留在完整画面并显示重播；点击画面或播放按钮可暂停/继续/重播。
- 底部简洁控制区：
  - 播放/重播按钮。
  - **时长**滑杆：1.5–8 秒，默认 3 秒；播放中调整会从头重播，暂停/完成时调整只回到开头并保持暂停；记住上次时长（应用级设置，不写入 `.gmm`）。
  - 主按钮：**保存视频**；次按钮：**分享**（生成后走系统分享）。
  - 导出中显示进度与取消；导出完成后轻提示“视频已保存”。
- 一行低权重提示：“按图层顺序依次播放”。不提供逐对象重排或时间线；用户需要改顺序时继续使用编辑器现有的图层前后移动操作。

### 默认参数（v1 不暴露复杂选项）

| 项目 | 默认值 |
|---|---|
| 动画样式 | 仅“描绘式”动画（内部代号）：先描出轮廓/笔画，填充图形在尾段淡入 |
| 顺序 | 按 `shapes` 列表从下到上依次播放/描绘；Generator 伴生副本随所属对象同步呈现 |
| 时长 | 1.5–8 秒，默认 3 秒，记住上次值 |
| 缓动 | 每段平滑缓出（ease-out cubic），无逐对象缓动选项 |
| 相机 | 固定适配整张绘图内容边界并留边距，不平移、不缩放 |
| 背景 | 使用绘图背景色，静态不动 |
| 导出 | 静音 MP4（H.264），30fps，短边 720px、长边按内容比例且上限 1280px，尺寸取偶数 |

## 2. 动画如何从现有数据推导

完全复用现有 `GeoShape` / `InkPath` / `GeneratorSpec` 数据，v1 **不修改 `GeoShape`、`GmmCodec`、`.gmm` 版本或编辑器状态机**。

- **元素划分**：`shapes` 中每个未删除对象是一个动画元素；列表顺序即 z 序，也就是播放顺序。空列表不提供动画入口。
- **轮廓来源**：
  - 多边形、圆、弧：复用 `GeoMath` 的 `points` / `circle` / `arcPoints` / `variants`，按轮廓折线累计长度切开；Generator 产生的变体全部属于同一元素，同步描绘。
  - 点阵笔画：复用 `StrokeMath.flat(path)` 已经得到的平坦化轮廓，按段顺序累计长度，支持部分折线、圆角/平头/方头端点的自然描出。
- **一个元素的描绘阶段**（元素进度 `p` 为 0..1）：
  1. `p = 0..0.78`：沿轮廓/笔画轨迹描出（已描部分按完整线宽渲染，当前笔端使用圆头）。填充图形使用填充色描边，宽度取“细描绘笔”（屏幕像素换算到世界坐标，约 2–3px）；线框图形使用它自己的 `outlineThickness`。
  2. `p = 0.60..1.0`：如果是填充图形或闭合填充笔画，填充色透明度从 0 淡入到 1。
  3. `p = 1`：只保留最终完整图形，与静态渲染结果一致；临时描绘描边随填充完成消失/融合。
- **时间分配**：有效动画时长占 90%，最后 10% 停留展示完整画面。多元素按相等时间片依次播放，相邻元素尾部允许约 15% 时间重叠，形成连续的“流动”而不需要逐个调时间；单元素占满有效时长。
- **静态一致性**：`progress = 1` 的渲染结果必须与现有静态绘制一致（同颜色、填充、线宽、线帽、线连接、Generator 变体、背景色），用测试保证导出末帧不会和编辑画布不同。

## 3. 技术结构（最小新增面）

新增独立 `animation/` 包，编辑器核心只增加入口与预览状态：

```
ui/
  EditorScreen.kt              # 仅新增菜单项与预览对话框调用
  AnimationPreview.kt          # 全屏预览 UI、播放/暂停/时长/导出进度
animation/
  RevealPlan.kt                # 纯 Kotlin：元素、轮廓、累计长度、时间窗、frameAt(progress)
  RevealComposeRenderer.kt     # Compose DrawScope 预览渲染（复用 ComposeScene/GeoMath/StrokeMath）
  RevealBitmapRenderer.kt      # Android Canvas 帧渲染（供视频导出）
  AnimationVideoExporter.kt       # MediaCodec + MediaMuxer，静音 H.264 MP4
data/AppSettings.kt            # 仅增加 animationDurationSeconds（默认 3s）
```

关键点：

- **`RevealPlan` 是唯一事实来源**：预览与导出都调用同一份 `RevealPlan` 在给定时间的元素状态（`traceFraction`、`fillAlpha`、轮廓切片），避免预览和成片不一致。
- **纯计算与平台渲染分离**：轮廓、长度、切分、时间窗为纯 Kotlin，无 Android 依赖，可直接 JVM 单测；平台渲染只负责按状态画路径与位图。
- **复用已有渲染基础**：复用 `GeoMath` 轮廓/边界、`InkRules` 线宽/填充判定、`StrokeMath` 平坦化、`ComposeScene` 的静态路径准备方式；不修改现有 `ShapeRenderer` / `InkRenderer` / `PngExporter` 的静态输出路径。
- **不落 `.gmm`**：v1 动画设置只有全局时长，不需要新版本格式；避免影响已有文件、导入导出和兼容测试。以后若确实需要保存“逐图动画时长”，再以可选顶层字段做向后兼容扩展，而不是现在引入。
- **视频导出**：
  - 不引入第三方依赖，使用系统 `MediaCodec`（H.264）+ `MediaMuxer`（MP4）。
  - 离线逐帧渲染到复用 `Bitmap`，转换 YUV420 后送入编码器；按 30fps 固定时间戳，渲染与编码在 `Dispatchers.Default`，通过回调更新进度，支持取消并确保释放 codec/muxer。
  - 保存位置：Android 10+ 使用 `MediaStore.Video` 写入 `Movies/Geolace`；Android 9 及更早沿用现有存储权限流程写入公共 Movies 目录。
  - 分享先把成片写入 `cacheDir/exports/`，沿用 `FileProvider` + `ShareUtils` 的 chooser 流程。
  - 空动画或编码器初始化失败时给出明确错误提示，不崩溃、不留下半个文件。
- **性能约束**：`RevealPlan` 只构建一次；导出时复用单张 `Bitmap` 和绘图像素缓冲；720p×30fps×最长 8 秒（240 帧）为上限；预览按屏幕刷新节拍用 `withFrameNanos` 驱动，不逐帧重建对象，退到后台/关闭对话框立即停止。

## 4. 不做什么与阶段 A 后重新评估

### 仍作为非目标（避免专业编辑器式臃肿）

- 不做多轨道时间线、关键帧曲线、逐对象延迟/缓动/时长编辑。
- 不做相机平移/缩放轨迹、粒子、3D、骨骼或逐点手绘动画。
- 不做音轨、Lottie、4K/60fps 或码率参数堆叠。
- 不改动已有手势绘制流程、选区、图层顺序、撤销重做、自动保存逻辑。

### 阶段 A 后重新评估：轻量可定制与格式变换

阶段 A 验证了“单一顺序 + 时长”已经能表达基本创意，但简单定制与格式变换确实有需求。后续采用**预设优先、默认零配置、次级面板收纳**的方式平衡复杂度与可定制度，不引入时间线：

- **动画行为定制（已实现）**：播放顺序（依次 / 同时）、节奏（舒缓 / 标准 / 利落）、循环形式（不循环 / 正放循环 / 正倒放循环 / 正放擦除循环，导出完整一组循环）、Generator 伴生副本变换过渡；均写入应用级设置，不提供逐对象时间轴。
- **格式变换（已实现）**：画幅（原始 / 1:1 / 16:9 / 9:16）、背景来源（绘图背景 / 应用背景）、分辨率（720p / 1080p）、帧率（30 / 60 fps），同时作用于预览取景与视频输出。
- **仍待评估**：透明背景视频、GIF/WebP 动图（仅在成本与体积可控时）；这些不阻塞 MP4 主流程。

平衡原则：任何新选项都必须有明确用户价值，并收在预览的“更多选项”次级入口；默认参数必须开箱即用；每加一个选项都要同步测试与文档；不因“专业软件有”而堆功能。

## 5. 为什么适合现有代码基础

- 现有图形与笔画已经统一为有序 `shapes` 列表和世界坐标；播放顺序天然等于现有 z 序。
- `GeoMath` / `StrokeMath` / `InkRules` 已经提供轮廓点、弧采样、笔画平坦化、填充/线宽规则；动画只需要按累计长度切片，不需要新的几何模型。
- 刚加入的 `ComposeScene` 与 `DrawingFrame`/`PngExporter` 已把“不可变帧 + 共享渲染”铺好；动画只需把“完整帧”推广为“按进度揭示的帧”。
- 不触碰 `.gmm` v5 与编辑器控制器；现有 122 项本地单测/界面测试和 20 项设备测试（18 项手势 + 2 项导出）作为安全网。

## 6. 实施阶段与验收

### 阶段 A：核心计划 + 预览（先验证手感，不出视频）

- 实现 `RevealPlan`：轮廓提取、长度累计、时间窗、`frameAt`；处理空画布、单元素、多元素、多边形/圆/弧、折线/弧线/贝塞尔笔画、填充/线框、Generator 变体。
- 实现 Compose 预览渲染与全屏 `AnimationPreview`：入口菜单、循环播放/暂停、时长滑杆、空画布禁用。
- **验收**：
  - `RevealPlanTest` 覆盖顺序、时间窗、切片单调性、最终帧与静态轮廓一致、零长度/空数据。
  - Compose/Robolectric 测试覆盖：空绘图菜单禁用、打开预览、播放/暂停、时长改变后重播、关闭返回编辑器。
  - 真机用示例绘图和手绘多元素图确认播放顺序自然、无闪烁；现有 18 项 `EditorGestureTest` 与单测不回归。

**阶段 A 执行记录（2027-01-02）**

- 已实现 `animation/RevealPlan.kt`：按 z 序构建轮廓、累计长度、90% 有效时长 + 10% 停留、25% 时间窗重叠、ease-out cubic、描线 0–78% 与填充 60–100%；支持多边形/圆/弧、线/弧/贝塞尔/闭合笔画、填充/线框与 Generator 变体；忽略删除对象；空画布返回 `null`。
- 已实现 `animation/RevealComposeRenderer.kt`：与静态渲染共享 `ComposeScene` 的 PreparedShape/Path；最终状态直接调用 `drawPreparedShape`，中间状态绘制部分轮廓与填充淡入。
- 已实现 `ui/AnimationPreview.kt` 与编辑器导出菜单入口：标题“动画预览”，显示当前颜色/图形边界适配的预览画布，播放/暂停/重播，时长滑杆（1.5–8 秒，默认 3 秒）并持久化到 `AppSettings.animationDurationSeconds`；空绘图菜单项禁用。
- 预览使用 `Animatable` 线性推进总进度，计划内部再对每元素施加缓出；未使用循环动画，打开自动播放一次后停留，避免持续干扰和额外耗电。
- 本地验证：新增 `RevealPlanTest` 7 项、`AppSettingsTest` 1 项、`MainActivitySmokeTest` 2 项界面测试；全套 **113 项**本地单元/Robolectric 通过；使用 Robolectric NATIVE 截取预览中段/末帧确认示例绘图逐层呈现且末帧与静态绘制一致。设备侧 `EditorGestureTest` 因测试机本轮断开连接尚未重跑。

### 阶段 B：MP4 导出与分享

- 实现 `RevealBitmapRenderer` 与 `AnimationVideoExporter`；预览底部接入保存/分享、进度与取消。
- **验收**：
  - 真机导出 3 秒与 8 秒 MP4，确认可被系统相册/播放器播放、时长与分辨率正确、静音、末帧与静态绘图一致。
  - 取消导出不残留损坏文件，连续导出不泄漏 codec；Android 9 及以下权限流程可用。
  - 分享视频调起系统分享面板。

**阶段 B 执行记录（2027-01-03）**

- 新增 `RevealBitmapRenderer.kt`（`AnimationVideoConfig` + `RevealFrameRenderer`）：复用了从静态渲染拆出的 `ShapeRenderer.drawPreparedShape` / `InkRenderer.drawAndroidPath`，完整元素使用缓存 Android Path，中间状态按 `RevealElement.traceSlices` 画部分轮廓与填充透明度；Robolectric NATIVE 测试验证 progress=1 与 `ShapeRenderer.drawBitmap` 像素一致。
- 新增 `AnimationVideoConfig.kt`：720px 短边、1280px 长边上限、尺寸取偶数、30fps、帧数与进度计算；纯 JVM 测试覆盖常见比例与边界。
- 新增 `AnimationVideoExporter.kt`：`MediaCodec`（H.264 / YUV420Flexible）+ `MediaMuxer`（MP4），逐帧 `Bitmap → YUV420`，静音，进度回调（每 3 帧及末帧），可取消并清理临时文件；`VideoSaver.kt` 在 Android 10+ 写入 `MediaStore.Video` 的 `Movies/Geolace`，旧系统走公共 Movies 目录；`ShareUtils.shareFile` 复制到 `cacheDir/exports` 后走 FileProvider 系统分享。
- 预览控制卡新增“保存视频 / 分享”按钮、确定进度条、百分比与“取消”；导出时禁用播放与时长控件，启动导出自动暂停预览；Android 9 及以下走现有存储权限申请。导出完成轻提示“视频已保存”，失败区分保存/分享失败。
- 验证：`AnimationVideoConfigTest` 5 项、`RevealBitmapRendererTest` 3 项、`RevealPlanTest` 同时顺序 1 项与界面测试通过；连接设备 20 项仪器测试全部通过（18 手势 + 2 导出：静音/尺寸/时长/进度，以及 720×720 方形预设）。真机实测示例导出为 776×720、3.000s、H.264、无音轨、30fps；方形预设导出 720×720；保存文件进入 `Movies/Geolace`；分享面板显示 `湖畔习作 副本.mp4`；取消 8 秒导出后无新增文件且缓存临时文件清空。

**阶段 C 执行记录（2027-01-03，前期 + 其余方向）**

- 已实现并持久化全部轻量行为/格式预设，默认保持“依次播放 + 标准节奏 + 原始画幅 + 绘图背景 + 720p + 30fps + 不循环 + 不改写变换副本”，零配置体验不变：
  - `AnimationOrder`：依次播放 / 同时播放。
  - `AnimationTempo`：舒缓（重叠 10%、有效至 93%、`easeInOutCubic`）/ 标准（25%、90%、`easeOutCubic`）/ 利落（42%、88%、`easeOutQuart`）。
  - `AnimationAspect`：原始 / 1:1 / 16:9 / 9:16，同时作用于 Compose 预览取景与 MP4 输出。
  - `AnimationBackground`：绘图背景 / 应用背景（主题 background，导出时将实际颜色写入帧渲染与视频）。
  - `AnimationVideoQuality`：720p / 1080p（短边 720/1080，长边上限 1280/1920，均为偶数）。
  - `AnimationFrameRate`：30 / 60 fps。
  - 循环形式 `AnimationLoopMode`（`RevealCycle`）：不循环 / 正放循环 / 正倒放交替循环 / 正放-擦除循环；预览按选定循环播放，导出始终只生成一组完整循环（不算无限重复）：正放循环导出单次正放，正倒放导出“正放 + 倒放”，正放擦除导出“正放 + 正序擦除”，导出时长随相位数变为 1× 或 2× 单次时长。单元/设备测试验证相位、擦除顺序（先画的先消失）与循环导出时长。注：倒放段曾因 `RevealSample.progress` 与 `RevealPlan.statesAt` 双重反转而表现为正放，现统一由 `phaseProgress` + `statesAt` 单次映射修复。
  - `animationCopyTransition`：Generator 伴生副本变换过渡——把几何/笔画的 Generator 变换拆为 `RevealCompanion`，渲染时从恒等变换按进度插值镜像（经过零轴翻转）、旋转、缩放与偏移，主体和副本同步描线/填充；完成后回退到静态 PreparedShape，保证末帧与静态绘制完全一致。
- 选项入口收在预览顶栏“更多（…）”图标，打开可滚动 `AlertDialog`（播放方式、节奏、画幅、背景、分辨率、帧率与两个 Switch），不改动主控制卡密度；应用级记忆且调整选项不打断当前播放状态。
- **验收**：`RevealPlanTest` 覆盖顺序/节奏窗口与同步揭示、Generator 过渡轮廓与外推插值；`AnimationVideoConfigTest` 覆盖画幅与 1080p 尺寸；`RevealBitmapRendererTest` 覆盖静态末帧一致性（含 Generator 过渡）、自定义背景填充；`AppSettingsTest` 覆盖全部新字段默认值/持久化；`MainActivitySmokeTest` 通过选项对话框切换全部预设并断言设置值、提示文案与方形画布；`AnimationVideoExporterInstrumentedTest` 在设备验证 720p/30fps 采样、720×720 方形预设、以及 1080×1080/60fps/自定义背景视频（含首帧背景像素容差断言）。本机 **127 项** 与设备 **21 项** 测试通过。
- 未纳入：GIF/WebP 动图（无第三方依赖且体积/编码成本较高，MP4 作为唯一视频格式）；逐对象时间线、关键帧、音频、相机轨迹仍保持不做。

## 7. 已确认与待确认决策

1. 入口：已确认放在导出/分享菜单（阶段 A 已实现）。
2. 阶段 B 输出：已实现静音 MP4、H.264、30fps、720px 短边/1280px 长边上限、偶数尺寸；画幅预设已在阶段 C 前期实现；分辨率/帧率档位与背景来源仍待评估。
3. 动画顺序与时长：时长应用级记忆、不写入 `.gmm`；“依次/同时播放”预设已在阶段 C 前期实现并持久化，默认依次。
