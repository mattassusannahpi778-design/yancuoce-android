import React, { useEffect, useState } from 'react';
import {
  Cloud,
  LayoutGrid,
  Maximize2,
  Minimize2,
  Minus,
  Moon,
  RefreshCw,
  Sparkles,
  Sun,
  X,
} from 'lucide-react';
import type { MainTab, ThemeMode, UserProfile } from '../types';

interface TitleBarProps {
  activeTab: MainTab;
  onSwitchTab: (tab: MainTab) => void;
  themeMode: ThemeMode;
  onToggleTheme: () => void;
  user: UserProfile | null;
  isSyncing: boolean;
  onSyncNow: () => void;
  appVersion: string;
}

export const TitleBar: React.FC<TitleBarProps> = ({
  activeTab,
  onSwitchTab,
  themeMode,
  onToggleTheme,
  user,
  isSyncing,
  onSyncNow,
  appVersion,
}) => {
  const [maximized, setMaximized] = useState(false);

  useEffect(() => {
    window.desktopAPI?.isMaximized().then(setMaximized).catch(() => {});
    const off = window.desktopAPI?.onMaximizedChanged(setMaximized);
    return () => {
      off?.();
    };
  }, []);

  const isNightBar = activeTab === 'feedback';

  return (
    <header className={`titlebar ${isNightBar ? 'night' : ''}`}>
      <div className="brand-mark">
        <span className="brand-seal">研</span>
        <span className="brand-title">研错策</span>
        {user && (
          <span
            style={{
              fontSize: 12,
              opacity: 0.68,
              paddingLeft: 6,
              borderLeft: isNightBar
                ? '1px solid rgba(255,255,255,0.16)'
                : '1px solid var(--hairline)',
            }}
          >
            {user.role === 'admin' ? `管理员 · ${user.display_name}` : user.display_name}
          </span>
        )}
      </div>

      {user && (
        <nav className="mode-switch titlebar-nodrag" aria-label="主界面切换">
          <button
            type="button"
            className={`mode-btn ${activeTab === 'feedback' ? 'active' : ''}`}
            onClick={() => onSwitchTab('feedback')}
          >
            <Sparkles size={13.5} />
            反馈
          </button>
          <button
            type="button"
            className={`mode-btn ${activeTab === 'workspace' ? 'active' : ''}`}
            onClick={() => onSwitchTab('workspace')}
          >
            <LayoutGrid size={13.5} />
            功能
          </button>
        </nav>
      )}

      <div className="win-actions titlebar-nodrag">
        {user && (
          <>
            <button
              type="button"
              className="sync-pill"
              onClick={onSyncNow}
              disabled={isSyncing}
              title="与手机端和香港云端双向同步"
            >
              {isSyncing ? <RefreshCw size={13} className="spin" /> : <Cloud size={13} />}
              {isSyncing ? '同步中' : '云端同步'}
            </button>

            <button
              type="button"
              className="icon-btn"
              onClick={onToggleTheme}
              title={themeMode === 'dark' ? '切换浅色纸面' : '切换深色墨石'}
              aria-label="切换明暗主题"
            >
              {themeMode === 'dark' ? <Sun size={15} /> : <Moon size={15} />}
            </button>
          </>
        )}

        <span className="tnum" style={{ fontSize: 11, opacity: 0.45, margin: '0 6px' }}>
          v{appVersion}
        </span>

        <button
          type="button"
          className="icon-btn"
          onClick={() => window.desktopAPI?.minimize()}
          aria-label="最小化"
        >
          <Minus size={15} />
        </button>
        <button
          type="button"
          className="icon-btn"
          onClick={() => window.desktopAPI?.toggleMaximize()}
          aria-label={maximized ? '还原窗口' : '最大化窗口'}
        >
          {maximized ? <Minimize2 size={13.5} /> : <Maximize2 size={13.5} />}
        </button>
        <button
          type="button"
          className="icon-btn close"
          onClick={() => window.desktopAPI?.close()}
          aria-label="关闭软件"
        >
          <X size={15} />
        </button>
      </div>
    </header>
  );
};
