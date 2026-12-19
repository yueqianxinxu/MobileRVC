# MobileRVC UI 阶段设计规格

- 日期：2026-11-14
- 状态：已获产品方向确认，待规格复核
- 范围：Android UI + ONNX Runtime 签名读取/占位张量执行；不包含完整 RVC 音频前处理与后处理

## 1. 目标

构建一个可直接安装运行的 Android 应用 `MobileRVC`，完整呈现 RVC 离线音频转换的界面与交互骨架。转换统一经过黑盒 `RvcEngine` 接口，当前由 `FakeRvcEngine` 模拟状态与耗时；播放、保存仍为 Mock 行为。页面跳转、进度动画、下拉框、滑块、开关、文件选择、背景持久化必须是真实可交互的。

### 成功标准

1. 应用可在 Android 8.0（API 26）及以上安装，目标版本 Android 15（API 35），APK 仅声明 `arm64-v8a` ABI。
2. 主页、历史记录、设置三个页面可完整跳转，系统返回键行为正确。
3. 转换任务产生可见的阶段进度动画，并最终进入完成状态。
4. 自定义背景图可通过系统相册选择、全屏 Crop 展示、重启后仍保留；授权失效时安全回退默认背景。
5. 所有主要界面控件为半透明液态玻璃视觉，默认背景为深色录音棚渐变。
6. 已导入模型支持重命名；新名称立即同步到主页模型下拉框，并在重启后保留。
7. 项目可在本机使用 Android SDK 编译出 debug APK。

## 2. 技术方案

| 项目 | 选择 |
| --- | --- |
| 语言 / UI | Kotlin 2.1.0 + Jetpack Compose（Material 3） |
| 构建 | AGP 8.7.3、Gradle 8.9、JDK 17 |
| 最低 / 目标 SDK | 26 / 35 |
| ABI | `arm64-v8a` |
| 页面导航 | 单 Activity + 密封类页面状态 + `AnimatedContent`，无 Navigation 依赖 |
| 状态管理 | `AndroidViewModel` + `StateFlow<UiState>` + 单向事件 `SharedFlow<UiEvent>` |
| 背景模糊 | Haze 1.5.4，Android 12+ 真实 backdrop blur，旧版本降级磨砂 |
| 背景图片 | Coil 2.7.0 加载 content URI，`ContentScale.Crop` |
| 持久化 | `SharedPreferences`（背景 URI、权限、设置、模型列表） |
| 推理透传 | `RvcEngine` 接口 + 真实 `OnnxRvcEngine`；ViewModel 构造注入，接口只暴露 `RvcInferenceParams` 与 `InferenceState` |
| ONNX | `com.microsoft.onnxruntime:onnxruntime-android:1.17.1`；读取真实输入签名并执行 session.run |
| 文件选择 | Storage Access Framework，不申请全盘存储权限 |

### 强制镜像配置

`gradle/wrapper/gradle-wrapper.properties`：

```properties
distributionUrl=https://mirrors.cloud.tencent.com/gradle/gradle-8.9-all.zip
```

`settings.gradle.kts` 的 `pluginManagement` 与 `dependencyResolutionManagement` 中，以下阿里云仓库必须排在 `google()`、`mavenCentral()` 之前：

```kotlin
maven { url = uri("https://maven.aliyun.com/repository/google") }
maven { url = uri("https://maven.aliyun.com/repository/public") }
```

同时加入 `https://maven.aliyun.com/repository/gradle-plugin` 作为 Gradle 插件备用镜像。

## 3. 视觉系统

### 3.1 色彩

- 默认背景：`#05070B` 到 `#0B0F16` 的深色渐变，叠加薄荷青与紫色径向氛围光。
- 主色：薄荷青 `#5FF5C8`；按钮渐变从 `#79FFD9` 到 `#40D8FF`。
- 辅色：电紫 `#8B7CFF`，仅用于氛围光与次要状态。
- 文字：主文字 `#F4F7FA`，次级文字 `rgba(244,247,250,0.64)`，弱化文字 `0.42`。
- 警示 / 删除：珊瑚红 `#FF6B7A`。
- 自定义图片之上覆盖深色渐变 scrim（顶部 35%、底部 65%），保证玻璃控件和文字的对比度。

### 3.2 玻璃材质

所有主要卡片、下拉框、图标按钮、大按钮外框应用统一玻璃质感：

- Haze backdrop blur 15–20dp（默认 18dp），保留背景细节与折射感；Android 8–11 自动退化为半透明遮罩。
- 低透明度填充（约 2%–6%），让自定义背景图更清晰地透出。
- 1dp 渐变边框：左上高光白 30% → 右下白 5%。
- 顶部内侧高光、左右边缘 specular 与极淡底边内阴影，叠加轻微噪点。
- 圆角 24–32dp，深色柔和投影。
- 主 CTA 在玻璃外框内使用高饱和薄荷渐变、深色文字、柔光呼吸动画。

### 3.3 动效

- 页面切换：水平轻微位移 + 淡入淡出，时长 300ms。
- 变调数字：`AnimatedContent` 弹性过渡，加减按钮提供触感反馈。
- 进度条：`animateFloatAsState` 平滑推进，转换阶段文案切换。
- 播放中：5 条均衡器柱循环跳动，播放进度条推进。
- 控件按压：0.97 缩放 + 高光变化。
- 所有动画遵循系统“移除动画”辅助功能设置时直接跳至终态。

### 3.4 字体

- 使用系统无衬线字体，避免额外字体文件。
- 主标题 30–34sp、Bold；卡片标题 15–17sp、Semibold；说明 12–13sp；数字展示 42–52sp。
- 英文品牌与状态标签增加字距（letterSpacing 1–2sp）。

## 4. 页面规格

### 4.1 主页

顶部：

- 左侧品牌标识（小波形图标 + `MobileRVC` 字标）。
- 右侧两个玻璃圆形按钮：历史记录（History 图标）、设置（Settings 图标）。
- 顶部栏尺寸 56–64dp，安全区适配。

主操作区（居中，宽屏最大宽度 560dp，小屏可滚动）：

1. **模型下拉框**：显示当前模型头像、名称、标签（RMVPE、48kHz）；点击展开玻璃菜单。
2. **音频文件选择**：点击调用系统音频选择器；选择后显示文件名、大小和“更换”入口；显示波形图标。
3. **变调调节器**：高亮玻璃卡片，显示大号 `+0` 半音数字、官方 RVC 范围 -24..+24，左右圆形减/加按钮；下方为可拖拽刻度滑块，轨道、滑块与中间数字均支持左右拖动。
4. **输出格式下拉框**：M4A（默认，AAC 高兼容）、MP3（通用小体积）、WAV（无损）、FLAC（无损压缩）；每个选项有副说明。
5. **开始转换按钮**：超大 64dp 高 CTA，带声波图标。未选音频时禁用并给出辅助文案；已选音频时发光。若已有任务进行中，按钮显示当前任务进度，点击进入历史页。
6. **底部版权**：固定居中显示 `© 2026 跃迁信绪 | B站：跃迁信绪 | 基于 RVC & ONNX 开源构建。`

转换触发后：

- 组装 `RvcInferenceParams`（modelPath、audioPath、pitchShift、pitchAlgorithm、indexRate、protect、outputFormat），调用注入的 `RvcEngine.convert`。
- 新建历史记录，但停留在主页展示推理状态卡：Preparing → Extracting → Inferencing → Success/Error。
- 主页状态卡、CTA 文案、CTA 进度条和历史卡片进度全部由 `InferenceState` 派生，不再使用随机计时器。
- 成功后保存引擎返回的 fake outputPath，Snackbar 提示“转换完成”。
- 失败时历史记录标记为“失败”，主页显示错误状态，并弹出 Android Toast。

### 4.2 历史记录页

- 独立全屏页面，顶部返回按钮、标题和记录数量。
- 列表项内容：
  - 文件名与输出格式。
  - 来源模型、创建时间。
  - 状态胶囊：转换中 / 已完成 / 失败 / 已取消。
  - 转换中：阶段文案、百分比、动态进度条。
  - 已完成：播放、保存到本地、删除三个操作按钮。
  - 播放中：显示旋转/跳动均衡器与模拟播放进度。
- 点击播放为 Mock 播放：图标切换、均衡器动画、进度推进，可暂停/继续。
- 保存按钮写入“已保存”状态并给出 Snackbar；不生成真实 RVC 音频文件。
- 删除立即移除，若任务转换中则取消其协程。
- 空列表显示玻璃空状态卡片和“去做第一次转换”按钮。
- 初次进入有 4 条已完成 Mock 记录；转换中/失败状态只在经过 `RvcEngine` 后产生。

### 4.3 设置页

分组玻璃卡片：

1. **外观**
   - 当前背景缩略预览（默认渐变或用户图片）。
   - 按钮“选择本地图片作为背景”，调用系统相册，获取持久 URI 权限。
   - 按钮“恢复默认渐变”，清除 URI 与权限。
   - 辅助说明“图片将裁切铺满全屏”。
2. **模型管理**
   - “导入模型”按钮，调用系统多文件选择器，接受 `.onnx` 与 `.index`。
   - 至少选择一个 `.onnx`；`.index` 可选。错误扩展名或仅选 index 时给出明确 Snackbar。
   - 已导入模型列表：头像、名称、ONNX/INDEX 标签、重命名按钮、删除按钮。
   - 导入时默认以 `.onnx` 文件名去掉扩展名作为模型名；若名称过长或为空，使用“未命名模型”兜底。
   - 每个已导入模型提供铅笔形编辑图标；点击弹出极简玻璃文本输入 Dialog，支持取消与确认。
   - 确认后立即更新内存状态与 SharedPreferences，主页模型下拉框无需重启即可显示新名称；空名称或纯空白输入时不提交，并在 Dialog 内提示。
   - 模型列表与选中模型持久化。
3. **高级参数**
   - 音高算法下拉：`rmvpe`（高精度，默认）/ `harvest`（兼容性强）/ `pm`（轻量快速）/ `crepe`（神经网络高精度）。本阶段仅提供 UI 选项与持久化，不接推理实现。
   - Index Rate 滑块：0%–100%，默认 75%。
   - Protect 滑块：0.00–0.50，默认 0.33。
   - 数值实时显示并持久化。
4. **全局开关**
   - “开启特征缓存” Switch，默认开启，副说明“加速同一模型的重复转换”。
5. 底部显示版本 `v0.1.0 · UI Preview` 与品牌版权。

### 4.4 背景选择与持久化

- 使用 `ActivityResultContracts.OpenDocument` 选择 `image/*`。
- 立即调用 `takePersistableUriPermission`（只读）。
- URI 写入 SharedPreferences；启动时读取并用 Coil 加载。
- 图片加载失败或权限丢失时回退默认渐变，不清除用户的设置键，待用户重新选择。
- 背景层与内容层分离：背景节点标记为 Haze source，内容卡片使用 haze effect 采样背景。

## 5. 数据模型

```kotlin
data class RvcModel(
    val id: String,
    val name: String,
    val version: String,
    val sampleRate: String,
    val algorithm: String,
    val source: RvcModelSource, // BUILT_IN / IMPORTED
    val onnxUri: String? = null, // imported payload is copied to app-private path
    val indexUri: String? = null
)

enum class OutputFormat(val extension: String, val label: String, val hint: String) {
    M4A("m4a", "M4A", "AAC · 便携与音质平衡"),
    MP3("mp3", "MP3", "兼容性最好 · 体积小"),
    WAV("wav", "WAV", "无损 · 体积最大"),
    FLAC("flac", "FLAC", "无损压缩 · 体积适中")
}

enum class ConversionStatus { CONVERTING, COMPLETED, CANCELLED }

data class HistoryItem(
    val id: String,
    val fileName: String,
    val modelName: String,
    val format: OutputFormat,
    val createdAtLabel: String,
    val status: ConversionStatus,
    val progress: Float,
    val stage: String,
    val isPlaying: Boolean = false,
    val playbackProgress: Float = 0f,
    val isSaved: Boolean = false
)

data class AdvancedSettings(
    val pitchAlgorithm: String = "rmvpe",
    val indexRate: Float = 0.75f,
    val protect: Float = 0.33f,
    val featureCache: Boolean = true
)

data class UiState(
    val screen: Screen = Screen.Home,
    val models: List<RvcModel>,
    val selectedModelId: String,
    val pickedAudio: PickedAudio?,
    val pitchSemitones: Int = 0,
    val outputFormat: OutputFormat = OutputFormat.M4A,
    val history: List<HistoryItem>,
    val settings: AdvancedSettings,
    val backgroundImageUri: String?
)
```

## 6. 状态与事件流

- UI 只通过 `viewModel.onAction(...)` 发送动作。
- ViewModel 更新不可变 `UiState`；Compose 使用 `collectAsStateWithLifecycle` 订阅。
- 一次性反馈通过 `SharedFlow<UiEvent>`：Snackbar、导航、触感事件。
- 转换协程保存在以历史项 id 为键的 Job 表中；删除时取消。
- 播放协程同一时间只允许一个；切换播放项时停止上一个。
- SharedPreferences 写入在 ViewModel 中完成；文本和数值即时写入，模型列表写入 JSON 字符串。
- ViewModel 通过构造函数接收 `RvcEngine`，由 `MainViewModel.factory(engine)` 创建；UI 组合根注入 `OnnxRvcEngine`。
- `RvcEngine.convert` 是唯一推理入口；`InferenceState` 是唯一进度/结果来源。
- `OnnxRvcEngine` 读取 `session.inputInfo` 的真实节点名、`TensorInfo.type` 与 `TensorInfo.shape`；按 FLOAT/INT64 生成全零 Tensor，执行 `session.run`，finally 关闭 Result、Tensor、Session 与 SessionOptions。
- 模型导入会复制 SAF 文件到 app 私有目录，确保 `createSession(path)` 使用真实文件路径。
- Error 通过 `UiEvent.Toast` 展示，Success 通过 Snackbar 展示。
- 模型重命名只修改 `RvcModel.name`，保留 `id`、URI、来源与标签；更新后的列表同时驱动设置页与主页下拉框。
- 选择音频后展示真实文件名；如果系统无法查询，则使用 `已选择的音频` 作为兜底。

### Mock 数据初始化

- 内置 3 个模型：
  - `星野 Hoshi · 女声`，RMVPE，48kHz。
  - `沉川 Chen · 男声`，Harvest，40kHz。
  - `白榆 Elm · 中性`，RMVPE，48kHz。
- 内置 4 条历史记录，全部为已完成状态；新任务的转换进度必须来自 `RvcEngine`。

## 7. 错误与边界处理

- 未选音频点击开始：Snackbar 提示，不创建任务。
- 导入模型时未选 `.onnx`：拒绝导入并提示。
- 相册选择取消：不改变现有背景。
- 背景 URI 失效：默认渐变回退；保留已存设置。
- 重复点击历史/设置导航：状态幂等。
- 删除正在转换的任务：取消协程并从列表移除。
- 同一时刻重复开始：若已有进行中任务，提示并可跳转历史页，不重复创建。
- 模型重命名输入为空或只有空白：不提交，Dialog 保持打开并显示错误提示。
- 重命名不存在的模型 id：静默忽略，不写坏列表。
- 旋转屏幕：主要状态由 ViewModel 持有，不丢失背景、设置与转换任务。
- 列表小屏：内容超出时滚动，不遮挡顶部栏与底部版权。
- 文本过长：文件名单行省略，模型名最多两行省略。

## 8. 项目结构

```text
MobileRVC/
├─ settings.gradle.kts
├─ build.gradle.kts
├─ gradle.properties
├─ gradle/wrapper/gradle-wrapper.properties
├─ gradlew / gradlew.bat
├─ app/
│  ├─ build.gradle.kts
│  ├─ proguard-rules.pro
│  └─ src/
│     ├─ main/
│     │  ├─ AndroidManifest.xml
│     │  ├─ java/com/yueqianxinxu/mobilervc/
│     │  │  ├─ MainActivity.kt
│     │  │  ├─ MobileRvcApp.kt
│     │  │  ├─ MainViewModel.kt
│     │  │  ├─ data/AppPreferences.kt
│     │  │  ├─ domain/Models.kt
│     │  │  ├─ domain/RvcInferenceParams.kt
│     │  │  ├─ domain/InferenceState.kt
│     │  │  ├─ domain/RvcEngine.kt
│     │  │  ├─ engine/OnnxRvcEngine.kt
│     │  │  ├─ engine/FakeRvcEngine.kt (仅测试)
│     │  │  ├─ ui/components/*.kt
│     │  │  ├─ ui/screens/*.kt
│     │  │  └─ ui/theme/*.kt
│     │  └─ res/（主题、图标、字符串、备份规则）
│     └─ test/（纯逻辑单元测试）
└─ docs/superpowers/
```

## 9. 验证

1. `./gradlew :app:assembleDebug` 成功，产出 APK。
2. `./gradlew :app:testDebugUnitTest` 成功。
3. 单元测试覆盖：
   - 输出文件名与扩展名生成。
   - 变调值钳制在 -24..+24。
   - 模型扩展名识别与导入校验。
   - 模型重命名后名称变更、选中项不变，并且持久化 JSON 可正确往返解析。
   - InferenceState 生命周期与 overallProgress 派生结果。
   - FakeRvcEngine 正常流程、fake outputPath 及 modelPath 含 error 时的精确错误消息。
   - RvcModel JSON 的 version/sampleRate 往返与旧 JSON 兼容。
   - OnnxRvcEngine 的真实 session 运行需在 arm64 设备上验收；本机仅完成编译与 APK 原生库打包检查。
4. 静态检查：`./gradlew :app:lintDebug` 无 error（允许已知 warning）。
5. 构建配置核对：targetSdk 35、minSdk 26、arm64-v8a、Tencent wrapper、Aliyun 仓库顺序。
6. 本机无模拟器/真机，不做运行时截图验收；APK 供用户侧安装验证。

## 10. 非目标

- 不实现声码器后处理、Index 检索融合或 Envelope Ratio DSP 公式；这些参数当前只持久化/透传。
- 历史试听与保存按钮仍为 UI 演示。
- 不做账号、云同步、B 站 API、分享功能。
- 不支持 v1，不支持非 arm64 ABI。
- 不做平板专用双栏布局。

## 11. 风险与缓解

- **Haze / Compose 版本兼容**：锁定 Kotlin 2.1.0、Compose BOM 2025.01.00、Haze 1.5.4；若构建失败，降级为纯半透明玻璃组件但保留现有 API 与视觉层次。
- **腾讯云 wrapper 反爬**：本地构建使用已缓存的 Gradle 8.9；用户侧仍按要求保留腾讯云 distributionUrl。
- **自定义背景性能**：Coil 负责采样与内存管理；玻璃模糊限制在卡片区域。
- **SAF 权限失效**：异常回退默认背景，不影响其他功能。

---

## 12. v0.2 全量推理管线补充（已确认实现）

### 12.1 设置与日志
- 音高算法锁定 RMVPE，设置页使用不可点击文本卡片：`当前算法：RMVPE (移动端最优已锁定)`。
- `AdvancedSettings` 新增 `medianFilterRadius=3`、`envelopeRatio=0.25f`、`postResampleRate=0`；全部持久化。
- Post Resample Rate 使用纯数字 OutlinedTextField，提示“0为不重采样”。
- `AppLogger` 单例 + 独立日志页（LazyColumn、复制、清空）；面板仅记录异常/降级警告/未知节点，正常成功不写面板。性能指标写 Logcat 并进入 Success。

### 12.2 前置模型
- 不打包 Assets；首次转换前下载到 `filesDir/premodels`。
- HuBERT 与 RMVPE 各自主源→备用源→直连源重试；文件存在且大于 50 MB 时跳过下载。
- 设置页提供下载进度与 SAF 手动导入。
- 需要 `android.permission.INTERNET`。

### 12.3 导入期签名
- 复制模型到 App 私有目录后，用 OrtSession 读取全部 TensorInfo 的 name/type/shape。
- 使用 AliasPool 定位 phone；末维 256 直接拒绝（暂不支持 v1），768 记为 v2；缺 phone 拒绝导入。
- `ModelSignature` 持久化在 `RvcModel.modelSignature`；模型列表显示 `版本 · 采样率 · 节点数`。

### 12.4 推理管线
1. MediaExtractor/MediaCodec 或 WAV parser → 单声道 float PCM。
2. 线性重采样到 16 kHz 与模型原生采样率。
3. 动态切片 T：
   - `modelSignature.phone` 固定（如 `[1,200,768]`）→ 使用该固定 T。
   - 动态（`[1,-1,768]` / symbolic）→ 默认 500 帧（5 秒）。
   - 音频切片样本数 = T × 160（16k @100fps）；末块补零。
   - 音频秒数 = T / 100。
4. HuBERT 输入 source + 全 false padding_mask，输出 768 维状态；仅 v2。
   - 根据目标 T/2 原始帧数反推 HuBERT 输入样本（2 秒：32000→32320→100 帧；5 秒：80000→80320→250 帧）。
   - 非末块借用下一块前 320 样本，末块补零；兼容奇数帧 hidden pad/mask 不同步问题。
   - 按 RVC 约定 `np.repeat(phone, 2)` → 100 fps、T 帧，并严格校验 `feature.frames == T`。
   - 主模型输出按每块真实 native 样本数裁剪，避免块边界漂移。
5. RMVPE log-mel 前端（16k/1024/160/128 HTK mel）→ ONNX salience → cents 局部加权 → 100 fps F0。
6. F0 音高移位、中值滤波、`1127*ln(1+f0/700)` 分箱，目标帧数 = T，生成 pitch/pitchf。
7. 主模型 Alias Pool：精确名优先，其次最长别名，避免 phone_lengths 被 phone 抢占、pitchf 被 pitch 抢占；失配再做 Float+768→phone 等保守形状猜测；仍未知则全零并写 AppLogger。
8. 核心 phone/pitch/pitchf 缺失或 shape/type 不兼容直接抛错；`phone_lengths` 传实际帧数；`ds` 填 0；`rnd` 填 `[1,192,T]` 标准正态噪声。
9. `session.run` 输出 float PCM 拼接，按原始 native 样本数裁剪。
10. postResample 后写标准 WAV；M4A 尝试 AAC，MP3/FLAC 无封装则回退 WAV + Toast + AppLogger。
11. Success 返回输出路径、音频时长、总耗时、RTF（总耗时/音频时长）、模型版本/节点数/采样率/切片帧数。

### 12.5 动态兜底与失败边界
- 主模型 Reshape/Shape 错误时，从 `Input shape:{1,2,500199}, requested shape:{1,2,501,999}` 反推 baked pad：`500199 - 2*500*500 = 199` → 实际 traced T=200；优先尝试推断值，再尝试 1000；全部失败提示“该模型切片长度未知，不兼容”。
- 固定 shape 模型只使用声明 T，不做其他尺寸重试。
- 48k 主模型 `upsample_rates=[12,10,2,2]` → latent 100 fps；2 秒 200 帧输出 96000 samples，5 段拼成 480000 / 10.000 秒。
- 前置模型合计约 704 MB；低内存设备可能 OOM。
- 用户提供的 HuBERT 备用源实测 404，保留该源并追加 Hugging Face 直连第三源。
- 已用真实 HuBERT、RMVPE 和用户提供的 48k RVC v2 主模型做桌面 ORT 验证；没有 arm64 真机，Android 端完整运行与最终听感未实机验收。