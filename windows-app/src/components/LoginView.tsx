import React, { useState } from 'react';
import { Lock, Server, UserPlus } from 'lucide-react';
import { DEFAULT_CLOUD_URL } from '../lib/api';

interface LoginViewProps {
  cloudBaseUrl: string;
  onChangeCloudUrl: (url: string) => void;
  onLogin: (account: string, password: string) => Promise<void>;
  onRegister: (username: string, email: string, password: string, targetExam: string) => Promise<void>;
}

export const LoginView: React.FC<LoginViewProps> = ({
  cloudBaseUrl,
  onChangeCloudUrl,
  onLogin,
  onRegister,
}) => {
  const [isRegister, setIsRegister] = useState(false);
  const [account, setAccount] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [targetExam, setTargetExam] = useState('考研数学二 + 408');
  const [showServer, setShowServer] = useState(false);
  const [serverInput, setServerInput] = useState(cloudBaseUrl || DEFAULT_CLOUD_URL);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!account.trim() || password.length < 6) {
      setError('请输入账号与至少 6 位密码');
      return;
    }
    setBusy(true);
    try {
      if (isRegister) {
        await onRegister(
          account.trim(),
          email.trim() || `${account.trim()}@yancuoce.app`,
          password,
          targetExam.trim() || '考研数学二 + 408'
        );
      } else {
        await onLogin(account.trim(), password);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '登录失败，请检查账号或网络');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div
      style={{
        flex: 1,
        display: 'grid',
        placeItems: 'center',
        padding: 32,
        background: 'var(--paper-canvas)',
        position: 'relative',
      }}
    >
      <div
        className="card"
        style={{
          width: '100%',
          maxWidth: 460,
          padding: '34px 36px 28px',
          boxShadow: '0 18px 48px rgba(20, 21, 24, 0.07)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 8 }}>
          <span
            className="brand-seal"
            style={{ width: 34, height: 34, fontSize: 18, borderRadius: 8 }}
          >
            研
          </span>
          <div>
            <h1 className="font-serif" style={{ margin: 0, fontSize: 26, lineHeight: 1.2 }}>
              研错策
            </h1>
          </div>
        </div>
        <p style={{ margin: '0 0 24px', color: 'var(--ink-secondary)', fontSize: 13.5 }}>
          登录后与手机端实时互通：42 套历年真题、AI 识题与三级考点归类、学习时长档案同步。
        </p>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            marginBottom: 18,
          }}
        >
          <span className="font-serif" style={{ fontSize: 18, fontWeight: 700 }}>
            {isRegister ? '注册新账号' : '账号登录'}
          </span>
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            style={{ color: 'var(--cobalt)' }}
            onClick={() => {
              setIsRegister(!isRegister);
              setError(null);
            }}
          >
            {isRegister ? '已有账号？去登录' : '没有账号？去注册'}
          </button>
        </div>

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div>
            <label className="field-label" htmlFor="login-account">
              {isRegister ? '登录用户名' : '账号 / 昵称 / 邮箱'}
            </label>
            <input
              id="login-account"
              className="input"
              value={account}
              onChange={(e) => setAccount(e.target.value)}
              placeholder={isRegister ? '请输入用户名' : '请输入你的登录账号或昵称'}
              autoFocus
            />
          </div>

          {isRegister && (
            <>
              <div>
                <label className="field-label" htmlFor="login-email">
                  邮箱（可选）
                </label>
                <input
                  id="login-email"
                  className="input"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="用于找回或多端识别"
                />
              </div>
              <div>
                <label className="field-label" htmlFor="login-target">
                  备考方向
                </label>
                <input
                  id="login-target"
                  className="input"
                  value={targetExam}
                  onChange={(e) => setTargetExam(e.target.value)}
                />
              </div>
            </>
          )}

          <div>
            <label className="field-label" htmlFor="login-password">
              密码（至少 6 位）
            </label>
            <input
              id="login-password"
              type="password"
              className="input"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
            />
          </div>

          {error && (
            <div
              style={{
                padding: '9px 12px',
                borderRadius: 8,
                background: 'var(--seal-vermilion-soft)',
                color: 'var(--seal-vermilion)',
                fontSize: 13,
                fontWeight: 500,
              }}
            >
              {error}
            </div>
          )}

          <button
            type="submit"
            className="btn btn-primary"
            style={{ height: 42, marginTop: 4, fontSize: 14 }}
            disabled={busy}
          >
            {isRegister ? <UserPlus size={16} /> : <Lock size={16} />}
            {busy ? '正在连接云端…' : isRegister ? '注册并同步数据' : '安全登录'}
          </button>
        </form>

        <div
          style={{
            marginTop: 18,
            paddingTop: 14,
            borderTop: '1px solid var(--hairline)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
          }}
        >
          <span style={{ fontSize: 12, color: 'var(--ink-muted)' }}>
            云端节点：{cloudBaseUrl.replace(/^https?:\/\//, '')}
          </span>
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={() => setShowServer(!showServer)}
          >
            <Server size={13} />
            服务器设置
          </button>
        </div>

        {showServer && (
          <div style={{ marginTop: 12, display: 'flex', gap: 8 }}>
            <input
              className="input"
              value={serverInput}
              onChange={(e) => setServerInput(e.target.value)}
              placeholder={DEFAULT_CLOUD_URL}
            />
            <button
              type="button"
              className="btn btn-sm"
              onClick={() => {
                onChangeCloudUrl(serverInput.trim() || DEFAULT_CLOUD_URL);
                setShowServer(false);
              }}
            >
              保存
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
