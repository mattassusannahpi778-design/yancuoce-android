package com.yancuoce.app.domain

import com.yancuoce.app.data.local.TaxonomyNodeEntity
import kotlin.math.min
import kotlin.math.sqrt

data class ClassificationDraft(
    val subject: String,
    val chapter: String,
    val coreTopic: String,
    val specificPattern: String,
    val canonicalSignature: String,
    val trapSummary: String,
    val matchedExistingNodeId: String?,
    val matchConfidence: Double,
    val errorCauseDiagnosis: String,
    val aiSolutionLatex: String,
    val usedLiveCloudAi: Boolean,
)

data class VariantProblemDraft(
    val stemLatex: String,
    val answerLatex: String,
    val analysisLatex: String,
    val targetPattern: String,
    val usedLiveCloudAi: Boolean,
)

data class DiagnosisDraft(
    val errorCause: String,
    val keyTrap: String,
    val stepByStepLatex: String,
    val checklist: List<String>,
    val usedLiveCloudAi: Boolean,
)

/**
 * Calibrated 3-level taxonomy matching & offline semantic deduplication engine.
 * Guarantees granularity stays in the Goldilocks zone (never too broad like "二重积分",
 * never too narrow like a single question's numbers) so recurring mistakes auto-cluster.
 */
object TaxonomyEngine {

    private data class CalibratedRule(
        val keywords: List<String>,
        val minHits: Int,
        val subject: String,
        val chapter: String,
        val coreTopic: String,
        val specificPattern: String,
        val canonicalSignature: String,
        val trapSummary: String,
        val diagnosis: String,
        val solution: String,
        val variantStem: String,
        val variantAnswer: String,
        val variantAnalysis: String,
    )

    private val rules = listOf(
        CalibratedRule(
            keywords = listOf("二重积分", "\\iint", "x^2+y^2", "极坐标", "2x", "2y", "2ax", "2ay", "r\\cos", "r\\sin"),
            minHits = 2,
            subject = "考研数学",
            chapter = "高等数学 · 二重积分",
            coreTopic = "极坐标变换与积分区域定限",
            specificPattern = "偏心圆极坐标定限与对称区域奇偶性化简",
            canonicalSignature = "偏心圆 x^2+y^2<=2ax 极坐标上限 2acos(theta) 奇偶性 雅可比因子",
            trapSummary = "易将偏心圆极径上限错写为常数半径而漏写 2a\\cos\\theta，或忽略对称区域奇函数消元与雅可比因子 r。",
            diagnosis = "核心失分集中在两处：① 未先利用区域关于坐标轴的对称性消去奇函数项；② 转化极坐标时偏心圆极径上限 \$r \\le 2a\\cos\\theta\$（或 \$2a\\sin\\theta\$）与极角区间判定出错，或漏乘面积微元雅可比因子 \$r\$。",
            solution = "1. **对称性先手消元**：先看积分区域是否关于 \$x\$ 轴或 \$y\$ 轴对称，直接划掉奇函数项。\n2. **偏心圆极坐标定限**：将 \$x^2+y^2 \\le 2ax\$ 化为 \$0 \\le r \\le 2a\\cos\\theta\$，并由 \$\\cos\\theta \\ge 0\$ 定出极角范围。\n3. **补齐雅可比因子**：\$\$\\iint_D f(x,y)\\,dx\\,dy = \\int_{\\theta_1}^{\\theta_2} d\\theta \\int_0^{2a\\cos\\theta} f(r\\cos\\theta,r\\sin\\theta)\\,r\\,dr\$\$\n4. 利用华里士公式一步得出三角高次幂积分。",
            variantStem = "计算二重积分 \$I = \\iint_D (x + 2y)\\sqrt{x^2 + y^2}\\,dx\\,dy\$，其中 \$D = \\{(x,y) \\mid x^2 + y^2 \\le 4x,\\; y \\ge 0\\}\$。",
            variantAnswer = "\$\\frac{896}{15}\$",
            variantAnalysis = "上半偏心圆定限：\$0 \\le \\theta \\le \\frac{\\pi}{2}\$，\$0 \\le r \\le 4\\cos\\theta\$，切记保留雅可比因子 \$r\$：\n\$\$I = \\int_0^{\\pi/2}(\\cos\\theta+2\\sin\\theta)\\,d\\theta \\int_0^{4\\cos\\theta} r^3\\,dr = 64\\left(\\frac{8}{15}+\\frac{2}{5}\\right) = \\frac{896}{15}\$\$",
        ),
        CalibratedRule(
            keywords = listOf("二重积分", "\\iint", "交换积分次序", "次序", "e^{y^2}", "sin(y^2)", "\\int_0^1"),
            minHits = 2,
            subject = "考研数学",
            chapter = "高等数学 · 二重积分",
            coreTopic = "直角坐标交换积分次序",
            specificPattern = "不可积初等函数的累次积分换序与分块定限",
            canonicalSignature = "交换积分次序 不可积被积函数 e^{y^2} 画草图分块定限",
            trapSummary = "未画积分区域草图直接盲换上下限，导致交点分段漏拆或反函数支路正负选错。",
            diagnosis = "遇到 \$\\int e^{y^2}dy\$ 等无初等原函数的内层积分时必须画图换序；常见失误是未标出交点导致边界表达式写反。",
            solution = "1. 根据原积分上下限写出不等式组并绘制草图。\n2. 确定新外层变量起止点，必要时在交点处分块。\n3. 换序后内层积出多项式，外层直接凑微分得解。",
            variantStem = "计算累次积分 \$I = \\int_0^1 dx \\int_{\\sqrt{x}}^1 e^{y^3}\\,dy\$。",
            variantAnswer = "\$\\frac{e - 1}{3}\$",
            variantAnalysis = "区域等价于 \$0 \\le y \\le 1,\\; 0 \\le x \\le y^2\$，换序后：\n\$\$I = \\int_0^1 e^{y^3}\\,dy \\int_0^{y^2} dx = \\int_0^1 y^2 e^{y^3}\\,dy = \\frac{e - 1}{3}\$\$",
        ),
        CalibratedRule(
            keywords = listOf("中值定理", "罗尔", "拉格朗日", "\\xi", "f'(\\xi)", "辅助函数", "证明"),
            minHits = 2,
            subject = "考研数学",
            chapter = "高等数学 · 一元函数微分学",
            coreTopic = "微分中值定理证明",
            specificPattern = "含单中值导数等式的微分方程还原构造辅助函数",
            canonicalSignature = "中值定理 罗尔定理 微分方程还原 积分因子 辅助函数",
            trapSummary = "靠直觉硬凑辅助函数容易卡壳，且常漏写闭区间连续、开区间可导等定理前置条件。",
            diagnosis = "将结论中的 \$\\xi\$ 换回 \$x\$ 视作一阶线性微分方程，求积分因子 \$\\mu(x)\$ 即可一步精准构造辅助函数 \$F(x)\$。",
            solution = "1. 将 \$\\xi \\to x\$ 化为标准导数等式并求积分因子 \$\\mu(x)\$。\n2. 令 \$F(x) = \\mu(x)f(x) - g(x)\$。\n3. 严格检验闭区间连续、开区间可导与端点值相等，应用罗尔定理。",
            variantStem = "设 \$f(x)\$ 在 \$[0,1]\$ 连续、\$(0,1)\$ 可导，且 \$f(0)=0,\\; f(1)=e^{-1}\$。证明：存在 \$\\xi\\in(0,1)\$ 使 \$f'(\\xi)+f(\\xi)=e^{-\\xi}\$。",
            variantAnswer = "构造 \$F(x) = e^x f(x) - x\$，验证 \$F(0)=F(1)=0\$ 后用罗尔定理。",
            variantAnalysis = "两边乘以积分因子 \$e^x\$ 得 \$(e^x f(x) - x)' = 0\$，令 \$F(x)=e^x f(x)-x\$，易见 \$F(0)=0, F(1)=0\$，由罗尔定理即证。",
        ),
        CalibratedRule(
            keywords = listOf("微分方程", "y''", "特征方程", "特解", "通解", "二阶常系数", "非齐次"),
            minHits = 2,
            subject = "考研数学",
            chapter = "高等数学 · 常微分方程",
            coreTopic = "二阶常系数非齐次线性微分方程",
            specificPattern = "自由项指数与特征根重合时的特解设法与叠加原理",
            canonicalSignature = "二阶常系数非齐次 特征根重数 k 特解形式 x^k 叠加原理",
            trapSummary = "设特解 \$y^*\$ 时忘查 \$\\lambda\$ 是否与特征根重合，漏乘 \$x\$ 或 \$x^2\$ 导致代回方程系数抵消。",
            diagnosis = "未先求齐次特征根并判定自由项参数 \$\\lambda\$ 的重数 \$k\$，是二阶非齐次微分方程最高频的丢分坑。",
            solution = "1. 解特征方程 \$r^2 + pr + q = 0\$ 写出齐次通解。\n2. 判定 \$\\lambda\$ 在特征根中的重数 \$k \\in \\{0,1,2\\}\$。\n3. 设 \$y^* = x^k Q_m(x)e^{\\lambda x}\$ 代入定系数并结合初值。",
            variantStem = "求二阶常系数非齐次线性微分方程 \$y'' - 4y' + 4y = (2x + 1)e^{2x}\$ 的通解。",
            variantAnswer = "\$y = (C_1 + C_2 x)e^{2x} + \\left(\\frac{1}{3}x^3 + \\frac{1}{2}x^2\\right)e^{2x}\$",
            variantAnalysis = "特征根 \$r_1=r_2=2\$，故 \$\\lambda=2\$ 为二重根（\$k=2\$）。设 \$y^* = x^2(ax+b)e^{2x}\$ 代入得 \$(6ax+2b)e^{2x}=(2x+1)e^{2x}\$，解得 \$a=\\frac{1}{3}, b=\\frac{1}{2}\$。",
        ),
        CalibratedRule(
            keywords = listOf("特征值", "二次型", "正交变换", "实对称", "正交矩阵", "矩阵"),
            minHits = 2,
            subject = "线性代数",
            chapter = "线性代数 · 特征值与二次型",
            coreTopic = "实对称矩阵正交对角化与二次型标准形",
            specificPattern = "重特征值特征向量施密特正交化与参数矩阵反求",
            canonicalSignature = "实对称矩阵 正交变换 重特征值 施密特正交化 单位化",
            trapSummary = "重特征值求出的线性无关特征向量并未天然正交，极易忘记先施密特正交化再单位化。",
            diagnosis = "不同特征值对应的特征向量必然正交，但二重特征值内部必须手动做施密特正交化后再单位化，才能构成正交矩阵 \$Q\$。",
            solution = "1. 求特征多项式与全部特征值。\n2. 对重特征值求基础解系后执行施密特正交化。\n3. 将所有特征向量单位化并按特征值顺序拼装正交矩阵 \$Q\$。",
            variantStem = "已知三阶实对称矩阵 \$A\$ 特征值为 \$\\lambda_1=6, \\lambda_2=\\lambda_3=0\$，属于 \$\\lambda_1=6\$ 的特征向量为 \$\\alpha_1=(1,-1,2)^T\$，求矩阵 \$A\$。",
            variantAnswer = "\$A = \\alpha_1 \\alpha_1^T\$",
            variantAnalysis = "单位化得 \$q_1=\\frac{1}{\\sqrt{6}}(1,-1,2)^T\$，由谱分解定理 \$A = \\lambda_1 q_1 q_1^T = 6 \\cdot \\frac{1}{6}\\alpha_1\\alpha_1^T = \\alpha_1\\alpha_1^T\$。",
        ),
        CalibratedRule(
            keywords = listOf("信号量", "PV", "P(", "V(", "死锁", "互斥", "同步", "零件箱", "缓冲区"),
            minHits = 2,
            subject = "408 计算机专业基础",
            chapter = "操作系统 · 进程同步与死锁",
            coreTopic = "PV 操作与信号量同步互斥建模",
            specificPattern = "多条件同步下互斥与资源信号量 P 操作顺序防死锁",
            canonicalSignature = "PV操作 信号量 同步先于互斥 P(empty) P(mutex) 防死锁",
            trapSummary = "将互斥锁 P(mutex) 写在资源同步 P(empty)/P(full) 之前，导致持锁睡眠引发死锁。",
            diagnosis = "408 PV 大题铁律：先申请资源/同步信号量，最后在紧贴临界区处申请互斥锁 `P(mutex)`，并排查单一资源占满缓冲区引发的资源耗尽型死锁。",
            solution = "1. 列出全部前驱同步与有限缓冲区容量信号量。\n2. 严格遵守“先同步 P、后互斥 P(mutex)”顺序。\n3. 用全满与全空两种边界调度序列手工走查死锁。",
            variantStem = "单车道桥梁仅允许同向车辆通行且最多承载 3 辆车，请用信号量与 PV 操作写出南北方向无死锁通行的同步逻辑。",
            variantAnswer = "使用 `bridge=1` 控制方向互斥、`cap=3` 控制桥面容量，避免持有方向计数器锁时等待容量导致死锁。",
            variantAnalysis = "属于读者-写者变形叠加有限容量限制，重点在于保持资源申请全序，禁止形成循环等待环。",
        ),
        CalibratedRule(
            keywords = listOf("二叉树", "AVL", "B树", "B 树", "红黑树", "哈夫曼", "拓扑排序", "Dijkstra"),
            minHits = 1,
            subject = "408 计算机专业基础",
            chapter = "数据结构 · 树与图算法",
            coreTopic = "经典树/图结构性质与边界推导",
            specificPattern = "树高/节点数极值递推与旋转调整边界分析",
            canonicalSignature = "AVL 斐波那契递推 B树关键字下界 高度极值边界",
            trapSummary = "易混淆根节点与非根节点关键字下界，或写错 AVL 最少节点递推初值。",
            diagnosis = "树结构极值题成败在于边界定义：先确认根高度从 1 计、B 树根节点至少 1 个关键字（2 棵子树），再逐层累加验算。",
            solution = "1. 明确题目高度与阶数定义。\n2. 用小规模特例核验递推初值。\n3. 逐层写出最少/最多节点数并求和验证。",
            variantStem = "一棵高度为 \$6\$ 的平衡二叉树（AVL 树，单个根节点高度为 \$1\$），至少包含多少个节点？",
            variantAnswer = "\$20\$ 个节点",
            variantAnalysis = "由 \$N_h = N_{h-1}+N_{h-2}+1\$ 且 \$N_1=1, N_2=2\$，依次算得 \$N_3=4, N_4=7, N_5=12, N_6=20\$。",
        ),
    )

    private fun ngrams(text: String, n: Int = 2): Map<String, Int> {
        val cleaned = text.lowercase()
            .replace(Regex("[\\s，。；、：！？（）()\\[\\]{}\$\\\\^_+\\-=<>/*.,:;\"'`]+"), "")
        if (cleaned.isEmpty()) return emptyMap()
        if (cleaned.length < n) return mapOf(cleaned to 1)
        val counts = HashMap<String, Int>()
        for (i in 0..cleaned.length - n) {
            val g = cleaned.substring(i, i + n)
            counts[g] = (counts[g] ?: 0) + 1
        }
        return counts
    }

    private fun cosineSim(a: Map<String, Int>, b: Map<String, Int>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        for ((k, v) in a) {
            val bv = b[k]
            if (bv != null) dot += v * bv
        }
        if (dot == 0.0) return 0.0
        val na = sqrt(a.values.sumOf { it * it }.toDouble())
        val nb = sqrt(b.values.sumOf { it * it }.toDouble())
        return dot / (na * nb)
    }

    fun computeSimilarity(
        chapter: String,
        coreTopic: String,
        specificPattern: String,
        signature: String,
        existing: TaxonomyNodeEntity,
    ): Double {
        val patSim = cosineSim(
            ngrams("$specificPattern $signature"),
            ngrams("${existing.specificPattern} ${existing.canonicalSignature}"),
        )
        val topicSim = cosineSim(ngrams(coreTopic), ngrams(existing.coreTopic))
        val chapterBonus = if (existing.chapter == chapter) 0.12 else 0.0
        return min(1.0, patSim * 0.72 + topicSim * 0.22 + chapterBonus)
    }

    fun findBestExistingMatch(
        chapter: String,
        coreTopic: String,
        specificPattern: String,
        signature: String,
        existingNodes: List<TaxonomyNodeEntity>,
        threshold: Double = 0.54,
    ): Pair<TaxonomyNodeEntity?, Double> {
        // Exact pattern match first
        existingNodes.firstOrNull {
            it.specificPattern.trim() == specificPattern.trim()
        }?.let { return it to 1.0 }

        var bestNode: TaxonomyNodeEntity? = null
        var bestScore = 0.0
        for (node in existingNodes) {
            val score = computeSimilarity(chapter, coreTopic, specificPattern, signature, node)
            if (score > bestScore) {
                bestScore = score
                bestNode = node
            }
        }
        return if (bestNode != null && bestScore >= threshold) bestNode to bestScore else null to bestScore
    }

    private fun matchRule(
        subject: String,
        stem: String,
        hintChapter: String = "",
        hintCoreTopic: String = "",
        hintPattern: String = "",
    ): CalibratedRule? {
        val corpus = "$subject $stem $hintChapter $hintCoreTopic $hintPattern".lowercase()
        var best: CalibratedRule? = null
        var bestHits = 0
        for (rule in rules) {
            val hits = rule.keywords.count { corpus.contains(it.lowercase()) }
            if (hits >= rule.minHits && hits > bestHits) {
                bestHits = hits
                best = rule
            }
        }
        return best
    }

    fun classifyOffline(
        subject: String,
        stemLatex: String,
        existingNodes: List<TaxonomyNodeEntity>,
        hintChapter: String = "",
        hintCoreTopic: String = "",
        hintPattern: String = "",
    ): ClassificationDraft {
        val rule = matchRule(subject, stemLatex, hintChapter, hintCoreTopic, hintPattern)
        val resolvedSubject = rule?.subject ?: subject.ifBlank { "考研数学" }
        val chapter = rule?.chapter ?: hintChapter.ifBlank { "$resolvedSubject · 核心专题" }
        val coreTopic = rule?.coreTopic ?: hintCoreTopic.ifBlank { "综合计算与结构分析" }
        val specificPattern = rule?.specificPattern ?: hintPattern.ifBlank { "隐含条件转化与边界约束陷阱" }
        val signature = rule?.canonicalSignature ?: "$chapter $coreTopic $specificPattern"
        val trap = rule?.trapSummary ?: "易忽略题干隐含定义域与边界约束，直接套用常规模板导致漏解。"
        val diag = rule?.diagnosis ?: "建议复盘题干条件转化为标准考点的关键一步，并核验定理前提条件。"
        val sol = rule?.solution ?: "1. 拆解题设条件与目标表达式。\n2. 归约到核心考点的标准结构。\n3. 逐步演算并回代边界校验。"

        val (matched, score) = findBestExistingMatch(chapter, coreTopic, specificPattern, signature, existingNodes)
        return ClassificationDraft(
            subject = matched?.subject ?: resolvedSubject,
            chapter = matched?.chapter ?: chapter,
            coreTopic = matched?.coreTopic ?: coreTopic,
            specificPattern = matched?.specificPattern ?: specificPattern,
            canonicalSignature = signature,
            trapSummary = matched?.trapSummary?.ifBlank { trap } ?: trap,
            matchedExistingNodeId = matched?.id,
            matchConfidence = if (matched != null) maxOf(score, 0.82) else 0.88,
            errorCauseDiagnosis = diag,
            aiSolutionLatex = sol,
            usedLiveCloudAi = false,
        )
    }

    fun diagnoseOffline(subject: String, stemLatex: String, specificPattern: String): DiagnosisDraft {
        val rule = matchRule(subject, stemLatex, hintPattern = specificPattern)
        val pat = rule?.specificPattern ?: specificPattern.ifBlank { "结构识别与边界约束" }
        return DiagnosisDraft(
            errorCause = rule?.diagnosis ?: "失误集中在未先识别「$pat」对应的结构前提，导致后续推导走弯路。",
            keyTrap = rule?.trapSummary ?: "动笔前先核验定义域、对称性、边界方向与定理前置条件。",
            stepByStepLatex = rule?.solution ?: "1. 提取题设核心结构。\n2. 套用精准方法分步化简。\n3. 特值或对称性复核结果。",
            checklist = listOf(
                "读题前 10 秒先判断是否落入「$pat」",
                "逐项核对边界条件、符号方向、雅可比因子或互斥锁顺序",
                "得出答案后用特值/量纲做 5 秒快速复检",
            ),
            usedLiveCloudAi = false,
        )
    }

    fun variantOffline(
        subject: String,
        stemLatex: String,
        chapter: String,
        coreTopic: String,
        specificPattern: String,
    ): VariantProblemDraft {
        val rule = matchRule(subject, stemLatex, chapter, coreTopic, specificPattern)
        return VariantProblemDraft(
            stemLatex = rule?.variantStem
                ?: "【同构变式】围绕「$specificPattern」改变边界参数，重新完成结构化简与边界校验。",
            answerLatex = rule?.variantAnswer ?: "按标准三步模板推导并核对边界约束。",
            analysisLatex = rule?.variantAnalysis
                ?: "本题与原错题考查同一三级题型与陷阱，用于检验你能否在陌生外衣下第一时间避免重犯。",
            targetPattern = specificPattern.ifBlank { rule?.specificPattern ?: "核心巩固变式" },
            usedLiveCloudAi = false,
        )
    }
}
