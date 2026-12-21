package com.yancuoce.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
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
 * Supports inline `$ ... $`, block `$$ ... $$`, Markdown bold `**...**`, code ticks,
 * and automatic Light/Dark theme synchronization with zero external network latency.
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
        val escaped = escapeHtmlKeepingMath(content)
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
          <link rel="stylesheet" href="file:///android_asset/katex/katex.min.css" />
          <script src="file:///android_asset/katex/katex.min.js"></script>
          <script src="file:///android_asset/katex/auto-render.min.js"></script>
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
            document.addEventListener("DOMContentLoaded", function() {
              if (typeof renderMathInElement === "function") {
                renderMathInElement(document.getElementById("math-root"), {
                  delimiters: [
                    {left: "$$", right: "$$", display: true},
                    {left: "$", right: "$", display: false},
                    {left: "\\(", right: "\\)", display: false},
                    {left: "\\[", right: "\\]", display: true}
                  ],
                  throwOnError: false
                });
              }
            });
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
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = true
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    domStorageEnabled = false
                }
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(
                    "file:///android_asset/katex/",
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

private fun escapeHtmlKeepingMath(raw: String): String {
    val safe = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    val withBold = Regex("\\*\\*(.+?)\\*\\*").replace(safe, "<strong>$1</strong>")
    val withCode = Regex("`([^`]+)`").replace(withBold, "<code>$1</code>")
    return withCode.replace("\n", "<br/>")
}
