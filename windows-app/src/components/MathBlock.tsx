import React, { useEffect, useRef } from 'react';
import { escapeHtmlKeepingMath, normalizeLatexForKatex, parseOptionParts } from '../lib/latex';

interface MathBlockProps {
  content: string;
  className?: string;
  fontSizePx?: number;
}

function renderKatexInElement(el: HTMLElement | null) {
  if (!el || typeof window.renderMathInElement !== 'function') return;
  try {
    window.renderMathInElement(el, {
      delimiters: [
        { left: '$$', right: '$$', display: true },
        { left: '$', right: '$', display: false },
        { left: '\\(', right: '\\)', display: false },
        { left: '\\[', right: '\\]', display: true },
      ],
      throwOnError: false,
      strict: false,
    });
  } catch {}
}

export const MathBlock: React.FC<MathBlockProps> = ({ content, className = '', fontSizePx }) => {
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const normalized = normalizeLatexForKatex(content || '');
    el.innerHTML = escapeHtmlKeepingMath(normalized);
    renderKatexInElement(el);
  }, [content]);

  return (
    <div
      ref={ref}
      className={`math-block ${className}`}
      style={fontSizePx ? { fontSize: `${fontSizePx}px` } : undefined}
    />
  );
};

interface OptionsGridProps {
  options: string[];
}

export const OptionsGrid: React.FC<OptionsGridProps> = ({ options }) => {
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    renderKatexInElement(el);
  }, [options]);

  if (!options || options.length === 0) return null;

  return (
    <div ref={ref} className="opt-grid">
      {options.map((raw, idx) => {
        const { letter, body } = parseOptionParts(raw, idx);
        const html = escapeHtmlKeepingMath(normalizeLatexForKatex(body));
        return (
          <div key={`${letter}-${idx}`} className="opt-card">
            <span className="opt-badge">{letter}</span>
            <div className="opt-body" dangerouslySetInnerHTML={{ __html: html }} />
          </div>
        );
      })}
    </div>
  );
};
