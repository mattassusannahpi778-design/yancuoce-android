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

import json
import uuid
from contextlib import asynccontextmanager
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, Query, UploadFile, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field
from sqlalchemy import desc, select
from sqlalchemy.ext.asyncio import AsyncSession

from .ai_engine import (
    DualLlmConfig,
    classify_mistake,
    diagnose_mistake,
    extract_question_from_image,
    generate_variant_problem,
    list_available_models,
)
from .auth import create_access_token, get_current_user, hash_password, require_admin, verify_password
from .config import settings
from .database import (
    ExamPaper,
    ExamQuestion,
    Mistake,
    ReviewLog,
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


async def seed_default_admin(db: AsyncSession) -> None:
    existing = (await db.execute(select(User).where(User.username == "admin"))).scalar_one_or_none()
    if existing is None:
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
        )
    data = json.loads(row.value_json or "{}")
    return DualLlmConfig(
        ocr_base_url=data.get("ocr_base_url", ""),
        ocr_api_key=data.get("ocr_api_key", ""),
        ocr_model=data.get("ocr_model", ""),
        ocr_thinking_level=data.get("ocr_thinking_level", "low"),
        analysis_base_url=data.get("analysis_base_url", ""),
        analysis_api_key=data.get("analysis_api_key", ""),
        analysis_model=data.get("analysis_model", ""),
        analysis_thinking_level=data.get("analysis_thinking_level", "medium"),
    )


@asynccontextmanager
async def lifespan(_: FastAPI):
    await init_db()
    async with AsyncSessionLocal() as db:
        await seed_exam_papers(db)
        await seed_default_admin(db)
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
    new_password: str = Field(min_length=6, max_length=128)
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


class AdminDualLlmConfigRequest(BaseModel):
    ocr_base_url: str = ""
    ocr_api_key: str = ""
    ocr_model: str = ""
    ocr_thinking_level: str = "low"
    analysis_base_url: str = ""
    analysis_api_key: str = ""
    analysis_model: str = ""
    analysis_thinking_level: str = "medium"


class AdminFetchModelsRequest(BaseModel):
    channel: str = "ocr"  # ocr | analysis
    base_url: str = ""
    api_key: str = ""


class SyncPushRequest(BaseModel):
    taxonomy_nodes: list[dict[str, Any]] = Field(default_factory=list)
    mistakes: list[dict[str, Any]] = Field(default_factory=list)


async def _resolve_dual_llm_config(db: AsyncSession = Depends(get_db)) -> DualLlmConfig:
    return await load_dual_llm_config(db)


def _iso(dt: datetime | None) -> str | None:
    if dt is None:
        return None
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.isoformat()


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
    )
    db.add(user)
    await db.commit()
    token = create_access_token(user.id, user.username)
    return {
        "access_token": token,
        "token_type": "bearer",
        "user": {
            "id": user.id,
            "username": user.username,
            "email": user.email,
            "display_name": user.display_name,
            "target_exam": user.target_exam,
            "role": user.role,
        },
    }


@app.post("/api/v1/auth/login")
async def login(req: LoginRequest, db: AsyncSession = Depends(get_db)):
    account = req.account.strip()
    result = await db.execute(
        select(User).where((User.username == account) | (User.email == account.lower()))
    )
    user = result.scalar_one_or_none()
    if user is None or not verify_password(req.password, user.password_hash):
        raise HTTPException(status_code=401, detail="账号或密码错误")

    token = create_access_token(user.id, user.username)
    return {
        "access_token": token,
        "token_type": "bearer",
        "user": {
            "id": user.id,
            "username": user.username,
            "email": user.email,
            "display_name": user.display_name,
            "target_exam": user.target_exam,
            "role": user.role,
        },
    }


@app.get("/api/v1/auth/me")
async def auth_me(user: User = Depends(get_current_user)):
    return {
        "id": user.id,
        "username": user.username,
        "email": user.email,
        "display_name": user.display_name,
        "target_exam": user.target_exam,
        "role": user.role,
    }


@app.put("/api/v1/auth/password")
async def change_password(
    req: ChangePasswordRequest,
    user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    if not verify_password(req.old_password, user.password_hash):
        raise HTTPException(status_code=400, detail="原密码不正确")
    user.password_hash = hash_password(req.new_password)
    if req.display_name is not None and req.display_name.strip():
        user.display_name = req.display_name.strip()
    await db.commit()
    return {"status": "password_updated", "username": user.username, "display_name": user.display_name}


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
    return {
        "ocr_base_url": ocr_url,
        "ocr_api_key_masked": _mask_key(ocr_key),
        "ocr_has_key": bool(ocr_key),
        "ocr_model": ocr_model,
        "ocr_thinking_level": ocr_level,
        "analysis_base_url": ana_url,
        "analysis_api_key_masked": _mask_key(ana_key),
        "analysis_has_key": bool(ana_key),
        "analysis_model": ana_model,
        "analysis_thinking_level": ana_level,
    }


@app.put("/api/v1/admin/llm-config")
async def update_admin_llm_config(
    req: AdminDualLlmConfigRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    existing_cfg = await load_dual_llm_config(db)
    merged = {
        "ocr_base_url": req.ocr_base_url.strip() or existing_cfg.ocr_base_url,
        "ocr_api_key": req.ocr_api_key.strip() if req.ocr_api_key.strip() else existing_cfg.ocr_api_key,
        "ocr_model": req.ocr_model.strip() or existing_cfg.ocr_model,
        "ocr_thinking_level": (req.ocr_thinking_level or existing_cfg.ocr_thinking_level or "low").strip().lower(),
        "analysis_base_url": req.analysis_base_url.strip() or existing_cfg.analysis_base_url,
        "analysis_api_key": req.analysis_api_key.strip() if req.analysis_api_key.strip() else existing_cfg.analysis_api_key,
        "analysis_model": req.analysis_model.strip() or existing_cfg.analysis_model,
        "analysis_thinking_level": (req.analysis_thinking_level or existing_cfg.analysis_thinking_level or "medium").strip().lower(),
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
        "analysis_base_url": merged["analysis_base_url"],
        "analysis_model": merged["analysis_model"],
        "analysis_thinking_level": merged["analysis_thinking_level"],
        "analysis_has_key": bool(merged["analysis_api_key"]),
    }


@app.post("/api/v1/admin/llm-models")
async def fetch_admin_llm_models(
    req: AdminFetchModelsRequest,
    admin: User = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    """Auto-fetch live model list from Gemini native or OpenAI-compatible provider."""
    cfg = await load_dual_llm_config(db)
    if req.channel == "analysis":
        saved_url, saved_key, _, _ = cfg.effective_analysis()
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
                    }
                    for q in qs
                ],
            }
        )
    return {"exams": out}


@app.post("/api/v1/exams/import/json")
async def import_exam_json(req: ImportExamJsonRequest, db: AsyncSession = Depends(get_db)):
    paper = await persist_imported_exam(db, req.model_dump())
    return {"exam_id": paper.id, "title": paper.title, "question_count": len(req.questions)}


@app.post("/api/v1/exams/import/markdown")
async def import_exam_markdown(req: ImportExamMarkdownRequest, db: AsyncSession = Depends(get_db)):
    parsed = parse_markdown_exam(req.markdown, req.title, req.subject, req.year, req.exam_type)
    paper = await persist_imported_exam(db, parsed)
    return {"exam_id": paper.id, "title": paper.title, "question_count": len(parsed["questions"])}


@app.post("/api/v1/exams/import/pdf")
async def import_exam_pdf(
    title: str = Form(...),
    subject: str = Form("考研数学"),
    year: int = Form(2025),
    file: UploadFile = File(...),
    db: AsyncSession = Depends(get_db),
):
    pdf_bytes = await file.read()
    parsed = parse_pdf_exam(pdf_bytes, title, subject, year)
    paper = await persist_imported_exam(db, parsed)
    return {"exam_id": paper.id, "title": paper.title, "question_count": len(parsed["questions"])}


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
            existing.deleted = bool(item.get("deleted", existing.deleted))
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
            existing.deleted = bool(item.get("deleted", existing.deleted))
            existing.updated_at = now
        upserted_mistakes += 1

    await db.commit()
    return {
        "server_time": _iso(now),
        "upserted_nodes": upserted_nodes,
        "upserted_mistakes": upserted_mistakes,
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
    if since_dt is not None:
        node_stmt = node_stmt.where(TaxonomyNode.updated_at >= since_dt)
        mis_stmt = mis_stmt.where(Mistake.updated_at >= since_dt)

    nodes = (await db.execute(node_stmt)).scalars().all()
    mistakes = (await db.execute(mis_stmt)).scalars().all()
    return {
        "server_time": _iso(utcnow()),
        "taxonomy_nodes": [_serialize_taxonomy(n) for n in nodes],
        "mistakes": [_serialize_mistake(m) for m in mistakes],
    }


# ---------------------------------------------------------------------------
# OTA Update Manifest & Self-Hosted / Local Test Mirror Endpoint
# ---------------------------------------------------------------------------
@app.get("/api/v1/ota/latest")
async def ota_latest():
    ota_path = Path(settings.ota_dir) / "version.json"
    if ota_path.exists():
        return json.loads(ota_path.read_text(encoding="utf-8"))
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


@app.get("/api/v1/ota/download/{filename}")
async def ota_download(filename: str):
    safe_name = Path(filename).name
    target = Path(settings.ota_dir) / safe_name
    if not target.exists() or not target.is_file():
        raise HTTPException(status_code=404, detail="APK 安装包尚未发布")
    return FileResponse(
        path=str(target),
        media_type="application/vnd.android.package-archive",
        filename=safe_name,
    )
