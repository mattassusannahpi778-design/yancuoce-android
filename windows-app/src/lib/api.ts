import type {
  AdminDualLlmConfig,
  AiPersona,
  AnnualReport,
  ChatMessage,
  ChatSession,
  CollectMistakeResponse,
  DiagnosisResult,
  ExamPaper,
  MistakeItem,
  OcrExtractionResult,
  ReviewLogItem,
  SandboxStatus,
  SandboxTestResult,
  StudyDailyStat,
  TaxonomyNode,
  UserProfile,
  VariantResult,
} from '../types';

export const DEFAULT_CLOUD_URL = 'https://acegrad.hk9.ccwu.cc';

export function resolveServerUrl(baseUrl: string, path: string): string {
  const cleanBase = (baseUrl || DEFAULT_CLOUD_URL).replace(/\/+$/, '');
  if (!path) return '';
  if (path.startsWith('http://') || path.startsWith('https://') || path.startsWith('data:')) {
    return path;
  }
  return `${cleanBase}${path.startsWith('/') ? '' : '/'}${path}`;
}

async function apiRequest<T>(
  baseUrl: string,
  path: string,
  opts: {
    method?: string;
    token?: string;
    body?: unknown;
    timeoutMs?: number;
  } = {}
): Promise<T> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), opts.timeoutMs ?? 60000);
  const headers: Record<string, string> = {};
  if (opts.token) {
    headers['Authorization'] = `Bearer ${opts.token}`;
  }
  let bodyInit: BodyInit | undefined;
  if (opts.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    bodyInit = JSON.stringify(opts.body);
  }
  try {
    const resp = await fetch(resolveServerUrl(baseUrl, path), {
      method: opts.method || (opts.body !== undefined ? 'POST' : 'GET'),
      headers,
      body: bodyInit,
      signal: controller.signal,
    });
    const text = await resp.text();
    let parsed: Record<string, unknown> = {};
    try {
      parsed = text ? JSON.parse(text) : {};
    } catch {
      parsed = { detail: text };
    }
    if (!resp.ok) {
      const msg =
        typeof parsed.detail === 'string'
          ? parsed.detail
          : `请求失败 (${resp.status})`;
      throw new Error(msg);
    }
    return parsed as T;
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      throw new Error('云端请求超时，请检查网络连接');
    }
    throw err;
  } finally {
    clearTimeout(timer);
  }
}

export async function loginAccount(baseUrl: string, account: string, password: string) {
  return apiRequest<{ access_token: string; user: UserProfile }>(baseUrl, '/api/v1/auth/login', {
    method: 'POST',
    body: { account, password },
    timeoutMs: 20000,
  });
}

export async function registerAccount(
  baseUrl: string,
  username: string,
  email: string,
  password: string,
  targetExam: string
) {
  return apiRequest<{ access_token: string; user: UserProfile }>(baseUrl, '/api/v1/auth/register', {
    method: 'POST',
    body: { username, email, password, display_name: username, target_exam: targetExam },
    timeoutMs: 20000,
  });
}

export async function fetchMe(baseUrl: string, token: string) {
  return apiRequest<UserProfile>(baseUrl, '/api/v1/auth/me', { token, timeoutMs: 15000 });
}

export async function updateProfile(
  baseUrl: string,
  token: string,
  payload: Partial<Pick<UserProfile, 'exam_category' | 'target_school' | 'exam_target_date' | 'diorama_weather_mode' | 'display_name' | 'target_exam'>>
) {
  return apiRequest<{ status: string; user: UserProfile }>(baseUrl, '/api/v1/auth/profile', {
    method: 'PUT',
    token,
    body: payload,
    timeoutMs: 15000,
  });
}

export async function changeCredentials(
  baseUrl: string,
  token: string,
  oldPassword: string,
  newPassword: string,
  newUsername?: string,
  displayName?: string
) {
  return apiRequest<{ status: string; access_token: string; username: string; display_name: string }>(
    baseUrl,
    '/api/v1/auth/password',
    {
      method: 'PUT',
      token,
      body: {
        old_password: oldPassword,
        new_password: newPassword,
        new_username: newUsername || null,
        display_name: displayName || null,
      },
      timeoutMs: 20000,
    }
  );
}

export async function fetchExams(baseUrl: string): Promise<ExamPaper[]> {
  const data = await apiRequest<{ exams: ExamPaper[] }>(baseUrl, '/api/v1/exams', { timeoutMs: 30000 });
  return data.exams || [];
}

export async function importExamMarkdown(
  baseUrl: string,
  token: string,
  payload: { title: string; subject: string; year: number; markdown: string }
) {
  return apiRequest<{ exam_id: string; title: string; question_count: number }>(
    baseUrl,
    '/api/v1/exams/import/markdown',
    { method: 'POST', token, body: payload, timeoutMs: 30000 }
  );
}

export async function deleteExamPaper(baseUrl: string, token: string, examId: string) {
  return apiRequest<{ status: string; exam_id: string }>(
    baseUrl,
    `/api/v1/exams/${encodeURIComponent(examId)}`,
    { method: 'DELETE', token, timeoutMs: 20000 }
  );
}

export async function ocrExtractQuestion(
  baseUrl: string,
  token: string,
  imageBase64: string,
  subjectHint: string
) {
  return apiRequest<OcrExtractionResult>(baseUrl, '/api/v1/ai/ocr-extract', {
    method: 'POST',
    token,
    body: { image_base64: imageBase64, subject_hint: subjectHint },
    timeoutMs: 90000,
  });
}

export async function classifyAndCollectMistake(
  baseUrl: string,
  token: string,
  payload: {
    source_type: string;
    source_exam_id?: string | null;
    source_question_id?: string | null;
    subject: string;
    stem_latex: string;
    options?: string[];
    image_base64?: string | null;
    user_wrong_note?: string;
    correct_answer_latex?: string;
    hint_chapter?: string;
    hint_core_topic?: string;
    hint_pattern?: string;
  }
) {
  return apiRequest<CollectMistakeResponse>(baseUrl, '/api/v1/ai/classify-and-collect', {
    method: 'POST',
    token,
    body: payload,
    timeoutMs: 90000,
  });
}

export async function diagnoseMistake(
  baseUrl: string,
  token: string,
  payload: {
    mistake_id?: string;
    subject: string;
    stem_latex: string;
    specific_pattern: string;
    user_wrong_note: string;
  }
) {
  return apiRequest<DiagnosisResult>(baseUrl, '/api/v1/ai/diagnose', {
    method: 'POST',
    token,
    body: payload,
    timeoutMs: 90000,
  });
}

export async function generateVariant(
  baseUrl: string,
  token: string,
  payload: {
    subject: string;
    stem_latex: string;
    chapter: string;
    core_topic: string;
    specific_pattern: string;
  }
) {
  return apiRequest<VariantResult>(baseUrl, '/api/v1/ai/variant', {
    method: 'POST',
    token,
    body: payload,
    timeoutMs: 90000,
  });
}

export async function deleteMistake(
  baseUrl: string,
  token: string,
  mistakeId: string
) {
  return apiRequest<{ status: string; mistake_id: string }>(
    baseUrl,
    `/api/v1/mistakes/${encodeURIComponent(mistakeId)}`,
    { method: 'DELETE', token, timeoutMs: 20000 }
  );
}

export async function submitMistakeReview(
  baseUrl: string,
  token: string,
  mistakeId: string,
  rating: number,
  timeSpentSec = 60
) {
  return apiRequest<{ mistake: MistakeItem; interval_days: number; next_review_at: string }>(
    baseUrl,
    `/api/v1/mistakes/${encodeURIComponent(mistakeId)}/review`,
    { method: 'POST', token, body: { rating, time_spent_sec: timeSpentSec }, timeoutMs: 20000 }
  );
}

export async function updateTaxonomyNode(
  baseUrl: string,
  token: string,
  nodeId: string,
  payload: Partial<Pick<TaxonomyNode, 'chapter' | 'core_topic' | 'specific_pattern' | 'trap_summary'>>
) {
  return apiRequest<{ node: TaxonomyNode }>(
    baseUrl,
    `/api/v1/taxonomy/${encodeURIComponent(nodeId)}`,
    { method: 'PATCH', token, body: payload, timeoutMs: 20000 }
  );
}

export async function mergeTaxonomyNodes(
  baseUrl: string,
  token: string,
  sourceNodeId: string,
  targetNodeId: string
) {
  return apiRequest<{ merged_into: TaxonomyNode; moved_count: number }>(
    baseUrl,
    '/api/v1/taxonomy/merge',
    { method: 'POST', token, body: { source_node_id: sourceNodeId, target_node_id: targetNodeId }, timeoutMs: 20000 }
  );
}

export async function pushSync(
  baseUrl: string,
  token: string,
  payload: {
    taxonomy_nodes: TaxonomyNode[];
    mistakes: MistakeItem[];
    study_daily_stats: StudyDailyStat[];
    review_logs?: ReviewLogItem[];
    user_profile?: Partial<UserProfile>;
  }
) {
  return apiRequest<{
    server_time: string;
    upserted_nodes: number;
    upserted_mistakes: number;
    upserted_study_days: number;
  }>(baseUrl, '/api/v1/sync/push', { method: 'POST', token, body: payload, timeoutMs: 30000 });
}

export async function pullSync(baseUrl: string, token: string) {
  return apiRequest<{
    server_time: string;
    user_profile?: UserProfile;
    taxonomy_nodes: TaxonomyNode[];
    mistakes: MistakeItem[];
    study_daily_stats: StudyDailyStat[];
    review_logs?: ReviewLogItem[];
  }>(baseUrl, '/api/v1/sync/pull', { token, timeoutMs: 30000 });
}

export async function fetchAnnualReports(baseUrl: string, token: string): Promise<AnnualReport[]> {
  const data = await apiRequest<{ reports: AnnualReport[] }>(baseUrl, '/api/v1/annual-reports', {
    token,
    timeoutMs: 20000,
  });
  return data.reports || [];
}

export async function adminPublishAnnualReports(
  baseUrl: string,
  token: string,
  year: number,
  targetUsername?: string,
  month?: number
) {
  return apiRequest<{ year: number; month?: number; published_count: number; used_live_llm_count: number; message: string }>(
    baseUrl,
    month && month >= 1 ? '/api/v1/admin/monthly-reports/publish' : '/api/v1/admin/annual-reports/publish',
    {
      method: 'POST',
      token,
      body: { year, month: month && month >= 1 ? month : null, target_username: targetUsername || null },
      timeoutMs: 120000,
    }
  );
}

export async function getAdminLlmConfig(baseUrl: string, token: string) {
  return apiRequest<AdminDualLlmConfig>(baseUrl, '/api/v1/admin/llm-config', { token, timeoutMs: 15000 });
}

export async function updateAdminLlmConfig(
  baseUrl: string,
  token: string,
  payload: {
    ocr_base_url: string;
    ocr_api_key: string;
    ocr_model: string;
    ocr_thinking_level: string;
    ocr_include_in_chat?: boolean;
    ocr_model_description?: string;
    analysis_base_url: string;
    analysis_api_key: string;
    analysis_model: string;
    analysis_thinking_level: string;
    chat_base_url?: string;
    chat_api_key?: string;
    chat_models?: Array<{ model: string; label?: string; description?: string; thinking_level: string }>;
    tavily_api_key?: string;
  }
) {
  return apiRequest<Record<string, unknown>>(baseUrl, '/api/v1/admin/llm-config', {
    method: 'PUT',
    token,
    body: payload,
    timeoutMs: 20000,
  });
}

export async function fetchAdminLlmModels(
  baseUrl: string,
  token: string,
  channel: 'ocr' | 'analysis' | 'chat',
  baseUrlInput: string,
  apiKeyInput: string
) {
  return apiRequest<{ channel: string; base_url: string; models: string[] }>(
    baseUrl,
    '/api/v1/admin/llm-models',
    {
      method: 'POST',
      token,
      body: { channel, base_url: baseUrlInput, api_key: apiKeyInput },
      timeoutMs: 25000,
    }
  );
}

// ── AI Q&A Channel 3 + Optional Channel 1 Models, Modes & Cloud Chat History ──
export async function fetchChatModels(
  baseUrl: string,
  token: string
): Promise<{
  models: Array<{
    model: string;
    label: string;
    description: string;
    thinking_level: string;
    source_channel: 'chat' | 'ocr' | 'analysis';
  }>;
  default_model: string;
  channel_configured: boolean;
  web_search_enabled: boolean;
}> {
  return apiRequest<{
    models: Array<{
      model: string;
      label: string;
      description: string;
      thinking_level: string;
      source_channel: 'chat' | 'ocr' | 'analysis';
    }>;
    default_model: string;
    channel_configured: boolean;
    web_search_enabled: boolean;
  }>(baseUrl, '/api/v1/chat/models', { token, timeoutMs: 15000 });
}
export async function fetchChatPersonas(baseUrl: string, token: string, includeInactive = false): Promise<AiPersona[]> {
  const qs = includeInactive ? '?include_inactive=true' : '';
  const data = await apiRequest<{ personas: AiPersona[] }>(baseUrl, `/api/v1/chat/personas${qs}`, {
    token,
    timeoutMs: 15000,
  });
  return data.personas || [];
}

export async function adminCreatePersona(
  baseUrl: string,
  token: string,
  payload: Omit<AiPersona, 'id' | 'updated_at'>
) {
  return apiRequest<{ persona: AiPersona }>(baseUrl, '/api/v1/admin/personas', {
    method: 'POST',
    token,
    body: payload,
    timeoutMs: 20000,
  });
}

export async function adminUpdatePersona(
  baseUrl: string,
  token: string,
  personaId: string,
  payload: Omit<AiPersona, 'id' | 'updated_at'>
) {
  return apiRequest<{ persona: AiPersona }>(
    baseUrl,
    `/api/v1/admin/personas/${encodeURIComponent(personaId)}`,
    {
      method: 'PUT',
      token,
      body: payload,
      timeoutMs: 20000,
    }
  );
}

export async function adminDeletePersona(baseUrl: string, token: string, personaId: string) {
  return apiRequest<{ status: string }>(
    baseUrl,
    `/api/v1/admin/personas/${encodeURIComponent(personaId)}`,
    { method: 'DELETE', token, timeoutMs: 15000 }
  );
}

export async function fetchSandboxStatus(baseUrl: string, token: string): Promise<SandboxStatus> {
  return apiRequest<SandboxStatus>(baseUrl, '/api/v1/sandbox/status', {
    token,
    timeoutMs: 20000,
  });
}

export async function runAdminSandboxTest(baseUrl: string, token: string): Promise<SandboxTestResult> {
  return apiRequest<SandboxTestResult>(baseUrl, '/api/v1/admin/sandbox/test', {
    method: 'POST',
    token,
    body: {},
    timeoutMs: 45000,
  });
}

export async function fetchChatSessions(baseUrl: string, token: string): Promise<ChatSession[]> {
  const data = await apiRequest<{ sessions: ChatSession[] }>(baseUrl, '/api/v1/chat/sessions', {
    token,
    timeoutMs: 15000,
  });
  return data.sessions || [];
}

export async function createChatSession(
  baseUrl: string,
  token: string,
  payload: { title?: string; persona_id?: string | null } = {}
) {
  return apiRequest<{ session: ChatSession }>(baseUrl, '/api/v1/chat/sessions', {
    method: 'POST',
    token,
    body: payload,
    timeoutMs: 15000,
  });
}

export async function updateChatSession(
  baseUrl: string,
  token: string,
  sessionId: string,
  payload: { title?: string; pinned?: boolean; persona_id?: string | null }
) {
  return apiRequest<{ session: ChatSession }>(
    baseUrl,
    `/api/v1/chat/sessions/${encodeURIComponent(sessionId)}`,
    { method: 'PATCH', token, body: payload, timeoutMs: 15000 }
  );
}

export async function deleteChatSession(baseUrl: string, token: string, sessionId: string) {
  return apiRequest<{ status: string }>(
    baseUrl,
    `/api/v1/chat/sessions/${encodeURIComponent(sessionId)}`,
    { method: 'DELETE', token, timeoutMs: 15000 }
  );
}

export async function fetchChatMessages(baseUrl: string, token: string, sessionId: string) {
  return apiRequest<{ session: ChatSession; messages: ChatMessage[] }>(
    baseUrl,
    `/api/v1/chat/sessions/${encodeURIComponent(sessionId)}/messages`,
    { token, timeoutMs: 20000 }
  );
}

export async function sendChatMessage(
  baseUrl: string,
  token: string,
  sessionId: string,
  payload: {
    content: string;
    image_base64?: string | null;
    persona_id?: string | null;
    model_name?: string | null;
    source_channel?: 'chat' | 'ocr' | 'analysis' | null;
    enable_web_search?: boolean;
    channel_override?: 'chat' | 'analysis' | 'ocr' | null;
  }
) {
  return apiRequest<{
    session: ChatSession;
    user_message: ChatMessage;
    assistant_message: ChatMessage;
    used_live_llm: boolean;
  }>(baseUrl, `/api/v1/chat/sessions/${encodeURIComponent(sessionId)}/send`, {
    method: 'POST',
    token,
    body: payload,
    timeoutMs: 120000,
  });
}
