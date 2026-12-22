import type {
  AchievementItem,
  DioramaStats,
  MistakeItem,
  ReviewLogItem,
  StudyDailyStat,
  TaxonomyNode,
  UserProfile,
} from '../types';

export function formatLocalDateIso(d: Date = new Date()): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function formatDurationLabel(totalSeconds: number): string {
  const sec = Math.max(0, Math.floor(totalSeconds));
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  if (h > 0) return `${h}小时 ${m}分`;
  if (m > 0) return `${m}分 ${s}秒`;
  return `${s}秒`;
}

function parseIsoDateLocal(iso: string): Date | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec((iso || '').trim());
  if (!m) return null;
  const y = Number(m[1]);
  const mo = Number(m[2]);
  const da = Number(m[3]);
  const dt = new Date(y, mo - 1, da);
  if (dt.getFullYear() !== y || dt.getMonth() !== mo - 1 || dt.getDate() !== da) return null;
  return dt;
}

export function mergeStudyDailyStats(
  local: StudyDailyStat[],
  remote: StudyDailyStat[]
): StudyDailyStat[] {
  const map = new Map<string, StudyDailyStat>();
  for (const s of local) {
    map.set(s.date_iso, { ...s });
  }
  for (const r of remote) {
    const existing = map.get(r.date_iso);
    if (!existing) {
      map.set(r.date_iso, { ...r });
      continue;
    }
    let hLocal: Record<string, number> = {};
    let hRemote: Record<string, number> = {};
    try {
      hLocal = JSON.parse(existing.hourly_seconds_json || '{}');
    } catch {}
    try {
      hRemote = JSON.parse(r.hourly_seconds_json || '{}');
    } catch {}
    const mergedH: Record<string, number> = { ...hLocal };
    for (const [k, v] of Object.entries(hRemote)) {
      mergedH[k] = Math.max(Number(mergedH[k] || 0), Number(v || 0));
    }
    map.set(r.date_iso, {
      date_iso: r.date_iso,
      total_seconds: Math.max(existing.total_seconds, r.total_seconds),
      session_count: Math.max(existing.session_count, r.session_count),
      hourly_seconds_json: JSON.stringify(mergedH),
      updated_at: new Date().toISOString(),
    });
  }
  return Array.from(map.values()).sort((a, b) => a.date_iso.localeCompare(b.date_iso));
}

export function computeDioramaStats(
  user: UserProfile | null,
  mistakes: MistakeItem[],
  nodes: TaxonomyNode[],
  reviewLogs: ReviewLogItem[],
  studyDailyStats: StudyDailyStat[],
  pipeUnlocked: boolean
): DioramaStats {
  const now = new Date();
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const todayIso = formatLocalDateIso(today);

  const examCategory = user?.exam_category || '考研';
  const rawSchool = (user?.target_school || '').trim();
  const targetSchool = rawSchool === '清华大学' || rawSchool === '目标院校未设置' ? '' : rawSchool;
  const weatherMode = user?.diorama_weather_mode || 'auto';

  let targetDate = parseIsoDateLocal(user?.exam_target_date || '');
  if (!targetDate) {
    if (examCategory === '高考') {
      targetDate = new Date(today.getFullYear(), 5, 7);
      if (targetDate <= today) targetDate = new Date(today.getFullYear() + 1, 5, 7);
    } else {
      targetDate = new Date(today.getFullYear(), 11, 20);
      if (targetDate <= today) targetDate = new Date(today.getFullYear() + 1, 11, 20);
    }
  }

  const daysRemaining = Math.round((targetDate.getTime() - today.getTime()) / 86400000);
  // 考研初试在前一年 7~12 月，对应次年入学届次（例：2027-12-20 → 28考研）
  const cohortYear =
    examCategory === '考研' && targetDate.getMonth() + 1 >= 7
      ? targetDate.getFullYear() + 1
      : targetDate.getFullYear();
  const yy = String(cohortYear % 100).padStart(2, '0');
  const examShortTag =
    examCategory === '考研'
      ? `${yy}考研`
      : examCategory === '高考'
        ? `${yy}高考`
        : targetSchool.slice(0, 4) || '目标冲刺';

  const activeMistakes = mistakes.filter((m) => !m.deleted);
  const activeNodes = nodes.filter((n) => !n.deleted && !n.merged_into_id);
  const realReviews = reviewLogs.filter((r) => r.mistake_id !== 'focus_session');

  const dailyMap = new Map<string, number>();
  for (const s of studyDailyStats) {
    dailyMap.set(s.date_iso, s.total_seconds);
  }

  const activeDates = new Set<string>();
  for (const [k, sec] of dailyMap.entries()) {
    if (sec >= 60) activeDates.add(k);
  }
  for (const r of realReviews) {
    if (r.reviewed_at) activeDates.add(formatLocalDateIso(new Date(r.reviewed_at)));
  }
  for (const m of activeMistakes) {
    if (m.created_at) activeDates.add(formatLocalDateIso(new Date(m.created_at)));
  }

  let streakDays = 0;
  const cursor = new Date(today);
  if (!activeDates.has(todayIso)) {
    cursor.setDate(cursor.getDate() - 1);
  }
  while (activeDates.has(formatLocalDateIso(cursor))) {
    streakDays += 1;
    cursor.setDate(cursor.getDate() - 1);
  }

  const todayOnlineSeconds = dailyMap.get(todayIso) || 0;
  const todayMinutes = Math.floor(todayOnlineSeconds / 60);

  const dailyHistory: Array<{ date: string; minutes: number }> = [];
  let weekSec = 0;
  for (let offset = 6; offset >= 0; offset--) {
    const d = new Date(today);
    d.setDate(d.getDate() - offset);
    const iso = formatLocalDateIso(d);
    const sec = dailyMap.get(iso) || 0;
    weekSec += sec;
    dailyHistory.push({ date: iso.slice(5), minutes: Math.floor(sec / 60) });
  }

  const totalOnlineSecondsAll = Array.from(dailyMap.values()).reduce((a, b) => a + b, 0);
  const totalOnlineMinutes = Math.floor(totalOnlineSecondsAll / 60);
  const totalOnlineHours = totalOnlineSecondsAll / 3600;
  const todayReviews = realReviews.filter(
    (r) => r.reviewed_at && formatLocalDateIso(new Date(r.reviewed_at)) === todayIso
  ).length;

  const nowMs = Date.now();
  const dueCount = activeMistakes.filter(
    (m) => !m.next_review_at || new Date(m.next_review_at).getTime() <= nowMs
  ).length;
  const recurringCount = activeMistakes.filter((m) => m.is_recurring_flag).length;
  const clearedCount = activeMistakes.filter((m) => m.fsrs_reps >= 2 && !m.is_recurring_flag).length;

  const fmtHours = (h: number) => (h >= 10 ? String(Math.floor(h)) : h.toFixed(1));
  const totalActiveDays = activeDates.size;

  const achievements: AchievementItem[] = [
    {
      id: 'first_mistake',
      tier: '短线',
      title: '点亮第一盏灯',
      description: '收藏并完成首次 AI 三级错题归类',
      unlocked: activeMistakes.length > 0,
      progressLabel: `${Math.min(activeMistakes.length, 1)}/1 题`,
      progressFraction: Math.min(activeMistakes.length, 1),
    },
    {
      id: 'daily_clear',
      tier: '短线',
      title: '深夜清零',
      description: '今日有真实复习记录且待复习队列全部清零',
      unlocked: todayReviews > 0 && dueCount === 0,
      progressLabel: todayReviews > 0 && dueCount === 0 ? '已达成' : `待复习 ${dueCount} 题`,
      progressFraction: todayReviews > 0 && dueCount === 0 ? 1 : todayReviews > 0 ? 0.5 : 0,
    },
    {
      id: 'focus_30',
      tier: '短线',
      title: '夜站常客',
      description: '单日真实在线学习时长达到 30 分钟',
      unlocked: todayMinutes >= 30,
      progressLabel: `${Math.min(todayMinutes, 30)}/30 分钟`,
      progressFraction: Math.min(1, todayMinutes / 30),
    },
    {
      id: 'streak_7',
      tier: '短线',
      title: '七夜连胜',
      description: '连续 7 天保持真实在线学习或错题复习',
      unlocked: streakDays >= 7,
      progressLabel: `${Math.min(streakDays, 7)}/7 天`,
      progressFraction: Math.min(1, streakDays / 7),
    },
    {
      id: 'streak_30',
      tier: '中线',
      title: '月度守夜人',
      description: '连续 30 天保持真实学习或复习打卡不断档',
      unlocked: streakDays >= 30,
      progressLabel: `${Math.min(streakDays, 30)}/30 天`,
      progressFraction: Math.min(1, streakDays / 30),
    },
    {
      id: 'hours_100',
      tier: '中线',
      title: '百小时蓄能',
      description: '累计真实在线学习时长突破 100 小时',
      unlocked: totalOnlineHours >= 100,
      progressLabel: `${fmtHours(Math.min(totalOnlineHours, 100))}/100 小时`,
      progressFraction: Math.min(1, totalOnlineHours / 100),
    },
    {
      id: 'taxonomy_25',
      tier: '中线',
      title: '考点测绘师',
      description: '累计建立 25 个精准三级高频考点坐标',
      unlocked: activeNodes.length >= 25,
      progressLabel: `${Math.min(activeNodes.length, 25)}/25 考点`,
      progressFraction: Math.min(1, activeNodes.length / 25),
    },
    {
      id: 'reviews_100',
      tier: '中线',
      title: '百题斩将',
      description: '累计完成 100 次 FSRS 真实错题回炉复习',
      unlocked: realReviews.length >= 100,
      progressLabel: `${Math.min(realReviews.length, 100)}/100 次`,
      progressFraction: Math.min(1, realReviews.length / 100),
    },
    {
      id: 'streak_100',
      tier: '长线',
      title: '百日长征',
      description: '连续 100 天坚持真实学习或错题复习',
      unlocked: streakDays >= 100,
      progressLabel: `${Math.min(streakDays, 100)}/100 天`,
      progressFraction: Math.min(1, streakDays / 100),
    },
    {
      id: 'hours_500',
      tier: '长线',
      title: '五百小时长明灯',
      description: '累计真实在线学习时长达到 500 小时',
      unlocked: totalOnlineHours >= 500,
      progressLabel: `${fmtHours(Math.min(totalOnlineHours, 500))}/500 小时`,
      progressFraction: Math.min(1, totalOnlineHours / 500),
    },
    {
      id: 'hours_1000',
      tier: '长线',
      title: '千小时朝圣者',
      description: '累计真实在线学习时长突破 1000 小时',
      unlocked: totalOnlineHours >= 1000,
      progressLabel: `${fmtHours(Math.min(totalOnlineHours, 1000))}/1000 小时`,
      progressFraction: Math.min(1, totalOnlineHours / 1000),
    },
    {
      id: 'year_breaker',
      tier: '长线',
      title: '全年破壁者',
      description: '累计活跃 240 天且沉淀 200 道高价值错题',
      unlocked: totalActiveDays >= 240 && activeMistakes.length >= 200,
      progressLabel: `${Math.min(totalActiveDays, 240)}/240天 · ${Math.min(activeMistakes.length, 200)}/200题`,
      progressFraction:
        Math.min(1, totalActiveDays / 240) * 0.5 + Math.min(1, activeMistakes.length / 200) * 0.5,
    },
    {
      id: 'pipe_inspector',
      tier: '彩蛋',
      title: '地下管网巡检员',
      description: '隐藏彩蛋：发现并点击了底座地下的红色阀门',
      unlocked: pipeUnlocked,
      progressLabel: pipeUnlocked ? '已解锁' : '探索剖面',
      progressFraction: pipeUnlocked ? 1 : 0,
    },
  ];

  return {
    examCategory,
    examShortTag,
    targetSchool,
    examTargetDate: formatLocalDateIso(targetDate),
    daysRemaining,
    streakDays,
    todayOnlineSeconds,
    todayMinutes,
    weekMinutes: Math.floor(weekSec / 60),
    totalOnlineMinutes,
    todayReviews,
    totalMistakes: activeMistakes.length,
    dueCount,
    recurringCount,
    clearedCount,
    weatherMode,
    dailyHistory,
    achievements,
  };
}
