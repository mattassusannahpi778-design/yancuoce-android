package com.yancuoce.app

import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.domain.FsrsEngine
import com.yancuoce.app.domain.TaxonomyEngine
import com.yancuoce.app.system.OtaUpdateManager
import com.yancuoce.app.ui.components.normalizeLatexForKatex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreEnginesTest {

    @Test
    fun fsrsSchedulerProgression() {
        val now = 1_700_000_000_000L
        val r1 = FsrsEngine.schedule(1.0, 5.0, 0, 0, rating = 3, nowEpochMs = now)
        assertEquals(1, r1.reps)
        assertTrue(r1.intervalDays >= 1.0)
        assertTrue(r1.nextReviewAtEpochMs > now)

        val r2 = FsrsEngine.schedule(r1.stability, r1.difficulty, r1.reps, r1.lapses, rating = 4, nowEpochMs = now)
        assertEquals(2, r2.reps)
        assertTrue(r2.stability > r1.stability)
        assertTrue(r2.masteryLevel > r1.masteryLevel)

        val lapse = FsrsEngine.schedule(r2.stability, r2.difficulty, r2.reps, r2.lapses, rating = 1, nowEpochMs = now)
        assertEquals(1, lapse.lapses)
        assertEquals(0.25, lapse.intervalDays, 0.01)
    }

    @Test
    fun calibratedTaxonomyCatchesRecurrenceWithoutOverBroadMerging() {
        // Mistake 1: 2023 eccentric-circle double integral
        val d1 = TaxonomyEngine.classifyOffline(
            subject = "考研数学",
            stemLatex = "计算二重积分 \$\\iint_D (x^2 + 3y)\\,dx\\,dy\$，其中 \$D: x^2 + y^2 \\le 2x\$。",
            existingNodes = emptyList(),
        )
        assertNull(d1.matchedExistingNodeId)
        assertNotEquals("二重积分", d1.specificPattern) // Never too broad!
        assertTrue(d1.specificPattern.contains("偏心圆"))

        val node1 = TaxonomyNodeEntity(
            id = "tax-eccentric-1",
            subject = d1.subject,
            chapter = d1.chapter,
            coreTopic = d1.coreTopic,
            specificPattern = d1.specificPattern,
            canonicalSignature = d1.canonicalSignature,
            trapSummary = d1.trapSummary,
            mistakeCount = 1,
        )

        // Mistake 2: 2024 DIFFERENT boundary (2y, x>=0) & integrand — MUST match node1!
        val d2 = TaxonomyEngine.classifyOffline(
            subject = "考研数学",
            stemLatex = "设区域 \$D: x^2 + y^2 \\le 2y, x \\ge 0\$，计算二重积分 \$\\iint_D (y - 2x)\\sqrt{x^2+y^2}\\,dx\\,dy\$。",
            existingNodes = listOf(node1),
        )
        assertEquals("tax-eccentric-1", d2.matchedExistingNodeId)

        // Mistake 3: Swap order of integration — ALSO 二重积分, MUST NOT match eccentric circle!
        val d3 = TaxonomyEngine.classifyOffline(
            subject = "考研数学",
            stemLatex = "交换积分次序并计算累次积分 \$\\int_0^1 dx \\int_x^1 e^{y^2}\\,dy\$。",
            existingNodes = listOf(node1),
        )
        assertNull(d3.matchedExistingNodeId)
        assertEquals(d1.chapter, d3.chapter)
        assertNotEquals(d1.specificPattern, d3.specificPattern)
    }

    @Test
    fun otaCandidateUrlsIncludeDomesticMirrorsAndCloudFallback() {
        val manager = OtaUpdateManager()
        val urls = manager.buildCandidateUrls(
            primaryUrl = "https://github.com/demo/yancuoce/releases/latest/download/version.json",
            cloudBaseUrl = "https://api.example.com",
        )
        assertEquals(4, urls.size)
        assertEquals("https://api.example.com/api/v1/ota/latest", urls[0])
        assertTrue(urls[1].startsWith("https://ghfast.top/https://github.com/"))
        assertTrue(urls[2].startsWith("https://gh-proxy.com/https://github.com/"))
        assertTrue(urls[3].startsWith("https://github.com/"))
    }

    @Test
    fun katexNormalizerHealsOverEscapedAndLegacyMathStrings() {
        val raw = "计算二重积分 \\ = \\\\iint_D (x^2 + 3y)\\\\,dx\\\\,dy\\\$，其中 \\ = \\\\{(x,y) \\\\mid x^2 + y^2 \\\\le 2x\\\\}\\\$。"
        val healed = normalizeLatexForKatex(raw)
        assertTrue(healed.contains("\$\\iint_D (x^2 + 3y)\\,dx\\,dy\$"))
        assertTrue(healed.contains("\$\\{(x,y) \\mid x^2 + y^2 \\le 2x\\}\$"))
        assertFalse(healed.contains("\\\\iint"))
        assertFalse(healed.contains("\\$"))

        val normal = "偏心圆边界 \$x^2+y^2=2x\$ 转极坐标为 \$r=2\\cos\\theta\$"
        assertEquals(normal, normalizeLatexForKatex(normal))

        // Prose \\ line breaks become real newlines while matrix \\ row breaks stay untouched!
        val proseAndMatrix = "条件如下： \\\\ ① \$A = \\begin{pmatrix} 1 & 0 \\\\ 0 & 1 \\end{pmatrix}\$ \\\\ 综上选 C。"
        val cleaned = normalizeLatexForKatex(proseAndMatrix)
        assertFalse(cleaned.contains("条件如下： \\\\"))
        assertTrue(cleaned.contains("1 & 0 \\\\ 0 & 1"))
        assertTrue(cleaned.contains("\n"))

        // Bare math answer without $ gets wrapped automatically
        assertEquals("\$-\\frac{1}{\\pi}\$", normalizeLatexForKatex("-\\frac{1}{\\pi}"))
        // Unbalanced $ gets healed
        assertEquals("\$\\frac{1}{72}\$", normalizeLatexForKatex("\\frac{1}{72}\$"))
    }
}
