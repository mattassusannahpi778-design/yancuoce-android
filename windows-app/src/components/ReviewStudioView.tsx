import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Brain,
  CheckCircle2,
  Eye,
  EyeOff,
  RefreshCw,
  Sparkles,
  Trash2,
} from 'lucide-react';
import type { DiagnosisResult, MistakeItem, VariantResult } from '../types';
import { MathBlock, OptionsGrid } from './MathBlock';
import { ModalDialog } from './ModalDialog';

interface ReviewStudioViewProps {
  mistakes: MistakeItem[];
  initialMistakeId?: string | null;
  onSubmitReview: (mistakeId: string, rating: 1 | 2 | 3 | 4) => Promise<void>;
  onDeleteMistake: (mistakeId: string) => Promise<void>;
  onDiagnose: (m: MistakeItem) => Promise<DiagnosisResult>;
  onGenerateVariant: (m: MistakeItem) => Promise<VariantResult>;
}

export const ReviewStudioView: React.FC<ReviewStudioViewProps> = ({
  mistakes,
  initialMistakeId,
  onSubmitReview,
  onDeleteMistake,
  onDiagnose,
  onGenerateVariant,
}) => {
  const [filterMode, setFilterMode] = useState<'due' | 'recurring' | 'all'>('all');
  const [selectedId, setSelectedId] = useState<string | null>(initialMistakeId || null);
  const [showSolution, setShowSolution] = useState(false);
  const [ratingBusy, setRatingBusy] = useState(false);
  const [confirmDeleteItem, setConfirmDeleteItem] = useState<MistakeItem | null>(null);
  const [deletingBusy, setDeletingBusy] = useState(false);

  const [diagMap, setDiagMap] = useState<Record<string, DiagnosisResult>>({});
  const [varMap, setVarMap] = useState<Record<string, VariantResult>>({});
  const [aiBusy, setAiBusy] = useState<'diag' | 'var' | null>(null);

  const activeMistakes = useMemo(() => {
    const nowMs = Date.now();
    return mistakes
      .filter((m) => !m.deleted)
      .filter((m) => {
        if (filterMode === 'due') {
          return !m.next_review_at || new Date(m.next_review_at).getTime() <= nowMs;
        }
        if (filterMode === 'recurring') return m.is_recurring_flag;
        return true;
      })
      .sort((a, b) => {
        const aDue = !a.next_review_at || new Date(a.next_review_at).getTime() <= nowMs ? 0 : 1;
        const bDue = !b.next_review_at || new Date(b.next_review_at).getTime() <= nowMs ? 0 : 1;
        if (aDue !== bDue) return aDue - bDue;
        return (b.created_at || '').localeCompare(a.created_at || '');
      });
  }, [mistakes, filterMode]);

  useEffect(() => {
    if (initialMistakeId && mistakes.some((m) => m.id === initialMistakeId && !m.deleted)) {
      setFilterMode('all');
      setSelectedId(initialMistakeId);
    }
  }, [initialMistakeId, mistakes]);

  useEffect(() => {
    if (!selectedId || !activeMistakes.some((m) => m.id === selectedId)) {
      setSelectedId(activeMistakes[0]?.id || null);
    }
  }, [selectedId, activeMistakes]);

  useEffect(() => {
    setShowSolution(false);
  }, [selectedId]);

  const current = activeMistakes.find((m) => m.id === selectedId) || null;
  const currentDiag = current ? diagMap[current.id] : undefined;
  const currentVar = current ? varMap[current.id] : undefined;

  const handleRate = async (rating: 1 | 2 | 3 | 4) => {
    if (!current) return;
    setRatingBusy(true);
    try {
      await onSubmitReview(current.id, rating);
      setShowSolution(false);
    } finally {
      setRatingBusy(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!confirmDeleteItem) return;
    setDeletingBusy(true);
    try {
      await onDeleteMistake(confirmDeleteItem.id);
      setConfirmDeleteItem(null);
    } finally {
      setDeletingBusy(false);
    }
  };

  const handleRunDiagnosis = async () => {
    if (!current) return;
    setAiBusy('diag');
    try {
      const res = await onDiagnose(current);
      setDiagMap((prev) => ({ ...prev, [current.id]: res }));
      setShowSolution(true);
    } finally {
      setAiBusy(null);
    }
  };

  const handleRunVariant = async () => {
    if (!current) return;
    setAiBusy('var');
    try {
      const res = await onGenerateVariant(current);
      setVarMap((prev) => ({ ...prev, [current.id]: res }));
    } finally {
      setAiBusy(null);
    }
  };

  return (
    <div style={{ flex: 1, minWidth: 0, display: 'flex', height: '100%', overflow: 'hidden' }}>
      {/* Left Queue */}
      <aside
        style={{
          width: 320,
          flexShrink: 0,
          borderRight: '1px solid var(--hairline)',
          background: 'var(--paper-elevated)',
          display: 'flex',
          flexDirection: 'column',
        }}
      >
        <div style={{ padding: '14px 14px 12px', borderBottom: '1px solid var(--hairline)' }}>
          <h2 className="font-serif" style={{ margin: '0 0 10px', fontSize: 16 }}>
            FSRS 间隔复习队列
          </h2>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 5 }}>
            {[
              { id: 'all', label: '全部错题' },
              { id: 'due', label: '今日到期' },
              { id: 'recurring', label: '高频再错' },
            ].map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setFilterMode(tab.id as 'all' | 'due' | 'recurring')}
                style={{
                  border: '1px solid var(--hairline)',
                  borderRadius: 8,
                  padding: '5px 0',
                  fontSize: 12,
                  fontWeight: 600,
                  cursor: 'pointer',
                  background: filterMode === tab.id ? 'var(--ink-primary)' : 'var(--paper-canvas)',
                  color: filterMode === tab.id ? 'var(--paper-elevated)' : 'var(--ink-secondary)',
                }}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        <div className="scroller" style={{ flex: 1, padding: 10, display: 'flex', flexDirection: 'column', gap: 7 }}>
          {activeMistakes.length === 0 ? (
            <div style={{ padding: 24, textAlign: 'center', color: 'var(--ink-muted)', fontSize: 13 }}>
              <CheckCircle2 size={28} style={{ color: 'var(--jade)', marginBottom: 8 }} />
              <div>当前筛选下没有待复习错题！</div>
            </div>
          ) : (
            activeMistakes.map((m) => {
              const active = m.id === selectedId;
              const isDue = !m.next_review_at || new Date(m.next_review_at).getTime() <= Date.now();
              return (
                <div
                  key={m.id}
                  onClick={() => setSelectedId(m.id)}
                  style={{
                    padding: '10px 12px',
                    borderRadius: 10,
                    cursor: 'pointer',
                    border: active ? '1px solid var(--cobalt)' : '1px solid transparent',
                    background: active ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 6 }}>
                    <span style={{ fontSize: 12, fontWeight: 700, color: m.is_recurring_flag ? 'var(--seal-vermilion)' : 'var(--cobalt)', flex: 1, minWidth: 0 }}>
                      {m.specific_pattern}
                    </span>
                    {isDue && <span className="badge badge-seal">到期</span>}
                    <button
                      type="button"
                      title="删除此复习题"
                      aria-label="删除此复习题"
                      onClick={(e) => {
                        e.stopPropagation();
                        setConfirmDeleteItem(m);
                      }}
                      style={{
                        border: 'none',
                        background: 'transparent',
                        color: 'var(--ink-muted)',
                        cursor: 'pointer',
                        padding: 4,
                        borderRadius: 6,
                        display: 'inline-flex',
                        alignItems: 'center',
                      }}
                    >
                      <Trash2 size={13.5} />
                    </button>
                  </div>
                  <div
                    style={{
                      fontSize: 12,
                      color: 'var(--ink-secondary)',
                      marginTop: 4,
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      display: '-webkit-box',
                      WebkitLineClamp: 2,
                      WebkitBoxOrient: 'vertical',
                    }}
                  >
                    {m.stem_latex}
                  </div>
                  <div className="tnum" style={{ fontSize: 11, color: 'var(--ink-muted)', marginTop: 5 }}>
                    已复盘 {m.fsrs_reps} 次 · 失手 {m.wrong_count} 次
                  </div>
                </div>
              );
            })
          )}
        </div>
      </aside>

      {/* Active Review Canvas */}
      <main className="scroller" style={{ flex: 1, minWidth: 0, padding: '24px 32px', background: 'var(--paper-canvas)' }}>
        {!current ? (
          <div style={{ height: '100%', display: 'grid', placeItems: 'center', color: 'var(--ink-muted)' }}>
            从左侧选择一道错题开始 FSRS 间隔复习与 AI 变式巩固。
          </div>
        ) : (
          <div style={{ maxWidth: 860, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 18 }}>
            <article className="card" style={{ padding: '24px 28px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 8 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span className="badge badge-cobalt">{current.chapter}</span>
                  <span className="badge badge-neutral">{current.specific_pattern}</span>
                  {current.is_recurring_flag && (
                    <span className="badge badge-seal">
                      <AlertTriangle size={12} />
                      高频再错
                    </span>
                  )}
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                  <span className="tnum" style={{ fontSize: 12.5, color: 'var(--ink-secondary)' }}>
                    已复盘 {current.fsrs_reps} 次 · 失手 {current.wrong_count} 次
                  </span>
                  <button
                    type="button"
                    className="btn btn-sm"
                    style={{ color: 'var(--seal-vermilion)', borderColor: 'color-mix(in oklab, var(--seal-vermilion) 28%, var(--hairline))' }}
                    onClick={() => setConfirmDeleteItem(current)}
                  >
                    <Trash2 size={13} />
                    删除此错题
                  </button>
                </div>
              </div>

              <MathBlock content={current.stem_latex} fontSizePx={16} />

              {current.image_base64 && (
                <div style={{ marginTop: 14, background: '#FFFFFF', borderRadius: 10, padding: 12, textAlign: 'center', border: '1px solid var(--hairline)' }}>
                  <img
                    src={`data:image/png;base64,${current.image_base64}`}
                    alt="错题原图"
                    style={{ maxWidth: '100%', maxHeight: 280, objectFit: 'contain' }}
                  />
                </div>
              )}

              <OptionsGrid options={current.options} />

              {current.user_wrong_note && (
                <div style={{ marginTop: 14, padding: '10px 14px', borderRadius: 9, background: 'var(--seal-vermilion-soft)', color: 'var(--seal-vermilion)', fontSize: 13 }}>
                  <strong>当时失误点：</strong>
                  {current.user_wrong_note}
                </div>
              )}
            </article>

            {/* AI Tools & Answer Reveal Bar */}
            <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
              <button
                type="button"
                className="btn"
                style={{ flex: 1 }}
                onClick={() => setShowSolution((v) => !v)}
              >
                {showSolution ? <EyeOff size={15} /> : <Eye size={15} />}
                {showSolution ? '收起答案与解析' : '展开答案与 AI 解析'}
              </button>

              <button
                type="button"
                className="btn btn-primary"
                disabled={aiBusy !== null}
                onClick={handleRunDiagnosis}
              >
                <Brain size={15} />
                {aiBusy === 'diag' ? 'AI 深度诊断中…' : 'AI 深度错因诊断'}
              </button>

              <button
                type="button"
                className="btn"
                disabled={aiBusy !== null}
                onClick={handleRunVariant}
              >
                <Sparkles size={15} />
                {aiBusy === 'var' ? '生成同构变式题中…' : '生成同构变式题'}
              </button>
            </div>

            {showSolution && (
              <section className="card" style={{ padding: '20px 24px', display: 'flex', flexDirection: 'column', gap: 14 }}>
                {current.correct_answer_latex && (
                  <div>
                    <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--jade)', marginBottom: 6 }}>参考答案</div>
                    <MathBlock content={current.correct_answer_latex} fontSizePx={15} />
                  </div>
                )}

                {(currentDiag?.error_cause || current.error_cause_diagnosis) && (
                  <div style={{ padding: 12, borderRadius: 10, background: 'var(--ochre-soft)' }}>
                    <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--ochre)', marginBottom: 4 }}>错因根因诊断</div>
                    <MathBlock content={currentDiag?.error_cause || current.error_cause_diagnosis} fontSizePx={14} />
                    {currentDiag?.memory_anchor && (
                      <div style={{ marginTop: 8, fontSize: 13, fontWeight: 600, color: 'var(--ink-primary)' }}>
                        避坑口诀：{currentDiag.memory_anchor}
                      </div>
                    )}
                  </div>
                )}

                {(currentDiag?.step_by_step_latex || current.ai_solution_latex) && (
                  <div>
                    <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--cobalt)', marginBottom: 6 }}>完整分步解析</div>
                    <MathBlock content={currentDiag?.step_by_step_latex || current.ai_solution_latex} fontSizePx={14.5} />
                  </div>
                )}
              </section>
            )}

            {/* Isomorphic Variant Card */}
            {currentVar && (
              <section className="card" style={{ padding: '20px 24px', borderColor: 'var(--cobalt)' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                  <span className="badge badge-cobalt">AI 同构变式强化题</span>
                  <span style={{ fontSize: 12, color: 'var(--ink-secondary)' }}>变形点：{currentVar.key_mutation}</span>
                </div>
                <MathBlock content={currentVar.stem_latex} fontSizePx={15} />
                <details style={{ marginTop: 12 }}>
                  <summary style={{ cursor: 'pointer', fontSize: 13, fontWeight: 600, color: 'var(--cobalt)' }}>
                    展开变式题参考答案与解析
                  </summary>
                  <div style={{ marginTop: 10, padding: 12, borderRadius: 10, background: 'var(--paper-canvas)' }}>
                    <MathBlock content={`**答案**：${currentVar.answer_latex}\n\n${currentVar.solution_latex}`} fontSizePx={14} />
                  </div>
                </details>
              </section>
            )}

            {/* FSRS 4-Level Grading Dock */}
            <section className="card" style={{ padding: '16px 20px' }}>
              <div style={{ fontSize: 13, fontWeight: 700, marginBottom: 10 }}>
                本次复盘掌握反馈（提交后自动按 FSRS-4.5 排定下次复习时间并同步手机端）
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 10 }}>
                {[
                  { r: 1 as const, label: '1 · 忘了', sub: '需短期重练', cls: 'btn-seal' },
                  { r: 2 as const, label: '2 · 困难', sub: '卡壳后想起', cls: '' },
                  { r: 3 as const, label: '3 · 良好', sub: '顺利解出', cls: 'btn-primary' },
                  { r: 4 as const, label: '4 · 轻松', sub: '秒杀陷阱', cls: 'btn-jade' },
                ].map((opt) => (
                  <button
                    key={opt.r}
                    type="button"
                    disabled={ratingBusy}
                    onClick={() => handleRate(opt.r)}
                    className={`btn ${opt.cls}`}
                    style={{ flexDirection: 'column', gap: 2, padding: '10px 8px' }}
                  >
                    <span>{ratingBusy ? <RefreshCw size={14} className="spin" /> : opt.label}</span>
                    <span style={{ fontSize: 11, opacity: 0.8, fontWeight: 400 }}>{opt.sub}</span>
                  </button>
                ))}
              </div>
            </section>
          </div>
        )}
      </main>

      <ModalDialog
        open={confirmDeleteItem !== null}
        onClose={() => !deletingBusy && setConfirmDeleteItem(null)}
        title="确认移出复习队列并删除错题"
        maxWidth={440}
      >
        <div style={{ padding: '18px 22px', display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div style={{ fontSize: 13.5, lineHeight: 1.7, color: 'var(--ink-secondary)' }}>
            确定要删除考点「<strong>{confirmDeleteItem?.specific_pattern}</strong>」下的这道错题吗？删除后将从 FSRS 复习队列和错题图谱移除，并同步到手机端与云端。
          </div>
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
            <button
              type="button"
              className="btn"
              disabled={deletingBusy}
              onClick={() => setConfirmDeleteItem(null)}
            >
              取消
            </button>
            <button
              type="button"
              className="btn btn-seal"
              disabled={deletingBusy}
              onClick={handleConfirmDelete}
            >
              <Trash2 size={14} />
              {deletingBusy ? '删除中…' : '确认删除'}
            </button>
          </div>
        </div>
      </ModalDialog>
    </div>
  );
};
