import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Eye,
  EyeOff,
  Layers,
  Plus,
  Search,
  Sparkles,
  Trash2,
  ZoomIn,
} from 'lucide-react';
import type { CollectMistakeResponse, ExamPaper, ExamQuestion, MistakeItem } from '../types';
import { resolveServerUrl } from '../lib/api';
import { extractChoiceAnswerLetter, MathBlock, OptionsGrid } from './MathBlock';
import { ModalDialog } from './ModalDialog';

interface ExamWorkspaceViewProps {
  cloudBaseUrl: string;
  isAdmin: boolean;
  exams: ExamPaper[];
  mistakes: MistakeItem[];
  isCollecting: boolean;
  latestOutcome: CollectMistakeResponse | null;
  onDismissOutcome: () => void;
  onCollectFromExam: (question: ExamQuestion, exam: ExamPaper, wrongNote: string) => Promise<void>;
  onImportMarkdown: (title: string, subject: string, year: number, markdown: string) => Promise<void>;
  onDeleteExam: (examId: string) => Promise<void>;
  onJumpToAtlas: (nodeId?: string) => void;
}

interface PatternBucket {
  key: string;
  chapter: string;
  coreTopic: string;
  pattern: string;
  items: Array<{ exam: ExamPaper; question: ExamQuestion }>;
}

export const ExamWorkspaceView: React.FC<ExamWorkspaceViewProps> = ({
  cloudBaseUrl,
  isAdmin,
  exams,
  mistakes,
  isCollecting,
  latestOutcome,
  onDismissOutcome,
  onCollectFromExam,
  onImportMarkdown,
  onDeleteExam,
  onJumpToAtlas,
}) => {
  const [subjectFilter, setSubjectFilter] = useState<string>('全部');
  const [browseMode, setBrowseMode] = useState<'paper' | 'pattern'>('paper');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedChapter, setSelectedChapter] = useState<string>('全部章节');

  const [selectedExamId, setSelectedExamId] = useState<string | null>(exams[0]?.id || null);
  const [selectedPatternKey, setSelectedPatternKey] = useState<string | null>(null);
  const [questionIndex, setQuestionIndex] = useState(0);

  const [showAnswer, setShowAnswer] = useState(false);
  const [selectedChoice, setSelectedChoice] = useState<string | null>(null);
  const [wrongNote, setWrongNote] = useState('');
  const [zoomImageUrl, setZoomImageUrl] = useState<string | null>(null);

  // Admin Markdown import dialog
  const [showImportModal, setShowImportModal] = useState(false);
  const [impTitle, setImpTitle] = useState('');
  const [impSubject, setImpSubject] = useState('考研数学二');
  const [impYear, setImpYear] = useState('2026');
  const [impMd, setImpMd] = useState('');
  const [impBusy, setImpBusy] = useState(false);

  const subjects = useMemo(() => {
    const set = new Set<string>();
    exams.forEach((e) => set.add(e.subject));
    return ['全部', ...Array.from(set)];
  }, [exams]);

  const filteredExams = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return exams
      .filter((e) => subjectFilter === '全部' || e.subject === subjectFilter)
      .filter(
        (e) =>
          !q ||
          e.title.toLowerCase().includes(q) ||
          String(e.year).includes(q) ||
          e.subject.toLowerCase().includes(q)
      )
      .sort((a, b) => b.year - a.year || a.title.localeCompare(b.title));
  }, [exams, subjectFilter, searchQuery]);

  // Pattern buckets for 按题型分类 mode
  const allPatternBuckets = useMemo<PatternBucket[]>(() => {
    const map = new Map<string, PatternBucket>();
    for (const exam of filteredExams) {
      for (const q of exam.questions) {
        const ch = q.hint_chapter || '未分类章节';
        const topic = q.hint_core_topic || '综合考点';
        const pat = q.hint_pattern || topic;
        const key = `${ch}|||${pat}`;
        if (!map.has(key)) {
          map.set(key, { key, chapter: ch, coreTopic: topic, pattern: pat, items: [] });
        }
        map.get(key)!.items.push({ exam, question: q });
      }
    }
    return Array.from(map.values()).sort((a, b) => b.items.length - a.items.length);
  }, [filteredExams]);

  const chapters = useMemo(() => {
    const set = new Set<string>();
    allPatternBuckets.forEach((b) => set.add(b.chapter));
    return ['全部章节', ...Array.from(set)];
  }, [allPatternBuckets]);

  const filteredPatterns = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return allPatternBuckets.filter(
      (b) =>
        (selectedChapter === '全部章节' || b.chapter === selectedChapter) &&
        (!q ||
          b.pattern.toLowerCase().includes(q) ||
          b.chapter.toLowerCase().includes(q) ||
          b.coreTopic.toLowerCase().includes(q))
    );
  }, [allPatternBuckets, selectedChapter, searchQuery]);

  // Ensure valid selection when switching filters
  useEffect(() => {
    if (browseMode === 'paper') {
      if (!selectedExamId || !filteredExams.some((e) => e.id === selectedExamId)) {
        setSelectedExamId(filteredExams[0]?.id || null);
        setQuestionIndex(0);
      }
    } else {
      if (!selectedPatternKey || !filteredPatterns.some((p) => p.key === selectedPatternKey)) {
        setSelectedPatternKey(filteredPatterns[0]?.key || null);
        setQuestionIndex(0);
      }
    }
  }, [browseMode, filteredExams, filteredPatterns, selectedExamId, selectedPatternKey]);

  const activeSequence = useMemo<Array<{ exam: ExamPaper; question: ExamQuestion }>>(() => {
    if (browseMode === 'paper') {
      const paper = filteredExams.find((e) => e.id === selectedExamId);
      if (!paper) return [];
      return [...paper.questions]
        .sort((a, b) => a.order_num - b.order_num)
        .map((question) => ({ exam: paper, question }));
    }
    const bucket = filteredPatterns.find((p) => p.key === selectedPatternKey);
    if (!bucket) return [];
    return [...bucket.items].sort((a, b) => b.exam.year - a.exam.year || a.question.order_num - b.question.order_num);
  }, [browseMode, filteredExams, selectedExamId, filteredPatterns, selectedPatternKey]);

  const safeIndex = Math.min(questionIndex, Math.max(0, activeSequence.length - 1));
  const currentPair = activeSequence[safeIndex] || null;
  const correctChoiceLetter = useMemo(
    () => (currentPair ? extractChoiceAnswerLetter(currentPair.question.answer_latex) : null),
    [currentPair]
  );

  // Reset answer reveal & choice selection when changing question
  useEffect(() => {
    setShowAnswer(false);
    setSelectedChoice(null);
    setWrongNote('');
  }, [currentPair?.question.id]);

  // Desktop keyboard shortcuts: Left/Right arrow switch question, Space reveals answer, A/B/C/D pick choice
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || showImportModal || zoomImageUrl) {
        return;
      }
      if (e.key === 'ArrowLeft' && safeIndex > 0) {
        e.preventDefault();
        setQuestionIndex(safeIndex - 1);
      } else if (e.key === 'ArrowRight' && safeIndex < activeSequence.length - 1) {
        e.preventDefault();
        setQuestionIndex(safeIndex + 1);
      } else if (e.key === ' ') {
        e.preventDefault();
        setShowAnswer((v) => !v);
      } else if (
        currentPair &&
        currentPair.question.options.length > 0 &&
        ['a', 'b', 'c', 'd'].includes(e.key.toLowerCase()) &&
        !e.ctrlKey &&
        !e.metaKey &&
        !e.altKey
      ) {
        const picked = e.key.toUpperCase();
        setSelectedChoice(picked);
        setShowAnswer(true);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [safeIndex, activeSequence.length, showImportModal, zoomImageUrl, currentPair]);

  const collectedQuestionIds = useMemo(
    () => new Set(mistakes.filter((m) => !m.deleted && m.source_question_id).map((m) => m.source_question_id!)),
    [mistakes]
  );

  const mistakeCountByExam = useMemo(() => {
    const map = new Map<string, number>();
    mistakes.forEach((m) => {
      if (!m.deleted && m.source_exam_id) {
        map.set(m.source_exam_id, (map.get(m.source_exam_id) || 0) + 1);
      }
    });
    return map;
  }, [mistakes]);

  const handleImportSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!impTitle.trim() || !impMd.trim()) return;
    setImpBusy(true);
    try {
      await onImportMarkdown(impTitle.trim(), impSubject, Number(impYear) || 2026, impMd);
      setShowImportModal(false);
      setImpTitle('');
      setImpMd('');
    } finally {
      setImpBusy(false);
    }
  };

  return (
    <div style={{ flex: 1, minWidth: 0, display: 'flex', height: '100%', overflow: 'hidden' }}>
      {/* Column 1: Left Exam / Pattern Navigator */}
      <aside
        style={{
          width: 300,
          flexShrink: 0,
          borderRight: '1px solid var(--hairline)',
          background: 'var(--paper-elevated)',
          display: 'flex',
          flexDirection: 'column',
        }}
      >
        <div style={{ padding: '14px 14px 10px', borderBottom: '1px solid var(--hairline)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
            <h2 className="font-serif" style={{ margin: 0, fontSize: 16 }}>
              历年真题库
            </h2>
            {isAdmin && (
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => setShowImportModal(true)}
              >
                <Plus size={13} />
                导入真题
              </button>
            )}
          </div>

          {/* Dual Browse Mode Switch */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: '1fr 1fr',
              gap: 4,
              padding: 3,
              borderRadius: 9,
              background: 'var(--paper-recessed)',
              marginBottom: 10,
            }}
          >
            <button
              type="button"
              onClick={() => {
                setBrowseMode('paper');
                setQuestionIndex(0);
              }}
              style={{
                border: 'none',
                borderRadius: 7,
                padding: '6px 0',
                fontSize: 12.5,
                fontWeight: 600,
                cursor: 'pointer',
                background: browseMode === 'paper' ? 'var(--paper-elevated)' : 'transparent',
                color: browseMode === 'paper' ? 'var(--ink-primary)' : 'var(--ink-secondary)',
                boxShadow: browseMode === 'paper' ? '0 1px 3px rgba(0,0,0,0.08)' : 'none',
              }}
            >
              按年份套卷
            </button>
            <button
              type="button"
              onClick={() => {
                setBrowseMode('pattern');
                setQuestionIndex(0);
              }}
              style={{
                border: 'none',
                borderRadius: 7,
                padding: '6px 0',
                fontSize: 12.5,
                fontWeight: 600,
                cursor: 'pointer',
                background: browseMode === 'pattern' ? 'var(--paper-elevated)' : 'transparent',
                color: browseMode === 'pattern' ? 'var(--ink-primary)' : 'var(--ink-secondary)',
                boxShadow: browseMode === 'pattern' ? '0 1px 3px rgba(0,0,0,0.08)' : 'none',
              }}
            >
              按题型分类
            </button>
          </div>

          {/* Search */}
          <div style={{ position: 'relative', marginBottom: 10 }}>
            <Search
              size={14}
              style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--ink-muted)' }}
            />
            <input
              className="input"
              style={{ paddingLeft: 32, paddingTop: 7, paddingBottom: 7, fontSize: 12.5 }}
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={browseMode === 'paper' ? '搜年份或试卷名…' : '搜题型或章节…'}
            />
          </div>

          {/* Subject Pills */}
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 5 }}>
            {subjects.map((sub) => (
              <button
                key={sub}
                type="button"
                onClick={() => {
                  setSubjectFilter(sub);
                  setQuestionIndex(0);
                }}
                style={{
                  border: '1px solid var(--hairline)',
                  borderRadius: 999,
                  padding: '3px 9px',
                  fontSize: 11.5,
                  fontWeight: 600,
                  cursor: 'pointer',
                  background: subjectFilter === sub ? 'var(--ink-primary)' : 'transparent',
                  color: subjectFilter === sub ? 'var(--paper-elevated)' : 'var(--ink-secondary)',
                }}
              >
                {sub.replace('考研', '')}
              </button>
            ))}
          </div>

          {browseMode === 'pattern' && (
            <select
              className="select"
              style={{ marginTop: 8, padding: '6px 10px', fontSize: 12 }}
              value={selectedChapter}
              onChange={(e) => {
                setSelectedChapter(e.target.value);
                setQuestionIndex(0);
              }}
            >
              {chapters.map((c) => (
                <option key={c} value={c}>
                  {c}
                </option>
              ))}
            </select>
          )}
        </div>

        {/* Scrollable List */}
        <div className="scroller" style={{ flex: 1, padding: 10, display: 'flex', flexDirection: 'column', gap: 6 }}>
          {browseMode === 'paper' ? (
            filteredExams.length === 0 ? (
              <div style={{ padding: 20, textAlign: 'center', color: 'var(--ink-muted)', fontSize: 13 }}>
                暂无匹配真题卷，点击顶部「云端同步」拉取最新题库。
              </div>
            ) : (
              filteredExams.map((exam) => {
                const active = exam.id === selectedExamId;
                const colCount = mistakeCountByExam.get(exam.id) || 0;
                return (
                  <div
                    key={exam.id}
                    onClick={() => {
                      setSelectedExamId(exam.id);
                      setQuestionIndex(0);
                    }}
                    style={{
                      padding: '10px 12px',
                      borderRadius: 10,
                      cursor: 'pointer',
                      border: active ? '1px solid var(--cobalt)' : '1px solid transparent',
                      background: active ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                      transition: 'background-color 140ms ease',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 6 }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                        <span className="badge badge-cobalt tnum">{exam.year}</span>
                        <span style={{ fontSize: 11.5, color: 'var(--ink-muted)' }}>
                          {exam.subject.replace('考研', '')}
                        </span>
                      </div>
                      <span className="tnum" style={{ fontSize: 11, color: 'var(--ink-muted)' }}>
                        {exam.question_count}题{colCount > 0 ? ` · ${colCount}错` : ''}
                      </span>
                    </div>
                    <div
                      style={{
                        fontWeight: 600,
                        fontSize: 13,
                        marginTop: 5,
                        color: active ? 'var(--cobalt)' : 'var(--ink-primary)',
                        lineHeight: 1.4,
                      }}
                    >
                      {exam.title}
                    </div>
                    {isAdmin && active && (
                      <div style={{ marginTop: 6, display: 'flex', justifyContent: 'flex-end' }}>
                        <button
                          type="button"
                          className="btn btn-ghost btn-sm"
                          style={{ color: 'var(--seal-vermilion)', padding: '2px 6px' }}
                          onClick={(ev) => {
                            ev.stopPropagation();
                            if (window.confirm(`确定删除真题卷「${exam.title}」？此操作会同步云端删除。`)) {
                              onDeleteExam(exam.id);
                            }
                          }}
                        >
                          <Trash2 size={12} />
                          删除卷子
                        </button>
                      </div>
                    )}
                  </div>
                );
              })
            )
          ) : (
            filteredPatterns.map((bucket) => {
              const active = bucket.key === selectedPatternKey;
              return (
                <div
                  key={bucket.key}
                  onClick={() => {
                    setSelectedPatternKey(bucket.key);
                    setQuestionIndex(0);
                  }}
                  style={{
                    padding: '10px 12px',
                    borderRadius: 10,
                    cursor: 'pointer',
                    border: active ? '1px solid var(--cobalt)' : '1px solid transparent',
                    background: active ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                    <span style={{ fontSize: 11, color: 'var(--ink-muted)' }}>{bucket.chapter}</span>
                    <span className="badge badge-cobalt tnum">{bucket.items.length} 题</span>
                  </div>
                  <div
                    style={{
                      fontWeight: 600,
                      fontSize: 13,
                      marginTop: 4,
                      color: active ? 'var(--cobalt)' : 'var(--ink-primary)',
                    }}
                  >
                    {bucket.pattern}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </aside>

      {/* Column 2 & 3: Practice Folio + Right Answer & Mistake Collect Dock */}
      {!currentPair ? (
        <div style={{ flex: 1, display: 'grid', placeItems: 'center', color: 'var(--ink-muted)' }}>
          <div style={{ textAlign: 'center' }}>
            <BookOpen size={36} style={{ opacity: 0.4, marginBottom: 10 }} />
            <div>请在左侧选择一份历年真题卷或题型分类开始演练</div>
          </div>
        </div>
      ) : (
        <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
          {/* Sticky Paper Header & Question Number Strip */}
          <div
            style={{
              padding: '12px 22px',
              borderBottom: '1px solid var(--hairline)',
              background: 'var(--paper-elevated)',
              flexShrink: 0,
            }}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
              <div>
                <div className="font-serif" style={{ fontWeight: 700, fontSize: 16 }}>
                  {currentPair.exam.title}
                </div>
                <div style={{ fontSize: 12, color: 'var(--ink-muted)', marginTop: 2 }}>
                  第 <strong className="tnum">{safeIndex + 1} / {activeSequence.length}</strong> 题 ·{' '}
                  {currentPair.question.question_type} · 快捷键：← / → 切题，空格查看解析
                </div>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <button
                  type="button"
                  className="btn btn-sm"
                  disabled={safeIndex <= 0}
                  onClick={() => setQuestionIndex(safeIndex - 1)}
                >
                  <ChevronLeft size={15} />
                  上一题
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  disabled={safeIndex >= activeSequence.length - 1}
                  onClick={() => setQuestionIndex(safeIndex + 1)}
                >
                  下一题
                  <ChevronRight size={15} />
                </button>
              </div>
            </div>

            {/* Question Number Ribbon */}
            <div
              className="scroller"
              onWheel={(e) => {
                if (Math.abs(e.deltaY) > Math.abs(e.deltaX)) {
                  e.currentTarget.scrollLeft += e.deltaY;
                }
              }}
              style={{ display: 'flex', gap: 6, overflowX: 'auto', overflowY: 'hidden', marginTop: 10, paddingBottom: 4 }}
            >
              {activeSequence.map((item, idx) => {
                const isCur = idx === safeIndex;
                const isCol = collectedQuestionIds.has(item.question.id);
                return (
                  <button
                    key={item.question.id}
                    type="button"
                    onClick={() => setQuestionIndex(idx)}
                    className="tnum"
                    style={{
                      flexShrink: 0,
                      padding: '4px 11px',
                      borderRadius: 7,
                      fontSize: 12,
                      fontWeight: 600,
                      cursor: 'pointer',
                      border: isCur
                        ? '1px solid var(--cobalt)'
                        : isCol
                          ? '1px solid var(--seal-vermilion)'
                          : '1px solid var(--hairline)',
                      background: isCur
                        ? 'var(--cobalt)'
                        : isCol
                          ? 'var(--seal-vermilion-soft)'
                          : 'var(--paper-canvas)',
                      color: isCur
                        ? '#FFFFFF'
                        : isCol
                          ? 'var(--seal-vermilion)'
                          : 'var(--ink-secondary)',
                    }}
                  >
                    {browseMode === 'paper' ? `第${item.question.order_num}题` : `${item.exam.year}·T${item.question.order_num}`}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Wide-Screen Split: Left Question Stem & Diagram / Right Answer & AI Collect Dock */}
          <div style={{ flex: 1, minHeight: 0, display: 'flex', overflow: 'hidden' }}>
            {/* Center-Left: Question Stem + Diagram + Options */}
            <div className="scroller" style={{ flex: 1, padding: '24px 28px', minWidth: 0 }}>
              <article className="card" style={{ padding: '24px 28px', maxWidth: 820, margin: '0 auto' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <span className="badge badge-cobalt tnum">
                      {currentPair.exam.year} 年 · 第 {currentPair.question.order_num} 题
                    </span>
                    <span className="badge badge-neutral">{currentPair.question.question_type}</span>
                    {collectedQuestionIds.has(currentPair.question.id) && (
                      <span className="badge badge-seal">
                        <CheckCircle2 size={12} />
                        已收入错题库
                      </span>
                    )}
                  </div>
                </div>

                <MathBlock content={currentPair.question.stem_latex} fontSizePx={16} />

                {/* Authentic PDF Cropped Diagram (Tap to Fullscreen Zoom) */}
                {currentPair.question.image_url && (
                  <div
                    style={{
                      marginTop: 18,
                      padding: 12,
                      borderRadius: 12,
                      border: '1px solid var(--hairline)',
                      background: '#FFFFFF',
                      textAlign: 'center',
                    }}
                  >
                    <img
                      src={resolveServerUrl(cloudBaseUrl, currentPair.question.image_url)}
                      alt="真题原卷配图"
                      onClick={() => setZoomImageUrl(resolveServerUrl(cloudBaseUrl, currentPair.question.image_url))}
                      style={{
                        maxWidth: '100%',
                        maxHeight: 340,
                        objectFit: 'contain',
                        cursor: 'zoom-in',
                        borderRadius: 6,
                      }}
                    />
                    <div
                      style={{
                        marginTop: 6,
                        fontSize: 11.5,
                        color: '#6E7480',
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: 5,
                      }}
                    >
                      <ZoomIn size={12.5} />
                      真题原卷高清配图 · 点击可放大查看
                    </div>
                  </div>
                )}

                <OptionsGrid
                  options={currentPair.question.options}
                  selectedLetter={selectedChoice}
                  correctLetter={correctChoiceLetter}
                  revealResult={Boolean(selectedChoice) || showAnswer}
                  onSelect={(letter) => {
                    setSelectedChoice(letter);
                    setShowAnswer(true);
                  }}
                />

                {selectedChoice && correctChoiceLetter && (
                  <div
                    style={{
                      marginTop: 14,
                      padding: '10px 14px',
                      borderRadius: 10,
                      border: `1px solid ${selectedChoice === correctChoiceLetter ? 'var(--jade)' : 'var(--seal-vermilion)'}`,
                      background: selectedChoice === correctChoiceLetter ? 'var(--jade-soft)' : 'var(--seal-vermilion-soft)',
                      color: selectedChoice === correctChoiceLetter ? 'var(--jade)' : 'var(--seal-vermilion)',
                      fontSize: 13.5,
                      fontWeight: 600,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 10,
                    }}
                  >
                    <span>
                      {selectedChoice === correctChoiceLetter
                        ? `✓ 回答正确！所选 (${selectedChoice}) 与标准答案一致`
                        : `✗ 你选择了 (${selectedChoice})，正确答案为 (${correctChoiceLetter}) — 建议在右侧收藏入错题本`}
                    </span>
                    <button
                      type="button"
                      className="btn btn-sm"
                      onClick={() => {
                        setSelectedChoice(null);
                        setShowAnswer(false);
                      }}
                    >
                      重选
                    </button>
                  </div>
                )}
              </article>

              {/* Recurrence Alert Banner right beneath stem if just collected */}
              {latestOutcome && (
                <div
                  className="card"
                  style={{
                    maxWidth: 820,
                    margin: '16px auto 0',
                    padding: 18,
                    borderColor: latestOutcome.recurrence_alert.is_recurring
                      ? 'var(--seal-vermilion)'
                      : 'var(--jade)',
                    background: latestOutcome.recurrence_alert.is_recurring
                      ? 'var(--seal-vermilion-soft)'
                      : 'var(--jade-soft)',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12 }}>
                    <div style={{ display: 'flex', gap: 10 }}>
                      {latestOutcome.recurrence_alert.is_recurring ? (
                        <AlertTriangle size={20} color="var(--seal-vermilion)" style={{ flexShrink: 0, marginTop: 2 }} />
                      ) : (
                        <CheckCircle2 size={20} color="var(--jade)" style={{ flexShrink: 0, marginTop: 2 }} />
                      )}
                      <div>
                        <div style={{ fontWeight: 700, fontSize: 14.5 }}>
                          {latestOutcome.recurrence_alert.warning_message}
                        </div>
                        <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginTop: 4 }}>
                          三级考点：{latestOutcome.taxonomy_node.chapter} › {latestOutcome.taxonomy_node.core_topic} ›{' '}
                          <strong>{latestOutcome.taxonomy_node.specific_pattern}</strong>
                        </div>
                        {latestOutcome.recurrence_alert.trap_summary && (
                          <div style={{ marginTop: 8 }}>
                            <MathBlock content={`**通用陷阱**：${latestOutcome.recurrence_alert.trap_summary}`} fontSizePx={13.5} />
                          </div>
                        )}
                      </div>
                    </div>
                    <div style={{ display: 'flex', gap: 6, flexShrink: 0 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-primary"
                        onClick={() => {
                          const nid = latestOutcome.taxonomy_node.id;
                          onDismissOutcome();
                          onJumpToAtlas(nid);
                        }}
                      >
                        在图谱中查看
                      </button>
                      <button type="button" className="btn btn-sm" onClick={onDismissOutcome}>
                        关闭
                      </button>
                    </div>
                  </div>
                </div>
              )}
            </div>

            {/* Right Dock: Answer / Analysis + Good-Mistake Collection */}
            <aside
              className="scroller"
              style={{
                width: 400,
                flexShrink: 0,
                borderLeft: '1px solid var(--hairline)',
                background: 'var(--paper-elevated)',
                padding: 20,
                display: 'flex',
                flexDirection: 'column',
                gap: 16,
              }}
            >
              {/* Reveal Answer Card */}
              <div>
                <button
                  type="button"
                  className="btn"
                  style={{ width: '100%', justifyContent: 'center', padding: '10px 14px' }}
                  onClick={() => setShowAnswer((v) => !v)}
                >
                  {showAnswer ? <EyeOff size={15} /> : <Eye size={15} />}
                  {showAnswer ? '收起参考答案与解析' : '核对答案与标准解析（空格）'}
                </button>

                {showAnswer && (
                  <div
                    style={{
                      marginTop: 12,
                      padding: 16,
                      borderRadius: 12,
                      background: 'var(--paper-canvas)',
                      border: '1px solid var(--hairline)',
                      display: 'flex',
                      flexDirection: 'column',
                      gap: 12,
                    }}
                  >
                    {(currentPair.question.hint_chapter || currentPair.question.hint_pattern) && (
                      <div
                        style={{
                          padding: '9px 11px',
                          borderRadius: 9,
                          background: 'var(--cobalt-soft)',
                          color: 'var(--cobalt)',
                        }}
                      >
                        <div style={{ fontSize: 11, opacity: 0.85, display: 'flex', alignItems: 'center', gap: 4 }}>
                          <Layers size={12} />
                          题型归属 · {currentPair.question.hint_chapter} › {currentPair.question.hint_core_topic}
                        </div>
                        <div style={{ fontWeight: 700, fontSize: 13, marginTop: 3 }}>
                          {currentPair.question.hint_pattern}
                        </div>
                      </div>
                    )}

                    <div>
                      <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--jade)', marginBottom: 6 }}>
                        参考答案
                      </div>
                      <MathBlock
                        content={currentPair.question.answer_latex || '暂无标准答案'}
                        fontSizePx={14.5}
                      />
                    </div>

                    <div style={{ borderTop: '1px solid var(--hairline)', paddingTop: 12 }}>
                      <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--cobalt)', marginBottom: 6 }}>
                        标准解析
                      </div>
                      <MathBlock
                        content={currentPair.question.analysis_latex || '暂无详细解析'}
                        fontSizePx={14}
                      />
                    </div>
                  </div>
                )}
              </div>

              {/* Collect Good Mistake Dock */}
              <div
                style={{
                  padding: 16,
                  borderRadius: 12,
                  border: '1px solid var(--hairline)',
                  background: 'var(--paper-canvas)',
                }}
              >
                <div className="font-serif" style={{ fontWeight: 700, fontSize: 15, marginBottom: 6 }}>
                  觉得这道题极具复盘价值？
                </div>
                <div style={{ fontSize: 12, color: 'var(--ink-secondary)', marginBottom: 10 }}>
                  认定为好错题后，云端大模型将校准三级考点粒度并自动检测历史同类再错陷阱。
                </div>
                <textarea
                  className="textarea"
                  value={wrongNote}
                  onChange={(e) => setWrongNote(e.target.value)}
                  placeholder="随手记下你的失误点（可选，将辅助 AI 更精准诊断）"
                />
                <button
                  type="button"
                  className="btn btn-seal"
                  style={{ width: '100%', marginTop: 12, padding: '11px 14px' }}
                  disabled={isCollecting}
                  onClick={() => onCollectFromExam(currentPair.question, currentPair.exam, wrongNote)}
                >
                  <Sparkles size={15} />
                  {isCollecting ? '云端 AI 正在三级归类与查重…' : '认定好错题 · 收藏并 AI 归类'}
                </button>
              </div>
            </aside>
          </div>
        </div>
      )}

      {/* Fullscreen Diagram Lightbox */}
      <ModalDialog
        open={Boolean(zoomImageUrl)}
        onClose={() => setZoomImageUrl(null)}
        title="真题原卷高清配图"
        maxWidth={960}
      >
        {zoomImageUrl && (
          <div style={{ textAlign: 'center', background: '#FFFFFF', padding: 16, borderRadius: 10 }}>
            <img
              src={zoomImageUrl}
              alt="真题原卷配图大图"
              style={{ maxWidth: '100%', maxHeight: '74vh', objectFit: 'contain' }}
            />
          </div>
        )}
      </ModalDialog>

      {/* Admin Markdown Import Modal */}
      <ModalDialog
        open={showImportModal}
        onClose={() => setShowImportModal(false)}
        title="导入 Markdown 真题卷（管理员）"
        maxWidth={680}
      >
        <form onSubmit={handleImportSubmit} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div>
            <label className="field-label">试卷标题</label>
            <input
              className="input"
              value={impTitle}
              onChange={(e) => setImpTitle(e.target.value)}
              placeholder="例如：2026年全国硕士研究生招生考试·数学（二）真题"
              required
            />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 140px', gap: 12 }}>
            <div>
              <label className="field-label">科目</label>
              <select className="select" value={impSubject} onChange={(e) => setImpSubject(e.target.value)}>
                <option value="考研数学一">考研数学一</option>
                <option value="考研数学二">考研数学二</option>
                <option value="考研数学三">考研数学三</option>
                <option value="408 计算机专业基础">408 计算机专业基础</option>
              </select>
            </div>
            <div>
              <label className="field-label">年份</label>
              <input className="input tnum" type="number" value={impYear} onChange={(e) => setImpYear(e.target.value)} />
            </div>
          </div>
          <div>
            <label className="field-label">Markdown 试题内容（每题以 ## [题型] 开头）</label>
            <textarea
              className="textarea"
              style={{ minHeight: 220, fontFamily: 'var(--font-mono)', fontSize: 12.5 }}
              value={impMd}
              onChange={(e) => setImpMd(e.target.value)}
              placeholder={"## [选择题]\n题干内容...\n**答案**：(C)\n**解析**：详细推导..."}
              required
            />
          </div>
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
            <button type="button" className="btn" onClick={() => setShowImportModal(false)}>
              取消
            </button>
            <button type="submit" className="btn btn-primary" disabled={impBusy}>
              {impBusy ? '正在写入云端…' : '导入并同步全端'}
            </button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
};
