package com.yancuoce.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.yancuoce.app.ui.theme.LocalEditorialColors

/**
 * Offline publication-grade KaTeX LaTeX renderer backed by local `assets/katex/`.
 *
 * Key engineering guarantees:
 *  1. Serves KaTeX JS/CSS/WOFF2 fonts over virtual HTTPS (`https://katex.local/katex/`) so
 *     Android 9..16 WebViews never block local fonts or scripts.
 *  2. Measures exact post-KaTeX rendered DOM height via `@JavascriptInterface` + ResizeObserver
 *     and sets explicit `Modifier.height(measuredHeightDp)` with `useWideViewPort = false` and
 *     `loadWithOverviewMode = false` — 100% eliminating horizontal squishing/stretching!
 *  3. Auto-heals prose `\\` line breaks, `\underline{\quad}`, bare LaTeX answers, unbalanced `$`,
 *     and over-escaped LaTeX commands without touching matrix/cases `\\` row breaks.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LatexMathView(
    content: String,
    modifier: Modifier = Modifier,
    fontSizePx: Int = 15,
    maxHeightPx: Int? = null,
) {
    val palette = LocalEditorialColors.current
    val textHex = remember(palette.inkPrimary) {
        String.format("#%06X", 0xFFFFFF and palette.inkPrimary.toArgb())
    }
    val accentHex = remember(palette.prussianCobalt) {
        String.format("#%06X", 0xFFFFFF and palette.prussianCobalt.toArgb())
    }
    val codeBgHex = remember(palette.paperRecessed) {
        String.format("#%06X", 0xFFFFFF and palette.paperRecessed.toArgb())
    }

    val html = remember(content, textHex, accentHex, codeBgHex, fontSizePx, maxHeightPx) {
        val normalized = normalizeLatexForKatex(content)
        val escaped = escapeHtmlKeepingMath(normalized)
        buildKatexHtml(
            bodyHtml = """<div id="math-root">$escaped</div>""",
            textHex = textHex,
            accentHex = accentHex,
            codeBgHex = codeBgHex,
            cardBgHex = codeBgHex,
            borderHex = "#DDD6C8",
            fontSizePx = fontSizePx,
            maxHeightPx = maxHeightPx,
        )
    }

    val estimatedInitialDp = remember(content, fontSizePx, maxHeightPx) {
        val lines = (content.count { it == '\n' } + 1 + (content.length / 26)).coerceIn(1, 24)
        val est = (lines * (fontSizePx * 1.65f)).toInt().coerceAtLeast(32)
        if (maxHeightPx != null) est.coerceAtMost(maxHeightPx) else est
    }

    LatexWebViewHost(
        html = html,
        initialHeightDp = estimatedInitialDp,
        maxHeightDp = maxHeightPx,
        modifier = modifier,
    )
}

fun extractChoiceAnswerLetter(answerLatex: String): String? {
    if (answerLatex.isBlank()) return null
    val cleaned = answerLatex.replace("$", "").trim()
    val match = Regex("""(?:^|[\s（(\[：:])([A-Da-d])(?:$|[\s）)\].,，。;；])""").find(cleaned)
    return match?.groupValues?.get(1)?.uppercase()
}

/**
 * Interactive editorial multiple-choice options renderer (`(A)` .. `(D)`).
 * Tapping any option selects & grades it immediately with crisp jade/vermilion feedback,
 * while rendering math cleanly via offline KaTeX inside each option card.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LatexOptionsView(
    options: List<String>,
    modifier: Modifier = Modifier,
    fontSizePx: Int = 15,
    selectedLetter: String? = null,
    correctLetter: String? = null,
    revealResult: Boolean = false,
    onSelect: ((String) -> Unit)? = null,
) {
    if (options.isEmpty()) return
    val palette = LocalEditorialColors.current
    androidx.compose.foundation.layout.Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { idx, rawOpt ->
            val fallbackLetter = ('A' + idx).toString()
            val trimmed = rawOpt.trim()
            val match = Regex("""^[\(（]?\s*([A-Da-d])\s*[\)）\.、．]?\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)
                .find(trimmed)
            val letter = (match?.groupValues?.get(1) ?: fallbackLetter).uppercase()
            val bodyRaw = match?.groupValues?.get(2)?.trim().takeIf { !it.isNullOrBlank() } ?: trimmed

            val isSelected = selectedLetter?.uppercase() == letter
            val isCorrect = correctLetter?.uppercase() == letter
            val showGraded = revealResult && correctLetter != null

            val bgColor = when {
                showGraded && isCorrect -> palette.jadeSoft
                showGraded && isSelected && !isCorrect -> palette.sealVermilionSoft
                isSelected -> palette.prussianCobaltSoft
                else -> palette.paperRecessed
            }
            val borderColor = when {
                showGraded && isCorrect -> palette.jadeMastery
                showGraded && isSelected && !isCorrect -> palette.sealVermilion
                isSelected -> palette.prussianCobalt
                else -> palette.hairline
            }
            val badgeBg = when {
                showGraded && isCorrect -> palette.jadeMastery
                showGraded && isSelected && !isCorrect -> palette.sealVermilion
                isSelected -> palette.prussianCobalt
                else -> palette.prussianCobalt
            }

            androidx.compose.material3.Surface(
                onClick = { onSelect?.invoke(letter) },
                enabled = onSelect != null,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                color = bgColor,
                border = androidx.compose.foundation.BorderStroke(
                    width = if (isSelected || (showGraded && isCorrect)) 1.5.dp else 1.dp,
                    color = borderColor,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                        color = badgeBg,
                    ) {
                        androidx.compose.material3.Text(
                            text = letter,
                            color = androidx.compose.ui.graphics.Color.White,
                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                        LatexMathView(content = bodyRaw, fontSizePx = fontSizePx)
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun LatexWebViewHost(
    html: String,
    initialHeightDp: Int,
    maxHeightDp: Int?,
    modifier: Modifier = Modifier,
) {
    var measuredHeightDp by remember(html) { mutableIntStateOf(initialHeightDp) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val heightBridge = remember(html, maxHeightDp) {
        object {
            @JavascriptInterface
            fun onHeight(cssPx: Int) {
                if (cssPx <= 0) return
                val clamped = if (maxHeightDp != null) cssPx.coerceAtMost(maxHeightDp) else cssPx
                val finalDp = clamped.coerceAtLeast(24)
                mainHandler.post {
                    if (kotlin.math.abs(measuredHeightDp - finalDp) >= 2) {
                        measuredHeightDp = finalDp
                    }
                }
            }
        }
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(measuredHeightDp.dp),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                // Only use software layer on Android 9 (API <= 28) to avoid Skia GLFunctorDrawable crash;
                // On Android 10+ (API 29+), hardware acceleration prevents large AI answers from
                // exceeding the ~16MB software drawing cache limit and rendering blank white!
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                } else {
                    setLayerType(View.LAYER_TYPE_NONE, null)
                }
                setBackgroundColor(Color.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val url = request?.url ?: return null
                        if (url.host == "katex.local") {
                            val assetPath = url.path?.trimStart('/') ?: return null
                            return runCatching {
                                val mime = when {
                                    assetPath.endsWith(".js") -> "application/javascript"
                                    assetPath.endsWith(".css") -> "text/css"
                                    assetPath.endsWith(".woff2") -> "font/woff2"
                                    assetPath.endsWith(".woff") -> "font/woff"
                                    assetPath.endsWith(".ttf") -> "font/ttf"
                                    else -> "application/octet-stream"
                                }
                                WebResourceResponse(
                                    mime,
                                    "UTF-8",
                                    context.assets.open(assetPath),
                                )
                            }.getOrNull()
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = true
                    useWideViewPort = false
                    loadWithOverviewMode = false
                    textZoom = 100
                    cacheMode = WebSettings.LOAD_DEFAULT
                    domStorageEnabled = false
                }
            }
        },
        update = { webView ->
            webView.removeJavascriptInterface("AndroidMathBridge")
            webView.addJavascriptInterface(heightBridge, "AndroidMathBridge")
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(
                    "https://katex.local/katex/",
                    html,
                    "text/html",
                    "utf-8",
                    null,
                )
            }
        },
        onRelease = { webView ->
            runCatching {
                webView.removeJavascriptInterface("AndroidMathBridge")
                webView.stopLoading()
                webView.destroy()
            }
        },
    )
}

private fun buildKatexHtml(
    bodyHtml: String,
    textHex: String,
    accentHex: String,
    codeBgHex: String,
    cardBgHex: String,
    borderHex: String,
    fontSizePx: Int,
    maxHeightPx: Int?,
): String {
    val overflowStyle = if (maxHeightPx != null) {
        "max-height:${maxHeightPx}px; overflow:hidden;"
    } else {
        "overflow-x:auto; overflow-y:hidden;"
    }
    return """
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="utf-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=1.0, maximum-scale=1.0, user-scalable=no" />
      <link rel="stylesheet" href="https://katex.local/katex/katex.min.css" />
      <script src="https://katex.local/katex/katex.min.js"></script>
      <script src="https://katex.local/katex/auto-render.min.js"></script>
      <style>
        * { box-sizing: border-box; }
        html, body {
          margin: 0;
          padding: 0;
          width: 100%;
          height: auto !important;
          min-height: 0 !important;
          background: transparent;
          color: $textHex;
          font-family: -apple-system, "Noto Sans SC", "PingFang SC", sans-serif;
          font-size: ${fontSizePx}px;
          line-height: 1.72;
          word-break: break-word;
          -webkit-text-size-adjust: 100%;
          $overflowStyle
        }
        #math-root {
          width: 100%;
          padding: 2px 0 4px 0;
        }
        strong { color: $accentHex; font-weight: 600; }
        h1, h2, h3, h4 {
          margin: 12px 0 6px 0;
          font-weight: 700;
          line-height: 1.4;
          color: $textHex;
        }
        h1 { font-size: 1.18em; }
        h2 { font-size: 1.10em; border-bottom: 1px solid $borderHex; padding-bottom: 3px; }
        h3, h4 { font-size: 1.03em; color: $accentHex; }
        ul, ol { margin: 4px 0 8px 0; padding-left: 20px; }
        li { margin: 3px 0; }
        blockquote {
          margin: 8px 0;
          padding: 6px 10px;
          border-left: 3px solid $accentHex;
          background: $codeBgHex;
          border-radius: 0 6px 6px 0;
        }
        table {
          width: 100%;
          border-collapse: collapse;
          margin: 8px 0;
          font-size: 0.92em;
        }
        th, td {
          border: 1px solid $borderHex;
          padding: 5px 8px;
          text-align: left;
          vertical-align: top;
        }
        th { background: $codeBgHex; font-weight: 600; }
        hr { border: none; border-top: 1px solid $borderHex; margin: 10px 0; }
        code {
          background: $codeBgHex;
          padding: 1px 5px;
          border-radius: 4px;
          font-family: ui-monospace, SFMono-Regular, monospace;
          font-size: 0.9em;
        }
        .katex-display {
          margin: 10px 0 !important;
          overflow-x: auto;
          overflow-y: hidden;
          padding: 2px 0;
        }
        .katex { font-size: 1.04em; line-height: 1.4; }
        .opt-list {
          display: flex;
          flex-direction: column;
          gap: 8px;
          width: 100%;
        }
        .opt-card {
          display: flex;
          align-items: flex-start;
          gap: 10px;
          width: 100%;
          padding: 9px 12px;
          border-radius: 10px;
          background: $cardBgHex;
          border: 1px solid $borderHex;
        }
        .opt-badge {
          flex: 0 0 auto;
          display: inline-flex;
          align-items: center;
          justify-content: center;
          min-width: 24px;
          height: 24px;
          margin-top: 1px;
          border-radius: 6px;
          background: $accentHex;
          color: #FFFFFF;
          font-size: 12px;
          font-weight: 700;
          font-family: ui-monospace, SFMono-Regular, sans-serif;
        }
        .opt-body {
          flex: 1 1 auto;
          min-width: 0;
          overflow-x: auto;
          line-height: 1.65;
        }
      </style>
    </head>
    <body>
      $bodyHtml
      <script>
        (function() {
          function reportHeight() {
            var root = document.getElementById("math-root");
            if (!root) return;
            var h = Math.ceil(root.getBoundingClientRect().height) + 6;
            if (window.AndroidMathBridge && typeof window.AndroidMathBridge.onHeight === "function") {
              window.AndroidMathBridge.onHeight(h);
            }
          }
          function doRender() {
            var root = document.getElementById("math-root");
            if (root && typeof renderMathInElement === "function" && !root.dataset.rendered) {
              root.dataset.rendered = "1";
              renderMathInElement(root, {
                delimiters: [
                  {left: "$$", right: "$$", display: true},
                  {left: "$", right: "$", display: false},
                  {left: "\\(", right: "\\)", display: false},
                  {left: "\\[", right: "\\]", display: true}
                ],
                throwOnError: false,
                strict: false
              });
            }
            reportHeight();
            setTimeout(reportHeight, 80);
            setTimeout(reportHeight, 240);
          }
          doRender();
          document.addEventListener("DOMContentLoaded", doRender);
          window.addEventListener("load", doRender);
          if (document.fonts && document.fonts.ready) {
            document.fonts.ready.then(reportHeight);
          }
          if (typeof ResizeObserver === "function") {
            var root = document.getElementById("math-root");
            if (root) new ResizeObserver(reportHeight).observe(root);
          }
        })();
      </script>
    </body>
    </html>
    """.trimIndent()
}

private val MATH_SEGMENT_RE = Regex(
    """\$\$[\s\S]*?\$\$|\$[^$\n]*?\$|\\\([\s\S]*?\\\)|\\\[[\s\S]*?\\\]"""
)

private val DOUBLE_ESCAPED_CMD_RE = Regex(
    """\\\\(iiint|iint|int|dfrac|tfrac|frac|sqrt|sum|prod|lim|arcsin|arccos|arctan|sinh|cosh|tanh|sin|cos|tan|cot|sec|csc|ln|log|exp|leq|le|geq|ge|neq|ne|approx|equiv|sim|mid|cdot|times|pm|mp|rightarrow|Rightarrow|implies|to|infty|partial|nabla|alpha|beta|gamma|delta|Delta|theta|lambda|mu|pi|sigma|omega|xi|eta|varphi|phi|psi|varepsilon|epsilon|left|right|begin|end|text|mathrm|mathbf|mathbb|mathcal|boldsymbol|overline|underline|hat|tilde|vec|bar|qquad|quad|[{},;!|])"""
)

private val BARE_LATEX_CMD_RE = Regex(
    """\\(frac|dfrac|tfrac|int|iint|sum|prod|lim|sqrt|sin|cos|tan|arcsin|arccos|arctan|ln|log|le|leq|ge|geq|ne|neq|to|infty|pi|theta|alpha|beta|lambda|mu|Delta|partial|cdot|times|pm|begin|left|right)\b"""
)

/**
 * Heals common LaTeX escaping & formatting artifacts produced by LLMs or legacy data:
 *  1. Unwraps `\$` math delimiters -> `$`
 *  2. Heals double-escaped LaTeX commands (`\\iint`, `\\frac`, `\\sin`) while keeping matrix `\\ ` row breaks intact
 *  3. Converts stray `\\` line breaks OUTSIDE math into real `\n` newlines (never touching matrix `\\`!)
 *  4. Replaces `\underline{\quad\quad}` fill-in-the-blank stubs outside math with `______`
 *  5. Auto-wraps bare math-only strings (like `-\frac{1}{\pi}` or `a \ge 0`) and heals unbalanced `$`
 */
internal fun normalizeLatexForKatex(raw: String): String {
    var s = raw.trim()
    if (s.isEmpty()) return s

    // 1. Heal escaped dollar delimiters (`\$...\$`)
    if (s.contains("\\$")) {
        s = s.replace("\\$", "$")
    }

    // 2. Heal double-escaped known LaTeX commands (preserving matrix `\\ ` row breaks)
    s = DOUBLE_ESCAPED_CMD_RE.replace(s) { m -> "\\${m.groupValues[1]}" }

    // 3. Heal legacy mangled shell-interpolated math like `\ = \iint_D ...$`
    s = Regex("""(?<!\\)\\\s*=\s*(\\[a-zA-Z{][^$]+?)\$""").replace(s) { m ->
        "\$${m.groupValues[1]}\$"
    }

    // 4. Heal unbalanced single `$` (e.g. `2 \arcsin \frac{\sqrt{x}}{2} + C$（或...）` or `\frac{1}{72}$`)
    val noDd = s.replace("$$", "")
    if (noDd.count { it == '$' } % 2 == 1) {
        val firstDollar = s.indexOf('$')
        if (firstDollar > 0 && BARE_LATEX_CMD_RE.containsMatchIn(s.substring(0, firstDollar))) {
            s = "$$s"
        } else if (firstDollar >= 0) {
            s = "$s$"
        }
    }

    // 5. If NO `$` / `\(` / `\[` at all, yet string is a bare LaTeX math answer (e.g. `-\frac{1}{\pi}` or `a \ge 0`)
    if (!s.contains('$') && !s.contains("\\(") && !s.contains("\\[") && BARE_LATEX_CMD_RE.containsMatchIn(s)) {
        val hasLongChinese = Regex("""[\u4e00-\u9fff]{3,}""").containsMatchIn(s)
        if (!hasLongChinese) {
            return "$$s$"
        }
    }

    // 6. Process ONLY prose segments outside math: convert stray `\\` into `\n` and `\underline{\quad}` into `______`
    val out = StringBuilder(s.length)
    var lastIdx = 0
    for (m in MATH_SEGMENT_RE.findAll(s)) {
        if (m.range.first > lastIdx) {
            out.append(cleanProseSegment(s.substring(lastIdx, m.range.first)))
        }
        out.append(m.value)
        lastIdx = m.range.last + 1
    }
    if (lastIdx < s.length) {
        out.append(cleanProseSegment(s.substring(lastIdx)))
    }
    return out.toString()
}

private fun cleanProseSegment(prose: String): String {
    var p = prose
    p = Regex("""\\underline\{[^}]*\}""").replace(p, "______")
    p = Regex("""\s*\\\\\s*""").replace(p, "\n")
    p = Regex("""\\qquad|\\quad""").replace(p, "  ")
    return p
}

private fun formatInlineMarkdown(escapedLine: String): String {
    var s = Regex("\\*\\*(.+?)\\*\\*").replace(escapedLine, "<strong>$1</strong>")
    s = Regex("`([^`]+)`").replace(s, "<code>$1</code>")
    return s
}

private fun escapeHtmlKeepingMath(raw: String): String {
    // Protect display math blocks `$$...$$` so multi-line LaTeX matrices/aligned stay intact
    val mathBlocks = mutableListOf<String>()
    val protected = Regex("""\$\$[\s\S]*?\$\$""").replace(raw) { m ->
        val idx = mathBlocks.size
        mathBlocks.add(
            m.value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        )
        "@@MATH_BLOCK_${idx}@@"
    }

    val safe = protected
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    val lines = safe.split("\n")
    val out = StringBuilder(safe.length + 128)
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // Horizontal rule
        if (trimmed == "---" || trimmed == "***") {
            out.append("<hr/>")
            i++
            continue
        }

        // Markdown table (`| a | b |` followed by `| --- | --- |`)
        if (trimmed.startsWith("|") && trimmed.endsWith("|") && i + 1 < lines.size) {
            val sep = lines[i + 1].trim()
            if (sep.startsWith("|") && sep.contains("---")) {
                val headers = trimmed.trim('|').split("|").map { formatInlineMarkdown(it.trim()) }
                out.append("<table><thead><tr>")
                headers.forEach { out.append("<th>").append(it).append("</th>") }
                out.append("</tr></thead><tbody>")
                i += 2
                while (i < lines.size) {
                    val rowT = lines[i].trim()
                    if (!rowT.startsWith("|")) break
                    val cells = rowT.trim('|').split("|").map { formatInlineMarkdown(it.trim()) }
                    out.append("<tr>")
                    cells.forEach { out.append("<td>").append(it).append("</td>") }
                    out.append("</tr>")
                    i++
                }
                out.append("</tbody></table>")
                continue
            }
        }

        // Headings (`#`, `##`, `###`, `####`)
        val hMatch = Regex("""^(#{1,4})\s+(.+)$""").find(trimmed)
        if (hMatch != null) {
            val level = hMatch.groupValues[1].length
            val body = formatInlineMarkdown(hMatch.groupValues[2].trim())
            out.append("<h$level>").append(body).append("</h$level>")
            i++
            continue
        }

        // Blockquote (`> ...`)
        if (trimmed.startsWith("&gt;")) {
            val bqLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith("&gt;")) {
                bqLines.add(formatInlineMarkdown(lines[i].trim().removePrefix("&gt;").trim()))
                i++
            }
            out.append("<blockquote>").append(bqLines.joinToString("<br/>")).append("</blockquote>")
            continue
        }

        // Unordered bullet list (`- ` or `* `)
        if (Regex("""^[-*•]\s+.+""").matches(trimmed)) {
            out.append("<ul>")
            while (i < lines.size && Regex("""^[-*•]\s+.+""").matches(lines[i].trim())) {
                val itemBody = formatInlineMarkdown(lines[i].trim().replaceFirst(Regex("""^[-*•]\s+"""), ""))
                out.append("<li>").append(itemBody).append("</li>")
                i++
            }
            out.append("</ul>")
            continue
        }

        // Regular line
        if (trimmed.isEmpty()) {
            out.append("<div style='height:6px'></div>")
        } else {
            out.append("<div>").append(formatInlineMarkdown(line)).append("</div>")
        }
        i++
    }

    var finalHtml = out.toString()
    mathBlocks.forEachIndexed { idx, block ->
        finalHtml = finalHtml.replace("@@MATH_BLOCK_${idx}@@", block)
    }
    return finalHtml
}
