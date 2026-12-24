const MATH_SEGMENT_RE = /\$\$[\s\S]*?\$\$|\$[^$\n]*?\$|\\\([\s\S]*?\\\)|\\\[[\s\S]*?\\\]/g;

const DOUBLE_ESCAPED_CMD_RE =
  /\\\\(iiint|iint|int|dfrac|tfrac|frac|sqrt|sum|prod|lim|arcsin|arccos|arctan|sinh|cosh|tanh|sin|cos|tan|cot|sec|csc|ln|log|exp|leq|le|geq|ge|neq|ne|approx|equiv|sim|mid|cdot|times|pm|mp|rightarrow|Rightarrow|implies|to|infty|partial|nabla|alpha|beta|gamma|delta|Delta|theta|lambda|mu|pi|sigma|omega|xi|eta|varphi|phi|psi|varepsilon|epsilon|left|right|begin|end|text|mathrm|mathbf|mathbb|mathcal|boldsymbol|overline|underline|hat|tilde|vec|bar|qquad|quad|[{},;!|])/g;

const BARE_LATEX_CMD_RE =
  /\\(frac|dfrac|tfrac|int|iint|sum|prod|lim|sqrt|sin|cos|tan|arcsin|arccos|arctan|ln|log|le|leq|ge|geq|ne|neq|to|infty|pi|theta|alpha|beta|lambda|mu|Delta|partial|cdot|times|pm|begin|left|right)\b/;

function cleanProseSegment(prose: string): string {
  return prose
    .replace(/\\underline\{[^}]*\}/g, '______')
    .replace(/\s*\\\\\s*/g, '\n')
    .replace(/\\qquad|\\quad/g, '  ');
}

export function normalizeLatexForKatex(raw: string): string {
  let s = (raw || '').trim();
  if (!s) return '';

  if (s.includes('\\$')) {
    s = s.replace(/\\\$/g, '$');
  }
  s = s.replace(DOUBLE_ESCAPED_CMD_RE, '\\$1');
  s = s.replace(/(?<!\\)\\\s*=\s*(\\[a-zA-Z{][^$]+?)\$/g, '$$1$');

  const noDd = s.replace(/\$\$/g, '');
  const singleDollarCount = (noDd.match(/\$/g) || []).length;
  if (singleDollarCount % 2 === 1) {
    const firstDollar = s.indexOf('$');
    if (firstDollar > 0 && BARE_LATEX_CMD_RE.test(s.slice(0, firstDollar))) {
      s = '$' + s;
    } else if (firstDollar >= 0) {
      s = s + '$';
    }
  }

  if (!s.includes('$') && !s.includes('\\(') && !s.includes('\\[') && BARE_LATEX_CMD_RE.test(s)) {
    const hasLongChinese = /[\u4e00-\u9fff]{3,}/.test(s);
    if (!hasLongChinese) {
      return `$${s}$`;
    }
  }

  let out = '';
  let lastIdx = 0;
  for (const m of s.matchAll(MATH_SEGMENT_RE)) {
    const idx = m.index ?? 0;
    if (idx > lastIdx) {
      out += cleanProseSegment(s.slice(lastIdx, idx));
    }
    out += m[0];
    lastIdx = idx + m[0].length;
  }
  if (lastIdx < s.length) {
    out += cleanProseSegment(s.slice(lastIdx));
  }
  return out;
}

function formatInlineMarkdown(escapedText: string): string {
  return escapedText
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|[^*])\*([^*\n]+?)\*(?!\*)/g, '$1<em>$2</em>')
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(
      /\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g,
      '<a href="$2" target="_blank" rel="noopener noreferrer" style="color:var(--cobalt);text-decoration:underline;">$1</a>'
    );
}

export function escapeHtmlKeepingMath(raw: string): string {
  // 1. Protect fenced code blocks first so their contents are never parsed as Markdown or math
  const codeBlocks: string[] = [];
  let text = (raw || '').replace(/```([a-zA-Z0-9_-]*)\n?([\s\S]*?)```/g, (_, _lang, code) => {
    const idx = codeBlocks.length;
    const esc = String(code || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');
    codeBlocks.push(`<pre><code>${esc}</code></pre>`);
    return `\n@@CODE_BLOCK_${idx}@@\n`;
  });

  // 2. Protect display & inline math blocks intact (keeping internal newlines!)
  const mathBlocks: string[] = [];
  text = text.replace(MATH_SEGMENT_RE, (m) => {
    const idx = mathBlocks.length;
    mathBlocks.push(
      m.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    );
    return `@@MATH_BLOCK_${idx}@@`;
  });

  // 3. Escape remaining HTML characters
  const safe = text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');

  // 4. Parse full GFM block structures: hr, tables, headings, blockquotes, ul/ol, paragraphs
  const lines = safe.split('\n');
  const out: string[] = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i];
    const trimmed = line.trim();

    if (/^@@CODE_BLOCK_\d+@@$/.test(trimmed)) {
      out.push(trimmed);
      i++;
      continue;
    }

    if (/^([-*_])\1{2,}$/.test(trimmed)) {
      out.push('<hr/>');
      i++;
      continue;
    }

    // GFM Table: `| a | b |` followed by `| --- | :---: |`
    if (trimmed.includes('|') && i + 1 < lines.length) {
      const sep = lines[i + 1].trim();
      if (/^\|?[\s:]*-{3,}[\s:]*(\|[\s:]*-{3,}[\s:]*)+\|?$/.test(sep)) {
        const splitRow = (r: string) =>
          r.replace(/^\|/, '').replace(/\|$/, '').split('|').map((c) => formatInlineMarkdown(c.trim()));
        const headers = splitRow(trimmed);
        let tbl = '<div class="md-table-wrap"><table><thead><tr>';
        for (const h of headers) tbl += `<th>${h}</th>`;
        tbl += '</tr></thead><tbody>';
        i += 2;
        while (i < lines.length) {
          const rowT = lines[i].trim();
          if (!rowT || !rowT.includes('|')) break;
          const cells = splitRow(rowT);
          tbl += '<tr>';
          for (let ci = 0; ci < Math.max(headers.length, cells.length); ci++) {
            tbl += `<td>${cells[ci] ?? ''}</td>`;
          }
          tbl += '</tr>';
          i++;
        }
        tbl += '</tbody></table></div>';
        out.push(tbl);
        continue;
      }
    }

    // Headings `#` .. `####`
    const hMatch = trimmed.match(/^(#{1,4})\s+(.+)$/);
    if (hMatch) {
      const lvl = hMatch[1].length;
      out.push(`<h${lvl}>${formatInlineMarkdown(hMatch[2].trim())}</h${lvl}>`);
      i++;
      continue;
    }

    // Blockquote (`> ...`)
    if (trimmed.startsWith('&gt;')) {
      const bq: string[] = [];
      while (i < lines.length && lines[i].trim().startsWith('&gt;')) {
        bq.push(formatInlineMarkdown(lines[i].trim().replace(/^&gt;\s?/, '')));
        i++;
      }
      out.push(`<blockquote>${bq.join('<br/>')}</blockquote>`);
      continue;
    }

    // Unordered list (`- `, `* `, `• `)
    if (/^[-*•]\s+.+/.test(trimmed)) {
      let ul = '<ul>';
      while (i < lines.length && /^[-*•]\s+.+/.test(lines[i].trim())) {
        ul += `<li>${formatInlineMarkdown(lines[i].trim().replace(/^[-*•]\s+/, ''))}</li>`;
        i++;
      }
      ul += '</ul>';
      out.push(ul);
      continue;
    }

    // Ordered list (`1. `)
    if (/^\d+[.)]\s+.+/.test(trimmed)) {
      let ol = '<ol>';
      while (i < lines.length && /^\d+[.)]\s+.+/.test(lines[i].trim())) {
        ol += `<li>${formatInlineMarkdown(lines[i].trim().replace(/^\d+[.)]\s+/, ''))}</li>`;
        i++;
      }
      ol += '</ol>';
      out.push(ol);
      continue;
    }

    if (!trimmed) {
      out.push('<div style="height:6px"></div>');
    } else {
      out.push(`<div>${formatInlineMarkdown(line)}</div>`);
    }
    i++;
  }

  let html = out.join('');
  mathBlocks.forEach((b, idx) => {
    html = html.replace(`@@MATH_BLOCK_${idx}@@`, () => b);
  });
  codeBlocks.forEach((b, idx) => {
    html = html.replace(`@@CODE_BLOCK_${idx}@@`, () => b);
  });
  return html;
}

export function parseOptionParts(raw: string, fallbackIndex: number): { letter: string; body: string } {
  const fallbackLetter = String.fromCharCode(65 + fallbackIndex);
  const trimmed = (raw || '').trim();
  const match = trimmed.match(/^[(（]?\s*([A-Da-d])\s*[)）\.、．]?\s*([\s\S]*)$/);
  const letter = match?.[1]?.toUpperCase() || fallbackLetter;
  const body = match?.[2]?.trim() ? match[2].trim() : trimmed;
  return { letter, body };
}
