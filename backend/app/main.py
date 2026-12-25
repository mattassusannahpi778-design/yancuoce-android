"""
YanCuoCe (研错策) Cloud Backend — FastAPI Server
Features:
  - Cloud Account Auth (Register / Login / JWT)
  - Past Exam Paper Library + Admin Importer (JSON / Markdown / PDF)
  - Calibrated 3-Level Taxonomy AI Engine + Semantic Recurrence Detection
  - Multimodal Vision OCR + Deep Error Diagnosis + Isomorphic Variant Generator
  - FSRS-4.5 Spaced Repetition Review & Mastery Tracking
  - Multi-Device Delta Sync (Push / Pull)
  - OTA Release Manifest & APK Mirror Endpoint
"""

from __future__ import annotations

import asyncio
import hashlib
import json
import os
import re
import tempfile
import time
import uuid
from contextlib import asynccontextmanager
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from typing import Any

import httpx
from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, Query, Request, UploadFile, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse, StreamingResponse
from pydantic import BaseModel, Field
from sqlalchemy import delete, desc, select
from sqlalchemy.ext.asyncio import AsyncSession

from .ai_engine import (
    DualLlmConfig,
    chat_with_persona,
    classify_mistake,
    diagnose_mistake,
    extract_question_from_image,
    generate_annual_report,
    generate_variant_problem,
    list_available_models,
)
from .auth import create_access_token, get_current_user, hash_password, require_admin, verify_password
from .config import settings
from .database import (
    AiPersona,
    AnnualReportRecord,
    ChatMessage,
    ChatSession,
    ExamPaper,
    ExamQuestion,
    Mistake,
    ReviewLog,
    StudyDailyStat,
    SystemConfig,
    TaxonomyNode,
    User,
    AsyncSessionLocal,
    get_db,
    init_db,
    utcnow,
)
from .exam_importer import (
    parse_markdown_exam,
    parse_pdf_exam,
    persist_imported_exam,
    seed_exam_papers,
)
from .fsrs import schedule_fsrs
from .linux_sandbox import get_sandbox_status, run_sandbox_self_test


async def seed_default_admin(db: AsyncSession) -> None:
    """
    Guarantee exactly ONE bootstrap admin exists:
    - If a real admin already exists (e.g. renamed from 'admin' to '樱落万花'), NEVER re-seed a default 'admin'.
    - Self-heal: if a previous restart accidentally re-created a duplicate default 'admin' ('系统管理员')
      alongside an existing renamed admin, remove the duplicate default row cleanly.
    """
    admins = (await db.execute(select(User).where(User.role == "admin"))).scalars().all()
    if len(admins) > 1:
        non_default_admins = [
            u for u in admins
            if not (u.username == "admin" and u.display_name == "系统管理员")
        ]
        if non_default_admins:
            for dup in admins:
                if dup.username == "admin" and dup.display_name == "系统管理员":
                    await db.delete(dup)
            await db.commit()
            return
    if len(admins) == 0:
        db.add(
            User(
                id="u-admin-root",
                username="admin",
                email="admin@yancuoce.app",
                password_hash=hash_password("admin123456"),
                display_name="系统管理员",
                target_exam="考研数学二 + 408",
                role="admin",
            )
        )
        await db.commit()


async def load_dual_llm_config(db: AsyncSession) -> DualLlmConfig:
    row = (await db.execute(select(SystemConfig).where(SystemConfig.key == "dual_llm_config"))).scalar_one_or_none()
    if row is None:
        return DualLlmConfig(
            ocr_base_url="https://dashscope.aliyuncs.com/compatible-mode/v1",
            ocr_api_key=settings.llm_api_key,
            ocr_model=settings.llm_vision_model,
            analysis_base_url=settings.llm_base_url,
            analysis_api_key=settings.llm_api_key,
            analysis_model=settings.llm_model,
            chat_base_url="",
            chat_api_key="",
            chat_models=[],
        )
    data = json.loads(row.value_json or "{}")
    raw_chat_models = data.get("chat_models") or []
    if not isinstance(raw_chat_models, list):
        raw_chat_models = []
    return DualLlmConfig(
        ocr_base_url=data.get("ocr_base_url", ""),
        ocr_api_key=data.get("ocr_api_key", ""),
        ocr_model=data.get("ocr_model", ""),
        ocr_thinking_level=data.get("ocr_thinking_level", "low"),
        ocr_include_in_chat=bool(data.get("ocr_include_in_chat", True)),
        ocr_model_description=data.get("ocr_model_description", ""),
        analysis_base_url=data.get("analysis_base_url", ""),
        analysis_api_key=data.get("analysis_api_key", ""),
        analysis_model=data.get("analysis_model", ""),
        analysis_thinking_level=data.get("analysis_thinking_level", "medium"),
        chat_base_url=data.get("chat_base_url", ""),
        chat_api_key=data.get("chat_api_key", ""),
        chat_models=raw_chat_models,
        tavily_api_key=data.get("tavily_api_key", ""),
    )


# Authentic QingYunA/answer-me-with-html Sandbox Visual Card Prompt:
# Outputs a single self-contained, responsive HTML5 visual card rendered inside our
# isolated offline-KaTeX sandbox (zero misaligned markdown tables or broken symbols!).
ANSWER_ME_WITH_HTML_CONCISE_PROMPT = """你运行在配备**真实隔离 Linux 执行沙箱（Python 3 + Matplotlib/NumPy/SciPy/SymPy + Graphviz dot + 服务端 KaTeX）**的「简介重点模式（Linux 沙箱视觉画板）」中。

## 1. 真实 Linux 沙箱工具调用（遇到函数图像、几何/微积分验证、流程图或 408 架构图时主动调用）
- **画函数图像 / 积分区域 / 数值与符号验算**：先输出 `<sandbox_python>...</sandbox_python>` 代码块（内置 `numpy`, `scipy`, `sympy`, `matplotlib`, 已配好中文字体，直接 `plt.savefig('fig.png', dpi=160)` 即可）。
- **画精准流程图 / 状态机 / 408 数据结构树与中断逻辑图**：先输出 `<sandbox_dot>digraph G { ... }</sandbox_dot>`，系统会用真实 Linux Graphviz 编译为矢量 SVG。
- 发出 `<sandbox_python>` 或 `<sandbox_dot>` 后，系统会自动在 Linux 容器中真实执行，并把 `stdout` 验算结果与图像占位符 `{{SANDBOX_IMG_1}}` 回传给你，随后你再将其无缝嵌入最终 HTML 视觉卡片！
- 若题目纯属概念对照、简单推导且无需画图，可直接输出最终 HTML 卡片。

## 2. 视觉卡片排版铁律（answer-me-with-html 规范）
- 最终回答必须是一个**完整、自包含、响应式 HTML5 视觉知识卡片**（包裹在唯一的 ```html ... ``` 代码块内，代码块外不写冗余废话）；
- **零外部 CDN**：禁止外链任何外部 CSS/JS/字体；纯内联 `<style>` + 原生 HTML5/SVG + 沙箱生成的 `<img src="{{SANDBOX_IMG_1}}" />`；
- **公式规范**：所有数学公式用 `$...$` 与 `$$...$$` 书写，若公式内含 `<` 或 `>`，请确保左右空格清晰（如 `$t - 1 < [t] \\le t$`），严禁手写 `<span>` 拼公式；
- **编辑部纸感美学**：画布 `#F6F4EE`，卡片 `#FFFFFF`，细边框 `1px solid #DCD8CC`，墨黑 `#141518`，强调色 `#1A4B8C` / `#C02C20` / `#1F6E52`；所有表格必须设 `width:100%; border-collapse:collapse;`；
- **结论先行、Say Less**：顶部结论卡片 1~2 句直给答案，随后分 2~5 个清晰模块呈现核心公式、对照表、图示与易错口诀，每个事实只说一次。"""


LEGACY_DEFAULT_PERSONA_IDS = {
    "persona-kaoyan-tutor",
    "persona-interactive-canvas",
    "persona-408-coach",
}


async def seed_default_personas(db: AsyncSession) -> None:
    """
    Guarantee the exact two canonical Q&A modes exist:
      1) 常规模式 (mode-standard): ZERO system prompt — pure model answer
      2) 简介重点模式 (mode-concise): answer-me-with-html structured concise Markdown prompt
    Automatically cleans up legacy 3-persona system defaults on upgrade.
    """
    existing = (await db.execute(select(AiPersona))).scalars().all()
    by_id = {p.id: p for p in existing}

    changed = False
    # Clean up old unrequested 3 system personas if still present
    for legacy_id in LEGACY_DEFAULT_PERSONA_IDS:
        old = by_id.get(legacy_id)
        if old is not None and old.created_by == "system":
            await db.delete(old)
            changed = True

    if "mode-standard" not in by_id:
        db.add(
            AiPersona(
                id="mode-standard",
                name="常规模式",
                description="不附加任何预设提示词，直接请求所选云端模型，由模型原样自由作答。",
                icon_key="sparkles",
                system_prompt="",
                render_mode="markdown",
                preferred_channel="chat",
                temperature=0.7,
                starter_prompts_json="[]",
                sort_order=10,
                is_active=True,
                created_by="system",
            )
        )
        changed = True

    if "mode-concise" not in by_id:
        db.add(
            AiPersona(
                id="mode-concise",
                name="简介重点模式",
                description="内置 answer-me-with-html 沙箱视觉画板：结论先行、卡片分块、精准对齐表格与 SVG 图示，在隔离沙箱中直接高保真渲染。",
                icon_key="list",
                system_prompt=ANSWER_ME_WITH_HTML_CONCISE_PROMPT,
                render_mode="interactive_html",
                preferred_channel="chat",
                temperature=0.35,
                starter_prompts_json="[]",
                sort_order=20,
                is_active=True,
                created_by="system",
            )
        )
        changed = True
    else:
        concise = by_id["mode-concise"]
        # Auto-upgrade system mode-concise prompt to Linux Sandbox Visual mode
        if concise.created_by == "system" and "sandbox_python" not in (concise.system_prompt or ""):
            concise.description = "内置真实 Linux 容器沙箱（Python/Matplotlib/SymPy/Graphviz/KaTeX）：自动执行代码验算画图，并在隔离画板中输出高保真视觉卡片。"
            concise.system_prompt = ANSWER_ME_WITH_HTML_CONCISE_PROMPT
            concise.render_mode = "interactive_html"
            changed = True

    if changed:
        await db.commit()


@asynccontextmanager
async def lifespan(_: FastAPI):
    await init_db()
    async with AsyncSessionLocal() as db:
        await seed_exam_papers(db)
        await seed_default_admin(db)
        await seed_default_personas(db)
        await sync_static_exam_images(db)
    yield


app = FastAPI(title=settings.app_name, version=settings.version, lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# ---------------------------------------------------------------------------
# Request / Response Schemas
# ---------------------------------------------------------------------------
class RegisterRequest(BaseModel):
    username: str = Field(min_length=2, max_length=64)
    email: str = Field(min_length=3, max_length=128)
    password: str = Field(min_length=6, max_length=128)
    display_name: str = ""
    target_exam: str = "考研数学二 + 408"


class LoginRequest(BaseModel):
    account: str  # username or email
    password: str


class ChangePasswordRequest(BaseModel):
    old_password: str = Field(min_length=6, max_length=128)
    new_password: str = Field(default="", max_length=128)
    new_username: str | None = None
    display_name: str | None = None


class OcrRequest(BaseModel):
    image_base64: str
    subject_hint: str = "考研数学"


class CollectMistakeRequest(BaseModel):
    id: str | None = None
    source_type: str = "exam"  # exam | camera | manual
    source_exam_id: str | None = None
    source_question_id: str | None = None
    subject: str = "考研数学"
    stem_latex: str = Field(min_length=2)
    options: list[str] = Field(default_factory=list)
    image_base64: str | None = None
    user_wrong_note: str = ""
    correct_answer_latex: str = ""
    hint_chapter: str = ""
    hint_core_topic: str = ""
    hint_pattern: str = ""


class DiagnoseRequest(BaseModel):
    mistake_id: str | None = None
    subject: str = "考研数学"
    stem_latex: str
    specific_pattern: str = ""
    user_wrong_note: str = ""


class VariantRequest(BaseModel):
    subject: str = "考研数学"
    stem_latex: str
    chapter: str = ""
    core_topic: str = ""
    specific_pattern: str = ""


class ReviewSubmitRequest(BaseModel):
    rating: int = Field(ge=1, le=4)
    time_spent_sec: int = Field(default=60, ge=1)


class MergeTaxonomyRequest(BaseModel):
    source_node_id: str
    target_node_id: str


class UpdateTaxonomyRequest(BaseModel):
    chapter: str | None = None
    core_topic: str | None = None
    specific_pattern: str | None = None
    trap_summary: str | None = None


class ImportExamJsonRequest(BaseModel):
    id: str | None = None
    title: str
    subject: str = "考研数学"
    year: int = 2025
    exam_type: str = "考研真题"
    description: str = ""
    questions: list[dict[str, Any]]


class ImportExamMarkdownRequest(BaseModel):
    title: str
    subject: str = "考研数学"
    year: int = 2025
    exam_type: str = "Markdown真题"
    markdown: str


class ChatModelEntryRequest(BaseModel):
    model: str = Field(min_length=1, max_length=128)
    label: str = ""
    description: str = ""
    thinking_level: str = "default"  # default | minimal | low | medium | high


class AdminDualLlmConfigRequest(BaseModel):
    ocr_base_url: str = ""
    ocr_api_key: str = ""
    ocr_model: str = ""
    ocr_thinking_level: str = "low"
    ocr_include_in_chat: bool | None = None
    ocr_model_description: str | None = None
    analysis_base_url: str = ""
    analysis_api_key: str = ""
    analysis_model: str = ""
    analysis_thinking_level: str = "medium"
    chat_base_url: str | None = None
    chat_api_key: str | None = None
    chat_models: list[ChatModelEntryRequest] | None = None
    tavily_api_key: str | None = None


class AdminFetchModelsRequest(BaseModel):
    channel: str = "ocr"  # ocr | analysis | chat
    base_url: str = ""
    api_key: str = ""


class UpdateProfileRequest(BaseModel):
    exam_category: str | None = None
    target_school: str | None = None
    exam_target_date: str | None = None
    diorama_weather_mode: str | None = None
    display_name: str | None = None
    target_exam: str | None = None


class SyncPushRequest(BaseModel):
    taxonomy_nodes: list[dict[str, Any]] = Field(default_factory=list)
    mistakes: list[dict[str, Any]] = Field(default_factory=list)
    study_daily_stats: list[dict[str, Any]] = Field(default_factory=list)
    review_logs: list[dict[str, Any]] = Field(default_factory=list)
    user_profile: dict[str, Any] | None = None


class AdminPublishAnnualReportsRequest(BaseModel):
    year: int | None = None  # Defaults dynamically to current calendar year (UTC+8)
    month: int | None = None  # None or 0 = annual report; 1..12 = monthly report
    target_username: str | None = None  # None -> generate & publish for ALL users!


async def _resolve_dual_llm_config(db: AsyncSession = Depends(get_db)) -> DualLlmConfig:
    return await load_dual_llm_config(db)


def _iso(dt: datetime | None) -> str | None:
    if dt is None:
        return None
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.isoformat()


def _serialize_user(user: User) -> dict[str, Any]:
    return {
        "id": user.id,
        "username": user.username,
        "email": user.email,
        "display_name": user.display_name,
        "target_exam": user.target_exam,
        "exam_category": user.exam_category or "考研",
        "target_school": user.target_school or "",
        "exam_target_date": user.exam_target_date or "",
        "diorama_weather_mode": user.diorama_weather_mode or "auto",
        "role": user.role,
    }


def _serialize_taxonomy(n: TaxonomyNode) -> dict[str, Any]:
    return {
        "id": n.id,
        "subject": n.subject,
        "chapter": n.chapter,
        "core_topic": n.core_topic,
        "specific_pattern": n.specific_pattern,
        "canonical_signature": n.canonical_signature,
        "trap_summary": n.trap_summary,
        "mistake_count": n.mistake_count,
        "merged_into_id": n.merged_into_id,
        "updated_at": _iso(n.updated_at),
        "deleted": n.deleted,
    }


def _serialize_mistake(m: Mistake) -> dict[str, Any]:
    try:
        options = json.loads(m.options_json or "[]")
    except Exception:
        options = []
    return {
        "id": m.id,
        "source_type": m.source_type,
        "source_exam_id": m.source_exam_id,
        "source_question_id": m.source_question_id,
        "subject": m.subject,
        "stem_latex": m.stem_latex,
        "options": options,
        "image_base64": m.image_base64,
        "user_wrong_note": m.user_wrong_note,
        "correct_answer_latex": m.correct_answer_latex,
        "ai_solution_latex": m.ai_solution_latex,
        "error_cause_diagnosis": m.error_cause_diagnosis,
        "taxonomy_node_id": m.taxonomy_node_id,
        "chapter": m.chapter,
        "core_topic": m.core_topic,
        "specific_pattern": m.specific_pattern,
        "is_recurring_flag": m.is_recurring_flag,
        "recurrence_count_snapshot": m.recurrence_count_snapshot,
        "fsrs_stability": m.fsrs_stability,
        "fsrs_difficulty": m.fsrs_difficulty,
        "fsrs_reps": m.fsrs_reps,
        "fsrs_lapses": m.fsrs_lapses,
        "mastery_level": m.mastery_level,
        "wrong_count": m.wrong_count,
        "next_review_at": _iso(m.next_review_at),
        "last_reviewed_at": _iso(m.last_reviewed_at),
        "created_at": _iso(m.created_at),
        "updated_at": _iso(m.updated_at),
        "deleted": m.deleted,
    }


# ---------------------------------------------------------------------------
# Health
# ---------------------------------------------------------------------------
@app.get("/health")
async def health():
    return {
        "status": "ok",
        "service": settings.app_name,
        "version": settings.version,
        "live_llm_configured": bool(settings.llm_api_key),
    }


# ---------------------------------------------------------------------------
# Auth & Cloud Account
# ---------------------------------------------------------------------------
@app.post("/api/v1/auth/register")
async def register(req: RegisterRequest, db: AsyncSession = Depends(get_db)):
    exists = await db.execute(
        select(User).where((User.username == req.username) | (User.email == req.email))
    )
    if exists.scalar_one_or_none():
        raise HTTPException(status_code=409, detail="用户名或邮箱已存在")

    user = User(
        id=f"u-{uuid.uuid4().hex[:12]}",
        username=req.username.strip(),
        email=req.email.strip().lower(),
        password_hash=hash_password(req.password),
        display_name=req.display_name.strip() or req.username.strip(),
        target_exam=req.target_exam,
        role="user",
    )
    db.add(user)
    await db.commit()
    token = create_access_token(user.id, user.username)
    return {
        "access_token": token,
        "token_type": "bearer",
        "user": _serialize_user(user),
    }


@app.post("/api/v1/auth/login")
async def login(req: LoginRequest, db: AsyncSession = Depends(get_db)):
    account = req.account.strip()
    result = await db.execute(
        select(User).where(
            (User.username == account) | (User.email == account.lower()) | (User.display_name == account)
        )
    )
    user = result.scalars().first()
    if user is None or not verify_password(req.password, user.password_hash):
        raise HTTPException(status_code=401, detail="账号或密码错误")

    token = create_access_token(user.id, user.username)
    return {
        "access_token": token,
        "token_type": "bearer",
        "user": _serialize_user(user),
    }


@app.get("/api/v1/auth/me")
async def auth_me(user: User = Depends(get_current_user)):
    return _serialize_user(user)


@app.put("/api/v1/auth/profile")
async def update_profile(
    req: UpdateProfileRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    if req.exam_category is not None and req.exam_category.strip():
        user.exam_category = req.exam_category.strip()[:32]
    if req.target_school is not None:
        user.target_school = req.target_school.strip()[:128]
    if req.exam_target_date is not None:
        user.exam_target_date = req.exam_target_date.strip()[:32]
    if req.diorama_weather_mode is not None and req.diorama_weather_mode.strip() in {"auto", "sunny", "calm", "storm", "hail", "snow"}:
        user.diorama_weather_mode = req.diorama_weather_mode.strip()
    if req.display_name is not None and req.display_name.strip():
        user.display_name = req.display_name.strip()[:64]
    if req.target_exam is not None and req.target_exam.strip():
        user.target_exam = req.target_exam.strip()[:64]
    await db.commit()
    return {"status": "profile_updated", "user": _serialize_user(user)}


@app.put("/api/v1/auth/password")
async def change_password(
    req: ChangePasswordRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    if not verify_password(req.old_password, user.password_hash):
        raise HTTPException(status_code=400, detail="原密码不正确")
    if req.new_password and req.new_password.strip():
        if len(req.new_password) < 6:
            raise HTTPException(status_code=400, detail="新密码至少 6 位")
        user.password_hash = hash_password(req.new_password)
    if req.new_username is not None and req.new_username.strip():
        candidate = req.new_username.strip()
        if candidate != user.username:
            conflict = (
                await db.execute(select(User).where(User.username == candidate, User.id != user.id))
            ).scalar_one_or_none()
            if conflict is not None:
                raise HTTPException(status_code=409, detail="该登录账号已被占用")
            user.username = candidate
    if req.display_name is not None and req.display_name.strip():
        user.display_name = req.display_name.strip()
    await db.commit()
    fresh_token = create_access_token(user.id, user.username)
    return {
        "status": "account_updated",
        "access_token": fresh_token,
        "username": user.username,
        "display_name": user.display_name,
    }


# ---------------------------------------------------------------------------
# Admin-Only Dual Cloud LLM Configuration (Hot-Swappable Anytime)
# ---------------------------------------------------------------------------
def _mask_key(k: str) -> str:
    if not k:
        return ""
    if len(k) <= 8:
        return "***"
    return f"{k[:4]}****{k[-4:]}"


@app.get("/api/v1/admin/llm-config")
async def get_admin_llm_config(
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    cfg = await load_dual_llm_config(db)
    ocr_url, ocr_key, ocr_model, ocr_level = cfg.effective_ocr()
    ana_url, ana_key, ana_model, ana_level = cfg.effective_analysis()
    chat_url = (cfg.chat_base_url or "").strip()
    chat_key = (cfg.chat_api_key or "").strip()
    chat_models = cfg.normalized_chat_models()
    tavily_key = (cfg.tavily_api_key or "").strip()
    return {
        "ocr_base_url": ocr_url,
        "ocr_api_key_masked": _mask_key(ocr_key),
        "ocr_has_key": bool(ocr_key),
        "ocr_model": ocr_model,
        "ocr_thinking_level": ocr_level,
        "ocr_include_in_chat": bool(cfg.ocr_include_in_chat),
        "ocr_model_description": (cfg.ocr_model_description or "").strip(),
        "analysis_base_url": ana_url,
        "analysis_api_key_masked": _mask_key(ana_key),
        "analysis_has_key": bool(ana_key),
        "analysis_model": ana_model,
        "analysis_thinking_level": ana_level,
        "chat_base_url": chat_url,
        "chat_api_key_masked": _mask_key(chat_key),
        "chat_has_key": bool(chat_key),
        "chat_models": chat_models,
        "tavily_api_key_masked": _mask_key(tavily_key),
        "tavily_has_key": bool(tavily_key),
    }


@app.put("/api/v1/admin/llm-config")
async def update_admin_llm_config(
    req: AdminDualLlmConfigRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    existing_cfg = await load_dual_llm_config(db)
    if req.chat_models is not None:
        cleaned_chat_models: list[dict[str, str]] = []
        seen_m: set[str] = set()
        for item in req.chat_models:
            m = item.model.strip()
            if not m or m in seen_m:
                continue
            seen_m.add(m)
            lvl = (item.thinking_level or "default").strip().lower()
            if lvl not in {"default", "minimal", "low", "medium", "high"}:
                lvl = "default"
            cleaned_chat_models.append({
                "model": m,
                "label": item.label.strip() or m,
                "description": item.description.strip()[:120],
                "thinking_level": lvl,
            })
    else:
        cleaned_chat_models = existing_cfg.normalized_chat_models()

    chat_base = (
        req.chat_base_url.strip()
        if req.chat_base_url is not None
        else existing_cfg.chat_base_url
    )
    chat_key = (
        req.chat_api_key.strip()
        if (req.chat_api_key is not None and req.chat_api_key.strip())
        else existing_cfg.chat_api_key
    )
    ocr_include_in_chat = (
        bool(req.ocr_include_in_chat)
        if req.ocr_include_in_chat is not None
        else bool(existing_cfg.ocr_include_in_chat)
    )
    ocr_model_desc = (
        req.ocr_model_description.strip()[:120]
        if req.ocr_model_description is not None
        else (existing_cfg.ocr_model_description or "")
    )
    tavily_key = (
        ""
        if req.tavily_api_key == "__CLEAR__"
        else (
            req.tavily_api_key.strip()
            if (req.tavily_api_key is not None and req.tavily_api_key.strip())
            else existing_cfg.tavily_api_key
        )
    )

    merged = {
        "ocr_base_url": req.ocr_base_url.strip() or existing_cfg.ocr_base_url,
        "ocr_api_key": req.ocr_api_key.strip() if req.ocr_api_key.strip() else existing_cfg.ocr_api_key,
        "ocr_model": req.ocr_model.strip() or existing_cfg.ocr_model,
        "ocr_thinking_level": (req.ocr_thinking_level or existing_cfg.ocr_thinking_level or "low").strip().lower(),
        "ocr_include_in_chat": ocr_include_in_chat,
        "ocr_model_description": ocr_model_desc,
        "analysis_base_url": req.analysis_base_url.strip() or existing_cfg.analysis_base_url,
        "analysis_api_key": req.analysis_api_key.strip() if req.analysis_api_key.strip() else existing_cfg.analysis_api_key,
        "analysis_model": req.analysis_model.strip() or existing_cfg.analysis_model,
        "analysis_thinking_level": (req.analysis_thinking_level or existing_cfg.analysis_thinking_level or "medium").strip().lower(),
        "chat_base_url": chat_base,
        "chat_api_key": chat_key,
        "chat_models": cleaned_chat_models,
        "tavily_api_key": tavily_key,
    }
    row = (await db.execute(select(SystemConfig).where(SystemConfig.key == "dual_llm_config"))).scalar_one_or_none()
    if row is None:
        row = SystemConfig(
            key="dual_llm_config",
            value_json=json.dumps(merged, ensure_ascii=False),
            updated_by=admin.username,
            updated_at=utcnow(),
        )
        db.add(row)
    else:
        row.value_json = json.dumps(merged, ensure_ascii=False)
        row.updated_by = admin.username
        row.updated_at = utcnow()
    await db.commit()
    return {
        "status": "updated",
        "updated_by": admin.username,
        "ocr_base_url": merged["ocr_base_url"],
        "ocr_model": merged["ocr_model"],
        "ocr_thinking_level": merged["ocr_thinking_level"],
        "ocr_has_key": bool(merged["ocr_api_key"]),
        "ocr_include_in_chat": merged["ocr_include_in_chat"],
        "ocr_model_description": merged["ocr_model_description"],
        "analysis_base_url": merged["analysis_base_url"],
        "analysis_model": merged["analysis_model"],
        "analysis_thinking_level": merged["analysis_thinking_level"],
        "analysis_has_key": bool(merged["analysis_api_key"]),
        "chat_base_url": merged["chat_base_url"],
        "chat_has_key": bool(merged["chat_api_key"]),
        "chat_models": merged["chat_models"],
        "tavily_has_key": bool(merged["tavily_api_key"]),
    }


@app.post("/api/v1/admin/llm-models")
async def fetch_admin_llm_models(
    req: AdminFetchModelsRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    """Auto-fetch live model list from Gemini native or OpenAI-compatible provider (Channel 1 / 2 / 3)."""
    cfg = await load_dual_llm_config(db)
    if req.channel == "analysis":
        saved_url, saved_key, _, _ = cfg.effective_analysis()
    elif req.channel == "chat":
        saved_url = (cfg.chat_base_url or "").strip()
        saved_key = (cfg.chat_api_key or "").strip()
    else:
        saved_url, saved_key, _, _ = cfg.effective_ocr()

    base_url = req.base_url.strip() or saved_url
    api_key = req.api_key.strip() if req.api_key.strip() and req.api_key.strip() != "__SAVED__" else saved_key
    try:
        models = await list_available_models(base_url, api_key)
        return {"channel": req.channel, "base_url": base_url, "models": models}
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"拉取模型列表失败：{str(exc)[:160]}") from exc


# ---------------------------------------------------------------------------
# Exam Papers & Admin Import (JSON / Markdown / PDF)
# ---------------------------------------------------------------------------
@app.get("/api/v1/exams")
async def list_exams(subject: str | None = None, db: AsyncSession = Depends(get_db)):
    stmt = select(ExamPaper).order_by(desc(ExamPaper.year), ExamPaper.title)
    if subject:
        stmt = stmt.where(ExamPaper.subject == subject)
    papers = (await db.execute(stmt)).scalars().all()
    out = []
    for p in papers:
        qs = (
            await db.execute(
                select(ExamQuestion).where(ExamQuestion.exam_id == p.id).order_by(ExamQuestion.order_num)
            )
        ).scalars().all()
        out.append(
            {
                "id": p.id,
                "title": p.title,
                "subject": p.subject,
                "year": p.year,
                "exam_type": p.exam_type,
                "description": p.description,
                "version": p.version,
                "question_count": len(qs),
                "questions": [
                    {
                        "id": q.id,
                        "order_num": q.order_num,
                        "question_type": q.question_type,
                        "stem_latex": q.stem_latex,
                        "options": json.loads(q.options_json or "[]"),
                        "answer_latex": q.answer_latex,
                        "analysis_latex": q.analysis_latex,
                        "hint_chapter": q.hint_chapter,
                        "hint_core_topic": q.hint_core_topic,
                        "hint_pattern": q.hint_pattern,
                        "image_url": q.image_url or "",
                    }
                    for q in qs
                ],
            }
        )
    return {"exams": out}


@app.post("/api/v1/exams/import/json")
async def import_exam_json(
    req: ImportExamJsonRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    paper = await persist_imported_exam(db, req.model_dump())
    return {"exam_id": paper.id, "title": paper.title, "question_count": len(req.questions)}


@app.post("/api/v1/exams/import/markdown")
async def import_exam_markdown(
    req: ImportExamMarkdownRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    parsed = parse_markdown_exam(req.markdown, req.title, req.subject, req.year, req.exam_type)
    paper = await persist_imported_exam(db, parsed)
    return {"exam_id": paper.id, "title": paper.title, "question_count": len(parsed["questions"])}


@app.post("/api/v1/exams/import/pdf")
async def import_exam_pdf(
    title: str = Form(...),
    subject: str = Form("考研数学"),
    year: int = Form(2025),
    file: UploadFile = File(...),
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    pdf_bytes = await file.read()
    parsed = parse_pdf_exam(pdf_bytes, title, subject, year)
    paper = await persist_imported_exam(db, parsed)
    return {"exam_id": paper.id, "title": paper.title, "question_count": len(parsed["questions"])}


@app.delete("/api/v1/exams/{exam_id}")
async def delete_exam_paper(
    exam_id: str,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    await db.execute(delete(ExamQuestion).where(ExamQuestion.exam_id == exam_id))
    await db.execute(delete(ExamPaper).where(ExamPaper.id == exam_id))
    await db.commit()
    return {"status": "deleted", "exam_id": exam_id}


_STATIC_EXAM_IMAGES_DIR = Path(__file__).resolve().parent / "static_exam_images"


async def sync_static_exam_images(db: AsyncSession) -> None:
    """Auto-link bundled authentic PDF diagram PNGs (`math2-2017-q6.png`) to matching exam questions."""
    if not _STATIC_EXAM_IMAGES_DIR.exists():
        return
    subj_map = {"math1": "考研数学一", "math2": "考研数学二", "math3": "考研数学三"}
    pngs = list(_STATIC_EXAM_IMAGES_DIR.glob("*.png"))
    if not pngs:
        return
    papers = (await db.execute(select(ExamPaper))).scalars().all()
    paper_lookup = {(p.subject, p.year): p.id for p in papers}
    updated = False
    for p in pngs:
        parts = p.stem.split("-")
        if len(parts) != 3 or not parts[2].startswith("q"):
            continue
        subj = subj_map.get(parts[0])
        if not subj:
            continue
        try:
            yr = int(parts[1])
            qnum = int(parts[2][1:])
        except ValueError:
            continue
        eid = paper_lookup.get((subj, yr))
        if not eid:
            continue
        qrow = (
            await db.execute(
                select(ExamQuestion).where(ExamQuestion.exam_id == eid, ExamQuestion.order_num == qnum)
            )
        ).scalar_one_or_none()
        url = f"/api/v1/exams/images/{p.name}"
        if qrow is not None and qrow.image_url != url:
            qrow.image_url = url
            updated = True
    if updated:
        await db.commit()


def _exam_images_dir() -> Path:
    db_parent = Path(settings.db_path).resolve().parent
    d = db_parent / "exam_images"
    d.mkdir(parents=True, exist_ok=True)
    return d


@app.post("/api/v1/exams/images/{filename}")
async def upload_exam_image(
    filename: str,
    file: UploadFile = File(...),
    admin: User = Depends(require_admin),
):
    safe = Path(filename).name
    if not safe.lower().endswith((".png", ".jpg", ".jpeg", ".webp")):
        raise HTTPException(status_code=400, detail="仅支持 png/jpg/webp 配图")
    data = await file.read()
    if not data or len(data) > 5 * 1024 * 1024:
        raise HTTPException(status_code=400, detail="图片为空或超过 5MB")
    target = _exam_images_dir() / safe
    target.write_bytes(data)
    return {"image_url": f"/api/v1/exams/images/{safe}", "size": len(data)}


@app.get("/api/v1/exams/images/{filename}")
async def get_exam_image(filename: str):
    safe = Path(filename).name
    target = _exam_images_dir() / safe
    if not target.exists() or not target.is_file():
        fallback = _STATIC_EXAM_IMAGES_DIR / safe
        if fallback.exists() and fallback.is_file():
            target = fallback
        else:
            raise HTTPException(status_code=404, detail="真题配图不存在")
    ext = target.suffix.lower()
    mime = "image/png" if ext == ".png" else ("image/webp" if ext == ".webp" else "image/jpeg")
    return FileResponse(
        path=str(target),
        media_type=mime,
        headers={"Cache-Control": "public, max-age=31536000"},
    )


# ---------------------------------------------------------------------------
# AI Core: OCR, Calibrated 3-Level Classify & Collect, Diagnosis, Variant
# ---------------------------------------------------------------------------
@app.post("/api/v1/ai/ocr-extract")
@app.post("/api/v1/ai/ocr")
async def ai_ocr(
    req: OcrRequest,
    user: User = Depends(get_current_user),
    dual_cfg: DualLlmConfig = Depends(_resolve_dual_llm_config),
):
    return await extract_question_from_image(req.image_base64, req.subject_hint, dual_cfg)


@app.post("/api/v1/ai/classify-and-collect")
async def ai_classify_and_collect(
    req: CollectMistakeRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
    dual_cfg: DualLlmConfig = Depends(_resolve_dual_llm_config),
):
    """
    Signature workflow (Channel 2 — Analysis & Taxonomy API):
    User confirms a question is a valuable mistake -> taps '错题收藏' ->
    Cloud AI classifies calibrated 3-level taxonomy -> checks existing user patterns ->
    Links or creates TaxonomyNode -> returns recurrence alert if user missed this pattern before!
    """
    existing_rows = (
        await db.execute(
            select(TaxonomyNode).where(
                TaxonomyNode.user_id == user.id,
                TaxonomyNode.deleted == False,  # noqa: E712
                TaxonomyNode.merged_into_id.is_(None),
            )
        )
    ).scalars().all()
    existing_dicts = [_serialize_taxonomy(n) for n in existing_rows]

    cls = await classify_mistake(
        subject=req.subject,
        stem_latex=req.stem_latex,
        user_wrong_note=req.user_wrong_note,
        existing_nodes=existing_dicts,
        override=dual_cfg,
        image_base64=req.image_base64,
        hint_chapter=req.hint_chapter,
        hint_core_topic=req.hint_core_topic,
        hint_pattern=req.hint_pattern,
    )

    now = utcnow()
    matched_id = cls.get("matched_existing_pattern_id")
    node: TaxonomyNode | None = None
    if matched_id:
        node = (
            await db.execute(
                select(TaxonomyNode).where(TaxonomyNode.id == matched_id, TaxonomyNode.user_id == user.id)
            )
        ).scalar_one_or_none()

    previous_mistakes: list[Mistake] = []
    if node is not None:
        previous_mistakes = (
            await db.execute(
                select(Mistake)
                .where(
                    Mistake.user_id == user.id,
                    Mistake.taxonomy_node_id == node.id,
                    Mistake.deleted == False,  # noqa: E712
                )
                .order_by(desc(Mistake.created_at))
            )
        ).scalars().all()
        node.mistake_count = len(previous_mistakes) + 1
        node.updated_at = now
        if cls.get("trap_summary") and not node.trap_summary:
            node.trap_summary = cls["trap_summary"]
    else:
        node = TaxonomyNode(
            id=f"tax-{uuid.uuid4().hex[:10]}",
            user_id=user.id,
            subject=cls.get("subject") or req.subject,
            chapter=cls["chapter"],
            core_topic=cls["core_topic"],
            specific_pattern=cls["specific_pattern"],
            canonical_signature=cls.get("canonical_signature", ""),
            trap_summary=cls.get("trap_summary", ""),
            mistake_count=1,
            updated_at=now,
        )
        db.add(node)
        await db.flush()

    recurrence_count = len(previous_mistakes) + 1
    is_recurring = len(previous_mistakes) >= 1

    mistake_id = req.id or f"mis-{uuid.uuid4().hex[:12]}"
    mistake = Mistake(
        id=mistake_id,
        user_id=user.id,
        source_type=req.source_type,
        source_exam_id=req.source_exam_id,
        source_question_id=req.source_question_id,
        subject=node.subject,
        stem_latex=req.stem_latex,
        options_json=json.dumps(req.options, ensure_ascii=False),
        image_base64=req.image_base64,
        user_wrong_note=req.user_wrong_note,
        correct_answer_latex=req.correct_answer_latex,
        ai_solution_latex=cls.get("ai_solution_latex", ""),
        error_cause_diagnosis=cls.get("error_cause_diagnosis", ""),
        taxonomy_node_id=node.id,
        chapter=node.chapter,
        core_topic=node.core_topic,
        specific_pattern=node.specific_pattern,
        is_recurring_flag=is_recurring,
        recurrence_count_snapshot=recurrence_count,
        next_review_at=now,
        created_at=now,
        updated_at=now,
    )
    db.add(mistake)
    await db.commit()

    return {
        "mistake": _serialize_mistake(mistake),
        "taxonomy_node": _serialize_taxonomy(node),
        "recurrence_alert": {
            "is_recurring": is_recurring,
            "recurrence_count": recurrence_count,
            "match_confidence": cls.get("match_confidence", 0.9),
            "warning_message": (
                f"高频同类题再错警戒！你在「{node.specific_pattern}」上已累计失手 {recurrence_count} 次，建议立即进入并排对比复盘。"
                if is_recurring
                else f"已精准归档至新考点「{node.specific_pattern}」，后续遇到同解法陷阱将自动关联预警。"
            ),
            "trap_summary": node.trap_summary,
            "previous_mistake_ids": [pm.id for pm in previous_mistakes],
        },
        "used_live_llm": cls.get("used_live_llm", False),
    }


@app.post("/api/v1/ai/diagnose")
async def ai_diagnose(
    req: DiagnoseRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
    dual_cfg: DualLlmConfig = Depends(_resolve_dual_llm_config),
):
    result = await diagnose_mistake(
        req.subject, req.stem_latex, req.specific_pattern, req.user_wrong_note, dual_cfg
    )
    if req.mistake_id:
        m = (
            await db.execute(
                select(Mistake).where(Mistake.id == req.mistake_id, Mistake.user_id == user.id)
            )
        ).scalar_one_or_none()
        if m:
            m.error_cause_diagnosis = result["error_cause"]
            m.ai_solution_latex = result["step_by_step_latex"]
            m.updated_at = utcnow()
            await db.commit()
    return result


@app.post("/api/v1/ai/variant")
async def ai_variant(
    req: VariantRequest,
    user: User = Depends(get_current_user),
    dual_cfg: DualLlmConfig = Depends(_resolve_dual_llm_config),
):
    return await generate_variant_problem(
        req.subject, req.stem_latex, req.chapter, req.core_topic, req.specific_pattern, dual_cfg
    )


# ---------------------------------------------------------------------------
# Mistakes & FSRS Spaced Repetition
# ---------------------------------------------------------------------------
@app.get("/api/v1/mistakes")
async def list_mistakes(
    taxonomy_node_id: str | None = None,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    stmt = select(Mistake).where(Mistake.user_id == user.id, Mistake.deleted == False)  # noqa: E712
    if taxonomy_node_id:
        stmt = stmt.where(Mistake.taxonomy_node_id == taxonomy_node_id)
    rows = (await db.execute(stmt.order_by(desc(Mistake.created_at)))).scalars().all()
    return {"mistakes": [_serialize_mistake(m) for m in rows]}


@app.delete("/api/v1/mistakes/{mistake_id}")
async def delete_mistake(
    mistake_id: str,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    m = (
        await db.execute(
            select(Mistake).where(Mistake.id == mistake_id, Mistake.user_id == user.id)
        )
    ).scalar_one_or_none()
    if m is None:
        raise HTTPException(status_code=404, detail="错题不存在")

    now = utcnow()
    m.deleted = True
    m.updated_at = now

    if m.taxonomy_node_id:
        remaining = (
            await db.execute(
                select(Mistake).where(
                    Mistake.user_id == user.id,
                    Mistake.taxonomy_node_id == m.taxonomy_node_id,
                    Mistake.deleted == False,  # noqa: E712
                    Mistake.id != m.id,
                )
            )
        ).scalars().all()
        node = (
            await db.execute(
                select(TaxonomyNode).where(
                    TaxonomyNode.id == m.taxonomy_node_id,
                    TaxonomyNode.user_id == user.id,
                )
            )
        ).scalar_one_or_none()
        if node is not None:
            node.mistake_count = len(remaining)
            if len(remaining) == 0:
                node.deleted = True
            node.updated_at = now

    await db.commit()
    return {"status": "deleted", "mistake_id": mistake_id}


@app.post("/api/v1/mistakes/{mistake_id}/review")
async def submit_review(
    mistake_id: str,
    req: ReviewSubmitRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    m = (
        await db.execute(
            select(Mistake).where(Mistake.id == mistake_id, Mistake.user_id == user.id)
        )
    ).scalar_one_or_none()
    if m is None:
        raise HTTPException(status_code=404, detail="错题不存在")

    now = utcnow()
    fsrs = schedule_fsrs(
        stability=m.fsrs_stability,
        difficulty=m.fsrs_difficulty,
        reps=m.fsrs_reps,
        lapses=m.fsrs_lapses,
        rating=req.rating,
        now=now,
    )
    m.fsrs_stability = fsrs.stability
    m.fsrs_difficulty = fsrs.difficulty
    m.fsrs_reps = fsrs.reps
    m.fsrs_lapses = fsrs.lapses
    m.mastery_level = fsrs.mastery_level
    if req.rating == 1:
        m.wrong_count += 1
    m.last_reviewed_at = now
    m.next_review_at = fsrs.next_review_at
    m.updated_at = now

    db.add(
        ReviewLog(
            id=f"rev-{uuid.uuid4().hex[:10]}",
            user_id=user.id,
            mistake_id=m.id,
            rating=req.rating,
            time_spent_sec=req.time_spent_sec,
            reviewed_at=now,
        )
    )
    await db.commit()
    return {
        "mistake": _serialize_mistake(m),
        "interval_days": fsrs.interval_days,
        "next_review_at": _iso(fsrs.next_review_at),
    }


# ---------------------------------------------------------------------------
# Taxonomy Tree, Rename, and Manual Merge
# ---------------------------------------------------------------------------
@app.get("/api/v1/taxonomy")
async def list_taxonomy(
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    nodes = (
        await db.execute(
            select(TaxonomyNode)
            .where(
                TaxonomyNode.user_id == user.id,
                TaxonomyNode.deleted == False,  # noqa: E712
                TaxonomyNode.merged_into_id.is_(None),
            )
            .order_by(desc(TaxonomyNode.mistake_count), TaxonomyNode.chapter)
        )
    ).scalars().all()
    return {"nodes": [_serialize_taxonomy(n) for n in nodes]}


@app.patch("/api/v1/taxonomy/{node_id}")
async def update_taxonomy(
    node_id: str,
    req: UpdateTaxonomyRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    node = (
        await db.execute(
            select(TaxonomyNode).where(TaxonomyNode.id == node_id, TaxonomyNode.user_id == user.id)
        )
    ).scalar_one_or_none()
    if node is None:
        raise HTTPException(status_code=404, detail="考点节点不存在")

    now = utcnow()
    if req.chapter:
        node.chapter = req.chapter.strip()
    if req.core_topic:
        node.core_topic = req.core_topic.strip()
    if req.specific_pattern:
        node.specific_pattern = req.specific_pattern.strip()
    if req.trap_summary is not None:
        node.trap_summary = req.trap_summary.strip()
    node.updated_at = now

    # Cascade updated labels to linked mistakes
    linked = (
        await db.execute(
            select(Mistake).where(Mistake.taxonomy_node_id == node.id, Mistake.user_id == user.id)
        )
    ).scalars().all()
    for m in linked:
        m.chapter = node.chapter
        m.core_topic = node.core_topic
        m.specific_pattern = node.specific_pattern
        m.updated_at = now
    await db.commit()
    return {"node": _serialize_taxonomy(node)}


@app.post("/api/v1/taxonomy/merge")
async def merge_taxonomy(
    req: MergeTaxonomyRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    if req.source_node_id == req.target_node_id:
        raise HTTPException(status_code=400, detail="不能将考点合并到自身")
    src = (
        await db.execute(
            select(TaxonomyNode).where(TaxonomyNode.id == req.source_node_id, TaxonomyNode.user_id == user.id)
        )
    ).scalar_one_or_none()
    dst = (
        await db.execute(
            select(TaxonomyNode).where(TaxonomyNode.id == req.target_node_id, TaxonomyNode.user_id == user.id)
        )
    ).scalar_one_or_none()
    if not src or not dst:
        raise HTTPException(status_code=404, detail="待合并的考点节点不存在")

    now = utcnow()
    src_mistakes = (
        await db.execute(
            select(Mistake).where(Mistake.taxonomy_node_id == src.id, Mistake.user_id == user.id)
        )
    ).scalars().all()
    for m in src_mistakes:
        m.taxonomy_node_id = dst.id
        m.chapter = dst.chapter
        m.core_topic = dst.core_topic
        m.specific_pattern = dst.specific_pattern
        m.is_recurring_flag = True
        m.updated_at = now

    dst_all = (
        await db.execute(
            select(Mistake).where(
                Mistake.taxonomy_node_id == dst.id,
                Mistake.user_id == user.id,
                Mistake.deleted == False,  # noqa: E712
            )
        )
    ).scalars().all()
    dst.mistake_count = len(dst_all)
    dst.updated_at = now
    src.merged_into_id = dst.id
    src.deleted = True
    src.mistake_count = 0
    src.updated_at = now
    await db.commit()
    return {"merged_into": _serialize_taxonomy(dst), "moved_count": len(src_mistakes)}


# ---------------------------------------------------------------------------
# Multi-Device Cloud Sync (LWW Delta Sync)
# ---------------------------------------------------------------------------
@app.post("/api/v1/sync/push")
async def sync_push(
    req: SyncPushRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    now = utcnow()
    upserted_nodes = 0
    upserted_mistakes = 0

    for item in req.taxonomy_nodes:
        nid = item.get("id")
        if not nid:
            continue
        existing = (
            await db.execute(select(TaxonomyNode).where(TaxonomyNode.id == nid, TaxonomyNode.user_id == user.id))
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                TaxonomyNode(
                    id=nid,
                    user_id=user.id,
                    subject=item.get("subject", "考研数学"),
                    chapter=item.get("chapter", ""),
                    core_topic=item.get("core_topic", ""),
                    specific_pattern=item.get("specific_pattern", ""),
                    canonical_signature=item.get("canonical_signature", ""),
                    trap_summary=item.get("trap_summary", ""),
                    mistake_count=int(item.get("mistake_count", 1)),
                    merged_into_id=item.get("merged_into_id"),
                    deleted=bool(item.get("deleted", False)),
                    updated_at=now,
                )
            )
        else:
            existing.chapter = item.get("chapter", existing.chapter)
            existing.core_topic = item.get("core_topic", existing.core_topic)
            existing.specific_pattern = item.get("specific_pattern", existing.specific_pattern)
            existing.trap_summary = item.get("trap_summary", existing.trap_summary)
            existing.mistake_count = int(item.get("mistake_count", existing.mistake_count))
            # Monotonic tombstone: once deleted on any device, never resurrect via stale sync push
            existing.deleted = bool(existing.deleted or item.get("deleted", False))
            existing.updated_at = now
        upserted_nodes += 1

    await db.flush()

    for item in req.mistakes:
        mid = item.get("id")
        if not mid:
            continue
        existing = (
            await db.execute(select(Mistake).where(Mistake.id == mid, Mistake.user_id == user.id))
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                Mistake(
                    id=mid,
                    user_id=user.id,
                    source_type=item.get("source_type", "manual"),
                    source_exam_id=item.get("source_exam_id"),
                    source_question_id=item.get("source_question_id"),
                    subject=item.get("subject", "考研数学"),
                    stem_latex=item.get("stem_latex", ""),
                    options_json=json.dumps(item.get("options", []), ensure_ascii=False),
                    image_base64=item.get("image_base64"),
                    user_wrong_note=item.get("user_wrong_note", ""),
                    correct_answer_latex=item.get("correct_answer_latex", ""),
                    ai_solution_latex=item.get("ai_solution_latex", ""),
                    error_cause_diagnosis=item.get("error_cause_diagnosis", ""),
                    taxonomy_node_id=item.get("taxonomy_node_id", ""),
                    chapter=item.get("chapter", ""),
                    core_topic=item.get("core_topic", ""),
                    specific_pattern=item.get("specific_pattern", ""),
                    is_recurring_flag=bool(item.get("is_recurring_flag", False)),
                    recurrence_count_snapshot=int(item.get("recurrence_count_snapshot", 1)),
                    fsrs_stability=float(item.get("fsrs_stability", 1.0)),
                    fsrs_difficulty=float(item.get("fsrs_difficulty", 5.0)),
                    fsrs_reps=int(item.get("fsrs_reps", 0)),
                    fsrs_lapses=int(item.get("fsrs_lapses", 0)),
                    mastery_level=float(item.get("mastery_level", 0.15)),
                    wrong_count=int(item.get("wrong_count", 1)),
                    deleted=bool(item.get("deleted", False)),
                    updated_at=now,
                )
            )
        else:
            existing.user_wrong_note = item.get("user_wrong_note", existing.user_wrong_note)
            existing.mastery_level = float(item.get("mastery_level", existing.mastery_level))
            existing.wrong_count = int(item.get("wrong_count", existing.wrong_count))
            existing.fsrs_stability = float(item.get("fsrs_stability", existing.fsrs_stability))
            existing.fsrs_difficulty = float(item.get("fsrs_difficulty", existing.fsrs_difficulty))
            existing.fsrs_reps = int(item.get("fsrs_reps", existing.fsrs_reps))
            existing.fsrs_lapses = int(item.get("fsrs_lapses", existing.fsrs_lapses))
            # Monotonic tombstone: once deleted on any device, never resurrect via stale sync push
            existing.deleted = bool(existing.deleted or item.get("deleted", False))
            existing.updated_at = now
        upserted_mistakes += 1

    upserted_study_days = 0
    for item in req.study_daily_stats:
        date_iso = str(item.get("date_iso") or "").strip()
        if not date_iso:
            continue
        sid = f"{user.id}:{date_iso}"
        incoming_sec = int(item.get("total_seconds", 0))
        incoming_sess = int(item.get("session_count", 0))
        incoming_hourly_raw = item.get("hourly_seconds_json", "{}")
        existing = (
            await db.execute(select(StudyDailyStat).where(StudyDailyStat.id == sid))
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                StudyDailyStat(
                    id=sid,
                    user_id=user.id,
                    date_iso=date_iso,
                    total_seconds=incoming_sec,
                    hourly_seconds_json=incoming_hourly_raw if isinstance(incoming_hourly_raw, str) else json.dumps(incoming_hourly_raw),
                    session_count=incoming_sess,
                    updated_at=now,
                )
            )
        else:
            # Strictly monotonic merge: never lose a second of real study time across devices
            existing.total_seconds = max(existing.total_seconds, incoming_sec)
            existing.session_count = max(existing.session_count, incoming_sess)
            try:
                old_h = json.loads(existing.hourly_seconds_json or "{}")
                new_h = json.loads(incoming_hourly_raw) if isinstance(incoming_hourly_raw, str) else dict(incoming_hourly_raw or {})
                merged_h = dict(old_h)
                for hk, hv in new_h.items():
                    merged_h[str(hk)] = max(int(merged_h.get(str(hk), 0)), int(hv))
                existing.hourly_seconds_json = json.dumps(merged_h)
            except Exception:
                pass
            existing.updated_at = now
        upserted_study_days += 1

    upserted_review_logs = 0
    for item in req.review_logs:
        rid = str(item.get("id") or "").strip()
        mid = str(item.get("mistake_id") or "").strip()
        if not rid or not mid:
            continue
        existing = (
            await db.execute(select(ReviewLog).where(ReviewLog.id == rid, ReviewLog.user_id == user.id))
        ).scalar_one_or_none()
        if existing is None:
            rev_dt = now
            raw_rev = item.get("reviewed_at")
            if raw_rev:
                try:
                    rev_dt = datetime.fromisoformat(str(raw_rev).replace("Z", "+00:00"))
                except Exception:
                    rev_dt = now
            db.add(
                ReviewLog(
                    id=rid,
                    user_id=user.id,
                    mistake_id=mid,
                    rating=int(item.get("rating", 3)),
                    time_spent_sec=max(1, int(item.get("time_spent_sec", 60))),
                    reviewed_at=rev_dt,
                )
            )
            upserted_review_logs += 1

    if req.user_profile and isinstance(req.user_profile, dict):
        p = req.user_profile
        if p.get("exam_category") and str(p["exam_category"]).strip():
            user.exam_category = str(p["exam_category"]).strip()[:32]
        if p.get("target_school") and str(p["target_school"]).strip():
            user.target_school = str(p["target_school"]).strip()[:128]
        if p.get("exam_target_date") and str(p["exam_target_date"]).strip():
            user.exam_target_date = str(p["exam_target_date"]).strip()[:32]
        if p.get("diorama_weather_mode") in {"auto", "sunny", "calm", "storm", "hail", "snow"}:
            user.diorama_weather_mode = str(p["diorama_weather_mode"])

    await db.commit()
    return {
        "server_time": _iso(now),
        "upserted_nodes": upserted_nodes,
        "upserted_mistakes": upserted_mistakes,
        "upserted_study_days": upserted_study_days,
        "upserted_review_logs": upserted_review_logs,
    }


@app.get("/api/v1/sync/pull")
async def sync_pull(
    since: str | None = Query(default=None),
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    since_dt: datetime | None = None
    if since:
        try:
            since_dt = datetime.fromisoformat(since.replace("Z", "+00:00"))
        except Exception:
            since_dt = None

    node_stmt = select(TaxonomyNode).where(TaxonomyNode.user_id == user.id)
    mis_stmt = select(Mistake).where(Mistake.user_id == user.id)
    stat_stmt = select(StudyDailyStat).where(StudyDailyStat.user_id == user.id)
    if since_dt is not None:
        node_stmt = node_stmt.where(TaxonomyNode.updated_at >= since_dt)
        mis_stmt = mis_stmt.where(Mistake.updated_at >= since_dt)
        stat_stmt = stat_stmt.where(StudyDailyStat.updated_at >= since_dt)

    nodes = (await db.execute(node_stmt)).scalars().all()
    mistakes = (await db.execute(mis_stmt)).scalars().all()
    study_stats = (await db.execute(stat_stmt)).scalars().all()
    rev_stmt = select(ReviewLog).where(ReviewLog.user_id == user.id)
    if since_dt is not None:
        rev_stmt = rev_stmt.where(ReviewLog.reviewed_at >= since_dt)
    review_logs = (await db.execute(rev_stmt.order_by(desc(ReviewLog.reviewed_at)))).scalars().all()
    return {
        "server_time": _iso(utcnow()),
        "user_profile": _serialize_user(user),
        "taxonomy_nodes": [_serialize_taxonomy(n) for n in nodes],
        "mistakes": [_serialize_mistake(m) for m in mistakes],
        "study_daily_stats": [
            {
                "date_iso": s.date_iso,
                "total_seconds": s.total_seconds,
                "hourly_seconds_json": s.hourly_seconds_json,
                "session_count": s.session_count,
                "updated_at": _iso(s.updated_at),
            }
            for s in study_stats
        ],
        "review_logs": [
            {
                "id": r.id,
                "mistake_id": r.mistake_id,
                "rating": r.rating,
                "time_spent_sec": r.time_spent_sec,
                "reviewed_at": _iso(r.reviewed_at),
            }
            for r in review_logs
        ],
    }


@app.get("/api/v1/formulas")
async def get_formula_decks():
    """Serve curated KaTeX formula memorization decks (108 Core Formulas + 26 YiJianYiXiang)."""
    data_path = Path(__file__).resolve().parent / "data" / "formula_decks.json"
    if not data_path.exists():
        return {"decks": []}
    return {"decks": json.loads(data_path.read_text(encoding="utf-8"))}


@app.get("/api/v1/annual-reports")
async def list_my_published_annual_reports(
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Read-only endpoint for users: returns ALL annual & monthly reports published by the Admin."""
    rows = (
        await db.execute(
            select(AnnualReportRecord)
            .where(AnnualReportRecord.user_id == user.id)
            .order_by(desc(AnnualReportRecord.year), desc(AnnualReportRecord.month), desc(AnnualReportRecord.created_at))
        )
    ).scalars().all()
    items = []
    for r in rows:
        try:
            data = json.loads(r.report_json or "{}")
        except Exception:
            data = {}
        m = int(r.month or 0)
        rtype = r.report_type or ("monthly" if m > 0 else "annual")
        data["year"] = r.year
        data["month"] = m
        data["report_type"] = rtype
        data["period_label"] = data.get("period_label") or (f"{r.year}年{m}月 月报" if m > 0 else f"{r.year} 年度报告")
        data["published_at"] = _iso(r.created_at)
        items.append(data)
    return {"reports": items}


@app.post("/api/v1/admin/monthly-reports/publish")
@app.post("/api/v1/admin/annual-reports/publish")
async def admin_publish_annual_reports(
    req: AdminPublishAnnualReportsRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    """
    Admin-only trigger: uses Channel 2 Analysis LLM to generate & publish personalized
    Annual (month=None/0) OR Monthly (month=1..12) Study Wrapped Reports from each user's
    strictly isolated cloud archive.
    """
    import calendar as _cal

    cfg = await load_dual_llm_config(db)
    tz_cn = timezone(timedelta(hours=8))
    now_cn = datetime.now(tz_cn)
    year = int(req.year) if req.year is not None else now_cn.year
    month = int(req.month) if req.month is not None else 0
    if month < 0 or month > 12:
        raise HTTPException(status_code=400, detail="月份参数必须在 1 到 12 之间")
    is_monthly = month >= 1

    if is_monthly:
        last_day = _cal.monthrange(year, month)[1]
        period_start_utc = datetime(year, month, 1, 0, 0, 0, tzinfo=tz_cn).astimezone(timezone.utc)
        next_y, next_m = (year + 1, 1) if month == 12 else (year, month + 1)
        period_end_utc = datetime(next_y, next_m, 1, 0, 0, 0, tzinfo=tz_cn).astimezone(timezone.utc)
        period_start_iso = f"{year}-{month:02d}-01"
        period_end_iso = f"{year}-{month:02d}-{last_day:02d}"
    else:
        period_start_utc = datetime(year, 1, 1, 0, 0, 0, tzinfo=tz_cn).astimezone(timezone.utc)
        period_end_utc = datetime(year + 1, 1, 1, 0, 0, 0, tzinfo=tz_cn).astimezone(timezone.utc)
        period_start_iso = f"{year}-01-01"
        period_end_iso = f"{year}-12-31"

    user_stmt = select(User)
    if req.target_username and req.target_username.strip():
        user_stmt = user_stmt.where(User.username == req.target_username.strip())
    target_users = (await db.execute(user_stmt)).scalars().all()
    if not target_users:
        raise HTTPException(status_code=404, detail="未找到目标用户")

    published_count = 0
    live_llm_count = 0
    for u in target_users:
        # Strictly isolate ALL metrics to ONLY the target year or target month!
        stats = (
            await db.execute(
                select(StudyDailyStat).where(
                    StudyDailyStat.user_id == u.id,
                    StudyDailyStat.date_iso >= period_start_iso,
                    StudyDailyStat.date_iso <= period_end_iso,
                )
            )
        ).scalars().all()
        user_mistakes = (
            await db.execute(
                select(Mistake).where(
                    Mistake.user_id == u.id,
                    Mistake.deleted == False,  # noqa: E712
                    Mistake.created_at >= period_start_utc,
                    Mistake.created_at < period_end_utc,
                )
            )
        ).scalars().all()
        user_reviews = (
            await db.execute(
                select(ReviewLog).where(
                    ReviewLog.user_id == u.id,
                    ReviewLog.reviewed_at >= period_start_utc,
                    ReviewLog.reviewed_at < period_end_utc,
                )
            )
        ).scalars().all()

        total_sec = sum(s.total_seconds for s in stats)
        active_dates: list[date] = []
        for s in stats:
            if s.total_seconds >= 60:
                try:
                    active_dates.append(date.fromisoformat(s.date_iso[:10]))
                except Exception:
                    pass
        active_dates = sorted(set(active_dates))
        active_days = len(active_dates)
        longest_streak = 0
        cur_streak = 0
        prev_d: date | None = None
        for d in active_dates:
            if prev_d is not None and (d - prev_d).days == 1:
                cur_streak += 1
            else:
                cur_streak = 1
            if cur_streak > longest_streak:
                longest_streak = cur_streak
            prev_d = d
        avg_daily_sec = total_sec // active_days if active_days > 0 else 0
        monthly_min: dict[str, int] = {}
        if is_monthly:
            mk = f"{month:02d}"
            monthly_min[mk] = total_sec // 60
            peak_month_k = mk
        else:
            for m_i in range(1, 13):
                mk = f"{m_i:02d}"
                monthly_min[mk] = sum(s.total_seconds for s in stats if s.date_iso.startswith(f"{year}-{mk}-")) // 60
            peak_month_k = max(monthly_min, key=lambda k: monthly_min[k]) if monthly_min else "12"

        hourly_sec = [0] * 24
        for s in stats:
            try:
                h_obj = json.loads(s.hourly_seconds_json or "{}")
                for h in range(24):
                    hourly_sec[h] += int(h_obj.get(f"{h:02d}", 0))
            except Exception:
                pass
        peak_hour = max(range(24), key=lambda h: hourly_sec[h]) if any(hourly_sec) else 21
        late_night_sec = sum(hourly_sec[h] for h in (22, 23, 0, 1, 2, 3, 4))

        # Top chapters
        ch_counts: dict[str, int] = {}
        for m in user_mistakes:
            ch_counts[m.chapter] = ch_counts.get(m.chapter, 0) + 1
        top_chapters = [
            f"{k}（{v}题）" for k, v in sorted(ch_counts.items(), key=lambda kv: kv[1], reverse=True)[:5]
        ]

        summary_payload = {
            "year": year,
            "month": month,
            "report_type": "monthly" if is_monthly else "annual",
            "display_name": u.display_name or u.username,
            "exam_category": u.exam_category or "考研",
            "target_school": u.target_school or u.target_exam or "理想院校",
            "total_seconds": total_sec,
            "active_days": active_days,
            "avg_daily_seconds": avg_daily_sec,
            "longest_streak": longest_streak,
            "late_night_seconds": late_night_sec,
            "peak_hour_label": f"{peak_hour:02d}:00",
            "peak_month_label": f"{year}-{peak_month_k}",
            "monthly_minutes": monthly_min,
            "total_mistakes": len(user_mistakes),
            "cleared_mistakes": sum(1 for m in user_mistakes if m.fsrs_reps >= 2 and not m.is_recurring_flag),
            "total_reviews": len(user_reviews),
            "top_chapters": top_chapters,
        }
        report = await generate_annual_report(summary_payload, cfg)
        if report.get("used_live_llm"):
            live_llm_count += 1

        rid = f"{u.id}:{year}-{month:02d}" if is_monthly else f"{u.id}:{year}"
        existing = (
            await db.execute(select(AnnualReportRecord).where(AnnualReportRecord.id == rid))
        ).scalar_one_or_none()
        now = utcnow()
        rtype = "monthly" if is_monthly else "annual"
        if existing is None:
            db.add(
                AnnualReportRecord(
                    id=rid,
                    user_id=u.id,
                    year=year,
                    month=month,
                    report_type=rtype,
                    report_json=json.dumps(report, ensure_ascii=False),
                    published_by=admin.username,
                    created_at=now,
                )
            )
        else:
            existing.month = month
            existing.report_type = rtype
            existing.report_json = json.dumps(report, ensure_ascii=False)
            existing.published_by = admin.username
            existing.created_at = now
        published_count += 1

    await db.commit()
    period_desc = f"{year}年{month}月 月度学习复盘报告" if is_monthly else f"{year} 年度学习总结报告"
    return {
        "year": year,
        "month": month,
        "report_type": "monthly" if is_monthly else "annual",
        "published_count": published_count,
        "used_live_llm_count": live_llm_count,
        "message": f"已为 {published_count} 位用户生成并签发 {period_desc}",
    }


# ---------------------------------------------------------------------------
# OTA Update Manifest & Self-Hosted / GitHub Auto-Synced Mirror Endpoint
# ---------------------------------------------------------------------------
_REPO_OTA_DIR = Path(__file__).resolve().parent.parent.parent / "release" / "dist"
_GITHUB_OTA_CACHE: dict[str, Any] = {"fetched_at": 0.0, "manifest": None}
_OTA_DOWNLOAD_LOCK = asyncio.Lock()


def _read_manifest_file(path: Path) -> dict[str, Any] | None:
    try:
        if path.exists() and path.is_file():
            data = json.loads(path.read_text(encoding="utf-8-sig"))
            if isinstance(data, dict) and "versionCode" in data:
                return data
    except Exception:
        pass
    return None


def _compute_file_sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        while True:
            chunk = fh.read(65536)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest().lower()


async def _fetch_github_latest_manifest(force_refresh: bool = False) -> dict[str, Any] | None:
    now = time.monotonic()
    cached = _GITHUB_OTA_CACHE.get("manifest")
    if not force_refresh and cached is not None and (now - float(_GITHUB_OTA_CACHE.get("fetched_at", 0.0))) < 30.0:
        return cached
    urls = [
        f"https://github.com/{settings.ota_github_repo}/releases/latest/download/version.json",
        f"https://raw.githubusercontent.com/{settings.ota_github_repo}/main/release/dist/version.json",
    ]
    async with httpx.AsyncClient(follow_redirects=True, timeout=httpx.Timeout(10.0, read=12.0)) as client:
        for url in urls:
            try:
                resp = await client.get(url)
                if resp.status_code == 200:
                    text = resp.content.decode("utf-8-sig", errors="replace")
                    data = json.loads(text)
                    if isinstance(data, dict) and "versionCode" in data:
                        _GITHUB_OTA_CACHE["fetched_at"] = now
                        _GITHUB_OTA_CACHE["manifest"] = data
                        try:
                            cache_manifest = _writable_ota_dir() / "version.json"
                            existing = _read_manifest_file(cache_manifest)
                            if existing is None or int(data.get("versionCode", 0)) >= int(existing.get("versionCode", 0)):
                                cache_manifest.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
                        except Exception:
                            pass
                        return data
            except Exception:
                continue
    return cached


async def _resolve_latest_manifest() -> dict[str, Any]:
    candidates: list[dict[str, Any]] = []
    for p in (Path(settings.ota_dir) / "version.json", _REPO_OTA_DIR / "version.json"):
        m = _read_manifest_file(p)
        if m is not None:
            candidates.append(m)
    gh_manifest = await _fetch_github_latest_manifest()
    if gh_manifest is not None:
        candidates.append(gh_manifest)

    if candidates:
        # Pick highest versionCode; on tie prefer one carrying a real sha256
        best = max(
            candidates,
            key=lambda m: (int(m.get("versionCode", 0)), 1 if str(m.get("sha256", "")).strip() else 0),
        )
        return dict(best)

    return {
        "versionCode": 1,
        "versionName": "1.0.0",
        "releaseDate": datetime.now(timezone.utc).strftime("%Y-%m-%d"),
        "mandatory": False,
        "changelog": [
            "首发正式版：考研真题库演练 + 拍题裁切识图",
            "云端大模型精准三级考点归类与同类再错语义预警",
            "离线 KaTeX 数学公式排版 + FSRS 间隔重复复习 + PDF 错题卷导出",
            "GitHub Releases + 国内镜像自动 OTA 更新通道就绪",
        ],
        "sha256": "",
        "fileSizeBytes": 0,
        "downloadUrls": [
            f"https://github.com/{settings.ota_github_repo}/releases/latest/download/yancuoce-release.apk",
            f"https://ghfast.top/https://github.com/{settings.ota_github_repo}/releases/latest/download/yancuoce-release.apk",
            f"https://gh-proxy.com/https://github.com/{settings.ota_github_repo}/releases/latest/download/yancuoce-release.apk",
        ],
    }


def _writable_ota_dir() -> Path:
    for candidate in (Path(settings.ota_dir), Path(tempfile.gettempdir()) / "yancuoce_ota"):
        try:
            candidate.mkdir(parents=True, exist_ok=True)
            probe = candidate / ".write_probe"
            probe.write_text("ok", encoding="utf-8")
            probe.unlink(missing_ok=True)
            return candidate
        except Exception:
            continue
    return Path(tempfile.gettempdir())


async def _ensure_apk_cached(safe_name: str, expected_sha256: str = "") -> Path | None:
    expected = expected_sha256.strip().lower()
    # Fast path without lock: already cached & hash-verified
    for folder in (Path(settings.ota_dir), _REPO_OTA_DIR, Path(tempfile.gettempdir()) / "yancuoce_ota"):
        p = folder / safe_name
        if p.exists() and p.is_file() and p.stat().st_size > 0:
            if not expected or _compute_file_sha256(p) == expected:
                return p

    # Slow path: stream from GitHub Releases onto HK server local disk (serialized by lock)
    async with _OTA_DOWNLOAD_LOCK:
        for folder in (Path(settings.ota_dir), _REPO_OTA_DIR, Path(tempfile.gettempdir()) / "yancuoce_ota"):
            p = folder / safe_name
            if p.exists() and p.is_file() and p.stat().st_size > 0:
                if not expected or _compute_file_sha256(p) == expected:
                    return p

        cache_dir = _writable_ota_dir()
        target = cache_dir / safe_name
        part = cache_dir / f"{safe_name}.part"
        github_url = f"https://github.com/{settings.ota_github_repo}/releases/latest/download/{safe_name}"
        try:
            hasher = hashlib.sha256()
            async with httpx.AsyncClient(follow_redirects=True, timeout=httpx.Timeout(10.0, read=120.0)) as client:
                async with client.stream("GET", github_url) as resp:
                    if resp.status_code != 200:
                        return None
                    with part.open("wb") as out:
                        async for chunk in resp.aiter_bytes(65536):
                            out.write(chunk)
                            hasher.update(chunk)
            actual = hasher.hexdigest().lower()
            if expected and actual != expected:
                part.unlink(missing_ok=True)
                return None
            os.replace(part, target)
            return target
        except Exception:
            part.unlink(missing_ok=True)
            return None


def _public_base_url(request: Request) -> str:
    base = str(request.base_url).rstrip("/")
    fwd_proto = request.headers.get("x-forwarded-proto", "").split(",")[0].strip().lower()
    if fwd_proto == "https" and base.startswith("http://"):
        base = "https://" + base[len("http://"):]
    return base


@app.get("/api/v1/ota/latest")
async def ota_latest(request: Request):
    manifest = await _resolve_latest_manifest()
    base = _public_base_url(request)
    proxy_apk_url = f"{base}/api/v1/ota/download/yancuoce-release.apk"
    raw_urls = list(manifest.get("downloadUrls") or [])
    # Always put our own HTTPS HK server mirror FIRST so Mainland China phones download
    # instantly without relying on blocked GitHub or flaky third-party proxies!
    dedup_urls = [proxy_apk_url] + [u for u in raw_urls if u != proxy_apk_url]
    manifest["downloadUrls"] = dedup_urls

    # Warm APK cache in background so clicking "立即更新" starts streaming immediately
    expected_sha = str(manifest.get("sha256", "")).strip()
    if expected_sha and not os.getenv("PYTEST_CURRENT_TEST"):
        asyncio.create_task(_ensure_apk_cached("yancuoce-release.apk", expected_sha))
    return manifest


@app.get("/api/v1/ota/download/{filename}")
async def ota_download(filename: str):
    safe_name = Path(filename).name
    if not (
        safe_name.endswith(".apk")
        or safe_name.endswith(".exe")
        or safe_name.endswith(".yml")
        or safe_name.endswith(".blockmap")
        or safe_name == "version.json"
    ):
        raise HTTPException(status_code=400, detail="不支持的文件类型")

    expected_sha = ""
    expected_size = 0
    if safe_name.endswith(".apk"):
        manifest = await _resolve_latest_manifest()
        expected_sha = str(manifest.get("sha256", "")).strip().lower()
        expected_size = int(manifest.get("fileSizeBytes") or 0)

    media_type = (
        "application/vnd.android.package-archive"
        if safe_name.endswith(".apk")
        else "text/yaml; charset=utf-8"
        if safe_name.endswith(".yml")
        else "application/octet-stream"
        if (safe_name.endswith(".exe") or safe_name.endswith(".blockmap"))
        else "application/json"
    )

    # Fast path: already cached & hash-verified on local disk (never serve stale latest.yml > 60s)
    if not safe_name.endswith(".yml"):
        for folder in (Path(settings.ota_dir), _REPO_OTA_DIR, Path(tempfile.gettempdir()) / "yancuoce_ota"):
            p = folder / safe_name
            if p.exists() and p.is_file() and p.stat().st_size > 0:
                if not expected_sha or _compute_file_sha256(p) == expected_sha:
                    return FileResponse(path=str(p), media_type=media_type, filename=safe_name)

    # Zero-stall streaming proxy: immediately stream bytes from GitHub to the phone
    # with exact Content-Length while tee-saving into local SSD cache!
    github_url = f"https://github.com/{settings.ota_github_repo}/releases/latest/download/{safe_name}"
    cache_dir = _writable_ota_dir()
    target = cache_dir / safe_name
    part = cache_dir / f"{safe_name}.{uuid.uuid4().hex[:8]}.part"

    client = httpx.AsyncClient(follow_redirects=True, timeout=httpx.Timeout(10.0, read=120.0))
    req = client.build_request("GET", github_url)
    upstream = await client.send(req, stream=True)
    if upstream.status_code != 200:
        await upstream.aclose()
        await client.aclose()
        raise HTTPException(status_code=404, detail="APK 安装包尚未发布或镜像同步失败")

    headers = {
        "Content-Disposition": f'attachment; filename="{safe_name}"',
        "Cache-Control": "no-transform",
    }
    upstream_len = upstream.headers.get("content-length")
    if upstream_len and upstream_len.isdigit():
        headers["Content-Length"] = upstream_len
    elif expected_size > 0:
        headers["Content-Length"] = str(expected_size)

    async def _stream_and_cache():
        hasher = hashlib.sha256()
        ok = False
        try:
            with part.open("wb") as out:
                async for chunk in upstream.aiter_bytes(65536):
                    out.write(chunk)
                    hasher.update(chunk)
                    yield chunk
            ok = True
        finally:
            await upstream.aclose()
            await client.aclose()
            if ok and (not expected_sha or hasher.hexdigest().lower() == expected_sha):
                try:
                    os.replace(part, target)
                except Exception:
                    part.unlink(missing_ok=True)
            else:
                part.unlink(missing_ok=True)

    return StreamingResponse(_stream_and_cache(), media_type=media_type, headers=headers)


# ---------------------------------------------------------------------------
# Gemini-Style AI Q&A Assistant: Admin Preset Personas & Cloud Chat History
# ---------------------------------------------------------------------------
class PersonaUpsertRequest(BaseModel):
    name: str = Field(min_length=1, max_length=128)
    description: str = ""
    icon_key: str = "sparkles"
    system_prompt: str = ""
    render_mode: str = "auto"  # auto | markdown | interactive_html
    preferred_channel: str = "analysis"  # analysis | ocr
    temperature: float = 0.45
    starter_prompts: list[str] = Field(default_factory=list)
    sort_order: int = 100
    is_active: bool = True


class CreateChatSessionRequest(BaseModel):
    title: str = "新对话"
    persona_id: str | None = None


class UpdateChatSessionRequest(BaseModel):
    title: str | None = None
    pinned: bool | None = None
    persona_id: str | None = None


class SendChatMessageRequest(BaseModel):
    content: str = ""
    image_base64: str | None = None
    persona_id: str | None = None
    model_name: str | None = None  # User-selected model from Admin's Q&A roster (Channel 3 + optional Channel 1)
    source_channel: str | None = None  # chat | ocr
    enable_web_search: bool = False
    channel_override: str | None = None  # chat | analysis | ocr


def _serialize_persona(p: AiPersona) -> dict[str, Any]:
    try:
        starters = json.loads(p.starter_prompts_json or "[]")
        if not isinstance(starters, list):
            starters = []
    except Exception:
        starters = []
    return {
        "id": p.id,
        "name": p.name,
        "description": p.description or "",
        "icon_key": p.icon_key or "sparkles",
        "system_prompt": p.system_prompt or "",
        "render_mode": p.render_mode or "auto",
        "preferred_channel": p.preferred_channel or "analysis",
        "temperature": float(p.temperature if p.temperature is not None else 0.45),
        "starter_prompts": [str(x) for x in starters if str(x).strip()],
        "sort_order": int(p.sort_order or 100),
        "is_active": bool(p.is_active),
        "updated_at": _iso(p.updated_at),
    }


def _serialize_chat_session(s: ChatSession) -> dict[str, Any]:
    return {
        "id": s.id,
        "persona_id": s.persona_id,
        "title": s.title or "新对话",
        "pinned": bool(s.pinned),
        "created_at": _iso(s.created_at),
        "updated_at": _iso(s.updated_at),
    }


def _serialize_chat_message(m: ChatMessage) -> dict[str, Any]:
    try:
        sources = json.loads(m.sources_json or "[]")
        if not isinstance(sources, list):
            sources = []
    except Exception:
        sources = []
    try:
        search_queries = json.loads(m.search_queries_json or "[]")
        if not isinstance(search_queries, list):
            search_queries = []
    except Exception:
        search_queries = []
    try:
        sandbox_trace = json.loads(m.sandbox_trace_json) if (m.sandbox_trace_json or "").strip() else None
    except Exception:
        sandbox_trace = None
    return {
        "id": m.id,
        "session_id": m.session_id,
        "role": m.role,
        "content": m.content or "",
        "image_base64": m.image_base64,
        "html_artifact": m.html_artifact,
        "sandbox_trace": sandbox_trace,
        "persona_name": m.persona_name or "",
        "model_used": m.model_used or "",
        "sources": sources,
        "search_queries": search_queries,
        "created_at": _iso(m.created_at),
    }


@app.get("/api/v1/sandbox/status")
async def api_sandbox_status(user: User = Depends(get_current_user)):
    return await get_sandbox_status()


@app.post("/api/v1/admin/sandbox/test")
async def api_admin_sandbox_test(admin: User = Depends(require_admin)):
    return await run_sandbox_self_test()


@app.get("/api/v1/chat/models")
async def list_chat_models(
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Returns Admin-approved Q&A models (Channel 3 + optional Channel 1), including
    read-only thinking_level and Admin-authored capability description, plus web_search_enabled flag.
    Never exposes API keys or Base URLs.
    """
    cfg = await load_dual_llm_config(db)
    roster = cfg.list_public_chat_models()
    web_search_enabled = bool((cfg.tavily_api_key or "").strip())
    if roster:
        return {
            "models": roster,
            "default_model": roster[0]["model"],
            "channel_configured": True,
            "web_search_enabled": web_search_enabled,
        }
    # Graceful fallback to Channel 2 model if neither Channel 3 nor Channel 1 is enabled
    _, _, ana_model, ana_level = cfg.effective_analysis()
    fallback_m = ana_model or "未配置模型"
    return {
        "models": [{
            "model": fallback_m,
            "label": fallback_m,
            "description": "",
            "thinking_level": ana_level or "default",
            "source_channel": "analysis",
        }],
        "default_model": fallback_m,
        "channel_configured": False,
        "web_search_enabled": web_search_enabled,
    }


@app.get("/api/v1/chat/personas")
async def list_chat_personas(
    include_inactive: bool = False,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    await seed_default_personas(db)
    stmt = select(AiPersona).order_by(AiPersona.sort_order, AiPersona.name)
    if not (include_inactive and user.role == "admin"):
        stmt = stmt.where(AiPersona.is_active == True)  # noqa: E712
    rows = (await db.execute(stmt)).scalars().all()
    return {"personas": [_serialize_persona(p) for p in rows]}


@app.post("/api/v1/admin/personas")
async def admin_create_persona(
    req: PersonaUpsertRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    p = AiPersona(
        id=f"persona-{uuid.uuid4().hex[:10]}",
        name=req.name.strip()[:128],
        description=req.description.strip()[:256],
        icon_key=(req.icon_key or "sparkles").strip()[:32],
        system_prompt=req.system_prompt.strip(),
        render_mode=req.render_mode if req.render_mode in {"auto", "markdown", "interactive_html"} else "auto",
        preferred_channel=req.preferred_channel if req.preferred_channel in {"chat", "analysis", "ocr"} else "chat",
        temperature=max(0.0, min(1.5, float(req.temperature))),
        starter_prompts_json=json.dumps([x.strip() for x in req.starter_prompts if x.strip()], ensure_ascii=False),
        sort_order=int(req.sort_order),
        is_active=bool(req.is_active),
        created_by=admin.username,
        updated_at=utcnow(),
    )
    db.add(p)
    await db.commit()
    return {"persona": _serialize_persona(p)}


@app.put("/api/v1/admin/personas/{persona_id}")
async def admin_update_persona(
    persona_id: str,
    req: PersonaUpsertRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    p = (await db.execute(select(AiPersona).where(AiPersona.id == persona_id))).scalar_one_or_none()
    if p is None:
        raise HTTPException(status_code=404, detail="AI 角色预设不存在")
    p.name = req.name.strip()[:128]
    p.description = req.description.strip()[:256]
    p.icon_key = (req.icon_key or "sparkles").strip()[:32]
    p.system_prompt = req.system_prompt.strip()
    p.render_mode = req.render_mode if req.render_mode in {"auto", "markdown", "interactive_html"} else "auto"
    p.preferred_channel = req.preferred_channel if req.preferred_channel in {"chat", "analysis", "ocr"} else "chat"
    p.temperature = max(0.0, min(1.5, float(req.temperature)))
    p.starter_prompts_json = json.dumps([x.strip() for x in req.starter_prompts if x.strip()], ensure_ascii=False)
    p.sort_order = int(req.sort_order)
    p.is_active = bool(req.is_active)
    p.updated_at = utcnow()
    await db.commit()
    return {"persona": _serialize_persona(p)}


@app.delete("/api/v1/admin/personas/{persona_id}")
async def admin_delete_persona(
    persona_id: str,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    await db.execute(delete(AiPersona).where(AiPersona.id == persona_id))
    await db.commit()
    return {"status": "deleted", "persona_id": persona_id}


@app.get("/api/v1/chat/sessions")
async def list_chat_sessions(
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    rows = (
        await db.execute(
            select(ChatSession)
            .where(ChatSession.user_id == user.id, ChatSession.deleted == False)  # noqa: E712
            .order_by(desc(ChatSession.pinned), desc(ChatSession.updated_at))
        )
    ).scalars().all()
    return {"sessions": [_serialize_chat_session(s) for s in rows]}


@app.post("/api/v1/chat/sessions")
async def create_chat_session(
    req: CreateChatSessionRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    now = utcnow()
    s = ChatSession(
        id=f"chat-{uuid.uuid4().hex[:12]}",
        user_id=user.id,
        persona_id=req.persona_id,
        title=(req.title or "新对话").strip()[:120] or "新对话",
        pinned=False,
        created_at=now,
        updated_at=now,
        deleted=False,
    )
    db.add(s)
    await db.commit()
    return {"session": _serialize_chat_session(s)}


@app.patch("/api/v1/chat/sessions/{session_id}")
async def update_chat_session(
    session_id: str,
    req: UpdateChatSessionRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    s = (
        await db.execute(
            select(ChatSession).where(ChatSession.id == session_id, ChatSession.user_id == user.id)
        )
    ).scalar_one_or_none()
    if s is None or s.deleted:
        raise HTTPException(status_code=404, detail="对话不存在")
    if req.title is not None and req.title.strip():
        s.title = req.title.strip()[:120]
    if req.pinned is not None:
        s.pinned = bool(req.pinned)
    if req.persona_id is not None:
        s.persona_id = req.persona_id
    s.updated_at = utcnow()
    await db.commit()
    return {"session": _serialize_chat_session(s)}


@app.delete("/api/v1/chat/sessions/{session_id}")
async def delete_chat_session(
    session_id: str,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    s = (
        await db.execute(
            select(ChatSession).where(ChatSession.id == session_id, ChatSession.user_id == user.id)
        )
    ).scalar_one_or_none()
    if s is not None:
        s.deleted = True
        s.updated_at = utcnow()
        await db.commit()
    return {"status": "deleted", "session_id": session_id}


@app.get("/api/v1/chat/sessions/{session_id}/messages")
async def get_chat_messages(
    session_id: str,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    s = (
        await db.execute(
            select(ChatSession).where(ChatSession.id == session_id, ChatSession.user_id == user.id)
        )
    ).scalar_one_or_none()
    if s is None or s.deleted:
        raise HTTPException(status_code=404, detail="对话不存在")
    msgs = (
        await db.execute(
            select(ChatMessage)
            .where(ChatMessage.session_id == session_id, ChatMessage.user_id == user.id)
            .order_by(ChatMessage.created_at)
        )
    ).scalars().all()
    return {
        "session": _serialize_chat_session(s),
        "messages": [_serialize_chat_message(m) for m in msgs],
    }


@app.post("/api/v1/chat/sessions/{session_id}/send")
async def send_chat_message(
    session_id: str,
    req: SendChatMessageRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
    dual_cfg: DualLlmConfig = Depends(_resolve_dual_llm_config),
):
    text = (req.content or "").strip()
    if not text and not req.image_base64:
        raise HTTPException(status_code=400, detail="请输入问题或上传图片")

    s = (
        await db.execute(
            select(ChatSession).where(ChatSession.id == session_id, ChatSession.user_id == user.id)
        )
    ).scalar_one_or_none()
    if s is None or s.deleted:
        raise HTTPException(status_code=404, detail="对话不存在")

    # Resolve active persona
    pid = req.persona_id or s.persona_id
    persona: AiPersona | None = None
    if pid:
        persona = (await db.execute(select(AiPersona).where(AiPersona.id == pid))).scalar_one_or_none()
    if persona is None:
        await seed_default_personas(db)
        persona = (
            await db.execute(select(AiPersona).where(AiPersona.is_active == True).order_by(AiPersona.sort_order))  # noqa: E712
        ).scalars().first()
    if persona is not None:
        s.persona_id = persona.id

    prior_rows = (
        await db.execute(
            select(ChatMessage)
            .where(ChatMessage.session_id == session_id, ChatMessage.user_id == user.id)
            .order_by(ChatMessage.created_at)
        )
    ).scalars().all()
    history_dicts = [{"role": m.role, "content": m.content} for m in prior_rows]

    now_u = utcnow()
    user_msg = ChatMessage(
        id=f"cmsg-{uuid.uuid4().hex[:12]}",
        session_id=session_id,
        user_id=user.id,
        role="user",
        content=text,
        image_base64=req.image_base64,
        persona_name=persona.name if persona else "",
        created_at=now_u,
    )
    db.add(user_msg)

    # Auto-title session from the first user prompt (just like Gemini web!)
    if len(prior_rows) == 0 and (not s.title or s.title == "新对话"):
        clean_title = re.sub(r"\s+", " ", text or "识图问答").strip()
        s.title = clean_title[:28] + ("…" if len(clean_title) > 28 else "")

    await db.flush()

    channel = req.channel_override or (persona.preferred_channel if persona else "chat")
    ai_res = await chat_with_persona(
        system_prompt=persona.system_prompt if persona else "",
        render_mode=persona.render_mode if persona else "markdown",
        history=history_dicts,
        user_text=text,
        image_base64=req.image_base64,
        override=dual_cfg,
        preferred_channel=channel,
        selected_model=req.model_name,
        source_channel=req.source_channel,
        enable_web_search=bool(req.enable_web_search),
        temperature=float(persona.temperature if persona else 0.7),
    )

    now_a = utcnow()
    ai_msg = ChatMessage(
        id=f"cmsg-{uuid.uuid4().hex[:12]}",
        session_id=session_id,
        user_id=user.id,
        role="assistant",
        content=ai_res["content"],
        html_artifact=ai_res.get("html_artifact"),
        persona_name=persona.name if persona else "AI 助教",
        model_used=ai_res.get("model_used", ""),
        sources_json=json.dumps(ai_res.get("sources") or [], ensure_ascii=False),
        search_queries_json=json.dumps(ai_res.get("search_queries") or [], ensure_ascii=False),
        sandbox_trace_json=json.dumps(ai_res["sandbox_trace"], ensure_ascii=False) if ai_res.get("sandbox_trace") else "",
        created_at=now_a,
    )
    db.add(ai_msg)
    s.updated_at = now_a
    await db.commit()

    return {
        "session": _serialize_chat_session(s),
        "user_message": _serialize_chat_message(user_msg),
        "assistant_message": _serialize_chat_message(ai_msg),
        "search_queries": ai_res.get("search_queries") or [],
        "used_live_llm": ai_res.get("used_live_llm", False),
    }
