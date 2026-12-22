import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Check,
  Code2,
  Copy,
  Cpu,
  Download,
  Edit3,
  Eye,
  ImagePlus,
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
  Trash2,
  X,
} from 'lucide-react';
import type { AiPersona, ChatMessage, ChatSession, UserProfile } from '../types';
import {
  adminCreatePersona,
  adminDeletePersona,
  adminUpdatePersona,
  createChatSession,
  deleteChatSession,
  fetchChatMessages,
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

function extractClientHtmlArtifact(content: string): string | null {
  if (!content) return null;
  const re = /```html\s*([\s\S]*?)```/gi;
  let last: string | null = null;
  let m: RegExpExecArray | null;
  while ((m = re.exec(content)) !== null) {
    const block = (m[1] || '').trim();
    if (block.length >= 60) last = block;
  }
  if (last) {
    if (!/<html/i.test(last)) {
      return `<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{margin:0;padding:16px;font-family:system-ui,-apple-system,'PingFang SC','Microsoft YaHei UI',sans-serif;background:#0f141e;color:#f3efe8;}</style></head><body>${last}</body></html>`;
    }
    return last;
  }
  const raw = content.match(/(<!DOCTYPE\s+html[\s\S]*?<\/html>)/i);
  return raw ? raw[1].trim() : null;
}

function stripLargeHtmlFenceForProse(content: string, hasArtifact: boolean): string {
  if (!hasArtifact) return content;
  return content.replace(/```html\s*[\s\S]*?```/gi, '\n> *(下方已为你实时渲染交互式 HTML 画布，可点击「查看源码」或「全屏交互」)*\n').trim();
}

const HtmlArtifactCard: React.FC<{
  html: string;
  onFullscreen: (html: string) => void;
}> = ({ html, onFullscreen }) => {
  const [tab, setTab] = useState<'preview' | 'code'>('preview');
  const [reloadKey, setReloadKey] = useState(0);
  const [copied, setCopied] = useState(false);

  const handleDownload = () => {
    const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `yancuoce-interactive-${Date.now()}.html`;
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
        marginTop: 14,
        borderRadius: 14,
        border: '1px solid var(--hairline)',
        background: 'var(--paper-elevated)',
        overflow: 'hidden',
        boxShadow: '0 8px 28px rgba(0, 0, 0, 0.08)',
      }}
    >
      <div
        style={{
          padding: '9px 14px',
          borderBottom: '1px solid var(--hairline)',
          background: 'var(--paper-recessed)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 10,
          flexWrap: 'wrap',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <span className="badge badge-cobalt">
            <Sparkles size={11.5} />
            实时交互 HTML 画布
          </span>
          <div style={{ display: 'inline-flex', gap: 4 }}>
            <button
              type="button"
              className={`btn btn-sm ${tab === 'preview' ? 'btn-primary' : ''}`}
              onClick={() => setTab('preview')}
            >
              <Eye size={12.5} />
              交互预览
            </button>
            <button
              type="button"
              className={`btn btn-sm ${tab === 'code' ? 'btn-primary' : ''}`}
              onClick={() => setTab('code')}
            >
              <Code2 size={12.5} />
              查看源码
            </button>
          </div>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          {tab === 'preview' && (
            <button
              type="button"
              className="btn btn-sm"
              title="重置画布状态"
              onClick={() => setReloadKey((k) => k + 1)}
            >
              <RotateCcw size={12.5} />
              重置
            </button>
          )}
          <button type="button" className="btn btn-sm" onClick={handleCopy}>
            {copied ? <Check size={12.5} /> : <Copy size={12.5} />}
            {copied ? '已复制' : '复制代码'}
          </button>
          <button type="button" className="btn btn-sm" onClick={handleDownload}>
            <Download size={12.5} />
            下载 HTML
          </button>
          <button
            type="button"
            className="btn btn-sm btn-primary"
            onClick={() => onFullscreen(html)}
          >
            <Maximize2 size={12.5} />
            全屏交互
          </button>
        </div>
      </div>

      {tab === 'preview' ? (
        <iframe
          key={reloadKey}
          srcDoc={html}
          title="AI 交互式 HTML 画布"
          sandbox="allow-scripts allow-forms allow-pointer-lock allow-modals"
          style={{
            width: '100%',
            height: 460,
            border: 'none',
            display: 'block',
            background: '#0F141E',
          }}
        />
      ) : (
        <pre
          className="scroller"
          style={{
            margin: 0,
            padding: 16,
            maxHeight: 420,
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

const FALLBACK_STARTER_PERSONAS: AiPersona[] = [
  {
    id: 'preview-tutor',
    name: '考研全科深度导师',
    icon_key: 'sparkles',
    description: '数学 / 408 / 专业课严谨推导，按「核心考点 → 分步推导 → 易错陷阱 → 举一反三」输出。',
    system_prompt: '你是考研全科深度导师，擅长数学与 408 推导。',
    render_mode: 'auto',
    preferred_channel: 'analysis',
    temperature: 0.35,
    starter_prompts: [
      '用反例讲透二重积分换序时积分区域边界容易画错的地方',
      '总结 408 操作系统 PV 信号量防死锁建模的通用模板',
      '帮我对比中值定理辅助函数构造的 4 种高频套路',
    ],
    sort_order: 10,
    is_active: true,
    updated_at: '',
  },
  {
    id: 'preview-html',
    name: '交互式 HTML 教学画板',
    icon_key: 'code',
    description: '将抽象定理、数据结构、函数图像或算法流程直接画成可拖拽交互的单文件 HTML 画布。',
    system_prompt: '你是交互式可视化教学设计师，会输出单文件交互式 HTML 教学画布。',
    render_mode: 'interactive_html',
    preferred_channel: 'analysis',
    temperature: 0.55,
    starter_prompts: [
      '画一个可拖拽偏心圆边界的二重积分极坐标定限交互演示',
      '做一个带单步动画的 AVL 树 LL/RR/LR/RL 旋转交互模拟器',
      '生成一个可调参数的二阶常系数微分方程阻尼振动交互图',
    ],
    sort_order: 20,
    is_active: true,
    updated_at: '',
  },
  {
    id: 'preview-408',
    name: '408 硬核源码与真题教练',
    icon_key: 'cpu',
    description: '专注数据结构、计组、操作系统与计网：直接给真题级代码模板、时空复杂度与边界陷阱。',
    system_prompt: '你是 408 专业课教练，聚焦数据结构、计组、OS 与计网。',
    render_mode: 'markdown',
    preferred_channel: 'analysis',
    temperature: 0.3,
    starter_prompts: [
      '手写 408 考场满分风格的链表原地逆置与快慢指针找中点',
      '把计组 Cache 组相联地址划分的位宽公式推导一遍',
      '画一张 TCP 拥塞控制慢开始/拥塞避免/快恢复状态转换表',
    ],
    sort_order: 30,
    is_active: true,
    updated_at: '',
  },
];

export const AiChatWorkspaceView: React.FC<AiChatWorkspaceViewProps> = ({
  cloudBaseUrl,
  authToken,
  user,
  onToast,
}) => {
  const isAdmin = user.role === 'admin';
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [searchText, setSearchText] = useState('');
  const [cloudNeedsUpdate, setCloudNeedsUpdate] = useState(false);

  const [personas, setPersonas] = useState<AiPersona[]>(FALLBACK_STARTER_PERSONAS);
  const [activePersonaId, setActivePersonaId] = useState<string>(FALLBACK_STARTER_PERSONAS[0].id);
  const [sessions, setSessions] = useState<ChatSession[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [loadingMessages, setLoadingMessages] = useState(false);

  const [inputText, setInputText] = useState('');
  const [attachedImageBase64, setAttachedImageBase64] = useState<string | null>(null);
  const [sending, setSending] = useState(false);
  const [fullscreenHtml, setFullscreenHtml] = useState<string | null>(null);

  // Admin Persona Manager modal state
  const [personaModalOpen, setPersonaModalOpen] = useState(false);
  const [editingPersona, setEditingPersona] = useState<AiPersona | null>(null);
  const [pName, setPName] = useState('');
  const [pDesc, setPDesc] = useState('');
  const [pPrompt, setPPrompt] = useState('');
  const [pRenderMode, setPRenderMode] = useState<'auto' | 'markdown' | 'interactive_html'>('auto');
  const [pChannel, setPChannel] = useState<'analysis' | 'ocr'>('analysis');
  const [pTemp, setPTemp] = useState('0.45');
  const [pStarters, setPStarters] = useState('');
  const [pSaving, setPSaving] = useState(false);

  const messagesEndRef = useRef<HTMLDivElement>(null);

  const loadPersonasAndSessions = useCallback(async () => {
    try {
      const [pList, sList] = await Promise.all([
        fetchChatPersonas(cloudBaseUrl, authToken, isAdmin),
        fetchChatSessions(cloudBaseUrl, authToken),
      ]);
      setCloudNeedsUpdate(false);
      setPersonas(pList);
      setSessions(sList);
      setActivePersonaId((prev) => {
        if (prev && pList.some((x) => x.id === prev)) return prev;
        return pList.find((x) => x.is_active)?.id || pList[0]?.id || '';
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : '加载 AI 问答历史失败';
      if (/404|Not Found/i.test(msg)) {
        setCloudNeedsUpdate(true);
        setPersonas(FALLBACK_STARTER_PERSONAS);
        setActivePersonaId((prev) => prev || FALLBACK_STARTER_PERSONAS[0].id);
      } else {
        onToast(msg);
      }
    }
  }, [cloudBaseUrl, authToken, isAdmin, onToast]);

  useEffect(() => {
    loadPersonasAndSessions();
  }, [loadPersonasAndSessions]);

  useEffect(() => {
    if (!activeSessionId) {
      setMessages([]);
      return;
    }
    setLoadingMessages(true);
    fetchChatMessages(cloudBaseUrl, authToken, activeSessionId)
      .then((res) => {
        setMessages(res.messages || []);
        if (res.session.persona_id) {
          setActivePersonaId(res.session.persona_id);
        }
      })
      .catch((err) => onToast(err instanceof Error ? err.message : '加载对话消息失败'))
      .finally(() => setLoadingMessages(false));
  }, [activeSessionId, cloudBaseUrl, authToken, onToast]);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length, sending]);

  const activePersonas = useMemo(() => personas.filter((p) => p.is_active), [personas]);
  const currentPersona =
    activePersonas.find((p) => p.id === activePersonaId) || activePersonas[0] || null;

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

  const handleSend = async (overridePrompt?: string) => {
    const text = (overridePrompt !== undefined ? overridePrompt : inputText).trim();
    if (!text && !attachedImageBase64) return;
    if (sending) return;

    setSending(true);
    const imgToSend = attachedImageBase64;
    if (overridePrompt === undefined) setInputText('');
    setAttachedImageBase64(null);

    try {
      let sid = activeSessionId;
      if (!sid) {
        const created = await createChatSession(cloudBaseUrl, authToken, {
          title: text.slice(0, 28) || '识图问答',
          persona_id: currentPersona?.id || null,
        });
        sid = created.session.id;
        setSessions((prev) => [created.session, ...prev]);
        setActiveSessionId(sid);
      }

      // Optimistic user bubble
      const tempId = `temp-${Date.now()}`;
      setMessages((prev) => [
        ...prev,
        {
          id: tempId,
          session_id: sid!,
          role: 'user',
          content: text,
          image_base64: imgToSend,
          persona_name: currentPersona?.name || '',
          created_at: new Date().toISOString(),
        },
      ]);

      const res = await sendChatMessage(cloudBaseUrl, authToken, sid, {
        content: text,
        image_base64: imgToSend,
        persona_id: currentPersona?.id || null,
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

  // Admin Persona Editor Helpers
  const openCreatePersona = () => {
    setEditingPersona(null);
    setPName('');
    setPDesc('');
    setPPrompt('');
    setPRenderMode('auto');
    setPChannel('analysis');
    setPTemp('0.45');
    setPStarters('');
    setPersonaModalOpen(true);
  };

  const openEditPersona = (p: AiPersona) => {
    setEditingPersona(p);
    setPName(p.name);
    setPDesc(p.description);
    setPPrompt(p.system_prompt);
    setPRenderMode(p.render_mode);
    setPChannel(p.preferred_channel);
    setPTemp(String(p.temperature));
    setPStarters((p.starter_prompts || []).join('\n'));
    setPersonaModalOpen(true);
  };

  const handleSavePersona = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!pName.trim()) return;
    setPSaving(true);
    try {
      const payload = {
        name: pName.trim(),
        description: pDesc.trim(),
        icon_key: pRenderMode === 'interactive_html' ? 'code' : 'sparkles',
        system_prompt: pPrompt.trim(),
        render_mode: pRenderMode,
        preferred_channel: pChannel,
        temperature: Number(pTemp) || 0.45,
        starter_prompts: pStarters
          .split('\n')
          .map((x) => x.trim())
          .filter(Boolean),
        sort_order: editingPersona?.sort_order ?? 50,
        is_active: true,
      };
      if (editingPersona) {
        await adminUpdatePersona(cloudBaseUrl, authToken, editingPersona.id, payload);
        onToast(`已更新 AI 预设「${payload.name}」，手机端与电脑端实时生效`);
      } else {
        const created = await adminCreatePersona(cloudBaseUrl, authToken, payload);
        setActivePersonaId(created.persona.id);
        onToast(`已新增 AI 预设「${payload.name}」`);
      }
      await loadPersonasAndSessions();
      setEditingPersona(null);
      setPName('');
      setPDesc('');
      setPPrompt('');
      setPStarters('');
    } catch (err) {
      onToast(err instanceof Error ? err.message : '保存预设失败');
    } finally {
      setPSaving(false);
    }
  };

  const handleDeletePersona = async (p: AiPersona) => {
    if (!window.confirm(`确定删除 AI 预设「${p.name}」？`)) return;
    await adminDeletePersona(cloudBaseUrl, authToken, p.id);
    await loadPersonasAndSessions();
    onToast(`已删除预设「${p.name}」`);
  };

  const isEmptyState = !activeSessionId && messages.length === 0;

  return (
    <div style={{ flex: 1, minWidth: 0, display: 'flex', height: '100%', overflow: 'hidden', background: 'var(--paper-canvas)' }}>
      {/* Left Gemini-Style Collapsible Sidebar */}
      {sidebarOpen && (
        <aside
          style={{
            width: 280,
            flexShrink: 0,
            borderRight: '1px solid var(--hairline)',
            background: 'var(--paper-elevated)',
            display: 'flex',
            flexDirection: 'column',
          }}
        >
          {/* Sidebar Header */}
          <div style={{ padding: '14px 14px 10px', display: 'flex', flexDirection: 'column', gap: 10 }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
              <span className="font-serif" style={{ fontSize: 16, fontWeight: 700, display: 'flex', alignItems: 'center', gap: 7 }}>
                <Sparkles size={16} color="var(--cobalt)" />
                研错策 AI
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

          {/* Preset AI Personas Section */}
          <div style={{ padding: '6px 14px 10px', borderBottom: '1px solid var(--hairline)' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 }}>
              <span style={{ fontSize: 11.5, fontWeight: 700, color: 'var(--ink-muted)' }}>
                AI 预设助手
              </span>
              {isAdmin && (
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  style={{ padding: '2px 6px', fontSize: 11.5, color: 'var(--cobalt)' }}
                  onClick={openCreatePersona}
                >
                  <SlidersHorizontal size={12} />
                  管理提示词
                </button>
              )}
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
              {activePersonas.map((p) => {
                const selected = p.id === activePersonaId;
                return (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => setActivePersonaId(p.id)}
                    style={{
                      textAlign: 'left',
                      padding: '7px 10px',
                      borderRadius: 9,
                      border: selected ? '1px solid var(--cobalt)' : '1px solid transparent',
                      background: selected ? 'var(--cobalt-soft)' : 'transparent',
                      color: selected ? 'var(--cobalt)' : 'var(--ink-primary)',
                      cursor: 'pointer',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 6,
                    }}
                  >
                    <span style={{ display: 'flex', alignItems: 'center', gap: 7, minWidth: 0 }}>
                      {p.render_mode === 'interactive_html' ? (
                        <Code2 size={14} style={{ flexShrink: 0 }} />
                      ) : p.icon_key === 'cpu' ? (
                        <Cpu size={14} style={{ flexShrink: 0 }} />
                      ) : (
                        <Sparkles size={14} style={{ flexShrink: 0 }} />
                      )}
                      <span style={{ fontSize: 12.5, fontWeight: 600, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {p.name}
                      </span>
                    </span>
                    {p.render_mode === 'interactive_html' && (
                      <span className="badge badge-jade" style={{ fontSize: 10, padding: '1px 5px' }}>
                        HTML
                      </span>
                    )}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Cloud Chat History List */}
          <div style={{ padding: '10px 14px 4px', fontSize: 11.5, fontWeight: 700, color: 'var(--ink-muted)' }}>
            全部对话（云端多端同步）
          </div>
          <div className="scroller" style={{ flex: 1, padding: '4px 10px 14px', display: 'flex', flexDirection: 'column', gap: 3 }}>
            {filteredSessions.length === 0 ? (
              <div style={{ padding: '20px 12px', textAlign: 'center', fontSize: 12.5, color: 'var(--ink-muted)' }}>
                暂无历史对话，提问后将自动归档至云端。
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

      {/* Main Gemini-Style Chat Canvas */}
      <main style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', position: 'relative' }}>
        {/* Slim Top Context Strip */}
        <div
          style={{
            height: 48,
            padding: '0 20px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            borderBottom: isEmptyState ? 'none' : '1px solid var(--hairline)',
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
            {currentPersona && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <span style={{ fontWeight: 700, fontSize: 14 }}>{currentPersona.name}</span>
                {currentPersona.render_mode === 'interactive_html' && (
                  <span className="badge badge-jade">支持交互式 HTML 画布</span>
                )}
                {cloudNeedsUpdate && (
                  <span className="badge badge-amber">云端待同步 v1.0.11 接口（本地已预览就绪）</span>
                )}
              </div>
            )}
          </div>

          {isAdmin && (
            <button type="button" className="btn btn-sm" onClick={openCreatePersona}>
              <SlidersHorizontal size={13.5} />
              预设提示词库
            </button>
          )}
        </div>

        {/* Empty State (Gemini Center Hero) OR Conversation Thread */}
        {isEmptyState ? (
          <div
            style={{
              flex: 1,
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              justifyContent: 'center',
              padding: '24px 32px 64px',
              maxWidth: 820,
              width: '100%',
              margin: '0 auto',
            }}
          >
            <div
              style={{
                width: 48,
                height: 48,
                borderRadius: 14,
                background: 'linear-gradient(135deg, var(--cobalt), var(--seal-vermilion))',
                color: '#FFFFFF',
                display: 'grid',
                placeItems: 'center',
                marginBottom: 18,
                boxShadow: '0 10px 30px color-mix(in srgb, var(--cobalt) 28%, transparent)',
              }}
            >
              <Sparkles size={24} />
            </div>

            <h1 className="font-serif" style={{ margin: '0 0 8px', fontSize: 30, textAlign: 'center' }}>
              {currentPersona ? currentPersona.name : `你好，${user.display_name}`}
            </h1>
            <p style={{ margin: '0 0 28px', color: 'var(--ink-secondary)', fontSize: 14, textAlign: 'center', maxWidth: 560 }}>
              {currentPersona?.description || '直接提问、Ctrl+V 贴图，或让 AI 画出交互式 HTML 教学演示与闯关画板，所有历史云端多端留存。'}
            </p>

            {/* Centered Gemini-Style Floating Composer Pill */}
            <ComposerPill
              inputText={inputText}
              setInputText={setInputText}
              attachedImageBase64={attachedImageBase64}
              onClearImage={() => setAttachedImageBase64(null)}
              onAttachImage={handleAttachImage}
              onPaste={handlePaste}
              onSend={() => handleSend()}
              sending={sending}
              personas={activePersonas}
              activePersonaId={activePersonaId}
              onChangePersona={setActivePersonaId}
            />

            {/* Starter Prompt Chips */}
            {currentPersona && currentPersona.starter_prompts.length > 0 && (
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, justifyContent: 'center', marginTop: 20 }}>
                {currentPersona.starter_prompts.map((sp, i) => (
                  <button
                    key={i}
                    type="button"
                    onClick={() => handleSend(sp)}
                    style={{
                      padding: '8px 14px',
                      borderRadius: 999,
                      border: '1px solid var(--hairline)',
                      background: 'var(--paper-elevated)',
                      color: 'var(--ink-secondary)',
                      fontSize: 12.5,
                      cursor: 'pointer',
                    }}
                  >
                    {sp}
                  </button>
                ))}
              </div>
            )}
          </div>
        ) : (
          <>
            <div className="scroller" style={{ flex: 1, padding: '20px 28px' }}>
              <div style={{ maxWidth: 860, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 20 }}>
                {loadingMessages ? (
                  <div style={{ textAlign: 'center', padding: 40, color: 'var(--ink-muted)' }}>
                    正在同步云端对话记录…
                  </div>
                ) : (
                  messages.map((msg) => {
                    const isUser = msg.role === 'user';
                    const artifact = !isUser
                      ? msg.html_artifact || extractClientHtmlArtifact(msg.content)
                      : null;
                    const displayProse = stripLargeHtmlFenceForProse(msg.content, Boolean(artifact));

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
                              <span
                                style={{
                                  width: 24,
                                  height: 24,
                                  borderRadius: 7,
                                  background: 'var(--cobalt-soft)',
                                  color: 'var(--cobalt)',
                                  display: 'grid',
                                  placeItems: 'center',
                                }}
                              >
                                <Sparkles size={13.5} />
                              </span>
                              <span style={{ fontWeight: 700, fontSize: 13 }}>
                                {msg.persona_name || currentPersona?.name || '研错策 AI'}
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
                              {displayProse && <MathBlock content={displayProse} fontSizePx={15} />}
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
                    <span>{currentPersona?.name || 'AI'} 正在思考与生成回答…</span>
                  </div>
                )}
                <div ref={messagesEndRef} />
              </div>
            </div>

            {/* Bottom Floating Composer */}
            <div style={{ padding: '12px 28px 18px', maxWidth: 916, width: '100%', margin: '0 auto', flexShrink: 0 }}>
              <ComposerPill
                inputText={inputText}
                setInputText={setInputText}
                attachedImageBase64={attachedImageBase64}
                onClearImage={() => setAttachedImageBase64(null)}
                onAttachImage={handleAttachImage}
                onPaste={handlePaste}
                onSend={() => handleSend()}
                sending={sending}
                personas={activePersonas}
                activePersonaId={activePersonaId}
                onChangePersona={setActivePersonaId}
              />
            </div>
          </>
        )}
      </main>

      {/* Fullscreen Interactive HTML Sandbox Modal */}
      <ModalDialog
        open={Boolean(fullscreenHtml)}
        onClose={() => setFullscreenHtml(null)}
        title="全屏交互式 HTML 沙箱"
        maxWidth={1280}
      >
        {fullscreenHtml && (
          <iframe
            srcDoc={fullscreenHtml}
            title="全屏交互式 HTML 沙箱"
            sandbox="allow-scripts allow-forms allow-pointer-lock allow-modals"
            style={{
              width: '100%',
              height: '76vh',
              border: '1px solid var(--hairline)',
              borderRadius: 12,
              background: '#0F141E',
            }}
          />
        )}
      </ModalDialog>

      {/* Admin Preset Prompts / Personas Manager Modal */}
      <ModalDialog
        open={personaModalOpen}
        onClose={() => setPersonaModalOpen(false)}
        title="管理 AI 预设提示词与交互能力（仅管理员）"
        maxWidth={880}
      >
        <div style={{ display: 'grid', gridTemplateColumns: '260px 1fr', gap: 20 }}>
          {/* Left list of existing personas */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8, borderRight: '1px solid var(--hairline)', paddingRight: 16 }}>
            <button type="button" className="btn btn-primary btn-sm" onClick={openCreatePersona}>
              <Plus size={14} />
              新建 AI 预设角色
            </button>
            {personas.map((p) => (
              <div
                key={p.id}
                onClick={() => openEditPersona(p)}
                style={{
                  padding: '10px 12px',
                  borderRadius: 10,
                  cursor: 'pointer',
                  border: editingPersona?.id === p.id ? '1px solid var(--cobalt)' : '1px solid var(--hairline)',
                  background: editingPersona?.id === p.id ? 'var(--cobalt-soft)' : 'var(--paper-canvas)',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 6 }}>
                  <strong style={{ fontSize: 13 }}>{p.name}</strong>
                  <button
                    type="button"
                    className="icon-btn"
                    style={{ width: 22, height: 22, color: 'var(--seal-vermilion)' }}
                    onClick={(ev) => {
                      ev.stopPropagation();
                      handleDeletePersona(p);
                    }}
                  >
                    <Trash2 size={12} />
                  </button>
                </div>
                <div style={{ fontSize: 11.5, color: 'var(--ink-muted)', marginTop: 3 }}>
                  {p.render_mode === 'interactive_html' ? '强制交互 HTML' : p.render_mode === 'markdown' ? '纯公式文本' : '自动（支持 HTML）'}
                </div>
              </div>
            ))}
          </div>

          {/* Right editor form */}
          <form onSubmit={handleSavePersona} style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <div style={{ fontWeight: 700, fontSize: 14.5 }}>
              {editingPersona ? `编辑预设：${editingPersona.name}` : '创建新的 AI 预设角色'}
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
              <div>
                <label className="field-label">角色名称</label>
                <input className="input" value={pName} onChange={(e) => setPName(e.target.value)} placeholder="例如：高数交互画图教练" required />
              </div>
              <div>
                <label className="field-label">一句话简介</label>
                <input className="input" value={pDesc} onChange={(e) => setPDesc(e.target.value)} placeholder="在欢迎页展示的简短说明" />
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 100px', gap: 10 }}>
              <div>
                <label className="field-label">回答与画布渲染模式</label>
                <select className="select" value={pRenderMode} onChange={(e) => setPRenderMode(e.target.value as 'auto' | 'markdown' | 'interactive_html')}>
                  <option value="auto">自动（按需交互 HTML）</option>
                  <option value="interactive_html">交互式 HTML 画布模式</option>
                  <option value="markdown">纯 Markdown + 公式推导</option>
                </select>
              </div>
              <div>
                <label className="field-label">默认云端模型通道</label>
                <select className="select" value={pChannel} onChange={(e) => setPChannel(e.target.value as 'analysis' | 'ocr')}>
                  <option value="analysis">通道二（分析 / 问答主模型）</option>
                  <option value="ocr">通道一（视觉多模态模型）</option>
                </select>
              </div>
              <div>
                <label className="field-label">温度</label>
                <input className="input tnum" type="number" step="0.05" min="0" max="1.5" value={pTemp} onChange={(e) => setPTemp(e.target.value)} />
              </div>
            </div>

            <div>
              <label className="field-label">系统预设提示词（System Prompt）</label>
              <textarea
                className="textarea"
                style={{ minHeight: 170, fontSize: 13 }}
                value={pPrompt}
                onChange={(e) => setPPrompt(e.target.value)}
                placeholder="在这里写入你为该 AI 准备的完整角色设定、回答格式、交互 HTML 绘图规范或闯关出题规则…"
              />
            </div>

            <div>
              <label className="field-label">开场快捷引导词（每行一条，展示在对话框下方）</label>
              <textarea
                className="textarea"
                style={{ minHeight: 74, fontSize: 12.5 }}
                value={pStarters}
                onChange={(e) => setPStarters(e.target.value)}
                placeholder={"帮我把这道二重积分画成交互式极坐标动画\n用 5 关闯关测验带我掌握 PV 信号量"}
              />
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
              <button type="button" className="btn" onClick={() => setPersonaModalOpen(false)}>关闭</button>
              <button type="submit" className="btn btn-primary" disabled={pSaving}>
                {pSaving ? '保存中…' : editingPersona ? '保存修改' : '创建预设并同步全端'}
              </button>
            </div>
          </form>
        </div>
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
  personas: AiPersona[];
  activePersonaId: string;
  onChangePersona: (id: string) => void;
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
  personas,
  activePersonaId,
  onChangePersona,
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
          <span style={{ fontSize: 12, color: 'var(--ink-muted)' }}>已附加截图，发送后自动调用视觉理解</span>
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
        placeholder="问任何数学 / 408 / 专业课问题，Ctrl+V 贴图，或让 AI 绘制交互式 HTML 教学演示…（Enter 发送，Shift+Enter 换行）"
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

          {personas.length > 0 && (
            <select
              className="select"
              style={{ width: 'auto', padding: '4px 10px', fontSize: 12, borderRadius: 999 }}
              value={activePersonaId}
              onChange={(e) => onChangePersona(e.target.value)}
              aria-label="切换 AI 预设角色"
            >
              {personas.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          )}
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
