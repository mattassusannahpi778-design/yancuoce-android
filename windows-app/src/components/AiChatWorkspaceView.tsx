import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Check,
  Code2,
  Copy,
  Download,
  Edit3,
  ExternalLink,
  Eye,
  Globe,
  ImagePlus,
  ListChecks,
  Maximize2,
  MessageSquare,
  PanelLeftClose,
  PanelLeftOpen,
  Pin,
  Plus,
  RotateCcw,
  Search,
  Send,
  SlidersHorizontal,
  Sparkles,
  Terminal,
  Trash2,
  X,
} from 'lucide-react';
import type { AiPersona, ChatMessage, ChatModelOption, ChatSession, SandboxTrace, UserProfile } from '../types';
import {
  adminUpdatePersona,
  createChatSession,
  deleteChatSession,
  fetchChatMessages,
  fetchChatModels,
  fetchChatPersonas,
  fetchChatSessions,
  sendChatMessage,
  updateChatSession,
} from '../lib/api';
import { MathBlock } from './MathBlock';
import { ModalDialog } from './ModalDialog';

interface AiChatWorkspaceViewProps {
  cloudBaseUrl: string;
  authToken: string;
  user: UserProfile;
  onToast: (msg: string) => void;
}

function formatThinkingLabel(level?: string): string {
  switch ((level || 'default').toLowerCase()) {
    case 'minimal':
      return '思考:极低';
    case 'low':
      return '思考:低';
    case 'medium':
      return '思考:中';
    case 'high':
      return '思考:高';
    default:
      return '思考:默认';
  }
}

function modelKeyOf(opt: ChatModelOption): string {
  return `${opt.source_channel || 'chat'}::${opt.model}`;
}

function formatModelOptionText(opt: ChatModelOption): string {
  const base = opt.description?.trim() ? `${opt.label}（${opt.description.trim()}）` : opt.label;
  const chTag = opt.source_channel === 'ocr' ? ' [通道一]' : '';
  return `${base}${chTag} · ${formatThinkingLabel(opt.thinking_level)}`;
}

const DEFAULT_TWO_MODES: AiPersona[] = [
  {
    id: 'mode-standard',
    name: '常规模式',
    icon_key: 'sparkles',
    description: '不附加任何预设提示词，直接请求所选云端模型，由模型原样自由作答。',
    system_prompt: '',
    render_mode: 'markdown',
    preferred_channel: 'chat',
    temperature: 0.7,
    starter_prompts: [],
    sort_order: 10,
    is_active: true,
    updated_at: '',
  },
  {
    id: 'mode-concise',
    name: '简介重点模式',
    icon_key: 'list',
    description:
      '采用 answer-me-with-html 精简结构化提示词：结论先行、分块拆解、表格与步骤提炼核心重点、剔除废话，无需 HTML 沙箱直接输出高密度要点。',
    system_prompt: '',
    render_mode: 'markdown',
    preferred_channel: 'chat',
    temperature: 0.35,
    starter_prompts: [],
    sort_order: 20,
    is_active: true,
    updated_at: '',
  },
];

let _cachedKatexCss: string | null = null;
let _katexCssPromise: Promise<string> | null = null;

function loadInlineKatexCss(): Promise<string> {
  if (_cachedKatexCss !== null) return Promise.resolve(_cachedKatexCss);
  if (!_katexCssPromise) {
    _katexCssPromise = (async () => {
      try {
        const resp = await fetch('./katex/katex.min.css');
        if (!resp.ok) return '';
        let css = await resp.text();
        const katexDir = new URL('./katex/', window.location.href).href;
        // Resolve relative fonts/ URLs cleanly so fonts load even inside opaque-origin srcDoc iframes
        css = css.replace(/url\((['"]?)fonts\//g, `url($1${katexDir}fonts/`);
        _cachedKatexCss = css;
        return css;
      } catch {
        return '';
      }
    })();
  }
  return _katexCssPromise;
}

function escapeAnglesInsideMath(rawHtml: string): string {
  // Split out <style>, <script>, <code>, <pre>, <svg> untouched
  const parts = rawHtml.split(/(<(?:style|script|code|pre|svg)\b[^>]*>[\s\S]*?<\/(?:style|script|code|pre|svg)>)/gi);
  const blockTagRe = /<\/?(?:div|p|span|td|th|tr|li|ul|ol|table|thead|tbody|h[1-6]|br|hr|section|article|header|footer|strong|em|img|svg|a|blockquote)\b/i;
  return parts
    .map((part, idx) => {
      if (idx % 2 === 1) return part;
      // Escape '<' inside $$...$$ and $...$ when it is a math inequality (e.g. $t-1 < [t] \le t$, $m>0$), NOT an HTML tag
      let out = part.replace(/\$\$([\s\S]+?)\$\$/g, (m, tex) => {
        if (blockTagRe.test(tex)) return m;
        return `$$${tex.replace(/</g, '&lt;').replace(/>/g, '&gt;')}$$`;
      });
      out = out.replace(/(?<!\\)\$([^$\n]{1,360}?)\$/g, (m, tex) => {
        if (blockTagRe.test(tex)) return m;
        return `$${tex.replace(/</g, '&lt;').replace(/>/g, '&gt;')}$`;
      });
      return out;
    })
    .join('');
}

function preRenderKatexInHtml(rawHtml: string): string {
  const katexObj = (window as unknown as { katex?: { renderToString: (tex: string, opts: Record<string, unknown>) => string } }).katex;
  if (!katexObj || typeof katexObj.renderToString !== 'function' || typeof DOMParser === 'undefined') {
    return rawHtml;
  }
  const safeHtml = escapeAnglesInsideMath(rawHtml || '');
  const doc = new DOMParser().parseFromString(safeHtml, 'text/html');
  const skipTags = new Set(['STYLE', 'SCRIPT', 'CODE', 'PRE', 'TEXTAREA', 'SVG', 'NOSCRIPT']);

  const renderLatex = (tex: string, displayMode: boolean): string => {
    try {
      const cleaned = tex.trim();
      if (!cleaned) return tex;
      return katexObj.renderToString(cleaned, {
        displayMode,
        output: 'html', // Strictly HTML output: eliminates .katex-mathml double-rendering forever!
        throwOnError: false,
        strict: false,
      });
    } catch {
      return tex;
    }
  };

  const escapeText = (s: string) =>
    s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

  const mathTokenRe = /(\$\$[\s\S]+?\$\$|\\\[[\s\S]+?\\\]|\\\([\s\S]+?\\\)|(?<!\\)\$[^$\n]+?\$)/g;
  const textNodes: Text[] = [];
  const walker = doc.createTreeWalker(doc.body || doc.documentElement, NodeFilter.SHOW_TEXT);
  let node: Node | null;
  while ((node = walker.nextNode())) {
    const val = node.nodeValue || '';
    if (!val.includes('$') && !val.includes('\\(') && !val.includes('\\[')) continue;
    let p: HTMLElement | null = node.parentElement;
    let skip = false;
    while (p) {
      if (skipTags.has(p.tagName) || p.classList?.contains('katex')) {
        skip = true;
        break;
      }
      p = p.parentElement;
    }
    if (!skip) textNodes.push(node as Text);
  }

  for (const tNode of textNodes) {
    const text = tNode.nodeValue || '';
    mathTokenRe.lastIndex = 0;
    let last = 0;
    let htmlOut = '';
    let matched = false;
    let m: RegExpExecArray | null;
    while ((m = mathTokenRe.exec(text)) !== null) {
      matched = true;
      if (m.index > last) htmlOut += escapeText(text.slice(last, m.index));
      const tok = m[0];
      if (tok.startsWith('$$')) {
        htmlOut += renderLatex(tok.slice(2, -2), true);
      } else if (tok.startsWith('\\[')) {
        htmlOut += renderLatex(tok.slice(2, -2), true);
      } else if (tok.startsWith('\\(')) {
        htmlOut += renderLatex(tok.slice(2, -2), false);
      } else {
        htmlOut += renderLatex(tok.slice(1, -1), false);
      }
      last = m.index + tok.length;
    }
    if (!matched) continue;
    if (last < text.length) htmlOut += escapeText(text.slice(last));
    const span = doc.createElement('span');
    span.innerHTML = htmlOut;
    const frag = doc.createDocumentFragment();
    while (span.firstChild) frag.appendChild(span.firstChild);
    tNode.parentNode?.replaceChild(frag, tNode);
  }

  return `<!DOCTYPE html>\n${doc.documentElement.outerHTML}`;
}

function enhanceSandboxHtml(rawHtml: string, frameId: string, inlineKatexCss: string): string {
  const baseHref = typeof window !== 'undefined' ? new URL('./', window.location.href).href : './';
  const katexStyleBlock = inlineKatexCss
    ? `<style>/* ycc-katex-inline */\n${inlineKatexCss}\n</style>`
    : `<link rel="stylesheet" href="./katex/katex.min.css" />`;
  const katexHead = `
    <base href="${baseHref}" />
    ${katexStyleBlock}
    <style>
      html, body { box-sizing: border-box; max-width: 100%; overflow-x: auto; }
      *, *::before, *::after { box-sizing: border-box; }
      .katex-mathml { display: none !important; }
      .katex-display { overflow-x: auto; overflow-y: hidden; padding: 3px 0; }
      table { border-collapse: collapse; width: 100%; }
      svg, img { max-width: 100%; height: auto; }
    </style>
  `;
  const bridgeScript = `
    <script>
      (function() {
        var fid = ${JSON.stringify(frameId)};
        function postH() {
          try {
            var h = Math.max(
              document.body ? document.body.scrollHeight : 0,
              document.documentElement ? document.documentElement.scrollHeight : 0
            );
            if (h > 40) window.parent.postMessage({ type: 'ycc-sandbox-height', id: fid, height: h }, '*');
          } catch (e) {}
        }
        window.addEventListener('load', function() {
          postH();
          setTimeout(postH, 160);
          setTimeout(postH, 480);
        });
        if (document.readyState === 'complete') {
          postH();
          setTimeout(postH, 160);
        }
        if (typeof ResizeObserver !== 'undefined') {
          try { new ResizeObserver(postH).observe(document.documentElement); } catch (e) {}
        }
      })();
    </script>
  `;
  let doc = preRenderKatexInHtml(rawHtml || '');
  if (/<head[\s>]/i.test(doc)) {
    doc = doc.replace(/<head([\s>])/i, `<head$1${katexHead}`);
  } else if (/<html[\s>]/i.test(doc)) {
    doc = doc.replace(/<html([^>]*)>/i, `<html$1><head>${katexHead}</head>`);
  } else {
    doc = `<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8" />${katexHead}</head><body>${doc}</body></html>`;
  }
  if (/<\/body>/i.test(doc)) {
    doc = doc.replace(/<\/body>/i, `${bridgeScript}</body>`);
  } else {
    doc += bridgeScript;
  }
  return doc;
}

const SandboxTracePanel: React.FC<{ trace: SandboxTrace }> = ({ trace }) => {
  const [open, setOpen] = useState(false);
  const isDocker = trace.runtime === 'docker_linux';
  return (
    <div
      style={{
        marginBottom: 10,
        borderRadius: 10,
        border: '1px solid var(--hairline)',
        background: 'var(--paper-recessed)',
        overflow: 'hidden',
      }}
    >
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        style={{
          width: '100%',
          padding: '7px 12px',
          border: 'none',
          background: 'transparent',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 8,
          cursor: 'pointer',
          fontSize: 12,
          color: 'var(--jade)',
          fontWeight: 600,
        }}
      >
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
          <Terminal size={13.5} />
          {isDocker ? 'Linux 容器沙箱已执行' : 'Python 沙箱已执行'}
          {trace.steps.length > 0 ? ` · ${trace.steps.length} 步代码` : ''}
          {trace.image_count > 0 ? ` · 生成 ${trace.image_count} 张图表` : ''}
          {trace.used_linux_katex ? ' · 服务端 KaTeX 编译' : ''}
          {trace.total_elapsed_ms > 0 ? ` · ${trace.total_elapsed_ms}ms` : ''}
        </span>
        <span style={{ fontSize: 11, color: 'var(--ink-muted)' }}>{open ? '收起日志' : '查看沙箱代码与输出'}</span>
      </button>
      {open && (
        <div style={{ padding: '0 12px 12px', display: 'flex', flexDirection: 'column', gap: 10 }}>
          {trace.steps.map((st, idx) => (
            <div
              key={idx}
              style={{
                borderRadius: 8,
                background: 'var(--paper-elevated)',
                border: '1px solid var(--hairline)',
                padding: '8px 10px',
                fontSize: 12,
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6, color: 'var(--ink-secondary)' }}>
                <strong>
                  #{idx + 1} · {st.kind === 'dot' ? 'Graphviz DOT' : 'Python 3'} ({st.ok ? '成功' : '报错'})
                </strong>
                <span className="tnum">{st.elapsed_ms}ms</span>
              </div>
              <pre
                style={{
                  margin: 0,
                  padding: 8,
                  borderRadius: 6,
                  background: '#111622',
                  color: '#E6EDF3',
                  fontSize: 11.5,
                  overflowX: 'auto',
                  maxHeight: 220,
                }}
              >
                {st.code}
              </pre>
              {st.stdout && (
                <pre style={{ margin: '6px 0 0', padding: 6, borderRadius: 6, background: 'var(--paper-canvas)', fontSize: 11.5, overflowX: 'auto' }}>
                  {st.stdout}
                </pre>
              )}
              {st.stderr && (
                <pre style={{ margin: '6px 0 0', padding: 6, borderRadius: 6, background: 'var(--seal-vermilion-soft)', color: 'var(--seal-vermilion)', fontSize: 11.5, overflowX: 'auto' }}>
                  {st.stderr}
                </pre>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

const HtmlArtifactCard: React.FC<{
  html: string;
  onFullscreen: (html: string) => void;
}> = ({ html, onFullscreen }) => {
  const [tab, setTab] = useState<'preview' | 'code'>('preview');
  const [reloadKey, setReloadKey] = useState(0);
  const [copied, setCopied] = useState(false);
  const [frameHeight, setFrameHeight] = useState(440);
  const [inlineKatexCss, setInlineKatexCss] = useState<string>(_cachedKatexCss || '');
  const frameIdRef = useRef(`sb-${Math.random().toString(36).slice(2, 10)}`);

  useEffect(() => {
    if (!inlineKatexCss) {
      loadInlineKatexCss().then((css) => {
        if (css) setInlineKatexCss(css);
      });
    }
  }, [inlineKatexCss]);

  const enhancedHtml = useMemo(
    () => enhanceSandboxHtml(html, frameIdRef.current, inlineKatexCss),
    [html, inlineKatexCss]
  );

  useEffect(() => {
    const onMsg = (ev: MessageEvent) => {
      const d = ev.data;
      if (d && d.type === 'ycc-sandbox-height' && d.id === frameIdRef.current && typeof d.height === 'number') {
        const clamped = Math.max(200, Math.min(1400, Math.ceil(d.height) + 18));
        setFrameHeight(clamped);
      }
    };
    window.addEventListener('message', onMsg);
    return () => window.removeEventListener('message', onMsg);
  }, []);

  const handleDownload = () => {
    const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `yancuoce-preview-${Date.now()}.html`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  };

  const handleCopy = () => {
    navigator.clipboard.writeText(html).then(() => {
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    });
  };

  return (
    <div
      style={{
        marginTop: 10,
        borderRadius: 14,
        border: '1px solid var(--hairline)',
        background: 'var(--paper-elevated)',
        overflow: 'hidden',
      }}
    >
      <div
        style={{
          padding: '8px 12px',
          borderBottom: '1px solid var(--hairline)',
          background: 'var(--paper-recessed)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 8,
          flexWrap: 'wrap',
        }}
      >
        <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'preview' ? 'btn-primary' : ''}`}
            onClick={() => setTab('preview')}
          >
            <Eye size={12.5} />
            沙箱渲染
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'code' ? 'btn-primary' : ''}`}
            onClick={() => setTab('code')}
          >
            <Code2 size={12.5} />
            源码
          </button>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          {tab === 'preview' && (
            <button type="button" className="btn btn-sm" onClick={() => setReloadKey((k) => k + 1)}>
              <RotateCcw size={12.5} />
              重置
            </button>
          )}
          <button type="button" className="btn btn-sm" onClick={handleCopy}>
            {copied ? <Check size={12.5} /> : <Copy size={12.5} />}
            {copied ? '已复制' : '复制'}
          </button>
          <button type="button" className="btn btn-sm" onClick={handleDownload}>
            <Download size={12.5} />
            下载
          </button>
          <button type="button" className="btn btn-sm btn-primary" onClick={() => onFullscreen(enhancedHtml)}>
            <Maximize2 size={12.5} />
            全屏
          </button>
        </div>
      </div>

      {tab === 'preview' ? (
        <iframe
          key={reloadKey}
          srcDoc={enhancedHtml}
          title="隔离 HTML 沙箱渲染"
          sandbox="allow-scripts allow-forms allow-pointer-lock allow-modals"
          style={{ width: '100%', height: frameHeight, border: 'none', display: 'block', background: '#F6F4EE', transition: 'height 180ms ease' }}
        />
      ) : (
        <pre
          className="scroller"
          style={{
            margin: 0,
            padding: 16,
            maxHeight: 400,
            fontFamily: 'var(--font-mono)',
            fontSize: 12,
            lineHeight: 1.6,
            background: '#11151E',
            color: '#E7E4DC',
            overflow: 'auto',
          }}
        >
          <code>{html}</code>
        </pre>
      )}
    </div>
  );
};

export const AiChatWorkspaceView: React.FC<AiChatWorkspaceViewProps> = ({
  cloudBaseUrl,
  authToken,
  user,
  onToast,
}) => {
  const isAdmin = user.role === 'admin';
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [searchText, setSearchText] = useState('');

  const [modes, setModes] = useState<AiPersona[]>(DEFAULT_TWO_MODES);
  const [activeModeId, setActiveModeId] = useState<string>(DEFAULT_TWO_MODES[0].id);

  const [chatModels, setChatModels] = useState<ChatModelOption[]>([]);
  const [selectedModelKey, setSelectedModelKey] = useState<string>('');
  const [webSearchReady, setWebSearchReady] = useState(false);
  const [enableWebSearch, setEnableWebSearch] = useState(false);

  const [sessions, setSessions] = useState<ChatSession[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [loadingMessages, setLoadingMessages] = useState(false);

  const [inputText, setInputText] = useState('');
  const [attachedImageBase64, setAttachedImageBase64] = useState<string | null>(null);
  const [sending, setSending] = useState(false);
  const [fullscreenHtml, setFullscreenHtml] = useState<string | null>(null);

  // Optional Admin prompt viewer/editor for the two modes
  const [promptModalOpen, setPromptModalOpen] = useState(false);
  const [editingMode, setEditingMode] = useState<AiPersona | null>(null);
  const [editDesc, setEditDesc] = useState('');
  const [editPrompt, setEditPrompt] = useState('');
  const [editTemp, setEditTemp] = useState('0.35');
  const [savingPrompt, setSavingPrompt] = useState(false);

  const messagesScrollerRef = useRef<HTMLDivElement>(null);
  const skipFetchSessionRef = useRef<string | null>(null);

  const loadWorkspaceData = useCallback(async () => {
    try {
      const [pList, sList, mRes] = await Promise.all([
        fetchChatPersonas(cloudBaseUrl, authToken, false),
        fetchChatSessions(cloudBaseUrl, authToken),
        fetchChatModels(cloudBaseUrl, authToken).catch(() => ({
          models: [],
          default_model: '',
          channel_configured: false,
          web_search_enabled: false,
        })),
      ]);

      const twoModes = pList.slice(0, 2);
      if (twoModes.length > 0) {
        setModes(twoModes);
        setActiveModeId((prev) => (twoModes.some((x) => x.id === prev) ? prev : twoModes[0].id));
      }
      setSessions(sList);
      const list = mRes.models || [];
      setChatModels(list);
      setWebSearchReady(Boolean(mRes.web_search_enabled));
      setSelectedModelKey((prev) => {
        if (prev && list.some((x) => modelKeyOf(x) === prev)) return prev;
        return list[0] ? modelKeyOf(list[0]) : '';
      });
    } catch {
      // Keep clean default 2-mode UI if server is still restarting
      setModes(DEFAULT_TWO_MODES);
    }
  }, [cloudBaseUrl, authToken]);

  useEffect(() => {
    loadWorkspaceData();
  }, [loadWorkspaceData]);

  useEffect(() => {
    if (!activeSessionId) {
      setMessages([]);
      return;
    }
    if (skipFetchSessionRef.current === activeSessionId) {
      skipFetchSessionRef.current = null;
      return;
    }
    setLoadingMessages(true);
    fetchChatMessages(cloudBaseUrl, authToken, activeSessionId)
      .then((res) => {
        setMessages(res.messages || []);
        if (res.session.persona_id && modes.some((m) => m.id === res.session.persona_id)) {
          setActiveModeId(res.session.persona_id);
        }
      })
      .catch((err) => onToast(err instanceof Error ? err.message : '加载对话消息失败'))
      .finally(() => setLoadingMessages(false));
  }, [activeSessionId, cloudBaseUrl, authToken, modes, onToast]);

  useEffect(() => {
    const el = messagesScrollerRef.current;
    if (!el) return;
    requestAnimationFrame(() => {
      el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' });
    });
  }, [messages.length, sending]);

  const currentMode = modes.find((m) => m.id === activeModeId) || modes[0];
  const currentModelOpt = chatModels.find((m) => modelKeyOf(m) === selectedModelKey) || chatModels[0] || null;

  const filteredSessions = useMemo(() => {
    const q = searchText.trim().toLowerCase();
    if (!q) return sessions;
    return sessions.filter((s) => s.title.toLowerCase().includes(q));
  }, [sessions, searchText]);

  const handleNewChat = () => {
    setActiveSessionId(null);
    setMessages([]);
    setInputText('');
    setAttachedImageBase64(null);
  };

  const handleSwitchMode = (modeId: string) => {
    if (modeId === activeModeId) return;
    setActiveModeId(modeId);
    // Switching to another mode starts a fresh conversation (keeps previous session in history)
    if (activeSessionId || messages.length > 0) {
      setActiveSessionId(null);
      setMessages([]);
    }
  };

  const handleAttachImage = async () => {
    const picked = await window.desktopAPI?.pickImageFile();
    if (picked) {
      setAttachedImageBase64(picked.base64);
      onToast(`已附加图片：${picked.name}`);
    }
  };

  const handlePaste = async (e: React.ClipboardEvent) => {
    const items = e.clipboardData?.items;
    if (!items) return;
    for (const item of Array.from(items)) {
      if (item.type.startsWith('image/')) {
        e.preventDefault();
        const file = item.getAsFile();
        if (!file) return;
        const reader = new FileReader();
        reader.onload = () => {
          const str = String(reader.result || '');
          const idx = str.indexOf(',');
          if (idx > 0) {
            setAttachedImageBase64(str.slice(idx + 1));
            onToast('已从剪贴板粘贴图片附件');
          }
        };
        reader.readAsDataURL(file);
        return;
      }
    }
  };

  const handleSend = async () => {
    const text = inputText.trim();
    if (!text && !attachedImageBase64) return;
    if (sending) return;

    setSending(true);
    const imgToSend = attachedImageBase64;
    setInputText('');
    setAttachedImageBase64(null);

    // Show user's own bubble IMMEDIATELY (0ms) and keep it visible while AI thinks!
    const tempId = `temp-${Date.now()}`;
    setMessages((prev) => [
      ...prev,
      {
        id: tempId,
        session_id: activeSessionId || 'pending',
        role: 'user',
        content: text,
        image_base64: imgToSend,
        persona_name: currentMode.name,
        created_at: new Date().toISOString(),
      },
    ]);

    try {
      let sid = activeSessionId;
      if (!sid) {
        const created = await createChatSession(cloudBaseUrl, authToken, {
          title: text.slice(0, 28) || '识图问答',
          persona_id: currentMode.id,
        });
        sid = created.session.id;
        skipFetchSessionRef.current = sid;
        setSessions((prev) => [created.session, ...prev]);
        setActiveSessionId(sid);
      }

      const res = await sendChatMessage(cloudBaseUrl, authToken, sid, {
        content: text,
        image_base64: imgToSend,
        persona_id: currentMode.id,
        model_name: currentModelOpt?.model || null,
        source_channel: currentModelOpt?.source_channel || null,
        enable_web_search: enableWebSearch,
      });

      setMessages((prev) => [
        ...prev.filter((m) => m.id !== tempId),
        res.user_message,
        res.assistant_message,
      ]);
      setSessions((prev) => {
        const others = prev.filter((x) => x.id !== res.session.id);
        return [res.session, ...others].sort((a, b) => {
          if (a.pinned !== b.pinned) return a.pinned ? -1 : 1;
          return (b.updated_at || '').localeCompare(a.updated_at || '');
        });
      });
    } catch (err) {
      onToast(err instanceof Error ? err.message : '发送消息失败');
    } finally {
      setSending(false);
    }
  };

  const handleRenameSession = async (s: ChatSession) => {
    const nextTitle = window.prompt('重命名对话标题', s.title);
    if (!nextTitle || !nextTitle.trim()) return;
    const res = await updateChatSession(cloudBaseUrl, authToken, s.id, { title: nextTitle.trim() });
    setSessions((prev) => prev.map((x) => (x.id === s.id ? res.session : x)));
  };

  const handleTogglePin = async (s: ChatSession) => {
    const res = await updateChatSession(cloudBaseUrl, authToken, s.id, { pinned: !s.pinned });
    setSessions((prev) =>
      prev
        .map((x) => (x.id === s.id ? res.session : x))
        .sort((a, b) => {
          if (a.pinned !== b.pinned) return a.pinned ? -1 : 1;
          return (b.updated_at || '').localeCompare(a.updated_at || '');
        })
    );
  };

  const handleDeleteSession = async (s: ChatSession) => {
    if (!window.confirm(`确定删除对话「${s.title}」？`)) return;
    await deleteChatSession(cloudBaseUrl, authToken, s.id);
    setSessions((prev) => prev.filter((x) => x.id !== s.id));
    if (activeSessionId === s.id) {
      setActiveSessionId(null);
      setMessages([]);
    }
  };

  const openEditModePrompt = (mode: AiPersona) => {
    setEditingMode(mode);
    setEditDesc(mode.description);
    setEditPrompt(mode.system_prompt);
    setEditTemp(String(mode.temperature ?? 0.35));
    setPromptModalOpen(true);
  };

  const handleSaveModePrompt = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingMode) return;
    setSavingPrompt(true);
    try {
      await adminUpdatePersona(cloudBaseUrl, authToken, editingMode.id, {
        name: editingMode.name,
        description: editDesc.trim(),
        icon_key: editingMode.icon_key,
        system_prompt: editPrompt.trim(),
        render_mode: 'markdown',
        preferred_channel: 'chat',
        temperature: Number(editTemp) || 0.45,
        starter_prompts: [],
        sort_order: editingMode.sort_order,
        is_active: true,
      });
      await loadWorkspaceData();
      setPromptModalOpen(false);
      onToast(`已更新「${editingMode.name}」提示词配置`);
    } catch (err) {
      onToast(err instanceof Error ? err.message : '保存提示词失败');
    } finally {
      setSavingPrompt(false);
    }
  };

  const isEmptyState = !activeSessionId && messages.length === 0;

  return (
    <div style={{ flex: 1, minWidth: 0, minHeight: 0, width: '100%', display: 'flex', height: '100%', overflow: 'hidden', background: 'var(--paper-canvas)' }}>
      {/* Left Collapsible History Sidebar */}
      {sidebarOpen && (
        <aside
          style={{
            width: 272,
            flexShrink: 0,
            minHeight: 0,
            overflow: 'hidden',
            borderRight: '1px solid var(--hairline)',
            background: 'var(--paper-elevated)',
            display: 'flex',
            flexDirection: 'column',
          }}
        >
          <div style={{ padding: '14px 14px 10px', display: 'flex', flexDirection: 'column', gap: 10 }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
              <span className="font-serif" style={{ fontSize: 16, fontWeight: 700 }}>
                AI 问答
              </span>
              <button
                type="button"
                className="icon-btn"
                title="收起侧边栏"
                onClick={() => setSidebarOpen(false)}
              >
                <PanelLeftClose size={16} />
              </button>
            </div>

            <button
              type="button"
              onClick={handleNewChat}
              style={{
                width: '100%',
                padding: '9px 14px',
                borderRadius: 999,
                border: '1px solid var(--hairline)',
                background: 'var(--paper-canvas)',
                color: 'var(--ink-primary)',
                fontWeight: 600,
                fontSize: 13,
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                cursor: 'pointer',
              }}
            >
              <Plus size={15} color="var(--cobalt)" />
              发起新对话
            </button>

            <div style={{ position: 'relative' }}>
              <Search
                size={13.5}
                style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--ink-muted)' }}
              />
              <input
                className="input"
                style={{ paddingLeft: 30, paddingTop: 6, paddingBottom: 6, fontSize: 12.5, borderRadius: 999 }}
                value={searchText}
                onChange={(e) => setSearchText(e.target.value)}
                placeholder="搜索历史问答…"
              />
            </div>
          </div>

          {/* Exactly TWO Mode Switcher in Sidebar */}
          <div style={{ padding: '6px 14px 12px', borderBottom: '1px solid var(--hairline)' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 }}>
              <span style={{ fontSize: 11.5, fontWeight: 700, color: 'var(--ink-muted)' }}>
                问答模式
              </span>
              {isAdmin && (
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  style={{ padding: '2px 6px', fontSize: 11.5, color: 'var(--cobalt)' }}
                  onClick={() => openEditModePrompt(currentMode)}
                >
                  <SlidersHorizontal size={12} />
                  编辑提示词
                </button>
              )}
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
              {modes.map((m) => {
                const selected = m.id === currentMode.id;
                return (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => handleSwitchMode(m.id)}
                    style={{
                      textAlign: 'left',
                      padding: '8px 11px',
                      borderRadius: 9,
                      border: selected ? '1px solid var(--cobalt)' : '1px solid transparent',
                      background: selected ? 'var(--cobalt-soft)' : 'transparent',
                      color: selected ? 'var(--cobalt)' : 'var(--ink-primary)',
                      cursor: 'pointer',
                      display: 'flex',
                      alignItems: 'center',
                      gap: 7,
                    }}
                  >
                    {m.id === 'mode-concise' ? <ListChecks size={14} /> : <Sparkles size={14} />}
                    <span style={{ fontSize: 13, fontWeight: 600 }}>{m.name}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Cloud Chat History List */}
          <div style={{ padding: '10px 14px 4px', fontSize: 11.5, fontWeight: 700, color: 'var(--ink-muted)' }}>
            全部历史对话（云端互通）
          </div>
          <div className="scroller" style={{ flex: 1, padding: '4px 10px 14px', display: 'flex', flexDirection: 'column', gap: 3 }}>
            {filteredSessions.length === 0 ? (
              <div style={{ padding: '20px 12px', textAlign: 'center', fontSize: 12.5, color: 'var(--ink-muted)' }}>
                暂无历史对话
              </div>
            ) : (
              filteredSessions.map((s) => {
                const active = s.id === activeSessionId;
                return (
                  <div
                    key={s.id}
                    onClick={() => setActiveSessionId(s.id)}
                    style={{
                      padding: '8px 10px',
                      borderRadius: 9,
                      cursor: 'pointer',
                      background: active ? 'var(--paper-recessed)' : 'transparent',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 6,
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 7, minWidth: 0, flex: 1 }}>
                      {s.pinned ? (
                        <Pin size={12.5} color="var(--cobalt)" style={{ flexShrink: 0 }} />
                      ) : (
                        <MessageSquare size={12.5} style={{ color: 'var(--ink-muted)', flexShrink: 0 }} />
                      )}
                      <span
                        style={{
                          fontSize: 12.5,
                          fontWeight: active ? 600 : 400,
                          color: 'var(--ink-primary)',
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {s.title}
                      </span>
                    </div>

                    {active && (
                      <div style={{ display: 'flex', gap: 2, flexShrink: 0 }} onClick={(e) => e.stopPropagation()}>
                        <button type="button" className="icon-btn" style={{ width: 22, height: 22 }} title="置顶" onClick={() => handleTogglePin(s)}>
                          <Pin size={11.5} />
                        </button>
                        <button type="button" className="icon-btn" style={{ width: 22, height: 22 }} title="重命名" onClick={() => handleRenameSession(s)}>
                          <Edit3 size={11.5} />
                        </button>
                        <button type="button" className="icon-btn" style={{ width: 22, height: 22, color: 'var(--seal-vermilion)' }} title="删除" onClick={() => handleDeleteSession(s)}>
                          <Trash2 size={11.5} />
                        </button>
                      </div>
                    )}
                  </div>
                );
              })
            )}
          </div>
        </aside>
      )}

      {/* Main Q&A Canvas */}
      <main style={{ flex: 1, minWidth: 0, minHeight: 0, overflow: 'hidden', display: 'flex', flexDirection: 'column', position: 'relative' }}>
        {/* Top Context Bar: Mode Chips + Channel 3 Model Selector (Blue Area) */}
        <div
          style={{
            height: 52,
            padding: '0 20px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            borderBottom: '1px solid var(--hairline)',
            gap: 12,
            flexShrink: 0,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            {!sidebarOpen && (
              <button
                type="button"
                className="icon-btn"
                title="展开历史侧边栏"
                onClick={() => setSidebarOpen(true)}
              >
                <PanelLeftOpen size={17} />
              </button>
            )}

            {/* Two-mode pill bar */}
            <div style={{ display: 'inline-flex', gap: 6 }}>
              {modes.map((m) => {
                const selected = m.id === currentMode.id;
                return (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => handleSwitchMode(m.id)}
                    style={{
                      padding: '5px 13px',
                      borderRadius: 999,
                      border: selected ? '1px solid var(--cobalt)' : '1px solid var(--hairline)',
                      background: selected ? 'var(--cobalt-soft)' : 'var(--paper-elevated)',
                      color: selected ? 'var(--cobalt)' : 'var(--ink-secondary)',
                      fontSize: 12.5,
                      fontWeight: selected ? 600 : 500,
                      cursor: 'pointer',
                    }}
                  >
                    {m.name}
                  </button>
                );
              })}
            </div>

            {/* Multi-Model Dropdown Selector (Channel 3 + optional Channel 1, with capability & thinking strength) */}
            <select
              className="select"
              style={{
                width: 'auto',
                minWidth: 210,
                maxWidth: 460,
                padding: '5px 30px 5px 13px',
                fontSize: 12.5,
                borderRadius: 999,
              }}
              value={selectedModelKey}
              onChange={(e) => setSelectedModelKey(e.target.value)}
              aria-label="选择问答模型"
            >
              {chatModels.length > 0 ? (
                chatModels.map((opt) => (
                  <option key={modelKeyOf(opt)} value={modelKeyOf(opt)}>
                    {formatModelOptionText(opt)}
                  </option>
                ))
              ) : (
                <option value="">默认模型（待管理员配置通道）</option>
              )}
            </select>
          </div>

          <button type="button" className="btn btn-sm" onClick={handleNewChat}>
            <Plus size={14} />
            新对话
          </button>
        </div>

        {/* Empty State: ONLY explains the active mode, disappears immediately upon asking */}
        {isEmptyState ? (
          <div
            style={{
              flex: 1,
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              justifyContent: 'center',
              padding: '24px 32px 64px',
              maxWidth: 780,
              width: '100%',
              margin: '0 auto',
            }}
          >
            <div
              className="card"
              style={{
                width: '100%',
                maxWidth: 560,
                padding: '22px 26px',
                marginBottom: 28,
                textAlign: 'center',
                background: 'var(--paper-elevated)',
              }}
            >
              <div style={{ fontSize: 18, fontWeight: 700, color: 'var(--ink-primary)', marginBottom: 8 }}>
                {currentMode.name}
              </div>
              <div style={{ fontSize: 13.5, lineHeight: 1.75, color: 'var(--ink-secondary)' }}>
                {currentMode.description}
              </div>
            </div>

            <ComposerPill
              inputText={inputText}
              setInputText={setInputText}
              attachedImageBase64={attachedImageBase64}
              onClearImage={() => setAttachedImageBase64(null)}
              onAttachImage={handleAttachImage}
              onPaste={handlePaste}
              onSend={handleSend}
              sending={sending}
              webSearchReady={webSearchReady}
              enableWebSearch={enableWebSearch}
              onToggleWebSearch={() => {
                if (!webSearchReady && !enableWebSearch) {
                  onToast('请管理员先在「设置 → 联网搜索增强（Tavily）」中填入 API Key');
                  return;
                }
                setEnableWebSearch((v) => !v);
              }}
            />
          </div>
        ) : (
          <>
            <div ref={messagesScrollerRef} className="scroller" style={{ flex: 1, minHeight: 0, padding: '20px 28px' }}>
              <div style={{ maxWidth: 860, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 20 }}>
                {loadingMessages ? (
                  <div style={{ textAlign: 'center', padding: 40, color: 'var(--ink-muted)' }}>
                    正在同步云端对话记录…
                  </div>
                ) : (
                  messages.map((msg) => {
                    const isUser = msg.role === 'user';
                    const artifact = !isUser ? msg.html_artifact || null : null;

                    return (
                      <div
                        key={msg.id}
                        style={{
                          display: 'flex',
                          justifyContent: isUser ? 'flex-end' : 'flex-start',
                        }}
                      >
                        {isUser ? (
                          <div
                            style={{
                              maxWidth: '76%',
                              padding: '12px 16px',
                              borderRadius: '18px 18px 4px 18px',
                              background: 'var(--cobalt)',
                              color: '#FFFFFF',
                              fontSize: 14.5,
                              lineHeight: 1.7,
                              whiteSpace: 'pre-wrap',
                            }}
                          >
                            {msg.image_base64 && (
                              <img
                                src={`data:image/png;base64,${msg.image_base64}`}
                                alt="用户提问图片"
                                style={{ maxWidth: '100%', maxHeight: 240, borderRadius: 10, display: 'block', marginBottom: msg.content ? 8 : 0 }}
                              />
                            )}
                            {msg.content}
                          </div>
                        ) : (
                          <div style={{ width: '100%', maxWidth: '100%' }}>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8 }}>
                              <span style={{ fontWeight: 700, fontSize: 13, color: 'var(--cobalt)' }}>
                                {msg.persona_name || currentMode.name}
                              </span>
                              {msg.model_used && (
                                <span style={{ fontSize: 11.5, color: 'var(--ink-muted)' }}>
                                  · {msg.model_used}
                                </span>
                              )}
                            </div>

                            <div
                              className="card"
                              style={{ padding: '18px 22px', background: 'var(--paper-elevated)' }}
                            >
                              {msg.sandbox_trace && (
                                <SandboxTracePanel trace={msg.sandbox_trace} />
                              )}
                              {msg.search_queries && msg.search_queries.length > 0 && (
                                <div
                                  style={{
                                    marginBottom: 12,
                                    padding: '7px 11px',
                                    borderRadius: 9,
                                    background: 'var(--cobalt-soft)',
                                    color: 'var(--cobalt)',
                                    fontSize: 12,
                                    display: 'flex',
                                    alignItems: 'center',
                                    gap: 6,
                                    flexWrap: 'wrap',
                                  }}
                                >
                                  <Globe size={13} />
                                  <span>
                                    已实时联网检索（{msg.sources?.length || 0} 篇网页）：
                                    <strong>{msg.search_queries.join(' / ')}</strong>
                                  </span>
                                </div>
                              )}
                              {(() => {
                                const proseText = artifact
                                  ? (msg.content || '')
                                      .replace(/```html[\s\S]*?```/gi, '')
                                      .replace(/<!DOCTYPE\s+html[\s\S]*?<\/html>/gi, '')
                                      .trim()
                                  : msg.content || '';
                                return proseText ? <MathBlock content={proseText} fontSizePx={15} /> : null;
                              })()}
                              {msg.sources && msg.sources.length > 0 && (
                                <div style={{ marginTop: 14, paddingTop: 10, borderTop: '1px solid var(--hairline)' }}>
                                  <div style={{ fontSize: 11.5, fontWeight: 600, color: 'var(--ink-muted)', marginBottom: 6 }}>
                                    联网参考来源
                                  </div>
                                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
                                    {msg.sources.map((src, idx) => (
                                      <button
                                        key={`${src.url}-${idx}`}
                                        type="button"
                                        className="btn btn-sm"
                                        style={{ fontSize: 11.5, maxWidth: 320, color: 'var(--cobalt)' }}
                                        onClick={() => window.desktopAPI?.openExternal(src.url) || window.open(src.url, '_blank')}
                                      >
                                        <ExternalLink size={11.5} />
                                        <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                                          [{idx + 1}] {src.title}
                                        </span>
                                      </button>
                                    ))}
                                  </div>
                                </div>
                              )}
                              {artifact && (
                                <HtmlArtifactCard
                                  html={artifact}
                                  onFullscreen={(h) => setFullscreenHtml(h)}
                                />
                              )}
                            </div>
                          </div>
                        )}
                      </div>
                    );
                  })
                )}

                {sending && (
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10, color: 'var(--cobalt)', fontSize: 13.5, padding: '6px 4px' }}>
                    <Sparkles size={16} className="spin" />
                    <span>{enableWebSearch ? '正在联网检索并等待模型回答…' : '正在等待模型回答…'}</span>
                  </div>
                )}
              </div>
            </div>

            <div style={{ padding: '12px 28px 18px', maxWidth: 916, width: '100%', margin: '0 auto', flexShrink: 0 }}>
              <ComposerPill
                inputText={inputText}
                setInputText={setInputText}
                attachedImageBase64={attachedImageBase64}
                onClearImage={() => setAttachedImageBase64(null)}
                onAttachImage={handleAttachImage}
                onPaste={handlePaste}
                onSend={handleSend}
                sending={sending}
                webSearchReady={webSearchReady}
                enableWebSearch={enableWebSearch}
                onToggleWebSearch={() => {
                  if (!webSearchReady && !enableWebSearch) {
                    onToast('请管理员先在「设置 → 联网搜索增强（Tavily）」中填入 API Key');
                    return;
                  }
                  setEnableWebSearch((v) => !v);
                }}
              />
            </div>
          </>
        )}
      </main>

      {/* Fullscreen HTML Modal (only if a reply contains an HTML artifact) */}
      <ModalDialog
        open={Boolean(fullscreenHtml)}
        onClose={() => setFullscreenHtml(null)}
        title="全屏预览"
        maxWidth={1280}
      >
        {fullscreenHtml && (
          <iframe
            srcDoc={enhanceSandboxHtml(fullscreenHtml, 'fullscreen', _cachedKatexCss || '')}
            title="全屏预览"
            sandbox="allow-scripts allow-forms allow-pointer-lock allow-modals"
            style={{ width: '100%', height: '76vh', border: '1px solid var(--hairline)', borderRadius: 12, background: '#F6F4EE' }}
          />
        )}
      </ModalDialog>

      {/* Admin Edit Mode Prompt Modal */}
      <ModalDialog
        open={promptModalOpen}
        onClose={() => setPromptModalOpen(false)}
        title={`编辑模式提示词：${editingMode?.name || ''}（仅管理员）`}
        maxWidth={720}
      >
        <form onSubmit={handleSaveModePrompt} style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          <div>
            <label className="field-label">模式作用说明（未提问时展示在页面中央）</label>
            <input className="input" value={editDesc} onChange={(e) => setEditDesc(e.target.value)} />
          </div>
          <div>
            <label className="field-label">系统预设提示词（留空则不注入任何系统提示词，由模型原生自由回答）</label>
            <textarea
              className="textarea"
              style={{ minHeight: 240, fontSize: 13 }}
              value={editPrompt}
              onChange={(e) => setEditPrompt(e.target.value)}
              placeholder="常规模式保持留空；简介重点模式默认内置 answer-me-with-html 精简结构化提示词。"
            />
          </div>
          <div style={{ width: 140 }}>
            <label className="field-label">温度（Temperature）</label>
            <input className="input tnum" type="number" step="0.05" min="0" max="1.5" value={editTemp} onChange={(e) => setEditTemp(e.target.value)} />
          </div>
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <button type="button" className="btn" onClick={() => setPromptModalOpen(false)}>取消</button>
            <button type="submit" className="btn btn-primary" disabled={savingPrompt}>
              {savingPrompt ? '保存中…' : '保存并同步全端'}
            </button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
};

interface ComposerPillProps {
  inputText: string;
  setInputText: (v: string) => void;
  attachedImageBase64: string | null;
  onClearImage: () => void;
  onAttachImage: () => void;
  onPaste: (e: React.ClipboardEvent) => void;
  onSend: () => void;
  sending: boolean;
  webSearchReady: boolean;
  enableWebSearch: boolean;
  onToggleWebSearch: () => void;
}

const ComposerPill: React.FC<ComposerPillProps> = ({
  inputText,
  setInputText,
  attachedImageBase64,
  onClearImage,
  onAttachImage,
  onPaste,
  onSend,
  sending,
  webSearchReady,
  enableWebSearch,
  onToggleWebSearch,
}) => {
  return (
    <div
      style={{
        width: '100%',
        borderRadius: 24,
        border: '1px solid var(--hairline)',
        background: 'var(--paper-elevated)',
        padding: '10px 14px 10px 16px',
        boxShadow: '0 8px 30px rgba(0, 0, 0, 0.06)',
        display: 'flex',
        flexDirection: 'column',
        gap: 8,
      }}
    >
      {attachedImageBase64 && (
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <div style={{ position: 'relative', display: 'inline-block' }}>
            <img
              src={`data:image/png;base64,${attachedImageBase64}`}
              alt="待发送图片"
              style={{ height: 64, borderRadius: 8, border: '1px solid var(--hairline)' }}
            />
            <button
              type="button"
              onClick={onClearImage}
              style={{
                position: 'absolute',
                top: -6,
                right: -6,
                width: 20,
                height: 20,
                borderRadius: 999,
                border: 'none',
                background: '#C02C20',
                color: '#FFF',
                display: 'grid',
                placeItems: 'center',
                cursor: 'pointer',
              }}
            >
              <X size={11} />
            </button>
          </div>
          <span style={{ fontSize: 12, color: 'var(--ink-muted)' }}>已附加图片</span>
        </div>
      )}

      <textarea
        value={inputText}
        onChange={(e) => setInputText(e.target.value)}
        onPaste={onPaste}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            onSend();
          }
        }}
        rows={2}
        placeholder="输入你的问题，支持 Ctrl+V 粘贴图片…（Enter 发送，Shift+Enter 换行）"
        style={{
          width: '100%',
          border: 'none',
          background: 'transparent',
          color: 'var(--ink-primary)',
          fontFamily: 'var(--font-sans)',
          fontSize: 14.5,
          lineHeight: 1.55,
          resize: 'none',
          outline: 'none',
        }}
      />

      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={onAttachImage}
            title="上传图片或直接 Ctrl+V 粘贴截图"
          >
            <ImagePlus size={16} />
            添加图片
          </button>

          <button
            type="button"
            className={`btn btn-sm ${enableWebSearch ? 'btn-primary' : ''}`}
            style={{ borderRadius: 999 }}
            onClick={onToggleWebSearch}
            title={webSearchReady ? '开启后调用 Tavily 实时联网检索并附带引用来源' : '需管理员先在设置页配置 Tavily API Key'}
          >
            <Globe size={14} />
            {enableWebSearch ? '联网搜索 · 已开启' : '联网搜索'}
          </button>
        </div>

        <button
          type="button"
          className="btn btn-primary"
          style={{ borderRadius: 999, padding: '7px 16px' }}
          disabled={sending || (!inputText.trim() && !attachedImageBase64)}
          onClick={onSend}
        >
          <Send size={14} />
          {sending ? '思考中' : '发送'}
        </button>
      </div>
    </div>
  );
};
