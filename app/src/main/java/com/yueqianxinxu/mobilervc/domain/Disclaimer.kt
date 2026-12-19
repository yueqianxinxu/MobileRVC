package com.yueqianxinxu.mobilervc.domain

/** Bump when the legal text changes; the dialog is shown again afterwards. */
const val DISCLAIMER_VERSION = 2

const val DISCLAIMER_TEXT = """MobileRVC 用户协议与免责声明（版本 2）

请在使用前完整阅读本协议。你点击“我已阅读并同意全部条款”或实际使用本软件，即视为你已阅读、理解并不可撤销地同意本协议全部条款。如不同意，请立即停止使用并卸载本软件。

一、软件性质
1. 本软件为纯本地离线运行的开源技术交流工具，仅供个人学习、技术研究与算法演示，不提供任何商业化服务，不以任何形式盈利。
2. 本软件不提供、不内置、不推荐任何声音模型、特征索引或音频素材；所有模型与素材均由用户自行导入。

二、责任隔离
3. 本软件仅提供技术演示。你使用本软件生成、保存、传播的全部音频及由此产生的一切后果，包括但不限于著作权纠纷，声音权、肖像权、姓名权、名誉权侵权，诈骗、冒充、伪造、传播违法信息等，均由你本人独立承担全部法律责任。
4. 开发者明确不承担任何连带责任、补充责任或监督义务；因你违反法律法规或本协议导致的任何索赔、处罚、损失，你应自行承担，并使开发者免受追责。

三、模型与素材授权
5. 你导入的 .onnx 模型、.index 索引、音频及视频素材，必须保证你拥有合法权利或已取得权利人明确授权。因模型、索引、素材的版权、授权或来源合法性引发的任何纠纷，由你自行承担，开发者不承担任何责任。
6. 严禁将本软件用于模仿、冒充特定自然人，或未经授权使用他人声音、形象进行合成与传播。

四、深度合成合规警示
7. 你理解并同意：将本软件生成的音频发布至任何公开平台前，必须遵守《互联网信息服务深度合成管理规定》《生成式人工智能服务管理暂行办法》及你所在地法律法规，并以显著方式标注“AI 生成”或同等含义标识，不得删除、篡改、隐匿相关标识。
8. 因未添加标识、虚假标注或规避平台审核导致的下架、封禁、处罚或法律责任，由你自行承担，与开发者无关。

五、隐私与网络
9. 本软件完全离线运行，不上传、不收集、不存储你的音频、模型或个人信息；仅在首次使用时联网下载开源前置模型 HuBERT / RMVPE。下载源为第三方公开地址，开发者不对其可用性、安全性作保证。

六、开源组件
10. 本软件基于 RVC（MIT 协议）、ONNX Runtime、FAISS 等开源项目构建，相关权利归各自作者所有；本协议不改变上述开源许可证赋予你的权利。

七、免责与责任限制
11. 本软件按“现状”（AS IS）提供，不附带任何明示或默示担保，包括但不限于适销性、特定用途适用性与不侵权担保。
12. 开发者不保证本软件无错误、不中断或兼容你的设备。因使用或无法使用本软件导致的设备损坏、数据丢失、转换失败、音质问题、时间或收益损失等，开发者不承担任何责任。
13. 在适用法律允许的最大范围内，开发者对你承担的全部责任总额不超过你为本软件实际支付的金额（本软件免费，故为零）。

八、协议变更与解释
14. 开发者可随时更新本协议，更新后将在首次启动时重新展示；你继续使用即视为接受更新后的协议。
15. 本协议适用中华人民共和国法律。因本协议产生的争议，双方应友好协商；协商不成的，提交开发者所在地有管辖权的人民法院。
16. 本协议任何条款被认定无效或不可执行，不影响其余条款的效力。

如你不同意上述任何条款，请立即卸载本软件并停止使用。"""

fun shouldShowDisclaimer(savedVersion: Int): Boolean = savedVersion < DISCLAIMER_VERSION

/**
 * A user may have accepted a newer text than the one currently shipped (e.g.
 * a rollback). Keep that acceptance so no dialog reappears, but clamp the
 * stored value down: otherwise a later re-release of the same version number
 * would look "already accepted" and nobody would ever re-read it.
 */
fun normalizeAcceptedDisclaimer(savedVersion: Int): Int =
    savedVersion.coerceIn(0, DISCLAIMER_VERSION)

/** Testable gate for the "scroll to bottom + tick" consent flow. */
object DisclaimerScrollPolicy {
    const val BOTTOM_TOLERANCE_PX = 8

    fun canAgree(
        needsScroll: Boolean,
        scrollValue: Int,
        scrollMax: Int,
        checked: Boolean,
        tolerance: Int = BOTTOM_TOLERANCE_PX,
    ): Boolean {
        if (!checked) return false
        if (!needsScroll) return true
        return scrollValue >= scrollMax - tolerance
    }
}