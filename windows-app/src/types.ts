export type ThemeMode = 'light' | 'dark';
export type MainTab = 'feedback' | 'workspace';
export type WorkspaceSection = 'exams' | 'formulas' | 'capture' | 'atlas' | 'review' | 'chat' | 'settings';

export interface UserProfile {
  id: string;
  username: string;
  email: string;
  display_name: string;
  target_exam: string;
  exam_category: string;
  target_school: string;
  exam_target_date: string;
  diorama_weather_mode: 'auto' | 'sunny' | 'calm' | 'storm' | 'hail' | 'snow';
  role: 'admin' | 'user';
}

export interface ExamQuestion {
  id: string;
  order_num: number;
  question_type: string;
  stem_latex: string;
  options: string[];
  answer_latex: string;
  analysis_latex: string;
  hint_chapter: string;
  hint_core_topic: string;
  hint_pattern: string;
  image_url: string;
}

export interface ExamPaper {
  id: string;
  title: string;
  subject: string;
  year: number;
  exam_type: string;
  description: string;
  version: number;
  question_count: number;
  questions: ExamQuestion[];
}

export interface TaxonomyNode {
  id: string;
  subject: string;
  chapter: string;
  core_topic: string;
  specific_pattern: string;
  canonical_signature: string;
  trap_summary: string;
  mistake_count: number;
  merged_into_id: string | null;
  updated_at: string | null;
  deleted: boolean;
}

export interface MistakeItem {
  id: string;
  source_type: string;
  source_exam_id: string | null;
  source_question_id: string | null;
  subject: string;
  stem_latex: string;
  options: string[];
  image_base64: string | null;
  user_wrong_note: string;
  correct_answer_latex: string;
  ai_solution_latex: string;
  error_cause_diagnosis: string;
  taxonomy_node_id: string;
  chapter: string;
  core_topic: string;
  specific_pattern: string;
  is_recurring_flag: boolean;
  recurrence_count_snapshot: number;
  fsrs_stability: number;
  fsrs_difficulty: number;
  fsrs_reps: number;
  fsrs_lapses: number;
  mastery_level: number;
  wrong_count: number;
  next_review_at: string | null;
  last_reviewed_at: string | null;
  created_at: string | null;
  updated_at: string | null;
  deleted: boolean;
}

export interface StudyDailyStat {
  date_iso: string;
  total_seconds: number;
  hourly_seconds_json: string;
  session_count: number;
  updated_at?: string | null;
}

export interface ReviewLogItem {
  id: string;
  mistake_id: string;
  rating: number;
  time_spent_sec: number;
  reviewed_at: string;
}

export interface AnnualReportHighlight {
  title?: string;
  metric?: string;
  note?: string;
  label?: string;
  value?: string;
  detail?: string;
}

export interface AnnualReport {
  year: number;
  month?: number;
  report_type?: 'annual' | 'monthly';
  period_label?: string;
  published_at?: string | null;
  year_keyword?: string;
  persona_title: string;
  persona_badge?: string;
  headline_summary?: string;
  time_story?: string;
  mistake_battle_story?: string;
  highlights: AnnualReportHighlight[];
  letter_to_future?: string;
  used_live_llm?: boolean;
}

export interface AchievementItem {
  id: string;
  tier: '短线' | '中线' | '长线' | '彩蛋';
  title: string;
  description: string;
  unlocked: boolean;
  progressLabel: string;
  progressFraction: number;
}

export interface DioramaStats {
  examCategory: string;
  examShortTag: string;
  targetSchool: string;
  examTargetDate: string;
  daysRemaining: number;
  streakDays: number;
  todayOnlineSeconds: number;
  todayMinutes: number;
  weekMinutes: number;
  totalOnlineMinutes: number;
  todayReviews: number;
  totalMistakes: number;
  dueCount: number;
  recurringCount: number;
  clearedCount: number;
  weatherMode: 'auto' | 'sunny' | 'calm' | 'storm' | 'hail' | 'snow';
  dailyHistory: Array<{ date: string; minutes: number }>;
  achievements: AchievementItem[];
}

export interface RecurrenceAlert {
  is_recurring: boolean;
  recurrence_count: number;
  match_confidence: number;
  warning_message: string;
  trap_summary: string;
  previous_mistake_ids: string[];
}

export interface CollectMistakeResponse {
  mistake: MistakeItem;
  taxonomy_node: TaxonomyNode;
  recurrence_alert: RecurrenceAlert;
  used_live_llm: boolean;
}

export interface OcrExtractionResult {
  subject: string;
  stem_latex: string;
  options: string[];
  diagram_note: string;
  has_diagram: boolean;
  diagram_bbox: number[] | null;
  used_live_llm: boolean;
}

export interface AdminChatModelEntry {
  model: string;
  label: string;
  description: string;
  thinking_level: string;
}

export interface ChatModelOption {
  model: string;
  label: string;
  description: string;
  thinking_level: string;
  source_channel: 'chat' | 'ocr' | 'analysis';
}

export interface ChatSource {
  title: string;
  url: string;
}

export interface AdminDualLlmConfig {
  ocr_base_url: string;
  ocr_api_key_masked: string;
  ocr_has_key: boolean;
  ocr_model: string;
  ocr_thinking_level: string;
  ocr_include_in_chat: boolean;
  ocr_model_description: string;
  analysis_base_url: string;
  analysis_api_key_masked: string;
  analysis_has_key: boolean;
  analysis_model: string;
  analysis_thinking_level: string;
  chat_base_url: string;
  chat_api_key_masked: string;
  chat_has_key: boolean;
  chat_models: AdminChatModelEntry[];
  tavily_api_key_masked: string;
  tavily_has_key: boolean;
}

export interface DiagnosisResult {
  error_cause: string;
  trap_summary: string;
  step_by_step_latex: string;
  memory_anchor: string;
  used_live_llm?: boolean;
}

export interface VariantResult {
  stem_latex: string;
  answer_latex: string;
  solution_latex: string;
  key_mutation: string;
  used_live_llm?: boolean;
}

export interface AiPersona {
  id: string;
  name: string;
  description: string;
  icon_key: string;
  system_prompt: string;
  render_mode: 'auto' | 'markdown' | 'interactive_html';
  preferred_channel: 'chat' | 'analysis' | 'ocr';
  temperature: number;
  starter_prompts: string[];
  sort_order: number;
  is_active: boolean;
  updated_at?: string | null;
}

export interface ChatSession {
  id: string;
  persona_id: string | null;
  title: string;
  pinned: boolean;
  created_at: string | null;
  updated_at: string | null;
}

export interface SandboxStep {
  kind: 'python' | 'dot' | string;
  runtime: string;
  ok: boolean;
  elapsed_ms: number;
  code: string;
  stdout: string;
  stderr: string;
  image_count: number;
}

export interface SandboxTrace {
  runtime: string;
  used_linux_katex?: boolean;
  total_elapsed_ms: number;
  image_count: number;
  steps: SandboxStep[];
}

export interface SandboxStatus {
  ready: boolean;
  runtime: string;
  runtime_label: string;
  docker_linux_active: boolean;
  image: string;
  elapsed_ms: number;
  tools: Record<string, string | boolean | null>;
  setup_command: string;
}

export interface SandboxTestResult {
  status: SandboxStatus;
  python_run: {
    ok: boolean;
    runtime: string;
    elapsed_ms: number;
    stdout: string;
    stderr: string;
    image_count: number;
  };
  used_linux_katex: boolean;
  preview_html: string;
}

export interface ChatMessage {
  id: string;
  session_id: string;
  role: 'user' | 'assistant';
  content: string;
  image_base64?: string | null;
  html_artifact?: string | null;
  sandbox_trace?: SandboxTrace | null;
  persona_name?: string;
  model_used?: string;
  sources?: ChatSource[];
  search_queries?: string[];
  created_at?: string | null;
}

export interface UpdaterStatus {
  state: 'idle' | 'checking' | 'available' | 'latest' | 'downloading' | 'downloaded' | 'error' | 'dev';
  version?: string;
  releaseDate?: string;
  releaseNotes?: string;
  percent?: number;
  bytesPerSecond?: number;
  transferred?: number;
  total?: number;
  message?: string;
}

export interface PersistedDesktopState {
  cloudBaseUrl: string;
  authToken: string;
  user: UserProfile | null;
  themeMode: ThemeMode;
  pipeEasterEggUnlocked: boolean;
  lastSyncIso: string | null;
  exams: ExamPaper[];
  mistakes: MistakeItem[];
  taxonomyNodes: TaxonomyNode[];
  studyDailyStats: StudyDailyStat[];
  reviewLogs: ReviewLogItem[];
  annualReports: AnnualReport[];
}

export interface DesktopAPI {
  minimize: () => Promise<void>;
  toggleMaximize: () => Promise<boolean>;
  close: () => Promise<void>;
  isMaximized: () => Promise<boolean>;
  onMaximizedChanged: (cb: (val: boolean) => void) => () => void;
  getAppInfo: () => Promise<{ version: string; isPackaged: boolean; platform: string; userDataPath: string }>;
  readStore: () => Promise<Partial<PersistedDesktopState>>;
  writeStore: (data: PersistedDesktopState) => Promise<boolean>;
  readClipboardImage: () => Promise<{ base64: string; mime: string; width: number; height: number } | null>;
  pickImageFile: () => Promise<{ name: string; base64: string; mime: string } | null>;
  exportPdf: (payload: { html: string; defaultFileName: string }) => Promise<{ canceled: boolean; filePath?: string }>;
  checkUpdate: () => Promise<UpdaterStatus>;
  downloadUpdate: () => Promise<boolean>;
  installUpdate: () => Promise<boolean>;
  onUpdaterStatus: (cb: (payload: UpdaterStatus) => void) => () => void;
  openExternal: (url: string) => Promise<void>;
}

declare global {
  interface Window {
    desktopAPI?: DesktopAPI;
    renderMathInElement?: (el: HTMLElement, opts: Record<string, unknown>) => void;
  }
}
