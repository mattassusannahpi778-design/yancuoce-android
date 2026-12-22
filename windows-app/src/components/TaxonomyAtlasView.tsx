import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Brain,
  Edit3,
  FileDown,
  GitMerge,
  Network,
  Play,
  Search,
  Sparkles,
} from 'lucide-react';
import type { MistakeItem, TaxonomyNode } from '../types';
import { escapeHtmlKeepingMath, normalizeLatexForKatex } from '../lib/latex';
import { MathBlock, OptionsGrid } from './MathBlock';
import { ModalDialog } from './ModalDialog';

interface TaxonomyAtlasViewProps {
  nodes: TaxonomyNode[];
  mistakes: MistakeItem[];
  initialSelectedNodeId?: string | null;
  onUpdateNode: (
    nodeId: string,
    payload: { chapter?: string; core_topic?: string; specific_pattern?: string; trap_summary?: string }
  ) => Promise<void>;
  onMergeNodes: (sourceId: string, targetId: string) => Promise<void>;
  onOpenMistakeInReview: (mistakeId: string) => void;
  onToast: (msg: string) => void;
}

export const TaxonomyAtlasView: React.FC<TaxonomyAtlasViewProps> = ({
  nodes,
  mistakes,
  initialSelectedNodeId,
  onUpdateNode,
  onMergeNodes,
  onOpenMistakeInReview,
  onToast,
}) => {
  const [search, setSearch] = useState('');
  const [selectedNodeId, setSelectedNodeId] = useState<string | null>(initialSelectedNodeId || null);

  // Edit modal
  const [editOpen, setEditOpen] = useState(false);
  const [editChapter, setEditChapter] = useState('');
  const [editTopic, setEditTopic] = useState('');
  const [editPattern, setEditPattern] = useState('');
  const [editTrap, setEditTrap] = useState('');
  const [editBusy, setEditBusy] = useState(false);

  // Merge modal
  const [mergeOpen, setMergeOpen] = useState(false);
  const [mergeTargetId, setMergeTargetId] = useState('');
  const [mergeBusy, setMergeBusy] = useState(false);

  const activeNodes = useMemo(
    () =>
      nodes
        .filter((n) => !n.deleted && !n.merged_into_id)
        .sort((a, b) => b.mistake_count - a.mistake_count || a.chapter.localeCompare(b.chapter)),
    [nodes]
  );

  const filteredNodes = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return activeNodes;
    return activeNodes.filter(
      (n) =>
        n.chapter.toLowerCase().includes(q) ||
        n.core_topic.toLowerCase().includes(q) ||
        n.specific_pattern.toLowerCase().includes(q) ||
        n.trap_summary.toLowerCase().includes(q)
    );
  }, [activeNodes, search]);

  const groupedByChapter = useMemo(() => {
    const map = new Map<string, TaxonomyNode[]>();
    for (const n of filteredNodes) {
      const ch = n.chapter || '未分组章节';
      if (!map.has(ch)) map.set(ch, []);
      map.get(ch)!.push(n);
    }
    return Array.from(map.entries());
  }, [filteredNodes]);

  useEffect(() => {
    if (initialSelectedNodeId && activeNodes.some((n) => n.id === initialSelectedNodeId)) {
      setSelectedNodeId(initialSelectedNodeId);
    }
  }, [initialSelectedNodeId, activeNodes]);

  useEffect(() => {
    if (!selectedNodeId || !activeNodes.some((n) => n.id === selectedNodeId)) {
      setSelectedNodeId(filteredNodes[0]?.id || null);
    }
  }, [selectedNodeId, activeNodes, filteredNodes]);

  const selectedNode = activeNodes.find((n) => n.id === selectedNodeId) || null;
  const nodeMistakes = useMemo(
    () =>
      mistakes
        .filter((m) => !m.deleted && m.taxonomy_node_id === selectedNodeId)
        .sort((a, b) => (b.created_at || '').localeCompare(a.created_at || '')),
    [mistakes, selectedNodeId]
  );

  const openEdit = () => {
    if (!selectedNode) return;
    setEditChapter(selectedNode.chapter);
    setEditTopic(selectedNode.core_topic);
    setEditPattern(selectedNode.specific_pattern);
    setEditTrap(selectedNode.trap_summary || '');
    setEditOpen(true);
  };

  const handleSaveEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedNode) return;
    setEditBusy(true);
    try {
      await onUpdateNode(selectedNode.id, {
        chapter: editChapter.trim(),
        core_topic: editTopic.trim(),
        specific_pattern: editPattern.trim(),
        trap_summary: editTrap.trim(),
      });
      setEditOpen(false);
    } finally {
      setEditBusy(false);
    }
  };

  const handleConfirmMerge = async () => {
    if (!selectedNode || !mergeTargetId) return;
    setMergeBusy(true);
    try {
      await onMergeNodes(selectedNode.id, mergeTargetId);
      setSelectedNodeId(mergeTargetId);
      setMergeOpen(false);
    } finally {
      setMergeBusy(false);
    }
  };

  const handleExportPdf = async (scope: 'node' | 'all') => {
    const items =
      scope === 'node' && selectedNode
        ? nodeMistakes
        : mistakes.filter((m) => !m.deleted);
    if (items.length === 0) {
      onToast('当前没有可导出的错题');
      return;
    }
    const title =
      scope === 'node' && selectedNode
        ? `研错策专项错题卷 · ${selectedNode.specific_pattern}`
        : `研错策全部好错题汇编（共 ${items.length} 题）`;

    const cards = items
      .map((m, idx) => {
        const stemHtml = escapeHtmlKeepingMath(normalizeLatexForKatex(m.stem_latex));
        const optHtml = (m.options || [])
          .map((o) => `<div class="opt">${escapeHtmlKeepingMath(normalizeLatexForKatex(o))}</div>`)
          .join('');
        const ansHtml = m.correct_answer_latex
          ? `<div class="ans"><strong>参考答案：</strong>${escapeHtmlKeepingMath(normalizeLatexForKatex(m.correct_answer_latex))}</div>`
          : '';
        const solHtml = m.ai_solution_latex
          ? `<div class="sol"><strong>解析与避坑：</strong>${escapeHtmlKeepingMath(normalizeLatexForKatex(m.ai_solution_latex))}</div>`
          : '';
        const imgHtml = m.image_base64
          ? `<div class="img-box"><img src="data:image/png;base64,${m.image_base64}" /></div>`
          : '';
        return `
          <div class="q-card">
            <div class="q-meta">第 ${idx + 1} 题 · ${m.chapter} › ${m.specific_pattern}（已复盘 ${m.fsrs_reps} 次 · 失手 ${m.wrong_count} 次）</div>
            <div class="q-stem">${stemHtml}</div>
            ${imgHtml}
            ${optHtml ? `<div class="opts">${optHtml}</div>` : ''}
            ${m.user_wrong_note ? `<div class="note"><strong>我的失误点：</strong>${escapeHtmlKeepingMath(m.user_wrong_note)}</div>` : ''}
            ${ansHtml}
            ${solHtml}
          </div>
        `;
      })
      .join('\n');

    const html = `<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<link rel="stylesheet" href="__KATEX_CSS__" />
<script src="__KATEX_JS__"></script>
<script src="__KATEX_AUTO__"></script>
<style>
  body { font-family: "Microsoft YaHei UI", "PingFang SC", sans-serif; color: #141518; padding: 12px 24px; line-height: 1.75; }
  h1 { font-family: "Songti SC", "SimSun", serif; font-size: 20px; border-bottom: 2px solid #141518; padding-bottom: 8px; margin-bottom: 18px; }
  .q-card { border: 1px solid #DCD8CC; border-radius: 8px; padding: 14px 16px; margin-bottom: 16px; break-inside: avoid; }
  .q-meta { font-size: 12px; color: #1A4B8C; font-weight: 700; margin-bottom: 8px; }
  .q-stem { font-size: 14px; }
  .img-box { margin: 10px 0; text-align: center; }
  .img-box img { max-width: 85%; max-height: 220px; object-fit: contain; }
  .opts { margin-top: 8px; padding-left: 8px; font-size: 13.5px; }
  .note { margin-top: 8px; font-size: 12.5px; color: #C02C20; background: #FBE9E7; padding: 6px 10px; border-radius: 6px; }
  .ans, .sol { margin-top: 8px; font-size: 13px; background: #F6F4EE; padding: 8px 10px; border-radius: 6px; }
</style>
</head>
<body>
  <h1>${title}</h1>
  <div id="print-root">${cards}</div>
  <script>
    renderMathInElement(document.getElementById('print-root'), {
      delimiters: [
        {left: "$$", right: "$$", display: true},
        {left: "$", right: "$", display: false},
        {left: "\\\\(", right: "\\\\)", display: false},
        {left: "\\\\[", right: "\\\\]", display: true}
      ],
      throwOnError: false,
      strict: false
    });
  </script>
</body>
</html>`;

    const res = await window.desktopAPI?.exportPdf({
      html,
      defaultFileName: `${title.replace(/[\\/:*?"<>|]/g, '_')}.pdf`,
    });
    if (res && !res.canceled) {
      onToast(`错题卷 PDF 已导出：${res.filePath}`);
    }
  };

  return (
    <div style={{ flex: 1, minWidth: 0, display: 'flex', height: '100%', overflow: 'hidden' }}>
      {/* Left 3-Level Taxonomy Tree */}
      <aside
        style={{
          width: 340,
          flexShrink: 0,
          borderRight: '1px solid var(--hairline)',
          background: 'var(--paper-elevated)',
          display: 'flex',
          flexDirection: 'column',
        }}
      >
        <div style={{ padding: '14px 14px 12px', borderBottom: '1px solid var(--hairline)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
            <h2 className="font-serif" style={{ margin: 0, fontSize: 16 }}>
              三级考点图谱
            </h2>
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => handleExportPdf('all')}
              title="导出全部错题为可打印 PDF 试卷"
            >
              <FileDown size={13.5} />
              导出 PDF
            </button>
          </div>

          <div style={{ position: 'relative' }}>
            <Search
              size={14}
              style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--ink-muted)' }}
            />
            <input
              className="input"
              style={{ paddingLeft: 32, paddingTop: 7, paddingBottom: 7, fontSize: 12.5 }}
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="搜索章节、三级题型或陷阱…"
            />
          </div>
        </div>

        <div className="scroller" style={{ flex: 1, padding: 12, display: 'flex', flexDirection: 'column', gap: 14 }}>
          {groupedByChapter.length === 0 ? (
            <div style={{ padding: 24, textAlign: 'center', color: 'var(--ink-muted)', fontSize: 13 }}>
              <Network size={28} style={{ opacity: 0.4, marginBottom: 8 }} />
              <div>暂无已归类考点，在真题库或录题页收藏错题后将自动构建你的专属考点坐标。</div>
            </div>
          ) : (
            groupedByChapter.map(([chapter, chNodes]) => (
              <div key={chapter}>
                <div
                  style={{
                    fontSize: 12,
                    fontWeight: 700,
                    color: 'var(--cobalt)',
                    marginBottom: 6,
                    display: 'flex',
                    justifyContent: 'space-between',
                  }}
                >
                  <span>{chapter}</span>
                  <span className="tnum" style={{ opacity: 0.7 }}>{chNodes.length} 个精准题型</span>
                </div>
                <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                  {chNodes.map((n) => {
                    const active = n.id === selectedNodeId;
                    const count = mistakes.filter((m) => !m.deleted && m.taxonomy_node_id === n.id).length;
                    const isRecurring = count >= 2;
                    return (
                      <div
                        key={n.id}
                        onClick={() => setSelectedNodeId(n.id)}
                        style={{
                          padding: '10px 12px',
                          borderRadius: 10,
                          cursor: 'pointer',
                          border: active ? '1px solid var(--cobalt)' : '1px solid var(--hairline)',
                          background: active ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                        }}
                      >
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 6 }}>
                          <span style={{ fontSize: 11.5, color: 'var(--ink-muted)' }}>{n.core_topic}</span>
                          <span className={`badge tnum ${isRecurring ? 'badge-seal' : 'badge-cobalt'}`}>
                            {isRecurring ? `再错 ${count} 题` : `${count} 题`}
                          </span>
                        </div>
                        <div style={{ fontWeight: 700, fontSize: 13.5, marginTop: 4, color: 'var(--ink-primary)' }}>
                          {n.specific_pattern}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            ))
          )}
        </div>
      </aside>

      {/* Right Side: Pattern Detail + Side-by-Side Mistake Comparison */}
      <main className="scroller" style={{ flex: 1, minWidth: 0, padding: '24px 28px', background: 'var(--paper-canvas)' }}>
        {!selectedNode ? (
          <div style={{ height: '100%', display: 'grid', placeItems: 'center', color: 'var(--ink-muted)' }}>
            选择左侧任一精准三级考点，查看共同命题陷阱与同类错题并排对比。
          </div>
        ) : (
          <div style={{ maxWidth: 960, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 18 }}>
            {/* Pattern Header Card */}
            <section className="card" style={{ padding: '22px 24px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 16 }}>
                <div>
                  <div style={{ fontSize: 12.5, color: 'var(--cobalt)', fontWeight: 600 }}>
                    {selectedNode.subject} · {selectedNode.chapter} › {selectedNode.core_topic}
                  </div>
                  <h1 className="font-serif" style={{ margin: '6px 0 0', fontSize: 22 }}>
                    {selectedNode.specific_pattern}
                  </h1>
                </div>

                <div style={{ display: 'flex', gap: 8, flexShrink: 0 }}>
                  <button type="button" className="btn btn-sm" onClick={openEdit}>
                    <Edit3 size={13.5} />
                    微调考点
                  </button>
                  {activeNodes.length >= 2 && (
                    <button
                      type="button"
                      className="btn btn-sm"
                      onClick={() => {
                        const firstOther = activeNodes.find((x) => x.id !== selectedNode.id);
                        setMergeTargetId(firstOther?.id || '');
                        setMergeOpen(true);
                      }}
                    >
                      <GitMerge size={13.5} />
                      合并考点
                    </button>
                  )}
                  <button type="button" className="btn btn-sm" onClick={() => handleExportPdf('node')}>
                    <FileDown size={13.5} />
                    导出本类 PDF
                  </button>
                </div>
              </div>

              {nodeMistakes.length >= 2 && (
                <div
                  style={{
                    marginTop: 14,
                    padding: '10px 14px',
                    borderRadius: 10,
                    background: 'var(--seal-vermilion-soft)',
                    color: 'var(--seal-vermilion)',
                    fontSize: 13,
                    fontWeight: 600,
                    display: 'flex',
                    alignItems: 'center',
                    gap: 8,
                  }}
                >
                  <AlertTriangle size={16} />
                  高频同类再错警戒：你已在该细分题型下累计失手 {nodeMistakes.length} 道题，下方已为你并排展开对照。
                </div>
              )}

              {selectedNode.trap_summary && (
                <div
                  style={{
                    marginTop: 14,
                    padding: '12px 14px',
                    borderRadius: 10,
                    background: 'var(--paper-canvas)',
                    border: '1px solid var(--hairline)',
                  }}
                >
                  <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--ochre)', marginBottom: 4, display: 'flex', alignItems: 'center', gap: 5 }}>
                    <Brain size={14} />
                    通用命题陷阱
                  </div>
                  <MathBlock content={selectedNode.trap_summary} fontSizePx={14} />
                </div>
              )}
            </section>

            {/* Side-by-Side Mistake Comparison Grid (2-column when >= 2 mistakes!) */}
            <section
              style={{
                display: 'grid',
                gridTemplateColumns: nodeMistakes.length >= 2 ? 'repeat(auto-fit, minmax(420px, 1fr))' : '1fr',
                gap: 16,
              }}
            >
              {nodeMistakes.map((m, idx) => (
                <article
                  key={m.id}
                  className="card"
                  style={{ padding: 20, display: 'flex', flexDirection: 'column', gap: 12 }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <span className="badge badge-cobalt tnum">错题 #{idx + 1}</span>
                      <span className="tnum" style={{ fontSize: 12, color: 'var(--ink-secondary)' }}>
                        已复盘 {m.fsrs_reps} 次 · 失手 {m.wrong_count} 次
                      </span>
                    </div>
                    <button
                      type="button"
                      className="btn btn-sm btn-primary"
                      onClick={() => onOpenMistakeInReview(m.id)}
                    >
                      <Play size={12.5} />
                      复盘 / 变式题
                    </button>
                  </div>

                  <MathBlock content={m.stem_latex} fontSizePx={14.5} />

                  {m.image_base64 && (
                    <div style={{ background: '#FFFFFF', borderRadius: 8, padding: 8, textAlign: 'center', border: '1px solid var(--hairline)' }}>
                      <img
                        src={`data:image/png;base64,${m.image_base64}`}
                        alt="错题配图"
                        style={{ maxWidth: '100%', maxHeight: 200, objectFit: 'contain' }}
                      />
                    </div>
                  )}

                  <OptionsGrid options={m.options} />

                  {m.user_wrong_note && (
                    <div
                      style={{
                        padding: '9px 12px',
                        borderRadius: 8,
                        background: 'var(--seal-vermilion-soft)',
                        color: 'var(--seal-vermilion)',
                        fontSize: 12.5,
                      }}
                    >
                      <strong>我的失误点：</strong>
                      {m.user_wrong_note}
                    </div>
                  )}

                  {m.error_cause_diagnosis && (
                    <div
                      style={{
                        padding: '9px 12px',
                        borderRadius: 8,
                        background: 'var(--paper-canvas)',
                        border: '1px solid var(--hairline)',
                        fontSize: 12.5,
                      }}
                    >
                      <div style={{ fontWeight: 700, color: 'var(--cobalt)', marginBottom: 4, display: 'flex', alignItems: 'center', gap: 5 }}>
                        <Sparkles size={13} />
                        AI 错因诊断
                      </div>
                      <MathBlock content={m.error_cause_diagnosis} fontSizePx={13} />
                    </div>
                  )}
                </article>
              ))}
            </section>
          </div>
        )}
      </main>

      {/* Edit Node Modal */}
      <ModalDialog open={editOpen} onClose={() => setEditOpen(false)} title="微调三级考点名称与陷阱">
        <form onSubmit={handleSaveEdit} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div>
            <label className="field-label">一级章节</label>
            <input className="input" value={editChapter} onChange={(e) => setEditChapter(e.target.value)} required />
          </div>
          <div>
            <label className="field-label">二级核心考点</label>
            <input className="input" value={editTopic} onChange={(e) => setEditTopic(e.target.value)} required />
          </div>
          <div>
            <label className="field-label">三级精准题型</label>
            <input className="input" value={editPattern} onChange={(e) => setEditPattern(e.target.value)} required />
          </div>
          <div>
            <label className="field-label">通用陷阱摘要（支持 LaTeX 公式）</label>
            <textarea className="textarea" value={editTrap} onChange={(e) => setEditTrap(e.target.value)} />
          </div>
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <button type="button" className="btn" onClick={() => setEditOpen(false)}>取消</button>
            <button type="submit" className="btn btn-primary" disabled={editBusy}>
              {editBusy ? '保存中…' : '保存修改'}
            </button>
          </div>
        </form>
      </ModalDialog>

      {/* Merge Node Modal */}
      <ModalDialog open={mergeOpen} onClose={() => setMergeOpen(false)} title="合并同类考点">
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div style={{ fontSize: 13.5, color: 'var(--ink-secondary)' }}>
            将「<strong>{selectedNode?.specific_pattern}</strong>」下的所有错题合并归入目标考点，合并后将自动触发同类再错关联：
          </div>
          <select className="select" value={mergeTargetId} onChange={(e) => setMergeTargetId(e.target.value)}>
            {activeNodes
              .filter((x) => x.id !== selectedNode?.id)
              .map((x) => (
                <option key={x.id} value={x.id}>
                  {x.chapter} › {x.specific_pattern}
                </option>
              ))}
          </select>
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <button type="button" className="btn" onClick={() => setMergeOpen(false)}>取消</button>
            <button type="button" className="btn btn-seal" disabled={mergeBusy || !mergeTargetId} onClick={handleConfirmMerge}>
              {mergeBusy ? '合并中…' : '确认合并'}
            </button>
          </div>
        </div>
      </ModalDialog>
    </div>
  );
};
