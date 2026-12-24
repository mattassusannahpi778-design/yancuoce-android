import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Award,
  Calendar,
  Car,
  ChevronLeft,
  ChevronRight,
  CloudRain,
  Compass,
  Eye,
  EyeOff,
  Flame,
  Fuel,
  Minus,
  Plus,
  RotateCcw,
  Sparkles,
  Store,
  Volume2,
  VolumeX,
  X,
  Zap,
} from 'lucide-react';
import type {
  AnnualReport,
  DioramaStats,
  MistakeItem,
  StudyDailyStat,
} from '../types';
import { formatDurationLabel } from '../lib/stats';
import { ModalDialog } from './ModalDialog';

interface DioramaFeedbackViewProps {
  isActive: boolean;
  stats: DioramaStats;
  liveSessionSeconds: number;
  studyDailyStats: StudyDailyStat[];
  mistakes: MistakeItem[];
  annualReports: AnnualReport[];
  onSaveExamGoal: (category: string, targetSchool: string, targetDateIso: string) => Promise<void>;
  onSelectWeather: (mode: 'auto' | 'sunny' | 'calm' | 'storm' | 'hail' | 'snow') => Promise<void>;
  onUnlockPipeEgg: () => void;
  onJumpToWorkspace: (section?: 'exams' | 'capture' | 'atlas' | 'review' | 'chat' | 'settings') => void;
  onSelectMistakeForReview: (mistakeId: string) => void;
}

export const DioramaFeedbackView: React.FC<DioramaFeedbackViewProps> = ({
  isActive,
  stats,
  liveSessionSeconds,
  studyDailyStats,
  mistakes,
  annualReports,
  onSaveExamGoal,
  onSelectWeather,
  onUnlockPipeEgg,
  onJumpToWorkspace,
  onSelectMistakeForReview,
}) => {
  const iframeRef = useRef<HTMLIFrameElement>(null);
  const [dioramaReady, setDioramaReady] = useState(false);
  const [showPins, setShowPins] = useState(true);
  const [audioEnabled, setAudioEnabled] = useState(true);
  const [showWeatherMenu, setShowWeatherMenu] = useState(false);
  const [activeHotspot, setActiveHotspot] = useState<string | null>(null);
  const [selectedReport, setSelectedReport] = useState<AnnualReport | null>(null);

  // Goal editing local state
  const [goalCategory, setGoalCategory] = useState(stats.examCategory);
  const [goalSchool, setGoalSchool] = useState(stats.targetSchool);
  const [goalDate, setGoalDate] = useState(stats.examTargetDate);
  const [savingGoal, setSavingGoal] = useState(false);

  // Study archive month selector
  const nowDate = new Date();
  const [archiveYear, setArchiveYear] = useState(nowDate.getFullYear());
  const [archiveMonth, setArchiveMonth] = useState(nowDate.getMonth() + 1);

  useEffect(() => {
    setGoalCategory(stats.examCategory);
    setGoalSchool(stats.targetSchool);
    setGoalDate(stats.examTargetDate);
  }, [stats.examCategory, stats.targetSchool, stats.examTargetDate]);

  // Listen to 3D diorama iframe events
  useEffect(() => {
    const onMessage = (evt: MessageEvent) => {
      const msg = evt.data;
      if (!msg || typeof msg !== 'object') return;
      if (msg.type === 'diorama:ready') {
        setDioramaReady(true);
      } else if (msg.type === 'diorama:hotspot' && typeof msg.id === 'string') {
        if (msg.id === 'pipes') {
          onUnlockPipeEgg();
        }
        setActiveHotspot(msg.id);
      }
    };
    window.addEventListener('message', onMessage);
    return () => window.removeEventListener('message', onMessage);
  }, [onUnlockPipeEgg]);

  const sendDiorama = (msg: Record<string, unknown>) => {
    iframeRef.current?.contentWindow?.postMessage(msg, '*');
  };

  // Push telemetry state to 3D scene
  useEffect(() => {
    if (!dioramaReady) return;
    sendDiorama({
      type: 'diorama:state',
      payload: {
        examCategory: stats.examCategory,
        examShortTag: stats.examShortTag,
        targetSchool: stats.targetSchool,
        daysRemaining: stats.daysRemaining,
        streakDays: stats.streakDays,
        dueCount: stats.dueCount,
        recurringCount: stats.recurringCount,
        todayOnlineSeconds: stats.todayOnlineSeconds,
        todayMinutes: stats.todayMinutes,
        todayReviews: stats.todayReviews,
        totalMistakes: stats.totalMistakes,
        weatherMode: stats.weatherMode,
        showPins,
      },
    });
  }, [
    dioramaReady,
    stats.examCategory,
    stats.examShortTag,
    stats.targetSchool,
    stats.daysRemaining,
    stats.streakDays,
    stats.dueCount,
    stats.recurringCount,
    stats.todayOnlineSeconds,
    stats.todayMinutes,
    stats.todayReviews,
    stats.totalMistakes,
    stats.weatherMode,
    showPins,
  ]);

  // Pause WebGL2 when switched to Workspace so GPU stays completely idle
  useEffect(() => {
    if (!dioramaReady) return;
    sendDiorama({ type: 'diorama:paused', paused: !isActive });
  }, [dioramaReady, isActive]);

  // Esc closes slide-over drawer
  useEffect(() => {
    if (!activeHotspot) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !selectedReport) setActiveHotspot(null);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [activeHotspot, selectedReport]);

  // Compute monthly & 24h charts for Study Archive drawer
  const archiveAnalytics = useMemo(() => {
    const ymPrefix = `${archiveYear}-${String(archiveMonth).padStart(2, '0')}-`;
    const yearPrefix = `${archiveYear}-`;
    const daysInMonth = new Date(archiveYear, archiveMonth, 0).getDate();
    const dailyMinutes = new Array<number>(daysInMonth).fill(0);
    const hourlyMinutes = new Array<number>(24).fill(0);
    let monthTotalSec = 0;
    let monthActiveDays = 0;
    let yearTotalSec = 0;

    for (const row of studyDailyStats) {
      if (row.date_iso.startsWith(yearPrefix)) {
        yearTotalSec += row.total_seconds;
      }
      if (row.date_iso.startsWith(ymPrefix)) {
        const day = Number(row.date_iso.slice(8, 10));
        if (day >= 1 && day <= daysInMonth) {
          dailyMinutes[day - 1] = Math.round(row.total_seconds / 60);
        }
        monthTotalSec += row.total_seconds;
        if (row.total_seconds >= 60) monthActiveDays += 1;
        try {
          const hObj = JSON.parse(row.hourly_seconds_json || '{}') as Record<string, number>;
          for (let h = 0; h < 24; h++) {
            const key = String(h).padStart(2, '0');
            hourlyMinutes[h] += Math.round((Number(hObj[key]) || 0) / 60);
          }
        } catch {}
      }
    }

    const maxDaily = Math.max(10, ...dailyMinutes);
    const maxHourly = Math.max(5, ...hourlyMinutes);
    return {
      daysInMonth,
      dailyMinutes,
      hourlyMinutes,
      monthTotalSec,
      monthActiveDays,
      yearTotalSec,
      maxDaily,
      maxHourly,
    };
  }, [studyDailyStats, archiveYear, archiveMonth]);

  // Live preview of edited goal date
  const goalPreview = useMemo(() => {
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(goalDate.trim());
    if (!m) return null;
    const dt = new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]));
    const today = new Date();
    const t0 = new Date(today.getFullYear(), today.getMonth(), today.getDate());
    const diff = Math.round((dt.getTime() - t0.getTime()) / 86400000);
    const cohort = goalCategory === '考研' && Number(m[2]) >= 7 ? Number(m[1]) + 1 : Number(m[1]);
    const tag =
      goalCategory === '考研'
        ? `${String(cohort % 100).padStart(2, '0')}考研`
        : goalCategory === '高考'
          ? `${String(cohort % 100).padStart(2, '0')}高考`
          : goalSchool.trim().slice(0, 4) || '目标冲刺';
    return { diff, tag };
  }, [goalCategory, goalDate, goalSchool]);

  const dueMistakes = useMemo(() => {
    const nowMs = Date.now();
    return mistakes.filter(
      (m) => !m.deleted && (!m.next_review_at || new Date(m.next_review_at).getTime() <= nowMs)
    );
  }, [mistakes]);

  const weatherLabel =
    stats.weatherMode === 'sunny'
      ? '晴天'
      : stats.weatherMode === 'calm'
        ? '微雨'
        : stats.weatherMode === 'storm'
          ? '暴雨'
          : stats.weatherMode === 'hail'
            ? '冰雹'
            : stats.weatherMode === 'snow'
              ? '飘雪'
              : '自动';

  const shiftMonth = (delta: number) => {
    const d = new Date(archiveYear, archiveMonth - 1 + delta, 1);
    setArchiveYear(d.getFullYear());
    setArchiveMonth(d.getMonth() + 1);
  };

  const handleSaveGoal = async () => {
    setSavingGoal(true);
    try {
      await onSaveExamGoal(goalCategory, goalSchool.trim(), goalDate.trim());
    } finally {
      setSavingGoal(false);
    }
  };

  const unlockedCount = stats.achievements.filter((a) => a.unlocked).length;

  return (
    <div
      style={{
        position: 'relative',
        flex: 1,
        width: '100%',
        height: '100%',
        background: '#04050A',
        overflow: 'hidden',
      }}
    >
      {/* Full-bleed WebGL2 3D Rainy Highway Gas Station */}
      <iframe
        ref={iframeRef}
        src="./diorama/index.html"
        title="暴雨夜荒野加油站 3D 交互场景"
        style={{
          position: 'absolute',
          inset: 0,
          width: '100%',
          height: '100%',
          border: 'none',
          background: '#04050A',
        }}
      />

      {/* Top-Left Goal & Countdown Pill */}
      <button
        type="button"
        onClick={() => setActiveHotspot('sign')}
        style={{
          position: 'absolute',
          top: 18,
          left: 20,
          zIndex: 10,
          background: 'rgba(12, 17, 27, 0.72)',
          backdropFilter: 'blur(12px)',
          border: '1px solid rgba(244, 239, 230, 0.16)',
          borderRadius: 14,
          padding: '10px 16px',
          color: '#F3EFE8',
          cursor: 'pointer',
          textAlign: 'left',
          display: 'flex',
          alignItems: 'center',
          gap: 14,
          boxShadow: '0 10px 30px rgba(0, 0, 0, 0.38)',
        }}
      >
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <span
              style={{
                background: 'rgba(192, 44, 32, 0.9)',
                color: '#FFF',
                fontSize: 11.5,
                fontWeight: 700,
                padding: '2px 8px',
                borderRadius: 6,
              }}
            >
              {stats.examShortTag}
            </span>
            <span className="tnum" style={{ fontSize: 20, fontWeight: 800, color: '#FFCF6E' }}>
              D-{Math.max(0, stats.daysRemaining)}
            </span>
          </div>
          <div style={{ fontSize: 12, color: '#A7B0C0', marginTop: 3 }}>
            {stats.targetSchool || '点击设置你的目标院校'} ·{' '}
            <span className="tnum">{stats.examTargetDate}</span>
          </div>
        </div>
      </button>

      {/* Top-Right Scene Atmosphere & Camera Toolbar */}
      <div
        style={{
          position: 'absolute',
          top: 18,
          right: 20,
          zIndex: 10,
          display: 'flex',
          alignItems: 'center',
          gap: 8,
        }}
      >
        {[
          {
            icon: audioEnabled ? <Volume2 size={15} /> : <VolumeX size={15} />,
            title: audioEnabled ? '关闭环境雨声/雷声/车声' : '开启环境雨声/雷声/车声',
            onClick: () => {
              const next = !audioEnabled;
              setAudioEnabled(next);
              sendDiorama({ type: 'diorama:audio', enabled: next });
            },
          },
          {
            icon: <Zap size={15} />,
            title: '触发一道闪电',
            onClick: () => sendDiorama({ type: 'diorama:lightning' }),
          },
          {
            icon: <CloudRain size={15} />,
            title: `选择天气（当前：${weatherLabel}）`,
            onClick: () => setShowWeatherMenu((v) => !v),
          },
          {
            icon: showPins ? <Eye size={15} /> : <EyeOff size={15} />,
            title: showPins ? '隐藏场景标注' : '显示场景标注',
            onClick: () => setShowPins((v) => !v),
          },
          {
            icon: <Plus size={15} />,
            title: '拉近镜头',
            onClick: () => sendDiorama({ type: 'diorama:zoom', factor: 0.82 }),
          },
          {
            icon: <Minus size={15} />,
            title: '拉远镜头',
            onClick: () => sendDiorama({ type: 'diorama:zoom', factor: 1.22 }),
          },
          {
            icon: <RotateCcw size={15} />,
            title: '重置全景视角',
            onClick: () => sendDiorama({ type: 'diorama:reset' }),
          },
        ].map((btn, i) => (
          <button
            key={i}
            type="button"
            title={btn.title}
            aria-label={btn.title}
            onClick={btn.onClick}
            style={{
              width: 36,
              height: 36,
              borderRadius: 999,
              border: '1px solid rgba(244, 239, 230, 0.16)',
              background: 'rgba(12, 17, 27, 0.72)',
              backdropFilter: 'blur(10px)',
              color: '#F3EFE8',
              display: 'grid',
              placeItems: 'center',
              cursor: 'pointer',
            }}
          >
            {btn.icon}
          </button>
        ))}
      </div>

      {/* 6-Weather Floating Selector Popover */}
      {showWeatherMenu && (
        <div
          style={{
            position: 'absolute',
            top: 62,
            right: 20,
            zIndex: 25,
            background: 'rgba(13, 18, 29, 0.90)',
            backdropFilter: 'blur(14px)',
            border: '1px solid rgba(244, 239, 230, 0.16)',
            borderRadius: 14,
            padding: 8,
            display: 'grid',
            gridTemplateColumns: 'repeat(3, 1fr)',
            gap: 6,
            boxShadow: '0 14px 36px rgba(0, 0, 0, 0.45)',
          }}
        >
          {(
            [
              ['auto', '自动'],
              ['sunny', '晴天'],
              ['calm', '微雨'],
              ['storm', '暴雨'],
              ['hail', '冰雹'],
              ['snow', '飘雪'],
            ] as const
          ).map(([mode, lbl]) => {
            const active = stats.weatherMode === mode;
            return (
              <button
                key={mode}
                type="button"
                onClick={() => {
                  onSelectWeather(mode);
                  setShowWeatherMenu(false);
                }}
                style={{
                  padding: '6px 12px',
                  borderRadius: 9,
                  border: active
                    ? '1px solid rgba(255, 207, 110, 0.85)'
                    : '1px solid rgba(244, 239, 230, 0.12)',
                  background: active ? 'rgba(255, 207, 110, 0.18)' : 'rgba(255, 255, 255, 0.04)',
                  color: active ? '#FFCF6E' : '#F3EFE8',
                  fontSize: 12.5,
                  fontWeight: active ? 700 : 500,
                  cursor: 'pointer',
                  whiteSpace: 'nowrap',
                }}
              >
                {lbl}
              </button>
            );
          })}
        </div>
      )}

      {/* Bottom Floating Telemetry Dock */}
      <div
        style={{
          position: 'absolute',
          bottom: 22,
          left: '50%',
          transform: 'translateX(-50%)',
          zIndex: 10,
          display: 'flex',
          alignItems: 'center',
          gap: 8,
          padding: '7px 10px',
          borderRadius: 999,
          background: 'rgba(12, 17, 27, 0.78)',
          backdropFilter: 'blur(14px)',
          border: '1px solid rgba(244, 239, 230, 0.16)',
          boxShadow: '0 14px 40px rgba(0, 0, 0, 0.45)',
          color: '#F3EFE8',
        }}
      >
        <button
          type="button"
          onClick={() => setActiveHotspot('sign')}
          style={hudChipStyle}
        >
          <Flame size={14} color="#63F2B6" />
          连胜 <strong className="tnum" style={{ color: '#63F2B6' }}>{stats.streakDays} 天</strong>
        </button>

        <button
          type="button"
          onClick={() => setActiveHotspot('pump')}
          style={hudChipStyle}
        >
          <Fuel size={14} color="#FFCF6E" />
          今日在线{' '}
          <strong className="tnum" style={{ color: '#FFCF6E' }}>
            {Math.floor((stats.todayOnlineSeconds + (liveSessionSeconds % 15)) / 60)} 分
          </strong>
        </button>

        <button
          type="button"
          onClick={() => setActiveHotspot('car')}
          style={hudChipStyle}
        >
          <Car size={14} color={stats.dueCount > 0 ? '#FF7A6B' : '#63F2B6'} />
          待复习{' '}
          <strong
            className="tnum"
            style={{ color: stats.dueCount > 0 ? '#FF7A6B' : '#63F2B6' }}
          >
            {stats.dueCount} 题
          </strong>
        </button>

        <button
          type="button"
          onClick={() => setActiveHotspot('store')}
          style={hudChipStyle}
        >
          <Store size={14} color="#9AC5FF" />
          错题库 <strong className="tnum">{stats.totalMistakes} 题</strong>
        </button>
      </div>

      {/* Right Slide-Over Obsidian Drawer for Active 3D Hotspot */}
      {activeHotspot && (
        <aside
          style={{
            position: 'absolute',
            top: 16,
            right: 16,
            bottom: 16,
            width: 460,
            maxWidth: 'calc(100vw - 32px)',
            zIndex: 25,
            background: 'rgba(13, 18, 29, 0.94)',
            backdropFilter: 'blur(20px)',
            border: '1px solid rgba(244, 239, 230, 0.16)',
            borderRadius: 18,
            color: '#F3EFE8',
            display: 'flex',
            flexDirection: 'column',
            boxShadow: '0 24px 64px rgba(0, 0, 0, 0.56)',
            overflow: 'hidden',
          }}
        >
          <div
            style={{
              padding: '16px 20px',
              borderBottom: '1px solid rgba(244, 239, 230, 0.12)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexShrink: 0,
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              {activeHotspot === 'sign' && <Award size={18} color="#FFCF6E" />}
              {activeHotspot === 'pump' && <Fuel size={18} color="#FFCF6E" />}
              {activeHotspot === 'store' && <Store size={18} color="#9AC5FF" />}
              {activeHotspot === 'car' && <Car size={18} color="#63F2B6" />}
              {activeHotspot === 'pipes' && <Compass size={18} color="#FF7A6B" />}
              <h2 className="font-serif" style={{ margin: 0, fontSize: 17 }}>
                {activeHotspot === 'sign' && '目标院校 · 倒计时与成就墙'}
                {activeHotspot === 'pump' && '真实学习时长档案与年度报告'}
                {activeHotspot === 'store' && '补给站 · 错题复盘总览'}
                {activeHotspot === 'car' && '即刻发车 · 今日到期复习'}
                {activeHotspot === 'pipes' && '隐藏彩蛋 · 地下管网阀门'}
              </h2>
            </div>
            <button
              type="button"
              className="icon-btn"
              style={{ color: '#F3EFE8' }}
              onClick={() => setActiveHotspot(null)}
              aria-label="关闭面板"
            >
              <X size={17} />
            </button>
          </div>

          <div className="scroller" style={{ flex: 1, padding: 20, display: 'flex', flexDirection: 'column', gap: 18 }}>
            {/* 1. SIGN HOTSPOT: Goal + 3-Tier Achievement Wall */}
            {activeHotspot === 'sign' && (
              <>
                <section style={nightCardStyle}>
                  <div style={{ fontSize: 12.5, color: '#A7B0C0', marginBottom: 12 }}>
                    填写你的目标院校与大考日期，3D 红灯箱、四面 LED 屏与手机端实时同步。
                  </div>

                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8, marginBottom: 14 }}>
                    {['考研', '高考', '自定义'].map((cat) => (
                      <button
                        key={cat}
                        type="button"
                        onClick={() => setGoalCategory(cat)}
                        style={{
                          padding: '8px 0',
                          borderRadius: 9,
                          border:
                            goalCategory === cat
                              ? '1px solid #C02C20'
                              : '1px solid rgba(244,239,230,0.14)',
                          background:
                            goalCategory === cat ? '#C02C20' : 'rgba(255,255,255,0.04)',
                          color: '#F3EFE8',
                          fontWeight: 600,
                          fontSize: 13,
                          cursor: 'pointer',
                        }}
                      >
                        {cat}
                      </button>
                    ))}
                  </div>

                  <div style={{ marginBottom: 12 }}>
                    <label style={nightLabelStyle}>目标院校（留空不显示预设校名）</label>
                    <input
                      value={goalSchool}
                      onChange={(e) => setGoalSchool(e.target.value)}
                      placeholder="输入你的目标院校"
                      style={nightInputStyle}
                    />
                  </div>

                  <div style={{ marginBottom: 12 }}>
                    <label style={nightLabelStyle}>考试日期</label>
                    <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                      <input
                        type="date"
                        value={goalDate}
                        onChange={(e) => setGoalDate(e.target.value)}
                        style={{ ...nightInputStyle, colorScheme: 'dark' }}
                      />
                    </div>
                  </div>

                  {goalPreview && (
                    <div style={{ fontSize: 12.5, color: '#63F2B6', marginBottom: 14 }}>
                      灯箱将显示 <strong>{goalPreview.tag}</strong> · 距离考试{' '}
                      <strong className="tnum">{Math.max(0, goalPreview.diff)} 天</strong>（D-
                      {Math.max(0, goalPreview.diff)}）
                    </div>
                  )}

                  <button
                    type="button"
                    disabled={savingGoal}
                    onClick={handleSaveGoal}
                    style={{
                      width: '100%',
                      padding: '10px 14px',
                      borderRadius: 10,
                      border: 'none',
                      background: '#FFCF6E',
                      color: '#11151E',
                      fontWeight: 700,
                      fontSize: 13.5,
                      cursor: 'pointer',
                    }}
                  >
                    {savingGoal ? '正在同步到云端与灯箱…' : '保存并点亮灯箱倒计时'}
                  </button>
                </section>

                {/* 3-Tier Achievement Wall */}
                <section>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                    <span style={{ fontWeight: 700, fontSize: 14.5 }}>
                      成就墙（已解锁 {unlockedCount}/{stats.achievements.length}）
                    </span>
                  </div>
                  {(['短线', '中线', '长线', '彩蛋'] as const).map((tier) => {
                    const tierItems = stats.achievements.filter((a) => a.tier === tier);
                    const tierCaption =
                      tier === '短线'
                        ? '短线 · 破冰启程'
                        : tier === '中线'
                          ? '中线 · 稳步深耕'
                          : tier === '长线'
                            ? '长线 · 终局远征'
                            : '隐藏彩蛋';
                    return (
                      <div key={tier} style={{ marginBottom: 14 }}>
                        <div style={{ fontSize: 12, color: '#A7B0C0', marginBottom: 8, fontWeight: 600 }}>
                          {tierCaption}
                        </div>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                          {tierItems.map((item) => (
                            <div
                              key={item.id}
                              style={{
                                ...nightCardStyle,
                                padding: '11px 13px',
                                borderColor: item.unlocked
                                  ? 'rgba(255, 207, 110, 0.45)'
                                  : 'rgba(244, 239, 230, 0.1)',
                              }}
                            >
                              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                                <span style={{ fontWeight: 700, fontSize: 13.5, color: item.unlocked ? '#FFCF6E' : '#F3EFE8' }}>
                                  {item.title}
                                </span>
                                <span className="tnum" style={{ fontSize: 11.5, color: item.unlocked ? '#63F2B6' : '#A7B0C0' }}>
                                  {item.progressLabel}
                                </span>
                              </div>
                              <div style={{ fontSize: 12, color: '#A7B0C0', marginTop: 3 }}>
                                {item.description}
                              </div>
                              <div
                                style={{
                                  marginTop: 8,
                                  height: 4,
                                  borderRadius: 999,
                                  background: 'rgba(255,255,255,0.08)',
                                  overflow: 'hidden',
                                }}
                              >
                                <div
                                  style={{
                                    width: `${Math.round(item.progressFraction * 100)}%`,
                                    height: '100%',
                                    background: item.unlocked ? '#63F2B6' : '#FFCF6E',
                                    borderRadius: 999,
                                  }}
                                />
                              </div>
                            </div>
                          ))}
                        </div>
                      </div>
                    );
                  })}
                </section>
              </>
            )}

            {/* 2. PUMP HOTSPOT: Multi-Year Study Archive + Curves + 24h Distribution + Annual Reports */}
            {activeHotspot === 'pump' && (
              <>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
                  <div style={nightCardStyle}>
                    <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>本次在线</div>
                    <div className="tnum" style={{ fontSize: 18, fontWeight: 700, color: '#FFCF6E', marginTop: 4 }}>
                      {formatDurationLabel(liveSessionSeconds)}
                    </div>
                  </div>
                  <div style={nightCardStyle}>
                    <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>今日累计</div>
                    <div className="tnum" style={{ fontSize: 18, fontWeight: 700, color: '#63F2B6', marginTop: 4 }}>
                      {formatDurationLabel(stats.todayOnlineSeconds)}
                    </div>
                  </div>
                  <div style={nightCardStyle}>
                    <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>{archiveYear} 全年累计</div>
                    <div className="tnum" style={{ fontSize: 18, fontWeight: 700, color: '#9AC5FF', marginTop: 4 }}>
                      {(archiveAnalytics.yearTotalSec / 3600).toFixed(1)} 小时
                    </div>
                  </div>
                </div>

                {/* Month Navigation & Curve */}
                <section style={nightCardStyle}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <Calendar size={14} color="#FFCF6E" />
                      <strong className="tnum" style={{ fontSize: 14 }}>
                        {archiveYear} 年 {archiveMonth} 月学习曲线
                      </strong>
                    </div>
                    <div style={{ display: 'flex', gap: 4 }}>
                      <button type="button" className="icon-btn" style={{ color: '#F3EFE8' }} onClick={() => shiftMonth(-1)}>
                        <ChevronLeft size={16} />
                      </button>
                      <button type="button" className="icon-btn" style={{ color: '#F3EFE8' }} onClick={() => shiftMonth(1)}>
                        <ChevronRight size={16} />
                      </button>
                    </div>
                  </div>
                  <div style={{ fontSize: 12, color: '#A7B0C0', marginBottom: 10 }}>
                    本月活跃 <strong className="tnum" style={{ color: '#F3EFE8' }}>{archiveAnalytics.monthActiveDays} 天</strong> ·
                    本月合计 <strong className="tnum" style={{ color: '#FFCF6E' }}>{Math.round(archiveAnalytics.monthTotalSec / 60)} 分钟</strong>
                  </div>

                  {/* SVG Daily Curve */}
                  <svg viewBox="0 0 380 120" style={{ width: '100%', height: 124, overflow: 'visible' }}>
                    {[0.25, 0.5, 0.75, 1].map((g) => (
                      <line
                        key={g}
                        x1={0}
                        x2={380}
                        y1={100 - g * 88}
                        y2={100 - g * 88}
                        stroke="rgba(255,255,255,0.07)"
                        strokeDasharray="3 3"
                      />
                    ))}
                    {(() => {
                      const pts = archiveAnalytics.dailyMinutes.map((m, idx) => {
                        const x = (idx / Math.max(1, archiveAnalytics.daysInMonth - 1)) * 380;
                        const y = 100 - (m / archiveAnalytics.maxDaily) * 86;
                        return `${x.toFixed(1)},${y.toFixed(1)}`;
                      });
                      const area = `0,100 ${pts.join(' ')} 380,100`;
                      return (
                        <>
                          <polygon points={area} fill="rgba(255, 207, 110, 0.16)" />
                          <polyline
                            points={pts.join(' ')}
                            fill="none"
                            stroke="#FFCF6E"
                            strokeWidth="2.2"
                            strokeLinecap="round"
                            strokeLinejoin="round"
                          />
                        </>
                      );
                    })()}
                    {[1, 8, 15, 22, archiveAnalytics.daysInMonth].map((d) => {
                      const x = ((d - 1) / Math.max(1, archiveAnalytics.daysInMonth - 1)) * 380;
                      return (
                        <text
                          key={d}
                          x={x}
                          y={116}
                          textAnchor="middle"
                          fill="#8D97A9"
                          fontSize="10"
                        >
                          {d}日
                        </text>
                      );
                    })}
                  </svg>
                </section>

                {/* 24-Hour Distribution */}
                <section style={nightCardStyle}>
                  <div style={{ fontWeight: 700, fontSize: 13.5, marginBottom: 10 }}>
                    24 小时学习时段分布（单位：分钟）
                  </div>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(24, 1fr)', gap: 3, alignItems: 'end', height: 78 }}>
                    {archiveAnalytics.hourlyMinutes.map((mins, h) => {
                      const pct = Math.max(4, Math.round((mins / archiveAnalytics.maxHourly) * 100));
                      return (
                        <div
                          key={h}
                          title={`${String(h).padStart(2, '0')}:00 — ${mins} 分钟`}
                          style={{
                            height: `${mins > 0 ? pct : 4}%`,
                            borderRadius: '3px 3px 0 0',
                            background: mins > 0 ? '#63F2B6' : 'rgba(255,255,255,0.09)',
                          }}
                        />
                      );
                    })}
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 6, fontSize: 10.5, color: '#8D97A9' }} className="tnum">
                    <span>00:00</span>
                    <span>06:00</span>
                    <span>12:00</span>
                    <span>18:00</span>
                    <span>23:00</span>
                  </div>
                </section>

                {/* Admin-Published Annual & Monthly Reports (Read-Only for Users) */}
                <section style={nightCardStyle}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 8 }}>
                    <Sparkles size={15} color="#FFCF6E" />
                    <strong style={{ fontSize: 14 }}>年度与月度学习报告</strong>
                  </div>
                  <div style={{ fontSize: 12, color: '#A7B0C0', marginBottom: 12 }}>
                    全年每日与每小时真实在线时长、错题复盘数据均在云端永久留存；管理员签发月报或年报后可在此随时拆封查阅。
                  </div>
                  {annualReports.length === 0 ? (
                    <div style={{ fontSize: 12.5, color: '#8D97A9', padding: '10px 12px', borderRadius: 8, background: 'rgba(255,255,255,0.04)' }}>
                      暂无已签发的月度/年度报告，当前学习档案持续归档中。
                    </div>
                  ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                      {annualReports.map((r) => {
                        const isMonthly = r.report_type === 'monthly' || (r.month && r.month > 0);
                        const titlePrefix = isMonthly
                          ? `${r.year}年${r.month}月 月度复盘`
                          : `${r.year} 年度学习总结`;
                        return (
                          <button
                            key={`${r.year}-${r.month || 0}`}
                            type="button"
                            onClick={() => setSelectedReport(r)}
                            style={{
                              textAlign: 'left',
                              padding: '11px 13px',
                              borderRadius: 10,
                              border: isMonthly
                                ? '1px solid rgba(99, 242, 182, 0.36)'
                                : '1px solid rgba(255, 207, 110, 0.35)',
                              background: isMonthly
                                ? 'rgba(99, 242, 182, 0.08)'
                                : 'rgba(255, 207, 110, 0.08)',
                              color: '#F3EFE8',
                              cursor: 'pointer',
                            }}
                          >
                            <div style={{ fontWeight: 700, color: isMonthly ? '#63F2B6' : '#FFCF6E', fontSize: 13.5 }}>
                              {titlePrefix} · {r.persona_title}
                            </div>
                            <div style={{ fontSize: 12, color: '#CBD2DF', marginTop: 3 }}>
                              {r.headline_summary || r.year_keyword || '点击展开专属学习报告'}
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </section>
              </>
            )}

            {/* 3. STORE HOTSPOT: Mistake Summary */}
            {activeHotspot === 'store' && (
              <>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
                  <div style={nightCardStyle}>
                    <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>累计好错题</div>
                    <div className="tnum" style={{ fontSize: 22, fontWeight: 800, marginTop: 4 }}>{stats.totalMistakes}</div>
                  </div>
                  <div style={nightCardStyle}>
                    <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>高频再错警戒</div>
                    <div className="tnum" style={{ fontSize: 22, fontWeight: 800, color: '#FF7A6B', marginTop: 4 }}>{stats.recurringCount}</div>
                  </div>
                  <div style={nightCardStyle}>
                    <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>已复盘通关</div>
                    <div className="tnum" style={{ fontSize: 22, fontWeight: 800, color: '#63F2B6', marginTop: 4 }}>{stats.clearedCount}</div>
                  </div>
                </div>

                <div style={{ display: 'flex', gap: 10 }}>
                  <button
                    type="button"
                    className="btn btn-primary"
                    style={{ flex: 1 }}
                    onClick={() => {
                      setActiveHotspot(null);
                      onJumpToWorkspace('exams');
                    }}
                  >
                    进入真题库演练
                  </button>
                  <button
                    type="button"
                    className="btn"
                    style={{ flex: 1, background: 'rgba(255,255,255,0.08)', color: '#F3EFE8', borderColor: 'rgba(255,255,255,0.16)' }}
                    onClick={() => {
                      setActiveHotspot(null);
                      onJumpToWorkspace('atlas');
                    }}
                  >
                    查看三级考点图谱
                  </button>
                </div>

                <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                  {mistakes.filter((m) => !m.deleted).slice(0, 8).map((m) => (
                    <button
                      key={m.id}
                      type="button"
                      onClick={() => {
                        setActiveHotspot(null);
                        onSelectMistakeForReview(m.id);
                      }}
                      style={{
                        ...nightCardStyle,
                        textAlign: 'left',
                        cursor: 'pointer',
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                        <span style={{ fontSize: 12.5, fontWeight: 700, color: '#FFCF6E' }}>
                          {m.specific_pattern}
                        </span>
                        <span className="tnum" style={{ fontSize: 11.5, color: '#A7B0C0' }}>
                          已复盘 {m.fsrs_reps} 次 · 失手 {m.wrong_count} 次
                        </span>
                      </div>
                      <div
                        style={{
                          fontSize: 12.5,
                          color: '#CBD2DF',
                          marginTop: 5,
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          display: '-webkit-box',
                          WebkitLineClamp: 2,
                          WebkitBoxOrient: 'vertical',
                        }}
                      >
                        {m.stem_latex}
                      </div>
                    </button>
                  ))}
                </div>
              </>
            )}

            {/* 4. CAR HOTSPOT: Instant FSRS Review */}
            {activeHotspot === 'car' && (
              <>
                <div style={nightCardStyle}>
                  <div style={{ fontSize: 14, fontWeight: 700, marginBottom: 6 }}>
                    {dueMistakes.length > 0
                      ? `引擎已预热：有 ${dueMistakes.length} 道错题到期等待 FSRS 回炉复习`
                      : '今日待复习队列已全部清零，状态极佳！'}
                  </div>
                  <div style={{ fontSize: 12.5, color: '#A7B0C0', marginBottom: 14 }}>
                    按艾宾浩斯记忆稳定性动态排程，优先攻克高频同类再错题型。
                  </div>
                  <button
                    type="button"
                    className="btn btn-seal"
                    style={{ width: '100%' }}
                    onClick={() => {
                      setActiveHotspot(null);
                      onJumpToWorkspace('review');
                    }}
                  >
                    立即发车进入 FSRS 复习室
                  </button>
                </div>

                {dueMistakes.slice(0, 6).map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => {
                      setActiveHotspot(null);
                      onSelectMistakeForReview(m.id);
                    }}
                    style={{ ...nightCardStyle, textAlign: 'left', cursor: 'pointer' }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ fontWeight: 700, fontSize: 13, color: m.is_recurring_flag ? '#FF7A6B' : '#FFCF6E' }}>
                        {m.specific_pattern}
                      </span>
                      <span className="tnum" style={{ fontSize: 11.5, color: '#A7B0C0' }}>
                        失手 {m.wrong_count} 次
                      </span>
                    </div>
                    <div style={{ fontSize: 12, color: '#A7B0C0', marginTop: 4 }}>
                      {m.chapter} › {m.core_topic}
                    </div>
                  </button>
                ))}
              </>
            )}

            {/* 5. PIPES EASTER EGG */}
            {activeHotspot === 'pipes' && (
              <div style={{ ...nightCardStyle, borderColor: 'rgba(255, 122, 107, 0.45)' }}>
                <div style={{ fontSize: 16, fontWeight: 700, color: '#FFCF6E', marginBottom: 8 }}>
                  已解锁隐藏成就：地下管网巡检员
                </div>
                <p style={{ margin: '0 0 12px', fontSize: 13, color: '#CBD2DF', lineHeight: 1.7 }}>
                  你在暴雨夜的公路剖面深处找到了主输油红阀。正如备考路上那些看似隐蔽的底层概念与定理推演，唯有潜到地表之下把错因彻底拧紧，考场上才能稳如磐石。
                </p>
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => setActiveHotspot('sign')}
                >
                  去成就墙查看勋章
                </button>
              </div>
            )}
          </div>
        </aside>
      )}

      {/* Annual Study Wrapped Report Modal */}
      <ModalDialog
        open={Boolean(selectedReport)}
        onClose={() => setSelectedReport(null)}
        title={selectedReport ? `${selectedReport.year} 年度学习回顾` : ''}
        night
        maxWidth={680}
      >
        {selectedReport && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
            <div style={{ padding: 18, borderRadius: 14, background: 'linear-gradient(135deg, rgba(192,44,32,0.22), rgba(255,207,110,0.12))', border: '1px solid rgba(255,207,110,0.3)' }}>
              <div style={{ fontSize: 12, color: '#FFCF6E', fontWeight: 700 }}>
                {selectedReport.year_keyword ? `年度关键词：${selectedReport.year_keyword} · ` : ''}
                {selectedReport.persona_title}
                {selectedReport.persona_badge ? ` · ${selectedReport.persona_badge}` : ''}
              </div>
              <h2 className="font-serif" style={{ margin: '8px 0 0', fontSize: 21, lineHeight: 1.4 }}>
                {selectedReport.headline_summary || `${selectedReport.year} 年度学习回顾`}
              </h2>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: 10 }}>
              {(selectedReport.highlights || []).map((h, idx) => (
                <div key={idx} style={nightCardStyle}>
                  <div style={{ fontSize: 11.5, color: '#A7B0C0' }}>{h.title || h.label}</div>
                  <div className="tnum" style={{ fontSize: 19, fontWeight: 800, color: '#FFCF6E', margin: '4px 0' }}>
                    {h.metric || h.value}
                  </div>
                  <div style={{ fontSize: 11.5, color: '#CBD2DF' }}>{h.note || h.detail}</div>
                </div>
              ))}
            </div>

            {selectedReport.time_story && (
              <div style={nightCardStyle}>
                <div style={{ fontSize: 12, color: '#63F2B6', fontWeight: 700, marginBottom: 6 }}>时间长河故事</div>
                <div style={{ fontSize: 13.5, lineHeight: 1.8, color: '#E8E3DA', whiteSpace: 'pre-wrap' }}>
                  {selectedReport.time_story}
                </div>
              </div>
            )}

            {selectedReport.mistake_battle_story && (
              <div style={nightCardStyle}>
                <div style={{ fontSize: 12, color: '#9AC5FF', fontWeight: 700, marginBottom: 6 }}>错题攻防战报</div>
                <div style={{ fontSize: 13.5, lineHeight: 1.75, color: '#E8E3DA', whiteSpace: 'pre-wrap' }}>
                  {selectedReport.mistake_battle_story}
                </div>
              </div>
            )}

            {selectedReport.letter_to_future && (
              <div style={{ ...nightCardStyle, borderColor: 'rgba(255,207,110,0.35)' }}>
                <div style={{ fontSize: 12, color: '#FFCF6E', fontWeight: 700, marginBottom: 6 }}>致下一程的你</div>
                <div style={{ fontSize: 13.5, lineHeight: 1.8, color: '#F3EFE8', whiteSpace: 'pre-wrap' }}>
                  {selectedReport.letter_to_future}
                </div>
              </div>
            )}
          </div>
        )}
      </ModalDialog>
    </div>
  );
};

const hudChipStyle: React.CSSProperties = {
  border: 'none',
  background: 'rgba(255, 255, 255, 0.06)',
  color: '#F3EFE8',
  borderRadius: 999,
  padding: '6px 13px',
  fontSize: 12.5,
  fontWeight: 500,
  cursor: 'pointer',
  display: 'inline-flex',
  alignItems: 'center',
  gap: 6,
};

const nightCardStyle: React.CSSProperties = {
  background: 'rgba(23, 30, 44, 0.84)',
  border: '1px solid rgba(244, 239, 230, 0.12)',
  borderRadius: 12,
  padding: 14,
};

const nightLabelStyle: React.CSSProperties = {
  display: 'block',
  fontSize: 12,
  color: '#A7B0C0',
  marginBottom: 6,
  fontWeight: 600,
};

const nightInputStyle: React.CSSProperties = {
  width: '100%',
  padding: '9px 12px',
  borderRadius: 9,
  border: '1px solid rgba(244, 239, 230, 0.18)',
  background: 'rgba(8, 12, 20, 0.72)',
  color: '#F3EFE8',
  fontSize: 13.5,
  outline: 'none',
};
