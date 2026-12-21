package com.yancuoce.app.system

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.yancuoce.app.data.local.MistakeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates an editorial print-ready A4 PDF mistake exam booklet ("研错策 · 错题精编打印卷")
 * with separated question section + answer/trap appendix, crisp typography, and page numbers.
 */
object PdfMistakeExporter {
    private const val PAGE_W = 595 // A4 at 72 DPI
    private const val PAGE_H = 842
    private const val MARGIN_X = 46f
    private const val MARGIN_TOP = 54f
    private const val MARGIN_BOTTOM = 52f
    private const val CONTENT_W = PAGE_W - MARGIN_X * 2

    suspend fun exportExamPaperPdf(
        context: Context,
        title: String,
        mistakes: List<MistakeEntity>,
        includeSolutions: Boolean = true,
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = MARGIN_TOP

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141518")
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#565A63")
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A4B8C")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val alertPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C02C20")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E2024")
            textSize = 11f
            typeface = Typeface.SANS_SERIF
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4CFC2")
            strokeWidth = 0.8f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7A7F8A")
            textSize = 8.5f
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(MARGIN_X, PAGE_H - 36f, PAGE_W - MARGIN_X, PAGE_H - 36f, rulePaint)
            c.drawText("研错策 YanCuoCe · 考研精准错题精编卷", MARGIN_X, PAGE_H - 22f, footerPaint)
            val label = "第 $pNum 页"
            c.drawText(label, PAGE_W - MARGIN_X - footerPaint.measureText(label), PAGE_H - 22f, footerPaint)
        }

        fun newPage() {
            drawFooter(canvas, pageNum)
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            canvas = page.canvas
            y = MARGIN_TOP
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_H - MARGIN_BOTTOM) newPage()
        }

        fun drawWrapped(text: String, paint: Paint, lineHeight: Float, indent: Float = 0f) {
            val cleaned = cleanLatexForPrint(text)
            val maxW = CONTENT_W - indent
            for (paragraph in cleaned.split("\n")) {
                if (paragraph.isBlank()) {
                    y += lineHeight * 0.45f
                    continue
                }
                var start = 0
                while (start < paragraph.length) {
                    val count = paint.breakText(paragraph, start, paragraph.length, true, maxW, null)
                    ensureSpace(lineHeight)
                    canvas.drawText(paragraph, start, start + count, MARGIN_X + indent, y, paint)
                    y += lineHeight
                    start += count.coerceAtLeast(1)
                }
            }
        }

        // Masthead
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())
        canvas.drawText(title, MARGIN_X, y, titlePaint)
        y += 18f
        canvas.drawText("导出时间：$dateStr   |   共收录 ${mistakes.size} 道精研错题   |   按三级考点与再错频次编排", MARGIN_X, y, subtitlePaint)
        y += 12f
        canvas.drawLine(MARGIN_X, y, PAGE_W - MARGIN_X, y, Paint().apply {
            color = Color.parseColor("#141518")
            strokeWidth = 1.6f
        })
        y += 22f

        // Part I: Questions Sheet
        mistakes.forEachIndexed { idx, m ->
            ensureSpace(88f)
            val header = "${idx + 1}. 【${m.subject}】${m.chapter} › ${m.specificPattern}"
            drawWrapped(header, tagPaint, 14f)
            if (m.isRecurringFlag || m.recurrenceCountSnapshot > 1) {
                drawWrapped("▲ 高频再错警戒（同类失手 ${m.recurrenceCountSnapshot} 次 · 掌握度 ${(m.masteryLevel * 100).toInt()}%）", alertPaint, 14f)
            }
            y += 3f
            drawWrapped(m.stemLatex, bodyPaint, 16f, indent = 8f)
            if (m.userWrongNote.isNotBlank()) {
                y += 2f
                drawWrapped("我的易错注记：${m.userWrongNote}", subtitlePaint, 14f, indent = 8f)
            }
            // Leave comfortable scratch space for handwriting
            y += 26f
            canvas.drawLine(MARGIN_X, y, PAGE_W - MARGIN_X, y, rulePaint)
            y += 18f
        }

        // Part II: Answer & AI Diagnosis Appendix
        if (includeSolutions && mistakes.isNotEmpty()) {
            newPage()
            canvas.drawText("附录 · 参考解析与 AI 错因诊断", MARGIN_X, y, titlePaint)
            y += 14f
            canvas.drawLine(MARGIN_X, y, PAGE_W - MARGIN_X, y, rulePaint)
            y += 20f

            mistakes.forEachIndexed { idx, m ->
                ensureSpace(70f)
                drawWrapped("第 ${idx + 1} 题 · ${m.specificPattern}", tagPaint, 15f)
                if (m.correctAnswerLatex.isNotBlank()) {
                    drawWrapped("标准答案：${m.correctAnswerLatex}", bodyPaint, 15f, indent = 8f)
                }
                if (m.errorCauseDiagnosis.isNotBlank()) {
                    drawWrapped("AI 错因诊断：${m.errorCauseDiagnosis}", alertPaint, 14f, indent = 8f)
                }
                if (m.aiSolutionLatex.isNotBlank()) {
                    drawWrapped("分步解析：${m.aiSolutionLatex}", bodyPaint, 15f, indent = 8f)
                }
                y += 12f
                canvas.drawLine(MARGIN_X, y, PAGE_W - MARGIN_X, y, rulePaint)
                y += 16f
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "yancuoce_exam_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun cleanLatexForPrint(input: String): String {
        return input
            .replace("$$", " ")
            .replace("$", "")
            .replace("\\iint_D", "∬_D ")
            .replace("\\iint", "∬")
            .replace("\\int", "∫")
            .replace("\\le", "≤")
            .replace("\\ge", "≥")
            .replace("\\pi", "π")
            .replace("\\theta", "θ")
            .replace("\\xi", "ξ")
            .replace("\\lambda", "λ")
            .replace("\\cos", "cos")
            .replace("\\sin", "sin")
            .replace("\\sqrt", "√")
            .replace("\\cdot", "·")
            .replace("\\in", "∈")
            .replace("\\mid", " | ")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("\\left", "")
            .replace("\\right", "")
            .replace("**", "")
    }
}
