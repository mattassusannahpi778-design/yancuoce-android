import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  BookOpen,
  Camera,
  FileSpreadsheet,
  MessageSquareText,
  Network,
  RotateCw,
  Settings,
} from 'lucide-react';
import type {
  AnnualReport,
  CollectMistakeResponse,
  ExamPaper,
  ExamQuestion,
  MainTab,
  MistakeItem,
  PersistedDesktopState,
  ReviewLogItem,
  StudyDailyStat,
  TaxonomyNode,
  ThemeMode,
  UpdaterStatus,
  UserProfile,
  WorkspaceSection,
} from './types';
import {
  adminPublishAnnualReports,
  changeCredentials,
  classifyAndCollectMistake,
  DEFAULT_CLOUD_URL,
  deleteExamPaper,
  deleteMistake,
  diagnoseMistake,
  fetchAnnualReports,
  fetchExams,
  fetchMe,
  generateVariant,
  importExamMarkdown,
  loginAccount,
  mergeTaxonomyNodes,
  ocrExtractQuestion,
  pullSync,
  pushSync,
  registerAccount,
  submitMistakeReview,
  updateProfile,
  updateTaxonomyNode,
} from './lib/api';
import { computeDioramaStats, formatLocalDateIso, mergeStudyDailyStats } from './lib/stats';
import { TitleBar } from './components/TitleBar';
import { LoginView } from './components/LoginView';
import { DioramaFeedbackView } from './components/DioramaFeedbackView';
import { ExamWorkspaceView } from './components/ExamWorkspaceView';
import { FormulaMemoView } from './components/FormulaMemoView';
import { CaptureMistakeView } from './components/CaptureMistakeView';
import { TaxonomyAtlasView } from './components/TaxonomyAtlasView';
import { ReviewStudioView } from './components/ReviewStudioView';
import { AiChatWorkspaceView } from './components/AiChatWorkspaceView';
import { SettingsView } from './components/SettingsView';

const INITIAL_STORE: PersistedDesktopState = {
  cloudBaseUrl: DEFAULT_CLOUD_URL,
  authToken: '',
  user: null,
  themeMode: 'light',
  pipeEasterEggUnlocked: false,
  lastSyncIso: null,
  exams: [],
  mistakes: [],
  taxonomyNodes: [],
  studyDailyStats: [],
  reviewLogs: [],
  annualReports: [],
};

export const App: React.FC = () => {
  const [hydrated, setHydrated] = useState(false);
  const [store, setStore] = useState<PersistedDesktopState>(INITIAL_STORE);
  const [appVersion, setAppVersion] = useState('1.0.18');

  const [activeTab, setActiveTab] = useState<MainTab>('feedback');
  const [workspaceSection, setWorkspaceSection] = useState<WorkspaceSection>('exams');
  const [atlasFocusNodeId, setAtlasFocusNodeId] = useState<string | null>(null);
  const [reviewFocusMistakeId, setReviewFocusMistakeId] = useState<string | null>(null);

  const [liveSessionSeconds, setLiveSessionSeconds] = useState(0);
  const unflushedSecRef = useRef(0);
  const sessionCountedRef = useRef(false);

  const [isSyncing, setIsSyncing] = useState(false);
  const [isCollecting, setIsCollecting] = useState(false);
  const [isOcrBusy, setIsOcrBusy] = useState(false);
  const [latestOutcome, setLatestOutcome] = useState<CollectMistakeResponse | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [updaterStatus, setUpdaterStatus] = useState<UpdaterStatus>({ state: 'idle' });

  const storeRef = useRef(store);
  storeRef.current = store;

  const showToast = useCallback((msg: string) => {
    setToast(msg);
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 4200);
    return () => clearTimeout(t);
  }, [toast]);

  // Apply Modern Web Guidance root color-scheme + data-theme
  useEffect(() => {
    document.documentElement.setAttribute('data-theme', store.themeMode);
  }, [store.themeMode]);

  // Hydrate persisted desktop state on startup
  useEffect(() => {
    (async () => {
      try {
        const info = await window.desktopAPI?.getAppInfo();
        if (info?.version) setAppVersion(info.version);
      } catch {}
      try {
        const saved = await window.desktopAPI?.readStore();
        if (saved && typeof saved === 'object') {
          setStore((prev) => ({
            ...prev,
            ...saved,
            cloudBaseUrl: saved.cloudBaseUrl || DEFAULT_CLOUD_URL,
          }));
        }
      } catch {}
      setHydrated(true);
    })();

    const offUpdater = window.desktopAPI?.onUpdaterStatus((payload) => {
      setUpdaterStatus(payload);
      if (payload.state === 'available') {
        showToast(`发现桌面端新版本 v${payload.version}，可前往设置一键更新`);
      } else if (payload.state === 'downloaded') {
        showToast(`v${payload.version} 已下载就绪，可重启安装`);
      }
    });
    return () => {
      offUpdater?.();
    };
  }, [showToast]);

  // Persist local store to disk cleanly (debounced 500ms)
  useEffect(() => {
    if (!hydrated) return;
    const t = setTimeout(() => {
      window.desktopAPI?.writeStore(store).catch(() => {});
    }, 500);
    return () => clearTimeout(t);
  }, [store, hydrated]);

  // Flush accumulated real foreground online study seconds into studyDailyStats
  const flushStudySeconds = useCallback(() => {
    const delta = unflushedSecRef.current;
    if (delta <= 0) return;
    unflushedSecRef.current = 0;

    const now = new Date();
    const todayIso = formatLocalDateIso(now);
    const hourKey = String(now.getHours()).padStart(2, '0');
    const incSess = !sessionCountedRef.current;
    sessionCountedRef.current = true;

    setStore((prev) => {
      const idx = prev.studyDailyStats.findIndex((s) => s.date_iso === todayIso);
      const nextList = [...prev.studyDailyStats];
      if (idx >= 0) {
        const cur = nextList[idx];
        let hMap: Record<string, number> = {};
        try {
          hMap = JSON.parse(cur.hourly_seconds_json || '{}');
        } catch {}
        hMap[hourKey] = (Number(hMap[hourKey]) || 0) + delta;
        nextList[idx] = {
          ...cur,
          total_seconds: cur.total_seconds + delta,
          hourly_seconds_json: JSON.stringify(hMap),
          session_count: cur.session_count + (incSess ? 1 : 0),
          updated_at: now.toISOString(),
        };
      } else {
        nextList.push({
          date_iso: todayIso,
          total_seconds: delta,
          hourly_seconds_json: JSON.stringify({ [hourKey]: delta }),
          session_count: 1,
          updated_at: now.toISOString(),
        });
      }
      return { ...prev, studyDailyStats: nextList };
    });
  }, []);

  // Automatic real foreground online study duration tracker (no fake manual buttons!)
  useEffect(() => {
    if (!store.user) return;
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') {
        setLiveSessionSeconds((s) => s + 1);
        unflushedSecRef.current += 1;
        if (unflushedSecRef.current >= 15) {
          flushStudySeconds();
        }
      }
    }, 1000);
    const onVis = () => {
      if (document.visibilityState !== 'visible') flushStudySeconds();
    };
    window.addEventListener('visibilitychange', onVis);
    window.addEventListener('beforeunload', flushStudySeconds);
    return () => {
      clearInterval(timer);
      flushStudySeconds();
      window.removeEventListener('visibilitychange', onVis);
      window.removeEventListener('beforeunload', flushStudySeconds);
    };
  }, [store.user, flushStudySeconds]);

  // Full bidirectional cloud sync (Android <-> HK Server <-> Windows)
  const syncWithCloud = useCallback(
    async (silent = false) => {
      const cur = storeRef.current;
      if (!cur.authToken) return;
      flushStudySeconds();
      setIsSyncing(true);
      try {
        // 1. Push local study archive & any local updates (never overwrite cloud target_school with blank!)
        const userProf: Record<string, string> = {};
        if (cur.user?.target_school) userProf.target_school = cur.user.target_school;
        if (cur.user?.exam_target_date) userProf.exam_target_date = cur.user.exam_target_date;
        if (cur.user?.exam_category && (cur.user?.target_school || cur.user?.exam_target_date)) {
          userProf.exam_category = cur.user.exam_category;
        }
        if (cur.user?.diorama_weather_mode && cur.user.diorama_weather_mode !== 'auto') {
          userProf.diorama_weather_mode = cur.user.diorama_weather_mode;
        }
        await pushSync(cur.cloudBaseUrl, cur.authToken, {
          taxonomy_nodes: cur.taxonomyNodes,
          mistakes: cur.mistakes,
          study_daily_stats: cur.studyDailyStats,
          review_logs: cur.reviewLogs,
          user_profile: Object.keys(userProf).length > 0 ? userProf : undefined,
        });

        // 2. Pull latest cloud state + 42 past exam papers + published annual reports in parallel
        const [pulled, exams, reports, freshUser] = await Promise.all([
          pullSync(cur.cloudBaseUrl, cur.authToken),
          fetchExams(cur.cloudBaseUrl),
          fetchAnnualReports(cur.cloudBaseUrl, cur.authToken).catch(() => [] as AnnualReport[]),
          fetchMe(cur.cloudBaseUrl, cur.authToken).catch(() => cur.user),
        ]);

        setStore((prev) => ({
          ...prev,
          user: pulled.user_profile || freshUser || prev.user,
          taxonomyNodes: pulled.taxonomy_nodes || prev.taxonomyNodes,
          mistakes: pulled.mistakes || prev.mistakes,
          studyDailyStats: mergeStudyDailyStats(prev.studyDailyStats, pulled.study_daily_stats || []),
          reviewLogs: pulled.review_logs || prev.reviewLogs,
          exams: exams.length > 0 ? exams : prev.exams,
          annualReports: reports,
          lastSyncIso: pulled.server_time || new Date().toISOString(),
        }));

        if (!silent) {
          showToast(
            `多端同步完成：${exams.length} 套真题 · ${(pulled.mistakes || []).filter((m) => !m.deleted).length} 道错题已对齐`
          );
        }
      } catch (err) {
        if (!silent) {
          showToast(err instanceof Error ? err.message : '云端同步失败');
        }
      } finally {
        setIsSyncing(false);
      }
    },
    [flushStudySeconds, showToast]
  );

  // Auto-sync right after hydration + every 60s + immediately when focusing back onto Windows window
  const didBootSyncRef = useRef(false);
  const lastFocusSyncRef = useRef(0);
  useEffect(() => {
    if (!hydrated || !store.authToken) return;
    if (!didBootSyncRef.current) {
      didBootSyncRef.current = true;
      syncWithCloud(true);
    }
    const interval = setInterval(() => {
      syncWithCloud(true);
    }, 60 * 1000);
    const onFocus = () => {
      const now = Date.now();
      if (now - lastFocusSyncRef.current > 15000) {
        lastFocusSyncRef.current = now;
        syncWithCloud(true);
      }
    };
    window.addEventListener('focus', onFocus);
    return () => {
      clearInterval(interval);
      window.removeEventListener('focus', onFocus);
    };
  }, [hydrated, store.authToken, syncWithCloud]);

  // Auth handlers
  const handleLogin = async (account: string, password: string) => {
    const res = await loginAccount(store.cloudBaseUrl, account, password);
    const nextState: PersistedDesktopState = {
      ...storeRef.current,
      authToken: res.access_token,
      user: res.user,
    };
    storeRef.current = nextState;
    setStore(nextState);
    didBootSyncRef.current = true;
    showToast(`欢迎回来，${res.user.display_name}`);
    await syncWithCloud(true);
  };

  const handleRegister = async (username: string, email: string, password: string, targetExam: string) => {
    const res = await registerAccount(store.cloudBaseUrl, username, email, password, targetExam);
    const nextState: PersistedDesktopState = {
      ...storeRef.current,
      authToken: res.access_token,
      user: res.user,
    };
    storeRef.current = nextState;
    setStore(nextState);
    didBootSyncRef.current = true;
    showToast(`账号注册成功，欢迎 ${res.user.display_name}`);
    await syncWithCloud(true);
  };

  const handleLogout = () => {
    flushStudySeconds();
    didBootSyncRef.current = false;
    setStore((prev) => ({
      ...prev,
      authToken: '',
      user: null,
      mistakes: [],
      taxonomyNodes: [],
      studyDailyStats: [],
      reviewLogs: [],
      annualReports: [],
    }));
    showToast('已安全退出当前账号');
  };

  // Profile goal & weather synced to cloud immediately
  const handleSaveExamGoal = async (category: string, targetSchool: string, targetDateIso: string) => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(targetDateIso)) {
      showToast('日期格式不正确，请选择有效日期');
      return;
    }
    setStore((prev) =>
      prev.user
        ? {
            ...prev,
            user: {
              ...prev.user,
              exam_category: category,
              target_school: targetSchool,
              exam_target_date: targetDateIso,
            },
          }
        : prev
    );
    try {
      const res = await updateProfile(store.cloudBaseUrl, store.authToken, {
        exam_category: category,
        target_school: targetSchool,
        exam_target_date: targetDateIso,
      });
      setStore((prev) => ({ ...prev, user: res.user }));
      showToast('目标院校与倒计时已保存并同步云端，灯箱已点亮');
    } catch {
      showToast('目标院校已保存本地，将在下次同步上传云端');
    }
  };

  const handleSelectWeather = async (next: 'auto' | 'sunny' | 'calm' | 'storm' | 'hail' | 'snow') => {
    setStore((prev) =>
      prev.user ? { ...prev, user: { ...prev.user, diorama_weather_mode: next } } : prev
    );
    const labelMap: Record<string, string> = {
      auto: '自动（跟随学习进度）',
      sunny: '晴朗暖阳',
      calm: '静夜微雨',
      storm: '暴雨雷电',
      hail: '风暴冰雹',
      snow: '静谧飘雪',
    };
    showToast(`3D 场景天气：${labelMap[next] || next}`);
    try {
      await updateProfile(store.cloudBaseUrl, store.authToken, { diorama_weather_mode: next });
    } catch {}
  };

  // Mistake collection & AI workflows
  const upsertCollectedOutcome = (res: CollectMistakeResponse) => {
    setStore((prev) => {
      const nextNodes = [
        res.taxonomy_node,
        ...prev.taxonomyNodes.filter((n) => n.id !== res.taxonomy_node.id),
      ];
      const nextMistakes = [
        res.mistake,
        ...prev.mistakes.filter((m) => m.id !== res.mistake.id),
      ];
      return { ...prev, taxonomyNodes: nextNodes, mistakes: nextMistakes };
    });
    setLatestOutcome(res);
    showToast(res.recurrence_alert.warning_message);
  };

  const handleCollectFromExam = async (question: ExamQuestion, exam: ExamPaper, wrongNote: string) => {
    setIsCollecting(true);
    try {
      const res = await classifyAndCollectMistake(store.cloudBaseUrl, store.authToken, {
        source_type: 'exam',
        source_exam_id: exam.id,
        source_question_id: question.id,
        subject: exam.subject,
        stem_latex: question.stem_latex,
        options: question.options,
        user_wrong_note: wrongNote,
        correct_answer_latex: question.answer_latex,
        hint_chapter: question.hint_chapter,
        hint_core_topic: question.hint_core_topic,
        hint_pattern: question.hint_pattern,
      });
      upsertCollectedOutcome(res);
    } catch (err) {
      showToast(err instanceof Error ? err.message : '收藏与归类失败');
    } finally {
      setIsCollecting(false);
    }
  };

  const handleOcrExtract = async (base64: string, subjectHint: string) => {
    setIsOcrBusy(true);
    try {
      return await ocrExtractQuestion(store.cloudBaseUrl, store.authToken, base64, subjectHint);
    } finally {
      setIsOcrBusy(false);
    }
  };

  const handleCollectCaptured = async (payload: {
    subject: string;
    stem_latex: string;
    options: string[];
    image_base64: string | null;
    user_wrong_note: string;
    correct_answer_latex: string;
  }) => {
    setIsCollecting(true);
    try {
      const res = await classifyAndCollectMistake(store.cloudBaseUrl, store.authToken, {
        source_type: 'camera',
        ...payload,
      });
      upsertCollectedOutcome(res);
    } catch (err) {
      showToast(err instanceof Error ? err.message : '收藏失败');
    } finally {
      setIsCollecting(false);
    }
  };

  const handleDeleteMistake = async (mistakeId: string) => {
    const target = storeRef.current.mistakes.find((m) => m.id === mistakeId);
    const nowIso = new Date().toISOString();
    setStore((prev) => {
      const nextMistakes = prev.mistakes.map((m) =>
        m.id === mistakeId ? { ...m, deleted: true, updated_at: nowIso } : m
      );
      const nextNodes = prev.taxonomyNodes.map((n) => {
        if (!target || n.id !== target.taxonomy_node_id) return n;
        const left = nextMistakes.filter((m) => !m.deleted && m.taxonomy_node_id === n.id).length;
        return { ...n, mistake_count: left, deleted: left === 0 ? true : n.deleted, updated_at: nowIso };
      });
      return { ...prev, mistakes: nextMistakes, taxonomyNodes: nextNodes };
    });
    try {
      await deleteMistake(storeRef.current.cloudBaseUrl, storeRef.current.authToken, mistakeId);
      showToast('已删除该错题并同步至云端');
    } catch {
      showToast('已在本地删除该错题，将在下次同步对齐云端');
    }
  };

  const handleSubmitReview = async (mistakeId: string, rating: 1 | 2 | 3 | 4) => {
    try {
      const res = await submitMistakeReview(store.cloudBaseUrl, store.authToken, mistakeId, rating, 60);
      const newLog: ReviewLogItem = {
        id: `rev-${Date.now()}`,
        mistake_id: mistakeId,
        rating,
        time_spent_sec: 60,
        reviewed_at: new Date().toISOString(),
      };
      setStore((prev) => ({
        ...prev,
        mistakes: prev.mistakes.map((m) => (m.id === mistakeId ? res.mistake : m)),
        reviewLogs: [newLog, ...prev.reviewLogs],
      }));
      showToast(`FSRS 复习已记录并同步云端，下次复习间隔约 ${res.interval_days.toFixed(1)} 天`);
    } catch (err) {
      showToast(err instanceof Error ? err.message : '提交复习失败');
    }
  };

  const handleUpdateTaxonomy = async (
    nodeId: string,
    payload: { chapter?: string; core_topic?: string; specific_pattern?: string; trap_summary?: string }
  ) => {
    const res = await updateTaxonomyNode(store.cloudBaseUrl, store.authToken, nodeId, payload);
    setStore((prev) => ({
      ...prev,
      taxonomyNodes: prev.taxonomyNodes.map((n) => (n.id === nodeId ? res.node : n)),
      mistakes: prev.mistakes.map((m) =>
        m.taxonomy_node_id === nodeId
          ? {
              ...m,
              chapter: res.node.chapter,
              core_topic: res.node.core_topic,
              specific_pattern: res.node.specific_pattern,
            }
          : m
      ),
    }));
    showToast('考点名称已更新并同步云端');
  };

  const handleMergeTaxonomy = async (sourceId: string, targetId: string) => {
    const res = await mergeTaxonomyNodes(store.cloudBaseUrl, store.authToken, sourceId, targetId);
    showToast(`已合并 ${res.moved_count} 道错题至「${res.merged_into.specific_pattern}」`);
    await syncWithCloud(true);
  };

  const handleImportMarkdown = async (title: string, subject: string, year: number, markdown: string) => {
    const res = await importExamMarkdown(store.cloudBaseUrl, store.authToken, { title, subject, year, markdown });
    showToast(`已导入「${res.title}」（共 ${res.question_count} 题）`);
    const exams = await fetchExams(store.cloudBaseUrl);
    setStore((prev) => ({ ...prev, exams }));
  };

  const handleDeleteExam = async (examId: string) => {
    await deleteExamPaper(store.cloudBaseUrl, store.authToken, examId);
    setStore((prev) => ({ ...prev, exams: prev.exams.filter((e) => e.id !== examId) }));
    showToast('真题卷已删除并同步云端');
  };

  const handleChangeCredentials = async (
    oldPwd: string,
    newPwd: string,
    newUsername: string,
    displayName: string
  ) => {
    const res = await changeCredentials(
      store.cloudBaseUrl,
      store.authToken,
      oldPwd,
      newPwd,
      newUsername,
      displayName
    );
    setStore((prev) => ({
      ...prev,
      authToken: res.access_token || prev.authToken,
      user: prev.user
        ? { ...prev.user, username: res.username, display_name: res.display_name }
        : prev.user,
    }));
    showToast('账号资料与密码已更新');
  };

  const handlePublishAnnualReports = async (year: number, targetUsername?: string, month?: number) => {
    await syncWithCloud(true);
    const res = await adminPublishAnnualReports(store.cloudBaseUrl, store.authToken, year, targetUsername, month);
    showToast(res.message);
    const reports = await fetchAnnualReports(store.cloudBaseUrl, store.authToken).catch(() => []);
    setStore((prev) => ({ ...prev, annualReports: reports }));
  };

  const handleCheckDesktopUpdate = async () => {
    setUpdaterStatus({ state: 'checking' });
    const res = await window.desktopAPI?.checkUpdate();
    if (res) {
      setUpdaterStatus(res);
      if (res.message) showToast(res.message);
    }
  };

  const dioramaStats = useMemo(
    () =>
      computeDioramaStats(
        store.user,
        store.mistakes,
        store.taxonomyNodes,
        store.reviewLogs,
        store.studyDailyStats,
        store.pipeEasterEggUnlocked
      ),
    [
      store.user,
      store.mistakes,
      store.taxonomyNodes,
      store.reviewLogs,
      store.studyDailyStats,
      store.pipeEasterEggUnlocked,
    ]
  );

  if (!hydrated) {
    return (
      <div style={{ width: '100%', height: '100%', background: '#04050A', display: 'grid', placeItems: 'center', color: '#A7B0C0' }}>
        正在载入研错策桌面端…
      </div>
    );
  }

  return (
    <div style={{ width: '100%', height: '100%', display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
      <TitleBar
        activeTab={activeTab}
        onSwitchTab={setActiveTab}
        themeMode={store.themeMode}
        onToggleTheme={() =>
          setStore((prev) => ({ ...prev, themeMode: prev.themeMode === 'dark' ? 'light' : 'dark' }))
        }
        user={store.user}
        isSyncing={isSyncing}
        onSyncNow={() => syncWithCloud(false)}
        appVersion={appVersion}
      />

      {!store.user ? (
        <LoginView
          cloudBaseUrl={store.cloudBaseUrl}
          onChangeCloudUrl={(url) => setStore((prev) => ({ ...prev, cloudBaseUrl: url }))}
          onLogin={handleLogin}
          onRegister={handleRegister}
        />
      ) : (
        <div style={{ flex: 1, minHeight: 0, minWidth: 0, overflow: 'hidden', position: 'relative', display: 'flex' }}>
          {/* Keep 3D Diorama mounted (hidden & paused when on Workspace) for zero-lag instant tab switch */}
          <div
            style={{
              position: 'absolute',
              inset: 0,
              display: activeTab === 'feedback' ? 'flex' : 'none',
            }}
          >
            <DioramaFeedbackView
              isActive={activeTab === 'feedback'}
              stats={dioramaStats}
              liveSessionSeconds={liveSessionSeconds}
              studyDailyStats={store.studyDailyStats}
              mistakes={store.mistakes}
              annualReports={store.annualReports}
              onSaveExamGoal={handleSaveExamGoal}
              onSelectWeather={handleSelectWeather}
              onUnlockPipeEgg={() =>
                setStore((prev) => ({ ...prev, pipeEasterEggUnlocked: true }))
              }
              onJumpToWorkspace={(section = 'exams') => {
                setWorkspaceSection(section);
                setActiveTab('workspace');
              }}
              onSelectMistakeForReview={(mid) => {
                setReviewFocusMistakeId(mid);
                setWorkspaceSection('review');
                setActiveTab('workspace');
              }}
            />
          </div>

          {/* Wide-Screen Desktop Workspace */}
          {activeTab === 'workspace' && (() => {
            const railItems: Array<{ id: WorkspaceSection; label: string; icon: React.ReactNode; badge?: number }> = [
              { id: 'exams', label: '真题', icon: <BookOpen size={19} strokeWidth={2.05} /> },
              { id: 'formulas', label: '公式', icon: <FileSpreadsheet size={19} strokeWidth={2.05} /> },
              { id: 'capture', label: '录题', icon: <Camera size={19} strokeWidth={2.05} /> },
              { id: 'atlas', label: '图谱', icon: <Network size={19} strokeWidth={2.05} /> },
              { id: 'review', label: '复习', icon: <RotateCw size={19} strokeWidth={2.05} />, badge: dioramaStats.dueCount },
              { id: 'chat', label: '问答', icon: <MessageSquareText size={19} strokeWidth={2.05} /> },
              { id: 'settings', label: '设置', icon: <Settings size={19} strokeWidth={2.05} /> },
            ];
            const activeRailIndex = Math.max(0, railItems.findIndex((x) => x.id === workspaceSection));
            return (
            <div className="workspace-shell">
              <div className="liquid-rail-stage" data-section={workspaceSection}>
                <div className="liquid-rail-aura" aria-hidden="true" />
                <nav
                  className="workspace-rail liquid-glass-rail"
                  aria-label="功能导航"
                  onMouseMove={(e) => {
                    const rect = e.currentTarget.getBoundingClientRect();
                    e.currentTarget.style.setProperty('--gx', `${e.clientX - rect.left}px`);
                    e.currentTarget.style.setProperty('--gy', `${e.clientY - rect.top}px`);
                  }}
                >
                  <div className="liquid-glass-backdrop" aria-hidden="true" />
                  <div
                    className="liquid-pill-indicator"
                    aria-hidden="true"
                    style={{ transform: `translate3d(0, ${activeRailIndex * 56}px, 0)` }}
                  />
                  {railItems.map((item) => (
                    <button
                      key={item.id}
                      type="button"
                      className={`rail-btn ${workspaceSection === item.id ? 'active' : ''}`}
                      onClick={() => setWorkspaceSection(item.id)}
                    >
                      {item.icon}
                      <span>{item.label}</span>
                      {item.badge && item.badge > 0 ? (
                        <span className="rail-dot tnum">{item.badge > 99 ? '99+' : item.badge}</span>
                      ) : null}
                    </button>
                  ))}
                </nav>
              </div>

              <div className="workspace-main">
                {workspaceSection === 'exams' && (
                  <ExamWorkspaceView
                    cloudBaseUrl={store.cloudBaseUrl}
                    isAdmin={store.user.role === 'admin'}
                    exams={store.exams}
                    mistakes={store.mistakes}
                    isCollecting={isCollecting}
                    latestOutcome={latestOutcome}
                    onDismissOutcome={() => setLatestOutcome(null)}
                    onCollectFromExam={handleCollectFromExam}
                    onImportMarkdown={handleImportMarkdown}
                    onDeleteExam={handleDeleteExam}
                    onJumpToAtlas={(nodeId) => {
                      setAtlasFocusNodeId(nodeId || null);
                      setWorkspaceSection('atlas');
                    }}
                  />
                )}

                {workspaceSection === 'formulas' && <FormulaMemoView />}

                {workspaceSection === 'capture' && (
                  <CaptureMistakeView
                    isOcrBusy={isOcrBusy}
                    isCollecting={isCollecting}
                    latestOutcome={latestOutcome}
                    onDismissOutcome={() => setLatestOutcome(null)}
                    onOcrExtract={handleOcrExtract}
                    onCollectCaptured={handleCollectCaptured}
                    onJumpToAtlas={(nodeId) => {
                      setAtlasFocusNodeId(nodeId || null);
                      setWorkspaceSection('atlas');
                    }}
                    onToast={showToast}
                  />
                )}

                {workspaceSection === 'atlas' && (
                  <TaxonomyAtlasView
                    nodes={store.taxonomyNodes}
                    mistakes={store.mistakes}
                    initialSelectedNodeId={atlasFocusNodeId}
                    onUpdateNode={handleUpdateTaxonomy}
                    onMergeNodes={handleMergeTaxonomy}
                    onOpenMistakeInReview={(mid) => {
                      setReviewFocusMistakeId(mid);
                      setWorkspaceSection('review');
                    }}
                    onToast={showToast}
                  />
                )}

                {workspaceSection === 'review' && (
                  <ReviewStudioView
                    mistakes={store.mistakes}
                    initialMistakeId={reviewFocusMistakeId}
                    onSubmitReview={handleSubmitReview}
                    onDeleteMistake={handleDeleteMistake}
                    onDiagnose={(m) =>
                      diagnoseMistake(store.cloudBaseUrl, store.authToken, {
                        mistake_id: m.id,
                        subject: m.subject,
                        stem_latex: m.stem_latex,
                        specific_pattern: m.specific_pattern,
                        user_wrong_note: m.user_wrong_note,
                      })
                    }
                    onGenerateVariant={(m) =>
                      generateVariant(store.cloudBaseUrl, store.authToken, {
                        subject: m.subject,
                        stem_latex: m.stem_latex,
                        chapter: m.chapter,
                        core_topic: m.core_topic,
                        specific_pattern: m.specific_pattern,
                      })
                    }
                  />
                )}

                {workspaceSection === 'chat' && (
                  <AiChatWorkspaceView
                    cloudBaseUrl={store.cloudBaseUrl}
                    authToken={store.authToken}
                    user={store.user}
                    onToast={showToast}
                  />
                )}

                {workspaceSection === 'settings' && (
                  <SettingsView
                    cloudBaseUrl={store.cloudBaseUrl}
                    authToken={store.authToken}
                    user={store.user}
                    appVersion={appVersion}
                    lastSyncIso={store.lastSyncIso}
                    isSyncing={isSyncing}
                    updaterStatus={updaterStatus}
                    onSyncNow={() => syncWithCloud(false)}
                    onChangeCredentials={handleChangeCredentials}
                    onLogout={handleLogout}
                    onPublishAnnualReports={handlePublishAnnualReports}
                    onCheckDesktopUpdate={handleCheckDesktopUpdate}
                    onToast={showToast}
                  />
                )}
              </div>
            </div>
            );
          })()}
        </div>
      )}

      {toast && (
        <div className="toast-banner" role="status" aria-live="polite">
          <span>{toast}</span>
        </div>
      )}
    </div>
  );
};

export default App;
