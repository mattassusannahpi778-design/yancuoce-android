package com.yancuoce.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.yancuoce.app.ui.theme.LocalEditorialColors

/**
 * Offline publication-grade KaTeX LaTeX renderer backed by local `assets/katex/`.
 * Serves KaTeX JS/CSS/WOFF2 fonts over a virtual HTTPS origin (`https://katex.local/katex/...`)
 * via `WebViewClient.shouldInterceptRequest` so Android 9..16 WebViews never block `file://` fonts
 * or scripts, and auto-heals over-escaped LaTeX (`\\frac`, `\\iint`, `\$...\$`) before rendering.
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
        val overflowStyle = if (maxHeightPx != null) {
            "max-height:${maxHeightPx}px; overflow:hidden;"
        } else {
            "overflow-x:auto;"
        }
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0" />
          <link rel="stylesheet" href="https://katex.local/katex/katex.min.css" />
          <script src="https://katex.local/katex/katex.min.js"></script>
          <script src="https://katex.local/katex/auto-render.min.js"></script>
          <style>
            * { box-sizing: border-box; }
            html, body {
              margin: 0;
              padding: 0;
              background: transparent;
              color: $textHex;
              font-family: -apple-system, "Noto Sans SC", "PingFang SC", sans-serif;
              font-size: ${fontSizePx}px;
              line-height: 1.65;
              word-break: break-word;
              $overflowStyle
            }
            strong { color: $accentHex; font-weight: 600; }
            code {
              background: $codeBgHex;
              padding: 1px 5px;
              border-radius: 4px;
              font-family: ui-monospace, SFMono-Regular, monospace;
              font-size: 0.9em;
            }
            .katex-display {
              margin: 8px 0 !important;
              overflow-x: auto;
              overflow-y: hidden;
              padding: 2px 0;
            }
            .katex { font-size: 1.05em; }
          </style>
        </head>
        <body>
          <div id="math-root">$escaped</div>
          <script>
            (function() {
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
              }
              doRender();
              document.addEventListener("DOMContentLoaded", doRender);
              window.addEventListener("load", doRender);
            })();
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        factory = { context ->
            WebView(context).apply {
                // Prevent Android 9 / Skia GLFunctorDrawable SIGSEGV inside Compose layers & sheets
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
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
                    cacheMode = WebSettings.LOAD_DEFAULT
                    domStorageEnabled = false
                }
            }
        },
        update = { webView ->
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
                webView.stopLoading()
                webView.destroy()
            }
        },
    )
}

/**
 * Heals common LaTeX escaping artifacts produced by LLMs or legacy double-escaped JSON strings:
 *  - `\$` math delimiters -> `$`
 *  - Double-escaped commands like `\\iint`, `\\frac`, `\\cos`, `\\le`, `\\{`, `\\,` -> `\iint`, `\frac`, ...
 *  - Legacy mangled shell-interpolated math like `\ = \iint_D ... $` -> `$I = \iint_D ...$`
 */
internal fun normalizeLatexForKatex(raw: String): String {
    var s = raw
    // 1. Heal escaped dollar delimiters (`\$...\$`) into standard `$`
    if (s.contains("\\$")) {
        s = s.replace("\\$", "$")
    }
    // 2. Heal double-escaped LaTeX commands (`\\frac`, `\\iint`, `\\{`, `\\}`, `\\,`, `\\;`)
    //    without EVER touching matrix/cases row breaks like `\\ 0`, `\\ x`, `\\ -1`!
    s = Regex(
        """\\\\(iiint|iint|int|dfrac|tfrac|frac|sqrt|sum|prod|lim|arcsin|arccos|arctan|sinh|cosh|tanh|sin|cos|tan|cot|sec|csc|ln|log|exp|leq|le|geq|ge|neq|ne|approx|equiv|sim|mid|cdot|times|pm|mp|rightarrow|Rightarrow|implies|to|infty|partial|nabla|alpha|beta|gamma|delta|theta|lambda|mu|pi|sigma|omega|xi|eta|varphi|phi|psi|varepsilon|epsilon|left|right|begin|end|text|mathrm|mathbf|mathbb|mathcal|overline|underline|hat|tilde|vec|bar|qquad|quad|[{},;!|])"""
    ).replace(s) { m ->
        "\\${m.groupValues[1]}"
    }
    // 3. Heal legacy corrupted stem where `$I` or `$D` before ` = \` was stripped into `\ = \`
    s = Regex("""(?<!\\)\\\s*=\s*(\\[a-zA-Z{][^$]+?)\$""").replace(s) { m ->
        "\$${m.groupValues[1]}\$"
    }
    return s
}

private fun escapeHtmlKeepingMath(raw: String): String {
    val safe = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    val withBold = Regex("\\*\\*(.+?)\\*\\*").replace(safe, "<strong>$1</strong>")
    val withCode = Regex("`([^`]+)`").replace(withBold, "<code>$1</code>")
    return withCode.replace("\n", "<br/>")
}
