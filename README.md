# MobileRVC

Android 端**纯本地、离线**的 RVC 音频转换应用（v2 模型，ONNX Runtime）。

音频解码、特征提取、音高分析与模型推理全部在手机上完成，不上传音频、模型或设备信息。

> 仅支持 RVC **v2**（768 维特征）模型与 `arm64-v8a` 设备。

## 功能

- **模型管理**：导入 `.onnx`（自动识别同批同名 `.index`）、绑定/更换/解绑索引、重命名、删除。
- **推理管线**：HuBERT 特征 → FAISS IVF 索引检索 → RMVPE F0 → 主模型 → 48 kHz 输出。
- **可调参数**：变调、Index Rate、Protect、Median Filter、Envelope Ratio、后重采样、静音跳过阈值。
- **长上下文模式（实验开关）**：8.02 s 窗口取中间 4 s（两个 2 s 块），块间距 1.9 s，提取步长 3.8 s，100 ms 等功率 OLA；一次 HuBERT/RMVPE 提取喂两块。当前假设主模型 `T=200`。
- **接缝处理**：相邻块电平匹配 + 等功率交叉淡化；输出总长严格等于输入。
- **历史记录**：转换记录持久化、试听、进度拖动、保存到本地。
- **性能开关**：索引快速检索、主模型 Session 缓存、XNNPACK、线程数。
- **界面**：主页模型下拉支持搜索与按屏高 45% 限制的独立滚动列表；设置页模型列表按最近使用排序并默认折叠到 3 个。

## 运行要求

- Android 8.0（API 26）及以上，`arm64-v8a`。
- 首次使用需联网下载约 **704 MB** 的 HuBERT / RMVPE 前置模型；下载后可完全离线。
- 自备 v2 `.onnx` 主模型（如需更接近原音色再绑定 `.index`）与你有权使用的音频素材。

## 快速开始

1. 安装 Release APK（见 GitHub Releases）。
2. 首次启动阅读并同意用户协议，按引导下载前置模型。
3. 设置 → 模型管理 → 导入 `.onnx`（同批选择同名 `.index` 会自动配对）。
4. 主页选择模型与音频，调整参数后开始转换；结果在历史记录中试听/保存。

## 构建

环境：JDK 17、Android SDK 35、Gradle 8.9（使用仓库自带 wrapper）。

```bash
# 单元测试
./gradlew :app:testDebugUnitTest

# Debug 包
./gradlew :app:assembleDebug

# Release 包（需自行配置签名，见下）
./gradlew :app:assembleRelease
```

**Release 签名**：仓库不包含任何密钥库或密码。在 `~/.gradle/gradle.properties` 或本机 `local.properties`（已被 `.gitignore` 忽略）中配置：

```properties
RELEASE_STORE_FILE=/path/to/your-release.jks
RELEASE_STORE_PASSWORD=******
RELEASE_KEY_ALIAS=your-alias
RELEASE_KEY_PASSWORD=******
```

未配置时 `assembleRelease` 仍可构建，但产物未签名。

## 项目结构

```text
app/src/main/java/com/yueqianxinxu/mobilervc/
├── audio/      PCM 重采样、RMVPE 前端与音高、RmsEnvelope、PitchContinuity
├── data/       偏好设置、模型/历史编解码、FAISS 索引、前置模型下载
├── domain/     状态模型、用户协议、模型列表策略
├── engine/     ONNX 会话管理、HuBERT/RMVPE/主模型、长上下文转换、接缝拼接
├── logging/    诊断日志
└── ui/         Compose 页面与组件
app/src/test/   164 个 JVM 单元测试（RVC 前处理、拼接、索引、协议、规划器等）
```

更多设计记录见 [`docs/v1.1.8-plan.md`](docs/v1.1.8-plan.md)、[`docs/superpowers/specs/2026-11-14-mobilervc-ui-design.md`](docs/superpowers/specs/2026-11-14-mobilervc-ui-design.md)，版本演进见 [`CHANGELOG.md`](CHANGELOG.md)。

## 合规与使用限制

- 本软件是纯本地离线技术工具，不提供、不预置、不推荐任何声音模型或素材；模型与素材的来源与授权由用户自行负责。
- 生成的音频属于《互联网信息服务深度合成管理规定》所称的**深度合成内容**。在公开平台发布时，必须以显著方式标注 **“AI 生成”或“AI 合成”**，不得删除、篡改或隐匿标识。
- 严禁用于冒充他人、造谣诽谤、诈骗敲诈、伪造证据、侵害他人声音权/肖像权/著作权及其他违法违规用途。
- 完整条款见应用内《MobileRVC 用户协议与免责声明》（版本 2），首次启动必须滚动到底并勾选确认。

## 隐私

- 所有音频处理与推理均在本地完成；没有云端推理服务器，不上传、不收集、不存储、不共享音频、模型与设备信息。
- 唯一联网行为是首次下载开源前置模型（HuBERT / RMVPE）。

## 已知限制

- 仅支持 v2 模型；v1 在导入阶段被拒绝。
- 仅 `arm64-v8a`；低端设备推理较慢。
- 长上下文模式当前假设主模型 `T=200`；普通模式通过模型 `phone` 形状自动适配 T（固定值或动态探测）。
- 音质与口胡程度很大程度取决于输入干声的分离质量。

## 开源许可与致谢

本项目自身以 **Apache License 2.0** 发布，见 [`LICENSE`](LICENSE) 与 [`NOTICE`](NOTICE)。

第三方组件仍遵循各自许可证，包括 RVC（MIT）、ONNX Runtime（MIT）、FAISS（MIT）、Jetpack Compose（Apache-2.0）、Haze、Coil 等，版权归各自作者所有。

## 反馈

欢迎通过 GitHub Issues 反馈问题（请附设备型号、Android 版本与诊断日志）。
