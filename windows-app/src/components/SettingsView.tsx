import React, { useEffect, useState } from 'react';
import {
  Cloud,
  Download,
  KeyRound,
  LogOut,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  UserCheck,
} from 'lucide-react';
import type { AdminDualLlmConfig, UpdaterStatus, UserProfile } from '../types';
import {
  fetchAdminLlmModels,
  getAdminLlmConfig,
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
  onPublishAnnualReports: (year: number, targetUsername?: string) => Promise<void>;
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
  const [ocrModels, setOcrModels] = useState<string[]>([]);
  const [fetchingOcr, setFetchingOcr] = useState(false);

  const [anaUrl, setAnaUrl] = useState('');
  const [anaKey, setAnaKey] = useState('');
  const [anaModel, setAnaModel] = useState('');
  const [anaThinking, setAnaThinking] = useState('medium');
  const [anaModels, setAnaModels] = useState<string[]>([]);
  const [fetchingAna, setFetchingAna] = useState(false);
  const [savingLlm, setSavingLlm] = useState(false);

  // Admin Annual Report publisher
  const [reportYear, setReportYear] = useState(String(new Date().getFullYear()));
  const [reportTarget, setReportTarget] = useState('');
  const [publishingReport, setPublishingReport] = useState(false);

  useEffect(() => {
    setNewUsername(user.username);
    setNewDisplay(user.display_name);
  }, [user.username, user.display_name]);

  useEffect(() => {
    if (!isAdmin || !authToken) return;
    getAdminLlmConfig(cloudBaseUrl, authToken)
      .then((cfg) => {
        setLlmCfg(cfg);
        setOcrUrl(cfg.ocr_base_url || '');
        setOcrModel(cfg.ocr_model || '');
        setOcrThinking(cfg.ocr_thinking_level || 'low');
        setAnaUrl(cfg.analysis_base_url || '');
        setAnaModel(cfg.analysis_model || '');
        setAnaThinking(cfg.analysis_thinking_level || 'medium');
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

  const handleFetchModels = async (channel: 'ocr' | 'analysis') => {
    const isOcr = channel === 'ocr';
    if (isOcr) setFetchingOcr(true);
    else setFetchingAna(true);
    try {
      const res = await fetchAdminLlmModels(
        cloudBaseUrl,
        authToken,
        channel,
        isOcr ? ocrUrl : anaUrl,
        (isOcr ? ocrKey : anaKey).trim() || '__SAVED__'
      );
      if (isOcr) setOcrModels(res.models);
      else setAnaModels(res.models);
      onToast(`已自动拉取 ${res.models.length} 个可用模型`);
    } catch (err) {
      onToast(err instanceof Error ? err.message : '拉取模型列表失败');
    } finally {
      if (isOcr) setFetchingOcr(false);
      else setFetchingAna(false);
    }
  };

  const handleSaveLlm = async () => {
    setSavingLlm(true);
    try {
      await updateAdminLlmConfig(cloudBaseUrl, authToken, {
        ocr_base_url: ocrUrl.trim(),
        ocr_api_key: ocrKey.trim(),
        ocr_model: ocrModel.trim(),
        ocr_thinking_level: ocrThinking,
        analysis_base_url: anaUrl.trim(),
        analysis_api_key: anaKey.trim(),
        analysis_model: anaModel.trim(),
        analysis_thinking_level: anaThinking,
      });
      setOcrKey('');
      setAnaKey('');
      const refreshed = await getAdminLlmConfig(cloudBaseUrl, authToken);
      setLlmCfg(refreshed);
      onToast('云端双通道大模型配置已热更新，手机端与桌面端立即生效');
    } catch (err) {
      onToast(err instanceof Error ? err.message : '保存模型配置失败');
    } finally {
      setSavingLlm(false);
    }
  };

  const handlePublishReport = async () => {
    setPublishingReport(true);
    try {
      await onPublishAnnualReports(Number(reportYear) || 2026, reportTarget.trim() || undefined);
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

        {/* Strictly Admin-Only Dual-Channel Cloud LLM Control Center */}
        {isAdmin && (
          <section className="card" style={{ padding: 22, borderColor: 'color-mix(in srgb, var(--cobalt) 35%, var(--hairline))' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 16 }}>
                <ShieldCheck size={18} color="var(--cobalt)" />
                云端双通道大模型配置（仅管理员可见）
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
                    <option value="low">low（快速识图推荐）</option>
                    <option value="medium">medium</option>
                    <option value="high">high</option>
                  </select>
                </div>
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
                    <option value="low">low</option>
                    <option value="medium">medium（归类分析推荐）</option>
                    <option value="high">high</option>
                  </select>
                </div>
              </div>
            </div>

            <div style={{ marginTop: 16, display: 'flex', justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-primary" disabled={savingLlm} onClick={handleSaveLlm}>
                <KeyRound size={15} />
                {savingLlm ? '保存并热更新中…' : '保存云端双通道配置'}
              </button>
            </div>
          </section>
        )}

        {/* Strictly Admin-Only Annual Report Publisher */}
        {isAdmin && (
          <section className="card" style={{ padding: 20 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 15, marginBottom: 6 }}>
              <Sparkles size={17} color="var(--ochre)" />
              签发年度学习总结报告（仅管理员控制）
            </div>
            <div style={{ fontSize: 12.5, color: 'var(--ink-secondary)', marginBottom: 14 }}>
              调用通道二大模型基于每位用户严格留存的全年学习时长与错题档案生成专属年度总结，签发后用户方可在加油机面板查阅。
            </div>
            <div style={{ display: 'flex', gap: 10, alignItems: 'end', flexWrap: 'wrap' }}>
              <div style={{ width: 130 }}>
                <label className="field-label">报告年份</label>
                <input className="input tnum" type="number" value={reportYear} onChange={(e) => setReportYear(e.target.value)} />
              </div>
              <div style={{ flex: 1, minWidth: 220 }}>
                <label className="field-label">指定用户名（留空则为全部用户批量签发）</label>
                <input className="input" value={reportTarget} onChange={(e) => setReportTarget(e.target.value)} placeholder="留空表示全部用户" />
              </div>
              <button type="button" className="btn btn-seal" disabled={publishingReport} onClick={handlePublishReport}>
                <Sparkles size={14} />
                {publishingReport ? '正在调用通道二生成…' : '签发年度学习报告'}
              </button>
            </div>
          </section>
        )}
      </div>
    </div>
  );
};
