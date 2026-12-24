import React, { useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Eye,
  EyeOff,
  RotateCcw,
  Search,
  Shuffle,
  Sparkles,
} from 'lucide-react';
import { FORMULA_DECKS, type FormulaCard } from '../data/formulaDecks';
import { MathBlock } from './MathBlock';

const STORAGE_KEY = 'yancuoce_formula_mastery_v1';

type MasteryMap = Record<string, 'mastered' | 'fuzzy'>;

function loadMastery(): MasteryMap {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return {};
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch {
    return {};
  }
}

export const FormulaMemoView: React.FC = () => {
  const [deckId, setDeckId] = useState<string>(FORMULA_DECKS[0].id);
  const [moduleFilter, setModuleFilter] = useState<string>('全部模块');
  const [statusFilter, setStatusFilter] = useState<'all' | 'unmastered' | 'mastered'>('all');
  const [searchText, setSearchText] = useState('');
  const [shuffleOrder, setShuffleOrder] = useState(false);
  const [shuffleSeed, setShuffleSeed] = useState(1);
  const [activeIndex, setActiveIndex] = useState(0);
  const [showAnswer, setShowAnswer] = useState(false);
  const [mastery, setMastery] = useState<MasteryMap>(() => loadMastery());

  const deck = useMemo(
    () => FORMULA_DECKS.find((d) => d.id === deckId) || FORMULA_DECKS[0],
    [deckId]
  );

  const modules = useMemo(() => {
    const list: string[] = [];
    for (const item of deck.items) {
      if (!list.includes(item.module)) list.push(item.module);
    }
    return ['全部模块', ...list];
  }, [deck]);

  const filteredCards = useMemo<FormulaCard[]>(() => {
    const q = searchText.trim().toLowerCase();
    let list = deck.items.filter((item) => {
      if (moduleFilter !== '全部模块' && item.module !== moduleFilter) return false;
      const st = mastery[item.id];
      if (statusFilter === 'mastered' && st !== 'mastered') return false;
      if (statusFilter === 'unmastered' && st === 'mastered') return false;
      if (q) {
        const hay = `${item.no} ${item.title} ${item.module} ${item.tag} ${item.prompt} ${item.answer}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    if (shuffleOrder && list.length > 1) {
      list = [...list];
      let s = shuffleSeed * 9301 + 49297;
      for (let i = list.length - 1; i > 0; i--) {
        s = (s * 9301 + 49297) % 233280;
        const j = s % (i + 1);
        [list[i], list[j]] = [list[j], list[i]];
      }
    }
    return list;
  }, [deck, moduleFilter, statusFilter, searchText, mastery, shuffleOrder, shuffleSeed]);

  const safeIdx = filteredCards.length > 0 ? Math.min(activeIndex, filteredCards.length - 1) : 0;
  const currentCard = filteredCards[safeIdx] || null;

  useEffect(() => {
    setShowAnswer(false);
  }, [currentCard?.id]);

  const updateStatus = (cardId: string, state: 'mastered' | 'fuzzy') => {
    setMastery((prev) => {
      const next = { ...prev, [cardId]: state };
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
      } catch {}
      return next;
    });
    if (safeIdx < filteredCards.length - 1) {
      setActiveIndex(safeIdx + 1);
    }
  };

  // Keyboard shortcuts: Space reveal/hide, Left/Right navigate, 1 fuzzy, 2 mastered
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
      if (!currentCard) return;
      if (e.code === 'Space') {
        e.preventDefault();
        setShowAnswer((v) => !v);
      } else if (e.key === 'ArrowRight') {
        e.preventDefault();
        setActiveIndex((i) => Math.min(filteredCards.length - 1, i + 1));
      } else if (e.key === 'ArrowLeft') {
        e.preventDefault();
        setActiveIndex((i) => Math.max(0, i - 1));
      } else if (e.key === '1') {
        updateStatus(currentCard.id, 'fuzzy');
      } else if (e.key === '2') {
        updateStatus(currentCard.id, 'mastered');
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [currentCard, filteredCards.length, safeIdx]);

  const deckMasteredCount = useMemo(
    () => deck.items.filter((i) => mastery[i.id] === 'mastered').length,
    [deck, mastery]
  );
  const deckProgressPct = deck.items.length > 0 ? Math.round((deckMasteredCount / deck.items.length) * 100) : 0;

  return (
    <div style={{ flex: 1, minWidth: 0, display: 'flex', height: '100%', overflow: 'hidden' }}>
      {/* Left Sidebar: Deck Switcher + Modules + Card Index */}
      <aside
        style={{
          width: 310,
          flexShrink: 0,
          borderRight: '1px solid var(--hairline)',
          background: 'var(--paper-elevated)',
          display: 'flex',
          flexDirection: 'column',
          minHeight: 0,
          overflow: 'hidden',
        }}
      >
        <div style={{ padding: '14px 14px 10px', borderBottom: '1px solid var(--hairline)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
            <h2 className="font-serif" style={{ margin: 0, fontSize: 16 }}>
              公式默写库
            </h2>
            <span className="badge badge-cobalt tnum">
              已背熟 {deckMasteredCount}/{deck.items.length}
            </span>
          </div>

          {/* Deck Selector */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 6, marginBottom: 10 }}>
            {FORMULA_DECKS.map((d) => {
              const active = d.id === deck.id;
              return (
                <button
                  key={d.id}
                  type="button"
                  onClick={() => {
                    setDeckId(d.id);
                    setModuleFilter('全部模块');
                    setActiveIndex(0);
                    setShowAnswer(false);
                  }}
                  style={{
                    textAlign: 'left',
                    padding: '9px 11px',
                    borderRadius: 10,
                    border: active ? '1.5px solid var(--cobalt)' : '1px solid var(--hairline)',
                    background: active ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                    cursor: 'pointer',
                  }}
                >
                  <div style={{ fontSize: 13, fontWeight: 700, color: active ? 'var(--cobalt)' : 'var(--ink-primary)' }}>
                    {d.title}
                  </div>
                  <div style={{ fontSize: 11.5, color: 'var(--ink-muted)', marginTop: 2 }}>
                    {d.subtitle}
                  </div>
                </button>
              );
            })}
          </div>

          {/* Mastery Progress Bar */}
          <div style={{ marginBottom: 10 }}>
            <div style={{ height: 6, borderRadius: 999, background: 'var(--paper-recessed)', overflow: 'hidden' }}>
              <div
                style={{
                  width: `${deckProgressPct}%`,
                  height: '100%',
                  background: 'var(--jade)',
                  transition: 'width 240ms ease',
                }}
              />
            </div>
          </div>

          {/* Search */}
          <div style={{ position: 'relative', marginBottom: 8 }}>
            <Search
              size={13.5}
              style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--ink-muted)' }}
            />
            <input
              className="input"
              style={{ paddingLeft: 30, paddingTop: 6, paddingBottom: 6, fontSize: 12.5 }}
              value={searchText}
              onChange={(e) => {
                setSearchText(e.target.value);
                setActiveIndex(0);
              }}
              placeholder="搜公式名、泰勒、级数、特征值…"
            />
          </div>

          {/* Module Dropdown */}
          <select
            className="select"
            style={{ fontSize: 12.5, padding: '6px 26px 6px 10px', marginBottom: 8 }}
            value={moduleFilter}
            onChange={(e) => {
              setModuleFilter(e.target.value);
              setActiveIndex(0);
            }}
          >
            {modules.map((m) => (
              <option key={m} value={m}>
                {m}
              </option>
            ))}
          </select>

          {/* Status Filter + Shuffle */}
          <div style={{ display: 'flex', gap: 5, flexWrap: 'wrap' }}>
            {(
              [
                ['all', '全部'],
                ['unmastered', '待默写'],
                ['mastered', '已背熟'],
              ] as const
            ).map(([k, lbl]) => (
              <button
                key={k}
                type="button"
                className={`btn btn-sm ${statusFilter === k ? 'btn-primary' : ''}`}
                style={{ padding: '4px 9px', fontSize: 11.5 }}
                onClick={() => {
                  setStatusFilter(k);
                  setActiveIndex(0);
                }}
              >
                {lbl}
              </button>
            ))}
            <button
              type="button"
              className={`btn btn-sm ${shuffleOrder ? 'btn-primary' : ''}`}
              style={{ padding: '4px 9px', fontSize: 11.5, marginLeft: 'auto' }}
              onClick={() => {
                if (shuffleOrder) {
                  setShuffleOrder(false);
                } else {
                  setShuffleSeed((s) => s + 1);
                  setShuffleOrder(true);
                }
                setActiveIndex(0);
              }}
            >
              <Shuffle size={12} />
              抽背
            </button>
          </div>
        </div>

        {/* Scrollable Card List */}
        <div className="scroller" style={{ flex: 1, padding: '8px 10px', display: 'flex', flexDirection: 'column', gap: 5 }}>
          {filteredCards.map((item, idx) => {
            const isCur = idx === safeIdx;
            const st = mastery[item.id];
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveIndex(idx)}
                style={{
                  textAlign: 'left',
                  padding: '8px 10px',
                  borderRadius: 9,
                  border: isCur ? '1.5px solid var(--cobalt)' : '1px solid var(--hairline)',
                  background: isCur ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: 8,
                }}
              >
                <div style={{ minWidth: 0, flex: 1 }}>
                  <div style={{ fontSize: 11, color: 'var(--ink-muted)' }}>
                    第 {item.no} 题 · {item.tag}
                  </div>
                  <div
                    style={{
                      fontSize: 12.5,
                      fontWeight: 600,
                      color: isCur ? 'var(--cobalt)' : 'var(--ink-primary)',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {item.title}
                  </div>
                </div>
                {st === 'mastered' && <CheckCircle2 size={15} color="var(--jade)" style={{ flexShrink: 0 }} />}
                {st === 'fuzzy' && <RotateCcw size={14} color="var(--seal-vermilion)" style={{ flexShrink: 0 }} />}
              </button>
            );
          })}
          {filteredCards.length === 0 && (
            <div style={{ padding: 24, textAlign: 'center', fontSize: 12.5, color: 'var(--ink-muted)' }}>
              当前筛选下暂无公式卡片
            </div>
          )}
        </div>
      </aside>

      {/* Main Practice Canvas */}
      <main style={{ flex: 1, minWidth: 0, minHeight: 0, display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
        {/* Header Bar */}
        <div
          style={{
            padding: '12px 24px',
            borderBottom: '1px solid var(--hairline)',
            background: 'var(--paper-elevated)',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 12,
          }}
        >
          <div style={{ minWidth: 0 }}>
            <div className="font-serif" style={{ fontSize: 16, fontWeight: 700, color: 'var(--ink-primary)' }}>
              {deck.title}
            </div>
            <div style={{ fontSize: 12, color: 'var(--ink-muted)', marginTop: 2 }}>
              第 {filteredCards.length > 0 ? safeIdx + 1 : 0} / {filteredCards.length} 条 · 快捷键：空格 揭晓答案，←/→ 切题，1 还模糊，2 已背熟
            </div>
          </div>

          <div style={{ display: 'flex', gap: 8 }}>
            <button
              type="button"
              className="btn btn-sm"
              disabled={safeIdx <= 0}
              onClick={() => setActiveIndex((i) => Math.max(0, i - 1))}
            >
              <ChevronLeft size={14} />
              上一条
            </button>
            <button
              type="button"
              className="btn btn-sm"
              disabled={safeIdx >= filteredCards.length - 1}
              onClick={() => setActiveIndex((i) => Math.min(filteredCards.length - 1, i + 1))}
            >
              下一条
              <ChevronRight size={14} />
            </button>
          </div>
        </div>

        {/* Formula Recitation Stage */}
        <div className="scroller" style={{ flex: 1, padding: '28px 32px' }}>
          {currentCard ? (
            <div style={{ maxWidth: 820, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 18 }}>
              {/* Prompt Card (Fill-in-the-blank Recitation View) */}
              <article className="card" style={{ padding: '26px 28px' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 8 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <span className="badge badge-cobalt tnum">第 {currentCard.no} 题</span>
                    <span className="badge badge-neutral">{currentCard.module}</span>
                    <span className="badge badge-neutral">{currentCard.tag}</span>
                  </div>
                  {mastery[currentCard.id] === 'mastered' && (
                    <span className="badge" style={{ background: 'var(--jade-soft)', color: 'var(--jade)' }}>
                      <CheckCircle2 size={12} /> 已背熟
                    </span>
                  )}
                  {mastery[currentCard.id] === 'fuzzy' && (
                    <span className="badge badge-seal">
                      <RotateCcw size={12} /> 需巩固
                    </span>
                  )}
                </div>

                <h3 className="font-serif" style={{ margin: '0 0 14px', fontSize: 19, color: 'var(--ink-primary)' }}>
                  【{currentCard.title}】
                </h3>

                <MathBlock content={currentCard.prompt} fontSizePx={16} />

                <div style={{ marginTop: 22, display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className={`btn ${showAnswer ? '' : 'btn-primary'}`}
                    onClick={() => setShowAnswer((v) => !v)}
                  >
                    {showAnswer ? <EyeOff size={15} /> : <Eye size={15} />}
                    {showAnswer ? '隐藏标准公式（空格）' : '揭晓标准公式（空格）'}
                  </button>

                  {showAnswer && (
                    <>
                      <button
                        type="button"
                        className="btn"
                        style={{
                          borderColor: 'var(--seal-vermilion)',
                          color: 'var(--seal-vermilion)',
                          background: 'var(--seal-vermilion-soft)',
                        }}
                        onClick={() => updateStatus(currentCard.id, 'fuzzy')}
                      >
                        <RotateCcw size={14} />
                        还模糊 · 稍后重默 (1)
                      </button>
                      <button
                        type="button"
                        className="btn"
                        style={{
                          borderColor: 'var(--jade)',
                          color: '#FFFFFF',
                          background: 'var(--jade)',
                        }}
                        onClick={() => updateStatus(currentCard.id, 'mastered')}
                      >
                        <CheckCircle2 size={14} />
                        已背熟 · 下一条 (2)
                      </button>
                    </>
                  )}
                </div>
              </article>

              {/* Revealed Answer Card */}
              {showAnswer && (
                <article
                  className="card"
                  style={{
                    padding: '22px 26px',
                    borderColor: 'var(--jade)',
                    background: 'var(--paper-elevated)',
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 12, color: 'var(--jade)', fontSize: 13, fontWeight: 700 }}>
                    <Sparkles size={14} />
                    标准公式答案
                  </div>
                  <MathBlock content={currentCard.answer} fontSizePx={16} />
                </article>
              )}
            </div>
          ) : (
            <div style={{ textAlign: 'center', padding: 60, color: 'var(--ink-muted)' }}>
              当前筛选条件没有匹配的公式卡片，可切换「全部」或清空搜索框。
            </div>
          )}
        </div>
      </main>
    </div>
  );
};
