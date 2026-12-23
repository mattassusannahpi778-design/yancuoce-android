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

export function escapeHtmlKeepingMath(raw: string): string {
  const formatProse = (seg: string) =>
    seg
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/^###\s+(.+)$/gm, '<div style="font-weight:700;font-size:1.05em;margin:10px 0 4px;">$1</div>')
      .replace(/^##\s+(.+)$/gm, '<div style="font-weight:700;font-size:1.12em;margin:12px 0 6px;">$1</div>')
      .replace(/^#\s+(.+)$/gm, '<div style="font-weight:800;font-size:1.2em;margin:14px 0 6px;">$1</div>')
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/`([^`]+)`/g, '<code>$1</code>')
      .replace(/\n/g, '<br/>');

  const escapeMath = (seg: string) =>
    seg
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');

  let out = '';
  let lastIdx = 0;
  for (const m of raw.matchAll(MATH_SEGMENT_RE)) {
    const idx = m.index ?? 0;
    if (idx > lastIdx) out += formatProse(raw.slice(lastIdx, idx));
    out += escapeMath(m[0]);
    lastIdx = idx + m[0].length;
  }
  if (lastIdx < raw.length) out += formatProse(raw.slice(lastIdx));
  return out;
}

export function parseOptionParts(raw: string, fallbackIndex: number): { letter: string; body: string } {
  const fallbackLetter = String.fromCharCode(65 + fallbackIndex);
  const trimmed = (raw || '').trim();
  const match = trimmed.match(/^[(（]?\s*([A-Da-d])\s*[)）\.、．]?\s*([\s\S]*)$/);
  const letter = match?.[1]?.toUpperCase() || fallbackLetter;
  const body = match?.[2]?.trim() ? match[2].trim() : trimmed;
  return { letter, body };
}
