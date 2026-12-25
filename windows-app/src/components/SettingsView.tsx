import React, { useEffect, useState } from 'react';
import {
  Cloud,
  Download,
  KeyRound,
  LogOut,
  Plus,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  Terminal,
  Trash2,
  UserCheck,
} from 'lucide-react';
import type { AdminChatModelEntry, AdminDualLlmConfig, SandboxStatus, SandboxTestResult, UpdaterStatus, UserProfile } from '../types';
import {
  fetchAdminLlmModels,
  fetchSandboxStatus,
  getAdminLlmConfig,
  runAdminSandboxTest,
  updateAdminLlmConfig,
} from '../lib/api';

interface SettingsViewProps {
  cloudBaseUrl: string;
  authToken: string;
  user: UserProfile;
  appVersion: string;
  lastSyncIso: string | null;
  isSyncing: boolean;
  updaterStatus: UpdaterStatus;
  onSyncNow: () => Promise<void>;
  onChangeCredentials: (oldPwd: string, newPwd: string, newUsername: string, displayName: string) => Promise<void>;
  onLogout: () => void;
  onPublishAnnualReports: (year: number, targetUsername?: string, month?: number) => Promise<void>;
  onCheckDesktopUpdate: () => Promise<void>;
  onToast: (msg: string) => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  cloudBaseUrl,
  authToken,
  user,
  appVersion,
  lastSyncIso,
  isSyncing,
  updaterStatus,
  onSyncNow,
  onChangeCredentials,
  onLogout,
  onPublishAnnualReports,
  onCheckDesktopUpdate,
  onToast,
}) => {
  const isAdmin = user.role === 'admin';

  // Account edit
  const [oldPwd, setOldPwd] = useState('');
  const [newPwd, setNewPwd] = useState('');
  const [newUsername, setNewUsername] = useState(user.username);
  const [newDisplay, setNewDisplay] = useState(user.display_name);
  const [credBusy, setCredBusy] = useState(false);

  // Admin Dual-Channel LLM state (raw keys live ONLY on HK server!)
  const [llmCfg, setLlmCfg] = useState<AdminDualLlmConfig | null>(null);
  const [ocrUrl, setOcrUrl] = useState('');
  const [ocrKey, setOcrKey] = useState('');
  const [ocrModel, setOcrModel] = useState('');
  const [ocrThinking, setOcrThinking] = useState('low');
  const [ocrIncludeInChat, setOcrIncludeInChat] = useState(true);
  const [ocrModelDesc, setOcrModelDesc] = useState('');
  const [ocrModels, setOcrModels] = useState<string[]>([]);
  const [fetchingOcr, setFetchingOcr] = useState(false);

  const [anaUrl, setAnaUrl] = useState('');
  const [anaKey, setAnaKey] = useState('');
  const [anaModel, setAnaModel] = useState('');
  const [anaThinking, setAnaThinking] = useState('medium');
  const [anaModels, setAnaModels] = useState<string[]>([]);
  const [fetchingAna, setFetchingAna] = useState(false);

  // Channel 3: Multi-model AI Q&A pool (per-model description + thinking_level)
  const [chatUrl, setChatUrl] = useState('');
  const [chatKey, setChatKey] = useState('');
  const [chatEnabledModels, setChatEnabledModels] = useState<AdminChatModelEntry[]>([]);
  const [chatFetchedModels, setChatFetchedModels] = useState<string[]>([]);
  const [customChatModel, setCustomChatModel] = useState('');
  const [fetchingChat, setFetchingChat] = useState(false);

  // Tavily Real-Time Web Search API key
  const [tavilyKey, setTavilyKey] = useState('');
  const [savingLlm, setSavingLlm] = useState(false);

  // Admin Annual / Monthly Report publisher — defaults dynamically to current calendar year & month!
  const nowDt = new Date();
  const currentYear = nowDt.getFullYear();
  const currentMonth = nowDt.getMonth() + 1;
  const [reportScope, setReportScope] = useState<'annual' | 'monthly'>('monthly');
  const [reportMonth, setReportMonth] = useState<number>(currentMonth);
  const [reportTarget, setReportTarget] = useState('');
  const [publishingReport, setPublishingReport] = useState(false);

  // Real Linux Container Sandbox status & live self-test
  const [sandboxStatus, setSandboxStatus] = useState<SandboxStatus | null>(null);
  const [sandboxTesting, setSandboxTesting] = useState(false);
  const [sandboxTestRes, setSandboxTestRes] = useState<SandboxTestResult | null>(null);

  useEffect(() => {
    setNewUsername(user.username);
    setNewDisplay(user.display_name);
  }, [user.username, user.display_name]);

  useEffect(() => {
    if (!authToken) return;
    fetchSandboxStatus(cloudBaseUrl, authToken)
      .then((st) => setSandboxStatus(st))
      .catch(() => {});
  }, [cloudBaseUrl, authToken]);

  useEffect(() => {
    if (!isAdmin || !authToken) return;
    getAdminLlmConfig(cloudBaseUrl, authToken)
      .then((cfg) => {
        setLlmCfg(cfg);
        setOcrUrl(cfg.ocr_base_url || '');
        setOcrModel(cfg.ocr_model || '');
        setOcrThinking(cfg.ocr_thinking_level || 'low');
        setOcrIncludeInChat(cfg.ocr_include_in_chat !== false);
        setOcrModelDesc(cfg.ocr_model_description || '');
        setAnaUrl(cfg.analysis_base_url || '');
        setAnaModel(cfg.analysis_model || '');
        setAnaThinking(cfg.analysis_thinking_level || 'medium');
        setChatUrl(cfg.chat_base_url || '');
        setChatEnabledModels(
          Array.isArray(cfg.chat_models)
            ? cfg.chat_models.map((m) => ({ ...m, description: m.description || '' }))
            : []
        );
      })
      .catch(() => {});
  }, [isAdmin, cloudBaseUrl, authToken]);

  const handleSaveCreds = async (e: React.FormEvent) => {
    e.preventDefault();
    if (oldPwd.length < 6) {
      onToast('请先输入当前密码以验证身份');
      return;
    }
    setCredBusy(true);
    try {
      await onChangeCredentials(oldPwd, newPwd, newUsername.trim(), newDisplay.trim());
      setOldPwd('');
      setNewPwd('');
    } finally {
      setCredBusy(false);
    }
  };

  const handleFetchModels = async (channel: 'ocr' | 'analysis' | 'chat') => {
    if (channel === 'ocr') setFetchingOcr(true);
    else if (channel === 'chat') setFetchingChat(true);
    else setFetchingAna(true);
    try {
      const targetUrl = channel === 'ocr' ? ocrUrl : channel === 'chat' ? chatUrl : anaUrl;
      const targetKey = (channel === 'ocr' ? ocrKey : channel === 'chat' ? chatKey : anaKey).trim() || '__SAVED__';
      const res = await fetchAdminLlmModels(cloudBaseUrl, authToken, channel, targetUrl, targetKey);
      if (channel === 'ocr') setOcrModels(res.models);
      else if (channel === 'chat') setChatFetchedModels(res.models);
      else setAnaModels(res.models);
      onToast(`已自动拉取 ${res.models.length} 个可用模型`);
    } catch (err) {
      onToast(err instanceof Error ? err.message : '拉取模型列表失败');
    } finally {
      if (channel === 'ocr') setFetchingOcr(false);
      else if (channel === 'chat') setFetchingChat(false);
      else setFetchingAna(false);
    }
  };

  const toggleChatModel = (modelId: string) => {
    const clean = modelId.trim();
    if (!clean) return;
    setChatEnabledModels((prev) => {
      if (prev.some((x) => x.model === clean)) {
        return prev.filter((x) => x.model !== clean);
      }
      return [...prev, { model: clean, label: clean, description: '', thinking_level: 'default' }];
    });
  };

  const handleAddCustomChatModel = () => {
    const clean = customChatModel.trim();
    if (!clean) return;
    setChatEnabledModels((prev) =>
      prev.some((x) => x.model === clean)
        ? prev
        : [...prev, { model: clean, label: clean, description: '', thinking_level: 'default' }]
    );
    setCustomChatModel('');
  };

  const handleSaveLlm = async () => {
    setSavingLlm(true);
    try {
      await updateAdminLlmConfig(cloudBaseUrl, authToken, {
        ocr_base_url: ocrUrl.trim(),
        ocr_api_key: ocrKey.trim(),
        ocr_model: ocrModel.trim(),
        ocr_thinking_level: ocrThinking,
        ocr_include_in_chat: ocrIncludeInChat,
        ocr_model_description: ocrModelDesc.trim(),
        analysis_base_url: anaUrl.trim(),
        analysis_api_key: anaKey.trim(),
        analysis_model: anaModel.trim(),
        analysis_thinking_level: anaThinking,
        chat_base_url: chatUrl.trim(),
        chat_api_key: chatKey.trim(),
        chat_models: chatEnabledModels,
        tavily_api_key: tavilyKey.trim(),
      });
      setOcrKey('');
      setAnaKey('');
      setChatKey('');
      setTavilyKey('');
      const refreshed = await getAdminLlmConfig(cloudBaseUrl, authToken);
      setLlmCfg(refreshed);
      setChatEnabledModels(
        Array.isArray(refreshed.chat_models)
          ? refreshed.chat_models.map((m) => ({ ...m, description: m.description || '' }))
          : []
      );
      onToast('云端三通道模型、能力简介与联网搜索配置已热更新');
    } catch (err) {
      onToast(err instanceof Error ? err.message : '保存模型配置失败');
    } finally {
      setSavingLlm(false);
    }
  };

  const handleRunSandboxTest = async () => {
    setSandboxTesting(true);
    try {
      const res = await runAdminSandboxTest(cloudBaseUrl, authToken);
      setSandboxStatus(res.status);
      setSandboxTestRes(res);
      onToast(
        res.python_run.ok
          ? `Linux 沙箱自检通过（${res.python_run.runtime === 'docker_linux' ? 'Docker Linux 容器' : '隔离 Python'} · ${res.python_run.elapsed_ms}ms · 生成 ${res.python_run.image_count} 张图表）`
          : `沙箱执行异常：${res.python_run.stderr.slice(0, 80)}`
      );
    } catch (err) {
      onToast(err instanceof Error ? err.message : '沙箱测试失败');
    } finally {
      setSandboxTesting(false);
    }
  };

  const handlePublishReport = async () => {
    setPublishingReport(true);
    try {
      await onPublishAnnualReports(
        currentYear,
        reportTarget.trim() || undefined,
        reportScope === 'monthly' ? reportMonth : undefined
      );
    } finally {
      setPublishingReport(false);
    }
  };

  return (
    <div className="scroller" style={{ flex: 1, padding: '26px 32px', background: 'var(--paper-canvas)' }}>
      <div style={{ maxWidth: 920, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 18 }}>
        <div>
          <h1 className="font-serif" style={{ margin: '0 0 4px', fontSize: 22 }}>
            账号、多端同步与系统设置
          </h1>
          <div style={{ fontSize: 13, color: 'var(--ink-secondary)' }}>
            与 Android 手机端共用同一套香港云端账号与数据库，错题、图谱、学习时长、目标院校和倒计时全量互通。
          </div>
        </div>

        {/* Row 1: Sync + Desktop Auto-Update */}
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
          <section className="card" style={{ padding: 20 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 15 }}>
                <Cloud size={17} color="var(--cobalt)" />
                多端数据同步
              </div>
              <span className="badge badge-jade">{isAdmin ? '唯一管理员' : '标准用户'}</span>
            </div>
            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginBottom: 14, lineHeight: 1.7 }}>
              当前账号：<strong>{user.display_name}</strong>（{user.username}）<br />
              云端节点：{cloudBaseUrl.replace(/^https?:\/\//, '')}<br />
              最近同步：<span className="tnum">{lastSyncIso ? new Date(lastSyncIso).toLocaleString() : '等待首次同步'}</span>
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
              <button type="button" className="btn btn-primary" disabled={isSyncing} onClick={onSyncNow}>
                <RefreshCw size={14} className={isSyncing ? 'spin' : ''} />
                {isSyncing ? '正在双向同步…' : '立即与手机端同步'}
              </button>
              <button
                type="button"
                className="btn"
                style={{ color: 'var(--seal-vermilion)' }}
                onClick={onLogout}
              >
                <LogOut size={14} />
                退出登录
              </button>
            </div>
          </section>

          <section className="card" style={{ padding: 20 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 15 }}>
                <Download size={17} color="var(--cobalt)" />
                Windows 桌面端自动更新
              </div>
              <span className="badge badge-cobalt tnum">v{appVersion}</span>
            </div>
            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginBottom: 14, lineHeight: 1.7 }}>
              通过香港 HTTPS 镜像节点直连拉取新版安装包，支持实时下载进度与一键重启升级。
            </div>

            {updaterStatus.state === 'downloading' && (
              <div style={{ marginBottom: 12 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 5 }} className="tnum">
                  <span>正在下载新版本… {updaterStatus.percent || 0}%</span>
                  <span>{((updaterStatus.bytesPerSecond || 0) / 1024 / 1024).toFixed(2)} MB/s</span>
                </div>
                <div style={{ height: 8, borderRadius: 999, background: 'var(--paper-recessed)', overflow: 'hidden' }}>
                  <div
                    style={{
                      width: `${updaterStatus.percent || 0}%`,
                      height: '100%',
                      background: 'var(--cobalt)',
                      borderRadius: 999,
                    }}
                  />
                </div>
              </div>
            )}

            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <button
                type="button"
                className="btn"
                disabled={updaterStatus.state === 'checking' || updaterStatus.state === 'downloading'}
                onClick={onCheckDesktopUpdate}
              >
                <RefreshCw size={14} className={updaterStatus.state === 'checking' ? 'spin' : ''} />
                {updaterStatus.state === 'checking' ? '检测中…' : '检查桌面端更新'}
              </button>

              {updaterStatus.state === 'available' && (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => window.desktopAPI?.downloadUpdate()}
                >
                  下载 v{updaterStatus.version}
                </button>
              )}

              {updaterStatus.state === 'downloaded' && (
                <button
                  type="button"
                  className="btn btn-jade"
                  onClick={() => window.desktopAPI?.installUpdate()}
                >
                  立即重启安装 v{updaterStatus.version}
                </button>
              )}
            </div>

            {updaterStatus.message && (
              <div style={{ marginTop: 8, fontSize: 12, color: 'var(--ink-muted)' }}>
                {updaterStatus.message}
              </div>
            )}
          </section>
        </div>

        {/* Account Credential Update */}
        <section className="card" style={{ padding: 20 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 15, marginBottom: 14 }}>
            <UserCheck size={17} color="var(--cobalt)" />
            修改账号、昵称与密码
          </div>
          <form onSubmit={handleSaveCreds} style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <div>
              <label className="field-label">登录账号</label>
              <input className="input" value={newUsername} onChange={(e) => setNewUsername(e.target.value)} />
            </div>
            <div>
              <label className="field-label">显示昵称</label>
              <input className="input" value={newDisplay} onChange={(e) => setNewDisplay(e.target.value)} />
            </div>
            <div>
              <label className="field-label">当前密码（必填验证）</label>
              <input type="password" className="input" value={oldPwd} onChange={(e) => setOldPwd(e.target.value)} placeholder="••••••••" />
            </div>
            <div>
              <label className="field-label">新密码（不改密码可留空）</label>
              <input type="password" className="input" value={newPwd} onChange={(e) => setNewPwd(e.target.value)} placeholder="至少 6 位" />
            </div>
            <div style={{ gridColumn: '1 / -1', display: 'flex', justifyContent: 'flex-end' }}>
              <button type="submit" className="btn btn-primary" disabled={credBusy}>
                {credBusy ? '更新中…' : '保存账号资料'}
              </button>
            </div>
          </form>
        </section>

        {/* Strictly Admin-Only Three-Channel Cloud LLM Control Center */}
        {isAdmin && (
          <section className="card" style={{ padding: 22, borderColor: 'color-mix(in srgb, var(--cobalt) 35%, var(--hairline))' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 16 }}>
                <ShieldCheck size={18} color="var(--cobalt)" />
                云端三通道大模型配置（仅管理员可见）
              </div>
              <span className="badge badge-jade">密钥仅存香港服务端，客户端零明文</span>
            </div>
            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginBottom: 16 }}>
              所有 API Key 均仅保存在服务端数据库中，此处修改后手机端与桌面端实时生效。密钥留空表示沿用服务端已保存密钥。
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 18 }}>
              {/* Channel 1: Vision OCR */}
              <div style={{ padding: 16, borderRadius: 12, background: 'var(--paper-canvas)', border: '1px solid var(--hairline)', display: 'flex', flexDirection: 'column', gap: 10 }}>
                <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--cobalt)' }}>
                  通道一：视觉拍题 / 截图公式与配图识别
                </div>
                <div>
                  <label className="field-label">API Base URL</label>
                  <input className="input" value={ocrUrl} onChange={(e) => setOcrUrl(e.target.value)} placeholder="https://generativelanguage.googleapis.com/v1beta" />
                </div>
                <div>
                  <label className="field-label">
                    API Key（服务端状态：{llmCfg?.ocr_has_key ? `已配置 ${llmCfg.ocr_api_key_masked}` : '未配置'}）
                  </label>
                  <input
                    type="password"
                    className="input"
                    value={ocrKey}
                    onChange={(e) => setOcrKey(e.target.value)}
                    placeholder={llmCfg?.ocr_has_key ? '留空保持当前密钥，或输入新密钥覆盖' : '输入视觉通道 API Key'}
                  />
                </div>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr auto', gap: 8, alignItems: 'end' }}>
                  <div>
                    <label className="field-label">视觉模型 ID</label>
                    <input className="input" value={ocrModel} onChange={(e) => setOcrModel(e.target.value)} placeholder="gemini-3.5-flash" />
                  </div>
                  <button type="button" className="btn btn-sm" disabled={fetchingOcr} onClick={() => handleFetchModels('ocr')}>
                    <RefreshCw size={13} className={fetchingOcr ? 'spin' : ''} />
                    拉取模型
                  </button>
                </div>
                {ocrModels.length > 0 && (
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 5, maxHeight: 96, overflowY: 'auto' }}>
                    {ocrModels.map((m) => (
                      <button
                        key={m}
                        type="button"
                        className="btn btn-sm"
                        style={{
                          padding: '3px 8px',
                          fontSize: 11.5,
                          background: ocrModel === m ? 'var(--cobalt)' : 'var(--paper-elevated)',
                          color: ocrModel === m ? '#FFF' : 'var(--ink-primary)',
                        }}
                        onClick={() => setOcrModel(m)}
                      >
                        {m}
                      </button>
                    ))}
                  </div>
                )}
                <div>
                  <label className="field-label">思考强度（Thinking Level）</label>
                  <select className="select" value={ocrThinking} onChange={(e) => setOcrThinking(e.target.value)}>
                    <option value="default">default（模型默认）</option>
                    <option value="minimal">minimal（极低）</option>
                    <option value="low">low（快速识图推荐）</option>
                    <option value="medium">medium</option>
                    <option value="high">high</option>
                  </select>
                </div>
                <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 12.5, cursor: 'pointer', marginTop: 2 }}>
                  <input
                    type="checkbox"
                    checked={ocrIncludeInChat}
                    onChange={(e) => setOcrIncludeInChat(e.target.checked)}
                  />
                  <span>同时允许通道一模型加入 AI 问答下拉列表</span>
                </label>
                {ocrIncludeInChat && (
                  <div>
                    <label className="field-label">通道一模型能力介绍（问答下拉括号展示）</label>
                    <input
                      className="input"
                      value={ocrModelDesc}
                      onChange={(e) => setOcrModelDesc(e.target.value)}
                      placeholder="例如：视觉识图/综合多模态"
                    />
                  </div>
                )}
              </div>

              {/* Channel 2: Analysis & Taxonomy */}
              <div style={{ padding: 16, borderRadius: 12, background: 'var(--paper-canvas)', border: '1px solid var(--hairline)', display: 'flex', flexDirection: 'column', gap: 10 }}>
                <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--jade)' }}>
                  通道二：错题三级归类、深度诊断与年度报告
                </div>
                <div>
                  <label className="field-label">API Base URL</label>
                  <input className="input" value={anaUrl} onChange={(e) => setAnaUrl(e.target.value)} placeholder="https://api.deepseek.com/v1" />
                </div>
                <div>
                  <label className="field-label">
                    API Key（服务端状态：{llmCfg?.analysis_has_key ? `已配置 ${llmCfg.analysis_api_key_masked}` : '未配置'}）
                  </label>
                  <input
                    type="password"
                    className="input"
                    value={anaKey}
                    onChange={(e) => setAnaKey(e.target.value)}
                    placeholder={llmCfg?.analysis_has_key ? '留空保持当前密钥，或输入新密钥覆盖' : '输入归类分析通道 API Key'}
                  />
                </div>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr auto', gap: 8, alignItems: 'end' }}>
                  <div>
                    <label className="field-label">分析模型 ID</label>
                    <input className="input" value={anaModel} onChange={(e) => setAnaModel(e.target.value)} placeholder="deepseek-chat" />
                  </div>
                  <button type="button" className="btn btn-sm" disabled={fetchingAna} onClick={() => handleFetchModels('analysis')}>
                    <RefreshCw size={13} className={fetchingAna ? 'spin' : ''} />
                    拉取模型
                  </button>
                </div>
                {anaModels.length > 0 && (
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 5, maxHeight: 96, overflowY: 'auto' }}>
                    {anaModels.map((m) => (
                      <button
                        key={m}
                        type="button"
                        className="btn btn-sm"
                        style={{
                          padding: '3px 8px',
                          fontSize: 11.5,
                          background: anaModel === m ? 'var(--jade)' : 'var(--paper-elevated)',
                          color: anaModel === m ? '#FFF' : 'var(--ink-primary)',
                        }}
                        onClick={() => setAnaModel(m)}
                      >
                        {m}
                      </button>
                    ))}
                  </div>
                )}
                <div>
                  <label className="field-label">思考强度（Thinking Level）</label>
                  <select className="select" value={anaThinking} onChange={(e) => setAnaThinking(e.target.value)}>
                    <option value="default">default（模型默认）</option>
                    <option value="minimal">minimal（极低）</option>
                    <option value="low">low</option>
                    <option value="medium">medium（归类分析推荐）</option>
                    <option value="high">high</option>
                  </select>
                </div>
              </div>
            </div>

            {/* Channel 3: Multi-model AI Q&A Pool */}
            <div
              style={{
                marginTop: 16,
                padding: 16,
                borderRadius: 12,
                background: 'var(--paper-canvas)',
                border: '1px solid var(--hairline)',
                display: 'flex',
                flexDirection: 'column',
                gap: 12,
              }}
            >
              <div>
                <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--ochre)' }}>
                  通道三：AI 问答专用通道（多模型可选 + 逐模型绑定思考强度）
                </div>
                <div style={{ fontSize: 12, color: 'var(--ink-secondary)', marginTop: 2 }}>
                  在问答页顶部供用户自由切换以下已启用模型；用户选定模型后，后端自动映射你为该模型配置的思考强度。
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
                <div>
                  <label className="field-label">问答通道 API Base URL</label>
                  <input
                    className="input"
                    value={chatUrl}
                    onChange={(e) => setChatUrl(e.target.value)}
                    placeholder="https://generativelanguage.googleapis.com/v1beta"
                  />
                </div>
                <div>
                  <label className="field-label">
                    问答通道 API Key（服务端状态：{llmCfg?.chat_has_key ? `已配置 ${llmCfg.chat_api_key_masked}` : '未配置'}）
                  </label>
                  <input
                    type="password"
                    className="input"
                    value={chatKey}
                    onChange={(e) => setChatKey(e.target.value)}
                    placeholder={llmCfg?.chat_has_key ? '留空保持当前密钥，或输入新密钥覆盖' : '输入问答通道 API Key'}
                  />
                </div>
              </div>

              <div style={{ display: 'flex', gap: 8, alignItems: 'end', flexWrap: 'wrap' }}>
                <div style={{ flex: 1, minWidth: 220 }}>
                  <label className="field-label">添加模型 ID（或点击右侧自动拉取列表多选）</label>
                  <input
                    className="input"
                    value={customChatModel}
                    onChange={(e) => setCustomChatModel(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        handleAddCustomChatModel();
                      }
                    }}
                    placeholder="如 gemini-2.5-pro / deepseek-reasoner"
                  />
                </div>
                <button type="button" className="btn btn-sm" onClick={handleAddCustomChatModel}>
                  <Plus size={13} />
                  添加模型
                </button>
                <button type="button" className="btn btn-sm" disabled={fetchingChat} onClick={() => handleFetchModels('chat')}>
                  <RefreshCw size={13} className={fetchingChat ? 'spin' : ''} />
                  拉取模型
                </button>
              </div>

              {chatFetchedModels.length > 0 && (
                <div>
                  <div style={{ fontSize: 11.5, color: 'var(--ink-muted)', marginBottom: 6 }}>
                    点击下方模型快速勾选 / 取消启用（可多选）：
                  </div>
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 5, maxHeight: 110, overflowY: 'auto' }}>
                    {chatFetchedModels.map((m) => {
                      const active = chatEnabledModels.some((x) => x.model === m);
                      return (
                        <button
                          key={m}
                          type="button"
                          className="btn btn-sm"
                          style={{
                            padding: '3px 9px',
                            fontSize: 11.5,
                            background: active ? 'var(--cobalt)' : 'var(--paper-elevated)',
                            color: active ? '#FFF' : 'var(--ink-primary)',
                          }}
                          onClick={() => toggleChatModel(m)}
                        >
                          {active ? '✓ ' : '+ '}
                          {m}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              {/* Enabled models list with per-model Thinking Level */}
              <div>
                <div style={{ fontSize: 12, fontWeight: 600, color: 'var(--ink-secondary)', marginBottom: 6 }}>
                  已启用的问答模型列表（{chatEnabledModels.length} 个）
                </div>
                {chatEnabledModels.length === 0 ? (
                  <div style={{ fontSize: 12, color: 'var(--ink-muted)' }}>
                    尚未添加模型（未配置时问答页将临时回退到通道二模型）。
                  </div>
                ) : (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                    {chatEnabledModels.map((entry) => (
                      <div
                        key={entry.model}
                        style={{
                          display: 'flex',
                          flexDirection: 'column',
                          gap: 8,
                          padding: '10px 12px',
                          borderRadius: 9,
                          background: 'var(--paper-elevated)',
                          border: '1px solid var(--hairline)',
                        }}
                      >
                        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
                          <span style={{ fontSize: 13, fontWeight: 600, color: 'var(--ink-primary)' }}>{entry.model}</span>
                          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                            <span style={{ fontSize: 11.5, color: 'var(--ink-muted)' }}>思考强度</span>
                            <select
                              className="select"
                              style={{ width: 136, padding: '4px 8px', fontSize: 12 }}
                              value={entry.thinking_level}
                              onChange={(e) => {
                                const nextLevel = e.target.value;
                                setChatEnabledModels((prev) =>
                                  prev.map((x) =>
                                    x.model === entry.model ? { ...x, thinking_level: nextLevel } : x
                                  )
                                );
                              }}
                            >
                              <option value="default">默认</option>
                              <option value="minimal">极低 (minimal)</option>
                              <option value="low">低 (low)</option>
                              <option value="medium">中 (medium)</option>
                              <option value="high">高 (high)</option>
                            </select>
                            <button
                              type="button"
                              className="icon-btn"
                              title="移除模型"
                              style={{ color: 'var(--seal-vermilion)' }}
                              onClick={() => setChatEnabledModels((prev) => prev.filter((x) => x.model !== entry.model))}
                            >
                              <Trash2 size={14} />
                            </button>
                          </div>
                        </div>
                        <input
                          className="input"
                          style={{ padding: '5px 10px', fontSize: 12 }}
                          value={entry.description || ''}
                          onChange={(e) => {
                            const nextDesc = e.target.value;
                            setChatEnabledModels((prev) =>
                              prev.map((x) =>
                                x.model === entry.model ? { ...x, description: nextDesc } : x
                              )
                            );
                          }}
                          placeholder="模型能力介绍（括号展示在问答下拉框中，如：深度推理 / 数学推导 / 极速答疑）"
                        />
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>

            {/* Tavily Real-Time Web Search Secret Config */}
            <div
              style={{
                marginTop: 14,
                padding: 16,
                borderRadius: 12,
                background: 'var(--paper-canvas)',
                border: '1px solid var(--hairline)',
                display: 'flex',
                flexDirection: 'column',
                gap: 8,
              }}
            >
              <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--cobalt)' }}>
                联网搜索增强 · Tavily API（全模型通用，密钥仅存服务端）
              </div>
              <div style={{ fontSize: 12, color: 'var(--ink-secondary)' }}>
                填入 Tavily API Key（<code>tvly-...</code>）后，问答页底部解锁「联网搜索」开关，所有通道模型均支持实时查资料并返回可点击的引用来源。
              </div>
              <div>
                <label className="field-label">
                  Tavily API Key（服务端状态：{llmCfg?.tavily_has_key ? `已配置 ${llmCfg.tavily_api_key_masked}` : '未配置'}）
                </label>
                <input
                  type="password"
                  className="input"
                  value={tavilyKey}
                  onChange={(e) => setTavilyKey(e.target.value)}
                  placeholder={llmCfg?.tavily_has_key ? '留空保持当前密钥，或输入新密钥覆盖' : '输入 tvly-... API Key'}
                />
              </div>
            </div>

            <div style={{ marginTop: 16, display: 'flex', justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-primary" disabled={savingLlm} onClick={handleSaveLlm}>
                <KeyRound size={15} />
                {savingLlm ? '保存并热更新中…' : '保存三通道与联网搜索配置'}
              </button>
            </div>
          </section>
        )}

        {/* Real Linux Execution Sandbox Monitor & Live Self-Test */}
        {isAdmin && (
          <section className="card" style={{ padding: 20 }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10, marginBottom: 10, flexWrap: 'wrap' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 15 }}>
                <Terminal size={17} color="var(--jade)" />
                云端 Linux 容器执行沙箱（函数绘图 / 符号验算 / Graphviz / KaTeX）
              </div>
              <span className={`badge ${sandboxStatus?.docker_linux_active ? 'badge-jade' : 'badge-ochre'}`}>
                {sandboxStatus?.docker_linux_active ? 'Docker Linux 容器已激活' : (sandboxStatus?.ready ? '本机 Python 沙箱模式' : '检测中…')}
              </span>
            </div>

            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', lineHeight: 1.7, marginBottom: 12 }}>
              AI 问答在涉及函数曲线、积分区域、408 流程图或公式推导时，会真实调用香港服务器上的隔离 Linux 容器（无外网、限内存 512MB、只读根文件系统）执行 Python/Matplotlib/SymPy/Graphviz 与服务端 KaTeX 编译，彻底消除公式乱码与手绘变形。
            </div>

            {sandboxStatus && (
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginBottom: 12 }}>
                <span className="badge badge-neutral">Python {String(sandboxStatus.tools?.python || '—')}</span>
                <span className={`badge ${sandboxStatus.tools?.matplotlib ? 'badge-jade' : 'badge-neutral'}`}>
                  Matplotlib {sandboxStatus.tools?.matplotlib ? String(sandboxStatus.tools.matplotlib) : '未装'}
                </span>
                <span className={`badge ${sandboxStatus.tools?.sympy ? 'badge-jade' : 'badge-neutral'}`}>
                  SymPy {sandboxStatus.tools?.sympy ? String(sandboxStatus.tools.sympy) : '未装'}
                </span>
                <span className={`badge ${sandboxStatus.tools?.numpy ? 'badge-jade' : 'badge-neutral'}`}>
                  NumPy {sandboxStatus.tools?.numpy ? String(sandboxStatus.tools.numpy) : '未装'}
                </span>
                <span className={`badge ${sandboxStatus.tools?.graphviz_dot ? 'badge-jade' : 'badge-neutral'}`}>
                  Graphviz {sandboxStatus.tools?.graphviz_dot ? '就绪' : '未装'}
                </span>
                <span className={`badge ${sandboxStatus.tools?.katex_cli ? 'badge-jade' : 'badge-neutral'}`}>
                  Linux KaTeX {sandboxStatus.tools?.katex_cli ? '就绪' : '未装'}
                </span>
              </div>
            )}

            {!sandboxStatus?.docker_linux_active && (
              <div
                style={{
                  padding: '9px 12px',
                  borderRadius: 9,
                  background: 'var(--paper-recessed)',
                  fontSize: 12,
                  color: 'var(--ink-secondary)',
                  marginBottom: 12,
                }}
              >
                在香港 Ubuntu 服务器执行一行命令即可一键安装完整 Debian 12 Linux 沙箱镜像：
                <code style={{ display: 'block', marginTop: 4, fontFamily: 'var(--font-mono)', color: 'var(--cobalt)' }}>
                  {sandboxStatus?.setup_command || 'bash /opt/yancuoce/backend/sandbox/setup_linux_sandbox.sh'}
                </code>
              </div>
            )}

            <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
              <button type="button" className="btn btn-jade" disabled={sandboxTesting} onClick={handleRunSandboxTest}>
                <Terminal size={14} />
                {sandboxTesting ? 'Linux 沙箱实测执行中…' : '一键实测 Linux 沙箱绘图与公式渲染'}
              </button>
            </div>

            {sandboxTestRes && (
              <div style={{ marginTop: 12, padding: 12, borderRadius: 10, border: '1px solid var(--hairline)', background: 'var(--paper-canvas)' }}>
                <div style={{ fontSize: 12, fontWeight: 600, color: sandboxTestRes.python_run.ok ? 'var(--jade)' : 'var(--seal-vermilion)', marginBottom: 6 }}>
                  {sandboxTestRes.python_run.ok ? '✓ 沙箱实测通过' : '✗ 执行异常'} · {sandboxTestRes.python_run.elapsed_ms}ms · {sandboxTestRes.python_run.stdout.trim()}
                </div>
                {sandboxTestRes.preview_html && (
                  <iframe
                    title="Linux 沙箱实测结果"
                    sandbox="allow-scripts"
                    srcDoc={sandboxTestRes.preview_html}
                    style={{ width: '100%', height: 420, border: '1px solid var(--hairline)', borderRadius: 8, background: '#F6F4EE' }}
                  />
                )}
              </div>
            )}
          </section>
        )}

        {/* Strictly Admin-Only Annual & Monthly Study Report Publisher */}
        {isAdmin && (
          <section className="card" style={{ padding: 20 }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10, marginBottom: 8, flexWrap: 'wrap' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 15 }}>
                <Sparkles size={17} color="var(--ochre)" />
                学习报告签发台（年报 / 月报 · 仅管理员）
              </div>
              <div style={{ display: 'inline-flex', gap: 6 }}>
                <button
                  type="button"
                  className={`btn btn-sm ${reportScope === 'monthly' ? 'btn-primary' : ''}`}
                  onClick={() => setReportScope('monthly')}
                >
                  月度签发
                </button>
                <button
                  type="button"
                  className={`btn btn-sm ${reportScope === 'annual' ? 'btn-primary' : ''}`}
                  onClick={() => setReportScope('annual')}
                >
                  年度签发
                </button>
              </div>
            </div>
            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginBottom: 14 }}>
              {reportScope === 'monthly' ? (
                <>
                  调用通道二大模型，严格仅读取 <strong>{currentYear} 年 {reportMonth} 月</strong> 单月的在线时长、错题与复习记录，绝不与其他月份混淆；签发后用户可在加油机面板查阅月报。
                </>
              ) : (
                <>
                  调用通道二大模型，严格仅读取 <strong>{currentYear} 年当年（{currentYear}-01-01 至 {currentYear}-12-31）</strong>的在线时长、错题与复习记录，绝不与往年数据混淆；签发后用户可在加油机面板查阅年报。
                </>
              )}
            </div>
            <div style={{ display: 'flex', gap: 10, alignItems: 'end', flexWrap: 'wrap' }}>
              {reportScope === 'monthly' && (
                <div style={{ width: 150 }}>
                  <label className="field-label">选择签发月份</label>
                  <select
                    className="select"
                    value={reportMonth}
                    onChange={(e) => setReportMonth(Number(e.target.value))}
                  >
                    {Array.from({ length: 12 }, (_, idx) => idx + 1).map((m) => (
                      <option key={m} value={m}>
                        {currentYear} 年 {m} 月
                      </option>
                    ))}
                  </select>
                </div>
              )}
              <div style={{ flex: 1, minWidth: 220 }}>
                <label className="field-label">指定用户名（留空则为全部用户统一签发）</label>
                <input className="input" value={reportTarget} onChange={(e) => setReportTarget(e.target.value)} placeholder="留空表示全部用户" />
              </div>
              <button type="button" className="btn btn-seal" disabled={publishingReport} onClick={handlePublishReport}>
                <Sparkles size={14} />
                {publishingReport
                  ? '正在调用通道二生成…'
                  : reportScope === 'monthly'
                    ? `签发 ${currentYear}年${reportMonth}月 月度报告`
                    : `签发今年（${currentYear}年）年度报告`}
              </button>
            </div>
          </section>
        )}
      </div>
    </div>
  );
};
