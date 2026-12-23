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
  selectedLetter?: string | null;
  correctLetter?: string | null;
  revealResult?: boolean;
  onSelect?: (letter: string) => void;
}

export function extractChoiceAnswerLetter(answerLatex: string): string | null {
  if (!answerLatex) return null;
  const cleaned = answerLatex.replace(/\$/g, '').trim();
  const m = cleaned.match(/(?:^|[\s（(\[：:])([A-D])(?:$|[\s）)\].,，。;；])/i);
  return m ? m[1].toUpperCase() : null;
}

export const OptionsGrid: React.FC<OptionsGridProps> = ({
  options,
  selectedLetter = null,
  correctLetter = null,
  revealResult = false,
  onSelect,
}) => {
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
        const upper = letter.toUpperCase();
        const html = escapeHtmlKeepingMath(normalizeLatexForKatex(body));
        const isSelected = selectedLetter?.toUpperCase() === upper;
        const isCorrect = correctLetter?.toUpperCase() === upper;

        let stateClass = '';
        if (revealResult && correctLetter) {
          if (isCorrect) stateClass = 'correct';
          else if (isSelected && !isCorrect) stateClass = 'wrong';
        } else if (isSelected) {
          stateClass = 'selected';
        }

        return (
          <button
            key={`${letter}-${idx}`}
            type="button"
            className={`opt-card ${onSelect ? 'clickable' : ''} ${stateClass}`}
            onClick={() => onSelect?.(upper)}
          >
            <span className="opt-badge">{upper}</span>
            <div className="opt-body" dangerouslySetInnerHTML={{ __html: html }} />
          </button>
        );
      })}
    </div>
  );
};
