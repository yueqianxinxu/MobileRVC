# MobileRVC 开发记录（Changelog）

> 历史开发日志，保留用于追溯版本演进。发布包通过 GitHub Releases 提供，不随仓库提交；本机路径与签名信息已脱敏。

Android 端 RVC 离线音频转换 App，当前已接入真实 ONNX Runtime 推理管线（v2-only）。

## 版本信息

- 最新版本：1.4.3（versionCode 28），安装包见 GitHub Releases（不随仓库提交）
- Android 8.0（API 26）及以上
- arm64-v8a 设备
- 目标 Android 15（API 35）
- 首次使用需要联网下载约 **704 MB** 的 HuBERT / RMVPE 前置模型
- 下载完成后可离线推理
- 最新 APK SHA256：`670BE376F198F10A1E4EE44095F3917FA5718A4D09C7C7294B5020CDC44876B2`

历史调试包与旧版本 APK 仅保留在作者本机，不随仓库提交。

## Release 发版配置

- 签名：Release 构建从 Gradle 属性或本机 `local.properties` 读取 `RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`；仓库不包含任何密钥或密码。
- 签名方案：`V1 / V2 / V3 = true`，**V4 已关闭**，不产出 `.idsig`。
- 校验命令：

```powershell
apksigner verify --min-sdk-version 23 --verbose dist/MobileRVC-v1.4.3-release.apk
```

- 混淆与压缩：`minifyEnabled true`、`shrinkResources true`，使用 `proguard-android-optimize.txt` + `proguard-rules.pro`；APK 约 **17.21 MB**。
- keep 规则覆盖 `ai.onnxruntime.**`、数据模型（实际在 `domain.**`，同时保留题目要求的 `model.**`）、`RvcEngine` 及所有实现、`engine/data/logging`、Kotlin 协程与 Kotlin metadata；另保留 enum `valueOf/values` 供 `ModelCodec`/`AppPreferences` 使用。
- 设置页底部新增：`本软件基于 RVC (MIT协议) 与 ONNX Runtime 构建，仅供学习交流。`
- Debug 构建保持 `minifyEnabled false`，便于迭代。

## 当前能力

### 特征索引（.index）与 DSP 参数
- **绑定管理**：导入 `.onnx` 时若同批选择了同名 `.index` 会自动配对；设置页每个模型提供「绑定 .index / 更换 .index / 解绑」。
- **维度校验**：v1 期望 256、v2 期望 768；绑定前解析文件头校验，不匹配直接拒绝并提示，不会写入配置。
- **未绑定提示**：点击转换时 Toast “⚠️ 当前模型未加载特征索引，音色还原度可能降低”，但继续推理。
- **超大文件**：`FaissIvfIndex` 使用 `FileChannel.map` 分块（512 MB/块）内存映射，按需读取，不使用 `readBytes`；支持 >2GB 文件。
- **FAISS 解析**：支持 `IndexIVFFlat`（`IwFl`）+ Flat 量化器（`IxF2/IxFI/IxFl`）+ `ArrayInvertedLists`（`ilar`，含 `full` 新布局与 legacy 布局）。
- **IVF 检索**：每帧对聚类中心算 L2/IP 距离取 `nprobe=10` 个簇，在倒排列表内取 Top-8，权重按 RVC 的 `(1/score)^2` 归一化后加权平均。
- **Index Rate**：严格按 `params.indexRate` 混合：`final = rate * retrieved + (1-rate) * original`；为 0 时完全跳过检索与文件加载。
- **Protect**：对照 `pipeline.py`，`protect < 0.5` 时用 `mask = pitchf>0 ? 1 : protect` 在 100 fps 特征上混合索引前特征与最终特征。
- **Median Filter**：对 RMVPE F0 做半径 `params.medianFilterRadius` 的中值滤波，0 跳过。
- **Envelope Ratio**：对照 `change_rms`，按 1 秒窗/0.5 秒 hop 计算输入与输出 RMS 包络，`data *= rms1^(1-rate) * rms2^(rate-1)`。
- **异常兜底**：索引缺失/损坏/维度不符/解析失败一律 `try-catch` 写 AppLogger 后降级为无索引继续推理，绝不闪退。

### 1.4.5 项目许可证改为 Apache-2.0
- 仓库 `LICENSE` 由 MIT 改为 **Apache License 2.0**，新增 `NOTICE` 说明第三方组件许可。
- 设置页底部声明更新为“本软件以 Apache-2.0 许可发布，基于 RVC (MIT) 与 ONNX Runtime 构建，仅供学习交流。”
- RVC、ONNX Runtime、FAISS 等第三方组件仍遵循各自许可证（MIT 等）。
- 版本 1.4.5（versionCode 30）。

### 1.4.4 设置页加入 GitHub 仓库入口
- 设置页底部新增「GitHub 源码与反馈」入口，点击用系统浏览器打开 https://github.com/yueqianxinxu/MobileRVC 。
- 新增 `REPO_URL` 常量与对应单测；其余功能不变。

### 1.4.3 对齐搜索下拉位置
- `Popup(alignment, offset)` 的偏移是**相对父布局**（字段 Box），1.4.2 又叠加了 `boundsInWindow()` 的绝对坐标，等于把原点算了两遍，向右/向下偏移。
- 改为相对偏移：`alignment = TopStart`、`offset = (0, 字段高度 + 8dp)`，水平与字段左缘对齐、宽度等于字段宽度。

### 1.4.2 修复搜索下拉常驻
- 1.4.1 的 `Popup` 只判断了 `searchable`，没有判断 `expanded`，导致进入主页就常驻展开，且点外部只改状态不消失。
- 修复为 `if (searchable && expanded)` 才渲染 `Popup`；非搜索下拉改为 `else if (!searchable)`，避免 `else` 误绑到内部条件。
- 视觉、搜索过滤、列表滚动均不变。

### 1.4.1 修复下拉框闪退（SubcomposeLayout intrinsic 测量）
- **闪退**：`java.lang.IllegalStateException: Asking for intrinsic measurements of SubcomposeLayout layouts is not supported`。M3 `DropdownMenu` 会对内容做 intrinsic 测量，而 `LazyColumn` 基于 `SubcomposeLayout`，二者不兼容；1.4.0 的下拉搜索列表因此崩溃。
- **修复**：搜索版下拉不再使用 `DropdownMenu`，改为自定义 `Popup`（`Alignment.TopStart` + 字段 `boundsInWindow()` 锚定到下方 8dp），内部是 `Surface` + `Column` + `LazyColumn(heightIn(max=45% 屏高 − 搜索框))`；非搜索下拉仍用原 `DropdownMenu`，行为不变。
- 视觉不变：深色半透明底、22dp 圆角、Mint 光标/勾选、阴影与描边保持一致。

### 1.4.0 主页下拉搜索 + 设置页模型折叠
- **主页模型下拉**：顶部新增搜索框（按名称即时过滤，忽略大小写、自动 trim）；列表改为 `LazyColumn` 独立滚动；最大高度 = `screenHeightDp * 45%`（下限 200dp），小屏约 300dp、平板约 500dp，不再占满全屏。
- **设置页模型列表**：按最近选择时间倒序，默认只显示 3 个；底部按钮「展开全部模型 (共 X 个) ▼」/「收起 ▲」，展开用 `expandVertically + fadeIn` 平滑动画。
- **最近使用**：`RvcModel` 新增 `lastUsedAt`（默认 0），**选中模型或开始转换**时写入并持久化；旧 JSON 缺省 0，排序稳定，无迁移风险。
- 纯逻辑抽到 `ModelListPolicy`（排序/折叠/过滤）并单测；主页下拉的搜索仅作用于模型选择，其它下拉不受影响。
- **待真机确认**：M3 `DropdownMenu` 内嵌 `LazyColumn` 已用 `heightIn(max=有限值)` 约束；若个别机型仍报无限高度异常，按计划切换为自定义 `Popup`。

### 1.3.6 协议版本归一化（回滚后的降级保护）
- 实机已同意 v3、而本版本发布 v2，保存值为 3 > 当前版本 2：**不会重复弹窗**（已同意更严格的文本，无需重新同意）。
- 但保存值若不处理，将来重新发布 v3 时 `saved >= 3` 会被判为“已同意”，包括老用户在内部不会再读到新文本。新增 `normalizeAcceptedDisclaimer()`，启动时把保存值**下调为当前版本（3 → 2）**：本次不弹窗，未来升回 v3 时会正常再次询问。
- 纯逻辑函数 + 单测覆盖（3 → 2、当前版本、0、1）。

### 1.3.5 协议回滚到 v2
- 1.3.4 的 12 条规范化协议文本被判定为“太怪”，**整份回滚**为 1.2.2 的《用户协议与免责声明（版本 2）》。
- 回滚范围严格限定在协议相关文件：`domain/Disclaimer.kt`、`ui/components/DisclaimerDialog.kt`、`MobileRvcApp.kt`、`DisclaimerComplianceTest.kt`、`Update110Test.kt`；引擎、规划器、设置页与 1.3.3 逐字节一致。
- `DISCLAIMER_VERSION` 回到 **2**：已同意 v2 的用户不再弹窗；新安装或仍停留在 v1 的用户会看到 v2。
- 交互回到 v2 的实现：不可取消、必须滚动到底、勾选后「同意并继续」才可用；不再有「不同意并退出」按钮。
- 1.3.2/1.3.3 的接缝修复保持不变。

### 1.3.4 用户协议 v3（规范化法务文本 + 强制阻断）——已回滚
- **文本重写为 12 条**：定义与解释、协议主体与生效、软件性质与开源许可、隐私与本地计算、深度合成合规义务（含九项禁止用途）、声音权益与著作权及模型合规、使用资格与未成年人保护、用户陈述保证、免责声明、责任限制与赔偿、协议变更与争议解决、确认与同意。
- **术语依据现行法**：引用《互联网信息服务深度合成管理规定》（深度合成内容定义）、《中华人民共和国民法典》人格权编（声音参照肖像权保护）、《中华人民共和国著作权法》，并采用“格式条款”“承诺”“法律适用”“管辖权”“可分性”“存续条款”等规范表述。
- **格式条款提示义务**：免除/限制责任条款以【】标注，弹窗顶部设【重要提示】，对应《民法典》关于格式条款提示说明的要求。
- **强制阻断链**：返回键与外部点击失效 → 必须滚动至底部（显示阅读进度百分比）→ 勾选才可用 → 勾选后「同意并继续」才可用；另设「不同意并退出」直接结束应用。
- 协议版本升至 3，老用户会重新看到；新增 7 项断言覆盖法务措辞、提示标注与阅读进度。

### 1.3.3 淡化长度按原生采样率换算（覆盖整个重叠区）
- **问题**：1.3.2 把 16 kHz 单位的 `FADE=1600` 直接传给在原生 48 kHz 缓冲区上工作的 `assembleAt`，实际只淡化 **33 ms**，而块间重叠是 **100 ms**；淡化结束后旧块剩余内容被整段覆盖，等于在重叠区中间硬拼接。
- **修复**：新增 `LongContextPlanner.fadeSamplesAt(nativeSampleRate)`，48 kHz → **4800**、44.1 kHz → **4410**、16 kHz → 1600，使淡化长度**恰好等于原生重叠长度**；并新增测试断言 `fade == nativeBlock − nativeStep`。
- **fade 长度 A/B（真实分块，1.9 s 几何）**：

| fade | 电平差中位 | 最差 | 爆音中位 | 爆音 p95 | 最大起伏 |
|---:|---:|---:|---:|---:|---:|
| 480（旧 10 ms） | −0.97 dB | −17.9 | 0.087 | 0.380 | +3.09 dB |
| 1600（1.3.2 的 33 ms） | −0.21 dB | −15.9 | 0.087 | 0.403 | +2.89 dB |
| **4800（覆盖重叠）** | **−0.74 dB** | **−15.6** | 0.087 | 0.403 | **+2.84 dB** |

覆盖整个重叠区不会引入等功率鼓包，指标与短淡化持平或更好。

### 1.3.2 修复 1.3.0/1.3.1 的接缝爆音与 200 ms 凹陷
- **根因**：C 方案把两个 2 秒块按 `s`、`s+2.0s` 首尾相接写入（重叠 0），但 `ChunkAssembler` 对每个块起点都会做交叉淡化。没有重叠时，新块第一个样本权重为 0、前一个样本仍是满电平 → **先瞬间掉到 0（爆音），再花 200 ms 淡入（凹陷）**；同一时刻旧块也没有被淡出。
- **实测（用户 wav / 桌面复现 / 修正版 / A）**：内部接缝电平差 `−4.4 / −3.8 / +0.0 / −1.2 dB`，爆音中位 `0.529 / 0.626 / 0.097 / 0.102`，爆音最大 `3.27 / 1.97 / 1.31 / 1.95`。
- **修复**：块间距改为 **1.9 s（30400 样本）**，即两个 2 秒块保留 100 ms 重叠；提取步长保持 **3.8 s**。这样每个块起点都有真实的 100 ms 尾巴可供等功率混合，接缝网格为 1.9 s，与 A 的 OLA 完全同构。
- **代价/收益**：提取次数仍为 58，主模型块数 115（与 A 相同）；桌面耗时 480 s vs A 483 s；LTAS 余弦 0.99972，RMS 0.1516 vs 0.1509。
- 新增规划器测试：任意相邻块的重叠必须 ≥ FADE，防止再次出现“无重叠却淡化”的几何错误。

### 1.3.1 删除死开关 + 长上下文接入 Session 缓存
- **删除“开启特征缓存”**：该开关只有 UI/SharedPreferences，没有 `RvcInferenceParams` 字段与任何缓存实现，对固定模式和长上下文都从未生效；本次从 `AdvancedSettings`、`UiAction`、偏好读写与设置页全部移除，旧偏好键残留无害。
- **长上下文接入主模型 Session 缓存**：`withMainSession` 改为泛型返回，`runLongContext` 不再用普通 `withSession`；开启“主模型 Session 缓存”后，长上下文同样复用主模型 Session，省去每次转换约 **1.5 秒**的初始化（只省一次初始化，不减少每块推理时间）。
- 未改算法、规划器与采样链路。

### 1.3.0 长上下文改为 C 居中（8.02 s / 4 s / 3.8 s）
- **提取结构**：8.02 秒窗口取中间 4 秒，切成两个 2 秒块连续推理，步长 3.8 秒，200 ms 等功率 OLA；一次 HuBERT/RMVPE 提取喂两块，F0 与特征在内部 2 秒边界连续。
- **T 仍固定 200**：未改 `MainModelFramePlanner`、未改引擎 T 解析；长上下文与 1.2.3 一样只对 T=200 模型可用，不引入动态适配风险。
- **F0 矩阵（3 首全曲，纯 RMVPE）**：C 居中 P95 **0.005** 半音、最大 5.66、接缝残差≈0；A 为 0.015 / 12.02。提取量 C 是 A 的 40%。
- **桌面全曲 A/B（含主模型）**：LTAS 余弦 **0.99942**、RMS 完全一致、接缝余弦 p95 **0.9575**（A 0.9263）、总长一致；C 411 s，A 483 s。
- **代价**：主模型调用次数不变（仍每 2 秒一次），随机噪声接缝数量不变；噪声模式 A/B 已证明独立/连续/零噪声对音色几乎无影响。

### 1.2.3 收尾：动态版本号 + 真机结论
- **设置页底部版本号不再写死**：改为读取已安装包的 `versionName`（例如 `v1.2.3 · Release`），读取失败时回退为 `Release`。
- **长上下文开关文案**：改为“开启后音质改善极佳，但耗时增加约 50%，建议充电时使用。”
- **真机听感结论**（用户反馈）：长上下文模式下长音极平滑不飘，旧版偶发偏移的短音也稳定；剩余少量口胡来自输入干声分离质量（混响/残留伴奏），非软件缺陷。**算法冻结，不再调整。**
- 功能冲突静态核对：长上下文 + 静音跳过（子帧 VAD）、快速索引、XNNPACK/线程、后重采样/RMS 均按同一参数链路生效；长上下文路径使用独立 Session，不复用主模型缓存（缓存开关在该模式下不生效，无副作用）；协议版本保持 2，1.2.2 用户不会重复弹窗。

### 1.2.2 合规协议升级 + 内存审计修复
- **《用户协议与免责声明》重写为版本 2**：明确纯本地离线、非商业；用户对生成内容及后果承担全部责任，开发者不承担任何连带责任；用户须保证模型/索引/素材授权；醒目提示《互联网信息服务深度合成管理规定》与“AI 生成”标识义务；按“现状”提供、不担保设备与数据；适用中国法律。
- **强制确认 UI**：必须滚动到协议底部，勾选框才可用；勾选后“同意并继续”才可用。协议版本升级，老用户会重新看到。
- **内存审计修复**（非泄漏，属浪费）：长上下文模式不再构建固定 2 秒切片数组（省约 14 MB）；10 秒切片与中间 2 秒缓冲改为转换器内复用（降低每窗约 0.77 MB 的 GC churn）。
- 审计结论：HuBERT/RMVPE/主模型的 `OnnxTensor` 均在 `finally` 关闭；索引在 `finally { index?.close() }` 中关闭且 `close()` 幂等、best-effort unmap；`stopPlayback()` 释放 MediaPlayer；`onCleared` 取消推理并关闭缓存 Session。

### 1.2.0 长上下文模式（实验，默认关闭）
- **长音偏音修复**：每段取 **10.02 秒上下文**（窗口前 4.00 秒），只推理**中间 2 秒**。主模型仍 200 帧（HuBERT 50 fps 的第 200–299 帧 ×2 = 100 fps 的 400–599 帧）。
- **步长 1.90 秒**，与 1.1.9 的 100 ms 接缝重叠一致；偏移按 `(s − slice_start)/320` 计算，开头 4 秒自动用 0–199 而不是写死 200。
- **VAD 升级**：只判中间 2 秒，切成 20 个 100 ms 子帧；**任一子帧**的峰值或 RMS 超过用户阈值就处理，避免吞掉半静音起音。阈值完全由用户设置，无内置下限。
- **尾部**：切片不足 10.02 秒时补零；生成结果按真实剩余长度裁剪；最后一块 `phone_lengths` 传真实帧数。
- **默认关闭**；关闭时走 1.1.9 原路径。开启后耗时约 **+15~25%**，低配设备建议关闭。
- **全曲四组对抗实测**（217 秒，真值 / 手机 2 秒 / 电脑 10 秒 / 手机 10 秒）：

| 组 | 长音平均偏差 | 长音 p95 | 短音平均偏差 |
|---|---:|---:|---:|
| A 手机 2 秒 | 0.074 | 0.290 | 0.200 |
| B 电脑 10 秒 | 0.027 | 0.092 | 0.168 |
| C 手机 10 秒 | **0.035** | **0.108** | 0.199 |

长音偏差从 A 的 0.074 降到 C 的 0.035（接近电脑版 0.027），短音没有明显恶化；四组均无整曲漂移。坐标系验证：正确截取与真实短上下文余弦 0.4453，错误截取（100 fps 200–299）仅 0.0009。

### 1.1.9 抗混叠重采样 + 100 ms 接缝
- **输入重采样改为 Kaiser 窗 sinc（带限）**：旧实现是线性插值，44.1 kHz→16 kHz 时把 8–22 kHz 折叠进 4–8 kHz；实测同一段音频 **6–8 kHz 能量是正确抗混叠的 4.09 倍**。新实现 cutoff 跟随较低采样率，14 个过零点 + Kaiser β=8，边缘钳位并归一化权重（常量信号不会边缘塌陷）。
- **接缝重叠 10 ms → 100 ms**：桌面两段各 20 秒的扫描显示，接缝音高残差从 0.53 半音降到 0.30–0.35，电平凹陷从 0.686（−3.3 dB）升到 0.969；500 ms 无进一步收益。代价是块数 +3~5%。
- **RMS 包络中心对齐未做**：电脑版用 `librosa` 的 `center=True`（边缘零填充），语义上更“对齐 PC”，但边缘会人为压低增益，且实测影响很小，不算音质改进，故不做。
- 新增测试：10 kHz 抑制（输出 < 输入 2%）、1 kHz 通带平坦、16→48 kHz 上采样、常量无边缘塌陷、100 ms 接缝长度与阶跃。

### 1.1.8 接缝重叠相加（时长精确 + 无凹陷）
- **改为重叠切片 + 重叠相加（OLA）**：切片步进取 2 s − 10 ms，相邻两块真实重叠 10 ms；接缝用**电平匹配 + 等功率**淡化，输出缓冲区长度恒等于输入采样数，**不可能再累计漂移**。
- 桌面真实人声预验证（40 秒、19 个接缝，真实 HuBERT/RMVPE/主模型）：

| 拼接方式 | 频谱连续性 | 接缝电平比 | 接缝阶跃 |
|---|---:|---:|---:|
| 1.1.7 硬接 | 0.9223 | 1.299 | 0.2833 |
| 等功率（无电平匹配） | 0.9576 | 1.326（过冲 +2.4 dB） | 0.0534 |
| 电平匹配 + 线性 | 0.9527 | 0.833（凹陷 −1.6 dB） | 0.0537 |
| **电平匹配 + 等功率（发布）** | 0.9542 | **0.985（≈0 dB）** | **0.0534** |

- 新增 `[接缝] 块数=… 最大跳变=… 平均跳变=… 本底=…` 遥测日志，可在真机直接确认接缝质量。
- 块数增加约 0.5%（217 s 从 109 → 110），耗时基本不变。
- 附带实验数据：0.5 s 左上下文 / 0.1 s 预热只带来 +0.0017 频谱收益，代价 +5.8%，**未纳入默认**，留作后续实验项（见 `docs/v1.1.8-plan.md`）。

### 1.1.7 修复输出总时长累计变短
- **根因**：`ChunkAssembler` 的 overlap 淡化每拼接一个 chunk 就吞掉 `fadeSamples`，109 个 2 秒 chunk 产生 108 个接缝 × 10 ms = **1.08 秒**，所以整首歌会越来越短；这不是采样率或编码问题。
- **实测**：原始 `217.05882 s`（44.1 kHz 立体声）→ 旧输出 `215.97881 s`（48 kHz 单声道），差值 `1.08001 s`，与 108 个接缝完全吻合。
- **修复**：接缝改为**边界内平滑**：只把上一块的尾部向下一块头部靠拢，下一块仍写入真实时间位置；输出长度严格等于输入，不再累计漂移。
- 新增 `[时长] 输入=… 输出=… 差=…` 诊断日志和 100 chunk 长音频长度回归测试。
- 注意：输出是 48 kHz 单声道、原始是 44.1 kHz 立体声，这是 App 的正常行为；请用 DAW 重采样后对齐，时长应一致。

### 1.1.6 性能设置归并
- 将 **CPU 后端（默认/XNNPACK）** 和 **CPU 线程数** 从“高级参数”移入 **“性能与实验开关”**，和特征缓存、索引检索优化、主模型 Session 缓存放在一起。
- XNNPACK 选择继续使用带选中底色、边框、勾选的胶囊，并显示“当前：默认 CPU / XNNPACK”。
- 仅 UI 归并，默认值和推理行为不变。

### 1.1.5 索引快路径、Session 缓存与屏幕常亮
- **索引检索优化（实验开关，默认关）**：新增 `searchInto` 复用距离/ID/向量缓冲，Top-8 不再每帧复制 8×768；粗聚类改为“查询模长 + 聚类模长 - 2·点积”。nprobe 保持不变，真实索引 ID 与 faiss 结果完全一致。JVM 实测 100 帧 431.8 ms → 426.4 ms（约 1.2%，收益有限，故默认关）。
- **主模型 Session 缓存（实验开关，默认关）**：开启后跨转换复用主模型 Session，省去约 1.5 s 初始化；代价是约 115 MB 常驻内存。删除模型、切换模型或 ViewModel 销毁时会关闭缓存；转换进行中会等待当前 chunk 结束再释放。
- **推理期间屏幕常亮**：转换开始时设置 `keepScreenOn=true`，完成/失败后恢复；避免息屏降频导致 RTF 明显变慢。仅 App 在前台时有效，切到其他 App 后系统仍可能息屏。
- **CPU 后端选择更清晰**：默认/XNNPACK 改为带选中底色、边框和勾选的胶囊，并显示“当前：默认 CPU / XNNPACK”；8 Gen 2 实测 XNNPACK 更慢，默认仍为 CPU。
- 设置页新增两个实验开关，位置：设置 → 性能与实验开关。

### 1.1.4 CPU 性能基线与开关
- **分阶段性能日志**：诊断页新增 `[性能]`，记录 Session 创建、HuBERT、索引检索、RMVPE、主模型、编码耗时，以及静音块数量。
- 设置页新增实验性 **CPU 后端（默认 CPU / XNNPACK）** 与 **CPU 线程数（0=自动）**；默认仍是 CPU + 自动线程。
- **Snapdragon 8 Gen 2 / 16 GB 实测**（每 2 秒 chunk，3 次中位数）：
  - 主模型：CPU auto **2139 ms**；XNNPACK 2411 ms；4 线程 2164 ms；6 线程 3178 ms；8 线程 3733 ms
  - RMVPE：CPU auto **222 ms**；XNNPACK 222 ms；6 线程 397 ms
  - HuBERT：CPU auto **299 ms**；XNNPACK 299 ms；6 线程 453 ms
  - 结论：**本机默认 CPU/自动线程已最优，XNNPACK 与 6/8 线程更慢**；因此不把 XNNPACK 设为默认，只保留为实验对比。
- 主模型是最大瓶颈（约 2.1 s/2 s chunk），下一步优先级：索引检索分配优化、主模型 Session 缓存、必要时模型量化；不再在 EP/线程上做无效调整。

### 1.1.3 历史持久化与参数提示
- **历史记录持久化**：转换开始、完成、失败、删除、保存到本地、ViewModel 销毁时写入 `SharedPreferences`（最多 100 条）；杀进程/划掉后台后重启可恢复。
- 启动恢复时：
  - 仍为 `CONVERTING` 的记录标记为“已中断”；
  - 完成但输出文件已不存在的记录自动丢弃；
  - `isPlaying` / 播放进度重置，避免恢复出不可播放的正在播放状态。
- **参数提示修正**：Protect 明确“0.5 表示关闭保护”；Index Rate 明确“1.0 会完全使用检索特征，推荐 0.6–0.8”；Median 提示“RMVPE 下推荐 0–3，5–7 会抹平颤音/滑音”。Median 默认仍为 **3**。
- **接缝交叉淡化从 5 ms 延长到 10 ms**，进一步降低残余电音；~~每接缝缩短约 10 ms（整首约 0.4–0.5%）~~（该累计缩短已在 1.1.7 修复）。

### 1.1.2 静音灵敏度与接缝
- **静音跳过灵敏度可调**：设置页新增 `Silence Skip`，范围 **-80 ~ -30 dBFS，5 dB 一档**，默认 **-65**；阈值越高越容易把整块判为静音。人声通常高于 -20 dB，清唱建议 -60~-50，-80 只跳近零。
- 判定同时使用 RMS 与 peak（peak 比 RMS 高 20 dB），避免单个点击声把静音块误判为有声；短尾块只统计实际有效样本，不再被零填充误判。
- 跳过的整块输出**数字静音**（不是原始音频），避免把未转换的原声/混响尾音混进结果；首尾通过 5 ms 交叉淡化过渡。
- **切片接缝交叉淡化**：主模型输出按 5 ms 线性重叠交叉淡化拼接，实测 2 秒边界跳变从 0.26 降到约 0.01；~~代价是每接缝缩短约 5 ms~~（累计缩短已在 1.1.7 修复，现改为边界内平滑、总时长不变）。
- 成功信息中的“音频时长”改为实际输出长度，避免与交叉淡化后的文件长度不一致。
- 1.1.1 的索引释放、取消、Context、缓存清理等修复全部保留。

### 1.1.1 静音门控与内存泄漏修复
- **整块静音跳过**：默认 RMS ≤ -65 dBFS 且 peak ≤ -45 dBFS 时跳过 HuBERT / RMVPE / 主模型与索引检索；阈值可在设置页调整。
- **时间轴不变**：静音切片直接旁路原始 native 音频段（不是写零），保留底噪、避免硬切点击；输出长度仍严格等于 `chunkNativeLengths`。
- **特征对齐**：`features` / `pitches` 使用可空占位；`PitchContinuity.smoothChunksWithSilence` 会跨过静音块寻找前后有效块做音高校正；全曲静音时直接输出原始音频，不再因 `主模型没有输出音频` 失败。
- **诊断日志**：输出 `[静音] 跳过 x/N 块，旁路原始音频`，每块音高日志对静音块标记“静音跳过”。
- **索引 mmap 释放**：`FaissIvfIndex.close()` 现在清空映射引用并 best-effort 调用 Cleaner unmap；`runFullPipeline` 在 `finally` 中关闭索引，`bindIndex` 改用只读 header 的 `validate()`，不再为校验映射整个 1 GB 文件。
- **取消可生效**：HuBERT / RMVPE / 主模型每个分块前检查 `ensureActive()`；取消/退出 Activity 后不再继续跑完整个音频，最多停在当前分块。
- **Context / 缓存**：`OnnxRvcEngine`、`AudioDecoder` 统一保存 `applicationContext`；Coil 请求改用 application context；删除模型时清理 `resolvedFrames` 与 `ModelFrameCache`；下载/导入不再把 `CancellationException` 当失败；AppLogger 单条 stack trace 截断到 8 KB。
- **索引校验**：`FaissIvfIndex.validate(path, dim)` 只读文件头/量化器/维度，不产生 mmap；真实 135 MB 索引验证通过。

### 1.1.0 体验与稳定性
- **免责协议**：首次启动弹出不可取消的 Dialog，完整条款滚动展示，必须点「同意并继续」才能进入；接受版本写入 `SharedPreferences`，条款升级后可再次弹出。
- **诊断日志**：日志页新增「异常 / 诊断 / 全部」筛选；诊断通道记录 `[透传验证]`（Index Rate、Protect、Median、Envelope、索引路径与维度）、每块检索命中/余弦/混合改变量、每块 F0 中位数与相邻块半音差，最多 1000 条，可分类复制。
- **音高连续性**：RMVPE 逐块结果在送入主模型前做跨块校正——只处理“前后块一致 + 本块稳定 + 偏差 0.45–2.5 半音”或整块八度错误；真实转调/渐进音高不处理；F0 帧对齐由“线性拉伸”改为裁剪/末帧填充。
- **进度条拖拽**：历史记录播放条支持点击定位与横向拖拽预览，松手后调用 `MediaPlayer.seekTo()`；拖动中显示“拖动中”，播放/暂停状态保持。
- **导入健壮性**：删除模型会同时删除私有 ONNX 与 `.index` 文件并取消该模型正在进行的推理；绑定 `.index` 前用 `StatFs` 预检剩余空间；前置模型导入校验 ONNX 文件头（`0x08`）与 50 MB 下限，并明确提示被跳过/无效的文件名；启动时清理已失效的索引路径。

### 推理
- `onnxruntime-android:1.17.1`，APK 内包含 `libonnxruntime.so` 与 `libonnxruntime4j_jni.so`。
- 导入期读取真实 ONNX 输入节点名称、shape、type，并持久化 `ModelSignature`。
- 只支持 v2：`phone` 末维必须是 768；v1 直接提示“暂不支持 v1”；缺少 phone 节点拒绝导入。
- 主页模型与设置模型列表显示：`版本 · 采样率 · 节点数`。
- 双管线音频处理：MediaExtractor/MediaCodec 解码 → 16 kHz 与模型原生采样率双重重采样 → **按主模型 T 动态切片**（秒数 = T / 100）。
- **切片长度 T 的三级绑定（只探测一次）**：
  1. **导入即定值**：`phone` shape 固定（如 `[1,200,768]`）时，直接把 T 写入 `RvcModel.inferredT` 并持久化，转换时零探测。
  2. **首次转换探测**：仅当 `inferredT == null` 且 shape 动态（`-1`/symbolic）时，用全零张量对主模型做一次形状探测；Reshape 错误会反推真实 T（如 `500199 - 2×500² = 199` → T=200）。探测 Session 在 `try/finally` 中立即关闭，不驻留内存。
  3. **后续转换**：ViewModel 直接传 `model.inferredT`，引擎第一步命中，**不加载额外 Session、不探测**；同模型第二次转换、第 2/3 个分片均不会重试 500。
  - 解析成功后回写 `inferredT` 到模型配置（模型 ID 维度隔离），并写入进程内/磁盘兜底缓存。
- **进度文案**：探测阶段显示“正在分析模型特征...”；锁定后推理阶段显示“主模型极速推理中...”。
- HuBERT：`source + padding_mask`，真实提取 768 维、50 fps 内容特征。
  - 按目标 T/2 原始帧数反推 HuBERT 输入样本数（例如 2 秒切片 `32000 → 32320 → 100 帧`）；非末块借用下一块前 320 个样本，末块补零。
  - 兼容该 ONNX 导出的奇数特征帧缺陷（内部 hidden pad 与 mask 不同步），保证 `featureFrames == T/2`。
  - 按 RVC 训练/推理约定 `np.repeat(phone, 2)` → **100 fps、T 帧**，严格与主模型 T 一致。
- RMVPE：真实 log-mel 前端（16 kHz / n_fft 1024 / hop 160 / 128 mel）→ ONNX salience → cents 映射 → 局部加权平均 → **100 fps F0**。
- F0 后处理：音高移位、中值滤波、`f0_mel = 1127 * ln(1 + f0/700)` 量化分箱，生成 `pitch` 与 `pitchf`，目标帧数 = T。
- 主模型输入使用 Alias Pool + 形状盲猜 + 全零兜底：
  - phone: `phone/hubert/features/content/feat`
  - pitch: `pitch/f0/pitch_coarse/midi`
  - pitchf: `pitchf/f0_continuous/f0_float/pitch_continuous`
  - rnd: `rnd/noise/noise_input/z`
  - ds: `ds/spk/speaker/sid/speaker_id`
  - lengths: `phone_lengths/lengths/input_lengths`
- 核心节点 `phone/pitch/pitchf` 无法匹配或形状不匹配会直接抛错；未知节点全零并写 AppLogger。
- 主模型张量约定：
  - `phone`：T × 768
  - `pitch` / `pitchf`：T，100 fps
  - `phone_lengths`：**实际帧数**（不是 0；0 与真实长度的输出完全不同）
  - `ds`：0（当前模型 speaker id）
  - `rnd`：`[1,192,T]` 标准正态噪声
- 每个切片调用主模型推理，输出 float PCM 按真实 native 长度裁剪后拼接，final post-resample 后写文件。
- WAV 使用标准 44 字节头、16-bit PCM、模型原生采样率。
- M4A 尝试 AAC 编码；MP3/FLAC 无可用封装时回退 WAV，并 Toast + AppLogger 记录。
- 输出成功消息包含：输出文件、音频时长、总耗时、RTF、模型版本、节点数、采样率。
- 全局 try-catch，异常写入 AppLogger 并通过 Toast/Error 状态反馈。

### 设置页
- 音高算法锁定为 RMVPE：不可点击文本卡片 `当前算法：RMVPE (移动端最优已锁定)`。
- Index Rate：0.0–1.0，默认 0.75。
- Protect：0.0–0.5，默认 0.33。
- Median Filter Radius：0–7，整数，默认 3。
- Envelope Ratio：0.0–1.0，默认 0.25。
- Post Resample Rate：仅数字输入，默认 0，提示“0为不重采样”。
- **恢复默认参数**：高级参数卡片右上角「恢复默认」按钮一键重置 Index Rate 0.75、Protect 0.33、Median Filter Radius 3、Envelope Ratio 0.25、Post Resample Rate 0，立即更新 UiState、写入 SharedPreferences，并 Toast “已恢复默认参数”；`inferredT`、模型选择、特征缓存等无关配置不受影响。
- 前置模型：下载/重试、手动 SAF 导入（文件名需包含 `hubert` 或 `rmvpe` 的 `.onnx`，≥50 MB）、每项就绪状态、下载进度。
- 模型列表：签名展示、重命名、删除。
- “查看异常日志”入口。

### 日志
- 独立日志页，LazyColumn 展示时间、等级、消息、stack trace。
- 「异常」：ERROR/WARNING 与降级事件；「诊断」：参数透传、检索与音高统计；「全部」合并展示。
- 一键复制当前分类、清空；最多保留 1000 条。
- 性能指标仍写入 Logcat，并进入 Success 文本。

### UI
- 深色录音棚渐变背景、自定义相册背景（Crop、持久 URI 权限）。
- Haze 液态玻璃卡片、18dp 模糊、30%→5% 渐变边缘、内高光与噪声。
- 主页：模型、音频、-24~+24 可拖拽变调、输出格式、大按钮、版权。
- 历史、设置、日志独立页面；返回键与转场。
- 前置模型下载失败多源自动切换。
- 音频选择卡片下方高亮警告：“⚠️ 请务必选择已分离的纯人声/清唱音频！本软件不包含去伴奏功能。”

### 真实进度阶段
- 0%–20%：正在解码与重采样音频...（动态模型首转会插入“正在分析模型特征...”）
- 20%–50%：正在提取 HuBERT 特征与 RMVPE 音高...
- 50%–90%：主模型极速推理中...
- 90%–100%：正在编码与拼接音频文件...
- 统一由 `InferenceStageText` 提供文案，代码/UI 中已移除“分离人声”、UVR 等不存在的步骤。

### 历史、保存与播放
- 转换成功时 `InferenceState.Success` 同时携带真实 `outputPath` 与展示 metrics；历史项保存真实文件路径。
- “保存到本地”使用真实文件：
  - Android 10+：MediaStore Downloads，写入 `Download/MobileRVC`。
  - Android 8/9：直接复制到公共 Download/MobileRVC，并请求 `WRITE_EXTERNAL_STORAGE`（maxSdk 28）。
  - 成功提示：“✅ 保存成功！文件已保存至 Download/MobileRVC 目录”。
- “播放/暂停”使用 Android MediaPlayer 读取历史项真实 `outputPath`，显示真实播放进度；播放时图标为暂停，再次点击暂停，再点继续。
- 不再注入演示历史或内置演示模型；启动时 `ModelSanitizer` 清理 `星野/沉川/白榆`、builtin、路径不存在的模型。
- `allowBackup=false`、`fullBackupContent=false`，并配置全排除的 `dataExtractionRules`，避免卸载重装恢复幽灵数据。

## 技术栈

- Kotlin 2.1.0 / Jetpack Compose Material 3
- Haze 1.5.4 / Coil 2.7.0
- ONNX Runtime Android 1.17.1
- AGP 8.7.3 / Gradle 8.9 / JDK 17
- compileSdk 35 / targetSdk 35 / minSdk 26
- ABI：仅 `arm64-v8a`

## 国内镜像

- Gradle Wrapper：腾讯云 `https://mirrors.cloud.tencent.com/gradle/gradle-8.9-all.zip`
- Maven：阿里云 `google` / `public` / `gradle-plugin` 位于 `google()`、`mavenCentral()` 之前。

Wrapper 下载链路已实测成功。

## 构建

```powershell
.\gradlew.bat :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

## 前置模型

- HuBERT：`filesDir/premodels/hubert_base.onnx`
- RMVPE：`filesDir/premodels/rmvpe.onnx`
- 下载源：
  - HuBERT：主 hf-mirror、用户提供的备用源、Hugging Face 直连
  - RMVPE：主 hf-mirror、用户提供的备用源、Hugging Face 直连
- 用户提供的 HuBERT 备用源 `skytnt/hubert-base-onnx` 实测 404；代码仍保留该源，追加了直连作为第三源。
- 文件已存在（>50 MB）时不再联网。
- 也可以在设置页“手动导入前置模型”选择两个 ONNX 文件。

## 已知边界

- 主模型 ONNX 直接输出波形，不再经过额外声码器；不同导出模型的质量差异较大。
- Index Rate、Protect、Envelope Ratio、Median Filter 已按官方 RVC 公式接入 DSP，并可在诊断日志中核对实际值。
- `phone_lengths` 使用实际帧数；`ds` 填 0；`rnd` 使用标准正态分布。
- 动态 shape 负维度除时间轴外用 1 构造；其他未知输入节点按 shape/type 填零。
- 主模型按 T 帧切片；标准 RVC PC 导出若 baked 相对位置 pad，会通过 Reshape 错误反推实际 T，而不是把 200 写死。
- MP3/FLAC 编码器通常不可用，失败会回退 WAV。
- 导入模型的采样率使用目录默认 48kHz；v1 不支持。
- 已在 Snapdragon 8 Gen 2 / Android 16 真机完成 ORT 主模型/RMVPE/HuBERT 基准和 v1.1.5 启动验证；完整转换听感、索引 mmap/unmap、MediaStore 保存仍需实机验收。
- 两个前置模型合计约 704 MB，低内存设备可能存在 OOM/耗时风险。
- 绑定 `.index` 时会复制到 App 私有目录（`files/models/<uuid>.index`），超大索引会额外占用同等空间；绑定成功后原位置文件可删除。
- SAF 无法枚举所选文件的同目录兄弟文件，因此“同名自动配对”只在一次多选 `.onnx` + `.index` 时生效；单独导入 `.onnx` 后请在设置页手动绑定。
- 索引检索每帧遍历 `nprobe=10` 个倒排列表，1 GB 级索引在手机上会增加耗时；这是保证音色还原度的必要成本。
- 音高跨块校正只处理内部切片；首尾切片与仅 2 块的短音频不触发校正。
- 静音门控默认阈值 -65 dBFS（可调 -80~-30，5 dB 一档，同时带 peak 高 20 dB 的保护）；高敏可能把气声/弱辅音也判为静音，请按素材调整。
- 静音块输出数字静音，不保留原始底噪/混响尾音；接缝在边界内做 10 ms 平滑，**不再改变总时长**。
- 1.1.7 起接缝平滑不再累计缩短音频；成功信息里的音频时长与实际文件一致。
- `MappedByteBuffer` 的 unmap 依赖 `sun.misc.Unsafe` 的 best-effort 调用；部分 Android 版本/ROM 会阻止该私有 API，此时只能清空引用并由 GC 回收，建议真机观察 direct memory。
- 取消在分块边界生效；单次 ONNX Runtime 调用本身不可中断，最坏会等当前分块结束。
- 免责协议为开发者草拟文本，不构成法律意见；正式公开发布前建议按目标地区法律复核。
- 诊断日志保存在内存中，进程结束后清空；需要反馈时请先复制。
- 历史记录持久化最多保留 100 条；启动时自动丢弃输出文件已丢失的完成项，进行中的任务标记为“已中断”。
- 索引快路径在本机 100 帧实测仅约 **1.2%** 提升（431.8→426.4 ms），因此默认关闭，只作为实验开关；真实索引 Top-8 ID 已回归验证与 faiss 一致。
- 主模型 Session 缓存默认关闭；开启后常驻约 115 MB，8 GB 以下机型建议保持关闭。
- 屏幕常亮依赖 `keepScreenOn`，只在 App 前台有效；切到其他应用后系统仍可能息屏降频。
- 历史上的 `nprobe` 仍由索引文件自身决定，本轮未修改。

## 验证

- `./gradlew :app:testDebugUnitTest`：**164 tests，0 failures**
- `./gradlew :app:lintDebug`：**No issues found**
- `./gradlew :app:assembleRelease`：**BUILD SUCCESSFUL**（R8 + 资源压缩 + V1/V2/V3 签名，V4 关闭）
- Release APK：**17.24 MB**，versionCode 17 / versionName 1.2.3，minSdk 26 / targetSdk 35 / 仅 arm64-v8a
- Release 签名校验：
  - V1 true（需 `--min-sdk-version 23`；默认 minSdk 26 时 apksigner 跳过 JAR 校验）
  - V2 true、V3 true
  - V4 false，发布目录无 `.idsig`
  - 证书与指纹不在仓库中记录
- R8 证据：`mapping.txt` 中 `MainViewModel -> K1.B`（已混淆），而 `OnnxRvcEngine`、`RvcModel` 保持原名（keep 生效）
- APK 内确认存在：
  - `lib/arm64-v8a/libonnxruntime.so`
  - `lib/arm64-v8a/libonnxruntime4j_jni.so`
- 权限：`INTERNET`（前置模型按需下载）+ `WRITE_EXTERNAL_STORAGE`（maxSdk 28）+ 系统动态接收器权限
- Manifest：`allowBackup=false`、`fullBackupContent=false`、`dataExtractionRules` 全排除
- Release dex 文案校验：免责声明/同意并继续、诊断日志 `[透传验证]`、`检索命中，是否进行了加权混合: true`、进度条“拖动中”、`[静音] 跳过`、`[接缝] 交叉淡化`、`[性能]`、`[时长]`、`XNNPACK`、`索引检索优化`、`主模型 Session 缓存`、`索引已关闭` 均存在；四段真实进度、MIT 声明、纯人声警告仍存在
- 真实索引 A/B（爱莉希雅 onnx + 135 MB index + 用户提供 18.83 秒干声）：
  - `cos(原始特征, 检索特征)` 均值 **0.848**（p10 0.735 / p90 0.958），`‖o‖≈8.85`、`‖r‖≈7.56`，说明索引与 HuBERT 同源
  - 官方公式（不归一化）：`cos(blend,o)=0.921`、`cos(blend,r)=0.987`，**改变量 7.9%**
  - 只对 retrieved 做 L2：`cos(blend,o)=0.991`，**改变量仅 0.9%**，会明显稀释索引效果
  - 结论：保持官方“不归一化”；已通过日志暴露 `cos(原,检索)` 与混合改变量供真机核对
- 真实模型与索引桌面验证：
  - **FAISS 真实索引**：本机 135 MB `added_IVF1099_Flat_nprobe_1_default_exp_name_v2.index`，Kotlin 解析 `d=768 / nlist=1099 / ntotal=42866`，Top-8 检索结果 `41226,6129,18705,34642,11341,26862,9791,36772`、距离 `746.2911…747.9171`，与 faiss 1.7.2 输出完全一致；新 `validate()` 对同一文件校验 `768/1099/42866`，`open` 后连续两次 `close()` 无异常
  - HuBERT `160000` 样本：复现 `/layers.0/self_attn/Where` 的 `499 by 500` 广播错误
  - HuBERT `160320` 样本：输出 `(1, 500, 768)`，数值有限，运行正常
  - RMVPE：输入 `[1,128,time]`，1024 帧输入输出 `(1, 1024, 360)`，与 extractor 假定一致
  - 用户提供的模型：`sr=48000`、`upsample_rates=[12,10,2,2]`、latent 100 fps；主模型 `T=199/201/500` 均触发 Reshape 错误，`T=200` 正常输出 `(1,1,96000)`（2 秒 @48k）
  - 完整 2 秒切片链路：`32000` 16k 样本 → HuBERT 输入 `32320` → 100 帧 → 2× → 200 帧 → 主模型 96000 samples；5 片拼接为 **480000 samples / 10.000 秒 @48k**，数值有限
  - `phone_lengths` 0 与真实长度 200 的输出完全不同（cos≈-0.13）；代码已改为传实际帧数
- 单元测试覆盖：免责协议触发条件与条款、前置模型文件名分类/ONNX 头校验、空间预检、删除模型文件、进度条位置映射、日志分类、静音门控双阈值/可调灵敏度/短尾有效样本、接缝交叉淡化、**历史编解码/中断恢复/缺失文件过滤/100 条上限**、FAISS IVF 解析/维度校验/header-only validate/close 幂等、**searchInto 与 search 结果一致性**、Index Rate 0/0.5/1、Protect 掩码、RMS 包络、中值滤波、音高八度/漂移校正（含静音占位跨块）、帧裁剪、**索引快路径/慢路径输出一致性**、高级参数默认值与重置、音频重采样、F0 分箱、WAV 头、进度区间、保存/播放、模型清洁等
- Android 设备端完整推理、索引 mmap/unmap、免责 Dialog、进度条拖拽/seek、静音门控听感、接缝听感、历史恢复、MediaStore 保存和最终音频听感仍需实机验收；编译、**132 项单测**、真实 HuBERT/RMVPE/主模型/索引桌面验证、接缝 A/B 桌面量化、Release 签名与 R8 产物校验已通过。

Release SHA256：`AED913FC2EE1585D6750AD4D3FA922884F9AE0D6B4355CA0C6A9CB1D87937738`

