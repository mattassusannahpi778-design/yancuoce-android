import React, { useCallback, useEffect, useState } from 'react';
import {
  CheckCircle2,
  ClipboardPaste,
  ImagePlus,
  ScanSearch,
  Sparkles,
  Trash2,
} from 'lucide-react';
import type { CollectMistakeResponse } from '../types';
import { cropAndEnhanceDiagram } from '../lib/imageEnhance';
import { MathBlock, OptionsGrid } from './MathBlock';

interface CaptureMistakeViewProps {
  isOcrBusy: boolean;
  isCollecting: boolean;
  latestOutcome: CollectMistakeResponse | null;
  onDismissOutcome: () => void;
  onOcrExtract: (base64: string, subjectHint: string) => Promise<{
    subject: string;
    stem_latex: string;
    options: string[];
    diagram_note: string;
    has_diagram: boolean;
    diagram_bbox: number[] | null;
    used_live_llm: boolean;
  }>;
  onCollectCaptured: (payload: {
    subject: string;
    stem_latex: string;
    options: string[];
    image_base64: string | null;
    user_wrong_note: string;
    correct_answer_latex: string;
  }) => Promise<void>;
  onJumpToAtlas: (nodeId?: string) => void;
  onToast: (msg: string) => void;
}

export const CaptureMistakeView: React.FC<CaptureMistakeViewProps> = ({
  isOcrBusy,
  isCollecting,
  latestOutcome,
  onDismissOutcome,
  onOcrExtract,
  onCollectCaptured,
  onJumpToAtlas,
  onToast,
}) => {
  const [subject, setSubject] = useState('考研数学二');
  const [rawDataUrl, setRawDataUrl] = useState<string | null>(null);
  const [rawBase64, setRawBase64] = useState<string | null>(null);
  const [enhancedDiagramUrl, setEnhancedDiagramUrl] = useState<string | null>(null);
  const [diagramNote, setDiagramNote] = useState('');

  const [stemLatex, setStemLatex] = useState('');
  const [optionsText, setOptionsText] = useState('');
  const [answerLatex, setAnswerLatex] = useState('');
  const [wrongNote, setWrongNote] = useState('');
  const [dragOver, setDragOver] = useState(false);

  const loadImageFromBase64 = useCallback((base64: string, mime = 'image/png') => {
    setRawBase64(base64);
    setRawDataUrl(`data:${mime};base64,${base64}`);
    setEnhancedDiagramUrl(null);
    setDiagramNote('');
  }, []);

  const handleReadClipboard = useCallback(async () => {
    const clip = await window.desktopAPI?.readClipboardImage();
    if (!clip) {
      onToast('剪贴板中暂无图片，可先用 Win+Shift+S 截屏后再粘贴');
      return;
    }
    loadImageFromBase64(clip.base64, clip.mime);
    onToast(`已读取剪贴板截图（${clip.width} × ${clip.height}），点击「AI 识题提取」即可还原公式与插图`);
  }, [loadImageFromBase64, onToast]);

  // Global Ctrl+V paste support on Capture view
  useEffect(() => {
    const onPaste = async (e: ClipboardEvent) => {
      const items = e.clipboardData?.items;
      if (items) {
        for (const item of Array.from(items)) {
          if (item.type.startsWith('image/')) {
            e.preventDefault();
            const file = item.getAsFile();
            if (!file) return;
            const reader = new FileReader();
            reader.onload = () => {
              const res = String(reader.result || '');
              const idx = res.indexOf(',');
              if (idx > 0) {
                setRawDataUrl(res);
                setRawBase64(res.slice(idx + 1));
                setEnhancedDiagramUrl(null);
                onToast('已粘贴截图，点击「AI 识题提取」即可还原');
              }
            };
            reader.readAsDataURL(file);
            return;
          }
        }
      }
      // Fallback: ask Electron main process clipboard directly if focus wasn't in a text field
      const tag = (e.target as HTMLElement)?.tagName;
      if (tag !== 'INPUT' && tag !== 'TEXTAREA') {
        const clip = await window.desktopAPI?.readClipboardImage();
        if (clip) {
          e.preventDefault();
          loadImageFromBase64(clip.base64, clip.mime);
          onToast(`已粘贴剪贴板截图（${clip.width} × ${clip.height}）`);
        }
      }
    };
    window.addEventListener('paste', onPaste);
    return () => window.removeEventListener('paste', onPaste);
  }, [loadImageFromBase64, onToast]);

  const handlePickFile = async () => {
    const picked = await window.desktopAPI?.pickImageFile();
    if (picked) {
      loadImageFromBase64(picked.base64, picked.mime);
      onToast(`已载入本地图片：${picked.name}`);
    }
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setDragOver(false);
    const file = e.dataTransfer.files?.[0];
    if (!file || !file.type.startsWith('image/')) return;
    const reader = new FileReader();
    reader.onload = () => {
      const res = String(reader.result || '');
      const idx = res.indexOf(',');
      if (idx > 0) {
        setRawDataUrl(res);
        setRawBase64(res.slice(idx + 1));
        setEnhancedDiagramUrl(null);
      }
    };
    reader.readAsDataURL(file);
  };

  const handleRunOcr = async () => {
    if (!rawBase64 || !rawDataUrl) {
      onToast('请先粘贴截图或拖入题目图片');
      return;
    }
    const res = await onOcrExtract(rawBase64, subject);
    if (res.subject) setSubject(res.subject);
    if (res.stem_latex) setStemLatex(res.stem_latex);
    if (res.options?.length) setOptionsText(res.options.join('\n'));
    setDiagramNote(res.diagram_note || '');

    if (res.has_diagram && res.diagram_bbox) {
      const cropped = await cropAndEnhanceDiagram(rawDataUrl, res.diagram_bbox);
      if (cropped) {
        setEnhancedDiagramUrl(cropped);
        onToast('识题完成，并已按坐标精准裁切与扫描增强原题配图');
        return;
      }
    }
    onToast(res.used_live_llm ? '云端视觉模型识题完成，公式已实时还原' : '已生成可编辑题目草稿');
  };

  const parsedOptions = optionsText
    .split('\n')
    .map((s) => s.trim())
    .filter(Boolean);

  const handleCollect = async () => {
    if (!stemLatex.trim()) {
      onToast('请先识图提取或输入题干内容');
      return;
    }
    const finalImgBase64 = enhancedDiagramUrl
      ? enhancedDiagramUrl.slice(enhancedDiagramUrl.indexOf(',') + 1)
      : rawBase64;
    await onCollectCaptured({
      subject,
      stem_latex: stemLatex.trim(),
      options: parsedOptions,
      image_base64: finalImgBase64,
      user_wrong_note: wrongNote.trim(),
      correct_answer_latex: answerLatex.trim(),
    });
  };

  return (
    <div style={{ flex: 1, minWidth: 0, display: 'flex', height: '100%', overflow: 'hidden' }}>
      {/* Left Pane: Screenshot Drop / Paste / Vision Diagram Restoration */}
      <section
        className="scroller"
        style={{
          width: '44%',
          minWidth: 380,
          borderRight: '1px solid var(--hairline)',
          padding: 24,
          display: 'flex',
          flexDirection: 'column',
          gap: 16,
          background: 'var(--paper-canvas)',
        }}
      >
        <div>
          <h2 className="font-serif" style={{ margin: '0 0 4px', fontSize: 20 }}>
            桌面极速录题
          </h2>
          <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)' }}>
            支持直接按 <strong>Ctrl+V</strong> 粘贴 Windows 截屏（Win+Shift+S）或拖入题目图片，自动还原 LaTeX 公式并精准裁切增强原图插画（数学 / 408 / 电路 / 机械图零幻觉保真）。
          </div>
        </div>

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <select
            className="select"
            style={{ width: 170 }}
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
          >
            <option value="考研数学一">考研数学一</option>
            <option value="考研数学二">考研数学二</option>
            <option value="考研数学三">考研数学三</option>
            <option value="408 计算机专业基础">408 计算机专业基础</option>
            <option value="电路原理 / 专业课">电路原理 / 专业课</option>
            <option value="机械 / 工程力学">机械 / 工程力学</option>
          </select>

          <button type="button" className="btn" onClick={handleReadClipboard}>
            <ClipboardPaste size={15} />
            粘贴剪贴板截图
          </button>

          <button type="button" className="btn" onClick={handlePickFile}>
            <ImagePlus size={15} />
            选择本地图片
          </button>

          {rawDataUrl && (
            <button
              type="button"
              className="btn btn-ghost"
              style={{ color: 'var(--seal-vermilion)' }}
              onClick={() => {
                setRawDataUrl(null);
                setRawBase64(null);
                setEnhancedDiagramUrl(null);
                setDiagramNote('');
              }}
            >
              <Trash2 size={14} />
              清空图片
            </button>
          )}
        </div>

        {/* Dropzone / Image Preview */}
        <div
          onDragOver={(e) => {
            e.preventDefault();
            setDragOver(true);
          }}
          onDragLeave={() => setDragOver(false)}
          onDrop={handleDrop}
          style={{
            border: dragOver ? '2px dashed var(--cobalt)' : '1.5px dashed var(--hairline)',
            borderRadius: 14,
            background: dragOver ? 'var(--cobalt-soft)' : 'var(--paper-elevated)',
            minHeight: 240,
            padding: 18,
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            justifyContent: 'center',
            textAlign: 'center',
            gap: 10,
          }}
        >
          {rawDataUrl ? (
            <img
              src={rawDataUrl}
              alt="待识别题目截图"
              style={{ maxWidth: '100%', maxHeight: 340, borderRadius: 8, objectFit: 'contain' }}
            />
          ) : (
            <>
              <ClipboardPaste size={34} style={{ color: 'var(--ink-muted)', opacity: 0.6 }} />
              <div style={{ fontWeight: 600, fontSize: 14 }}>
                按 Ctrl+V 直接粘贴截图，或将题目图片拖到此处
              </div>
              <div style={{ fontSize: 12, color: 'var(--ink-muted)' }}>
                支持 PNG / JPG / WebP，也支持下方直接粘贴 LaTeX 文本录题
              </div>
            </>
          )}
        </div>

        <button
          type="button"
          className="btn btn-primary"
          style={{ padding: '11px 16px', fontSize: 14 }}
          disabled={!rawBase64 || isOcrBusy}
          onClick={handleRunOcr}
        >
          <ScanSearch size={16} />
          {isOcrBusy ? '通道一视觉大模型正在提取公式与配图坐标…' : '调用 AI 视觉识题与原图裁切'}
        </button>

        {/* Cropped & Enhanced Diagram Card */}
        {enhancedDiagramUrl && (
          <div className="card" style={{ padding: 14 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
              <span className="badge badge-jade">
                <CheckCircle2 size={12} />
                已精准裁切并白底扫描增强原题配图
              </span>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => setEnhancedDiagramUrl(null)}
              >
                保留整图
              </button>
            </div>
            <div style={{ background: '#FFFFFF', borderRadius: 8, padding: 10, textAlign: 'center' }}>
              <img
                src={enhancedDiagramUrl}
                alt="裁切增强后的题目配图"
                style={{ maxWidth: '100%', maxHeight: 240, objectFit: 'contain' }}
              />
            </div>
            {diagramNote && (
              <div style={{ fontSize: 12, color: 'var(--ink-secondary)', marginTop: 8 }}>
                图示说明：{diagramNote}
              </div>
            )}
          </div>
        )}
      </section>

      {/* Right Pane: Editable LaTeX + Real-Time KaTeX Preview + AI Collect */}
      <section
        className="scroller"
        style={{
          flex: 1,
          minWidth: 0,
          padding: 24,
          background: 'var(--paper-elevated)',
          display: 'flex',
          flexDirection: 'column',
          gap: 16,
        }}
      >
        <div style={{ display: 'grid', gridTemplateColumns: '1fr', gap: 14 }}>
          <div>
            <label className="field-label">题干 LaTeX（可自由校对微调）</label>
            <textarea
              className="textarea"
              style={{ minHeight: 110, fontFamily: 'var(--font-mono)', fontSize: 13 }}
              value={stemLatex}
              onChange={(e) => setStemLatex(e.target.value)}
              placeholder="例如：计算二重积分 $I = \iint_D (x^2+y^2)\,dx\,dy$，其中 $D: x^2+y^2 \le 2x$。"
            />
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <div>
              <label className="field-label">选择题选项（每行一个，非选择题留空）</label>
              <textarea
                className="textarea"
                style={{ minHeight: 92, fontFamily: 'var(--font-mono)', fontSize: 12.5 }}
                value={optionsText}
                onChange={(e) => setOptionsText(e.target.value)}
                placeholder={"(A) $1$\n(B) $2$\n(C) $3$\n(D) $4$"}
              />
            </div>
            <div>
              <label className="field-label">参考答案与失误点笔记（可选）</label>
              <input
                className="input"
                style={{ marginBottom: 8 }}
                value={answerLatex}
                onChange={(e) => setAnswerLatex(e.target.value)}
                placeholder="参考答案（可选）"
              />
              <input
                className="input"
                value={wrongNote}
                onChange={(e) => setWrongNote(e.target.value)}
                placeholder="记录你的卡壳点或错因，辅助 AI 诊断"
              />
            </div>
          </div>
        </div>

        {/* Real-Time Publication-Grade KaTeX Preview */}
        <div
          style={{
            padding: 18,
            borderRadius: 12,
            border: '1px solid var(--hairline)',
            background: 'var(--paper-canvas)',
            minHeight: 130,
          }}
        >
          <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--cobalt)', marginBottom: 10 }}>
            实时 KaTeX 排版预览
          </div>
          {stemLatex.trim() ? (
            <>
              <MathBlock content={stemLatex} fontSizePx={15.5} />
              <OptionsGrid options={parsedOptions} />
            </>
          ) : (
            <div style={{ color: 'var(--ink-muted)', fontSize: 13 }}>
              识题或输入公式后，这里将实时呈现无乱码出版级排版效果。
            </div>
          )}
        </div>

        <button
          type="button"
          className="btn btn-seal"
          style={{ padding: '12px 16px', fontSize: 14.5 }}
          disabled={isCollecting || !stemLatex.trim()}
          onClick={handleCollect}
        >
          <Sparkles size={16} />
          {isCollecting ? '云端通道二模型正在校准三级考点并查重…' : '认定好错题 · 收藏并 AI 三级归类'}
        </button>

        {latestOutcome && (
          <div
            className="card"
            style={{
              padding: 16,
              borderColor: latestOutcome.recurrence_alert.is_recurring ? 'var(--seal-vermilion)' : 'var(--jade)',
              background: latestOutcome.recurrence_alert.is_recurring ? 'var(--seal-vermilion-soft)' : 'var(--jade-soft)',
            }}
          >
            <div style={{ fontWeight: 700, fontSize: 14 }}>{latestOutcome.recurrence_alert.warning_message}</div>
            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginTop: 4 }}>
              已归类：{latestOutcome.taxonomy_node.chapter} › {latestOutcome.taxonomy_node.core_topic} ›{' '}
              <strong>{latestOutcome.taxonomy_node.specific_pattern}</strong>
            </div>
            <div style={{ display: 'flex', gap: 8, marginTop: 10 }}>
              <button
                type="button"
                className="btn btn-sm btn-primary"
                onClick={() => {
                  const id = latestOutcome.taxonomy_node.id;
                  onDismissOutcome();
                  onJumpToAtlas(id);
                }}
              >
                去考点图谱复盘
              </button>
              <button type="button" className="btn btn-sm" onClick={onDismissOutcome}>
                关闭提示
              </button>
            </div>
          </div>
        )}
      </section>
    </div>
  );
};
