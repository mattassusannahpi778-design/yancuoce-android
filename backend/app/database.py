from datetime import datetime, timezone
from pathlib import Path
from typing import AsyncGenerator

from sqlalchemy import Boolean, DateTime, Float, ForeignKey, Integer, String, Text
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column

from .config import settings


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class Base(DeclarativeBase):
    pass


class User(Base):
    __tablename__ = "users"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    username: Mapped[str] = mapped_column(String(64), unique=True, index=True)
    email: Mapped[str] = mapped_column(String(128), unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(256))
    display_name: Mapped[str] = mapped_column(String(64), default="")
    target_exam: Mapped[str] = mapped_column(String(64), default="考研数学二 + 408")
    exam_category: Mapped[str] = mapped_column(String(32), default="考研")
    target_school: Mapped[str] = mapped_column(String(128), default="")
    exam_target_date: Mapped[str] = mapped_column(String(32), default="")
    diorama_weather_mode: Mapped[str] = mapped_column(String(16), default="auto")
    role: Mapped[str] = mapped_column(String(32), default="user")  # admin | user
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class SystemConfig(Base):
    """Admin-managed runtime configuration (e.g., Dual-Channel Cloud LLM APIs)."""

    __tablename__ = "system_config"

    key: Mapped[str] = mapped_column(String(64), primary_key=True)
    value_json: Mapped[str] = mapped_column(Text, default="{}")
    updated_by: Mapped[str] = mapped_column(String(64), default="system")
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class TaxonomyNode(Base):
    """Calibrated 3-level knowledge taxonomy: Chapter -> Core Topic -> Specific Pattern & Trap."""

    __tablename__ = "taxonomy_nodes"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    subject: Mapped[str] = mapped_column(String(64), index=True)
    chapter: Mapped[str] = mapped_column(String(128))
    core_topic: Mapped[str] = mapped_column(String(128))
    specific_pattern: Mapped[str] = mapped_column(String(256))
    canonical_signature: Mapped[str] = mapped_column(Text, default="")
    trap_summary: Mapped[str] = mapped_column(Text, default="")
    mistake_count: Mapped[int] = mapped_column(Integer, default=0)
    merged_into_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)
    deleted: Mapped[bool] = mapped_column(Boolean, default=False)


class Mistake(Base):
    __tablename__ = "mistakes"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    source_type: Mapped[str] = mapped_column(String(32), default="exam")  # exam | camera | manual
    source_exam_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    source_question_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    subject: Mapped[str] = mapped_column(String(64), index=True)
    stem_latex: Mapped[str] = mapped_column(Text)
    options_json: Mapped[str] = mapped_column(Text, default="[]")
    image_base64: Mapped[str | None] = mapped_column(Text, nullable=True)
    diagram_base64: Mapped[str | None] = mapped_column(Text, nullable=True)
    user_wrong_note: Mapped[str] = mapped_column(Text, default="")
    correct_answer_latex: Mapped[str] = mapped_column(Text, default="")
    ai_solution_latex: Mapped[str] = mapped_column(Text, default="")
    error_cause_diagnosis: Mapped[str] = mapped_column(Text, default="")

    taxonomy_node_id: Mapped[str] = mapped_column(String(64), ForeignKey("taxonomy_nodes.id"), index=True)
    chapter: Mapped[str] = mapped_column(String(128))
    core_topic: Mapped[str] = mapped_column(String(128))
    specific_pattern: Mapped[str] = mapped_column(String(256))

    is_recurring_flag: Mapped[bool] = mapped_column(Boolean, default=False)
    recurrence_count_snapshot: Mapped[int] = mapped_column(Integer, default=1)

    # FSRS scheduling fields
    fsrs_stability: Mapped[float] = mapped_column(Float, default=1.0)
    fsrs_difficulty: Mapped[float] = mapped_column(Float, default=5.0)
    fsrs_reps: Mapped[int] = mapped_column(Integer, default=0)
    fsrs_lapses: Mapped[int] = mapped_column(Integer, default=0)
    mastery_level: Mapped[float] = mapped_column(Float, default=0.15)
    wrong_count: Mapped[int] = mapped_column(Integer, default=1)
    next_review_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)
    last_reviewed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)

    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)
    deleted: Mapped[bool] = mapped_column(Boolean, default=False)


class ExamPaper(Base):
    __tablename__ = "exam_papers"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    title: Mapped[str] = mapped_column(String(256))
    subject: Mapped[str] = mapped_column(String(64), index=True)
    year: Mapped[int] = mapped_column(Integer, index=True)
    exam_type: Mapped[str] = mapped_column(String(64), default="考研真题")
    description: Mapped[str] = mapped_column(Text, default="")
    version: Mapped[int] = mapped_column(Integer, default=1)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class ExamQuestion(Base):
    __tablename__ = "exam_questions"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    exam_id: Mapped[str] = mapped_column(String(64), ForeignKey("exam_papers.id"), index=True)
    order_num: Mapped[int] = mapped_column(Integer, default=1)
    question_type: Mapped[str] = mapped_column(String(32), default="解答题")
    stem_latex: Mapped[str] = mapped_column(Text)
    options_json: Mapped[str] = mapped_column(Text, default="[]")
    answer_latex: Mapped[str] = mapped_column(Text, default="")
    analysis_latex: Mapped[str] = mapped_column(Text, default="")
    hint_chapter: Mapped[str] = mapped_column(String(128), default="")
    hint_core_topic: Mapped[str] = mapped_column(String(128), default="")
    hint_pattern: Mapped[str] = mapped_column(String(256), default="")
    image_url: Mapped[str] = mapped_column(String(512), default="")


class ReviewLog(Base):
    __tablename__ = "review_logs"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    mistake_id: Mapped[str] = mapped_column(String(64), ForeignKey("mistakes.id"), index=True)
    rating: Mapped[int] = mapped_column(Integer)  # 1=Again, 2=Hard, 3=Good, 4=Easy
    time_spent_sec: Mapped[int] = mapped_column(Integer, default=60)
    reviewed_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class StudyDailyStat(Base):
    """Strictly preserved multi-year daily & hourly study archive for monthly analytics and AI Annual Reports."""

    __tablename__ = "study_daily_stats"

    id: Mapped[str] = mapped_column(String(96), primary_key=True)  # f"{user_id}:{date_iso}"
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    date_iso: Mapped[str] = mapped_column(String(16), index=True)  # YYYY-MM-DD
    total_seconds: Mapped[int] = mapped_column(Integer, default=0)
    hourly_seconds_json: Mapped[str] = mapped_column(Text, default="{}")
    session_count: Mapped[int] = mapped_column(Integer, default=0)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)


class AnnualReportRecord(Base):
    """Admin-published Annual & Monthly Study Wrapped Reports per user (users read-only, admin controls generation)."""

    __tablename__ = "annual_reports"

    id: Mapped[str] = mapped_column(String(96), primary_key=True)  # f"{user_id}:{year}" or f"{user_id}:{year}-{month:02d}"
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    year: Mapped[int] = mapped_column(Integer, index=True)
    month: Mapped[int] = mapped_column(Integer, default=0, index=True)  # 0 = annual, 1..12 = monthly
    report_type: Mapped[str] = mapped_column(String(16), default="annual")  # annual | monthly
    report_json: Mapped[str] = mapped_column(Text, default="{}")
    published_by: Mapped[str] = mapped_column(String(64), default="admin")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)


class AiPersona(Base):
    """Admin-configurable AI assistant personas with preset system prompts & interactive HTML render modes."""

    __tablename__ = "ai_personas"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    name: Mapped[str] = mapped_column(String(128))
    description: Mapped[str] = mapped_column(String(256), default="")
    icon_key: Mapped[str] = mapped_column(String(32), default="sparkles")
    system_prompt: Mapped[str] = mapped_column(Text, default="")
    render_mode: Mapped[str] = mapped_column(String(32), default="auto")  # auto | markdown | interactive_html
    preferred_channel: Mapped[str] = mapped_column(String(16), default="analysis")  # analysis | ocr
    temperature: Mapped[float] = mapped_column(Float, default=0.45)
    starter_prompts_json: Mapped[str] = mapped_column(Text, default="[]")
    sort_order: Mapped[int] = mapped_column(Integer, default=100)
    is_active: Mapped[bool] = mapped_column(Boolean, default=True)
    created_by: Mapped[str] = mapped_column(String(64), default="system")
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class ChatSession(Base):
    """Multi-device synced AI Q&A conversation threads (Gemini-style left history sidebar)."""

    __tablename__ = "chat_sessions"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    persona_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    title: Mapped[str] = mapped_column(String(256), default="新对话")
    pinned: Mapped[bool] = mapped_column(Boolean, default=False)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)
    deleted: Mapped[bool] = mapped_column(Boolean, default=False)


class ChatMessage(Base):
    """Persisted multi-turn messages supporting LaTeX Markdown, image uploads, and interactive HTML artifacts."""

    __tablename__ = "chat_messages"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    session_id: Mapped[str] = mapped_column(String(64), ForeignKey("chat_sessions.id"), index=True)
    user_id: Mapped[str] = mapped_column(String(64), ForeignKey("users.id"), index=True)
    role: Mapped[str] = mapped_column(String(16), default="user")  # user | assistant
    content: Mapped[str] = mapped_column(Text, default="")
    image_base64: Mapped[str | None] = mapped_column(Text, nullable=True)
    html_artifact: Mapped[str | None] = mapped_column(Text, nullable=True)
    persona_name: Mapped[str] = mapped_column(String(128), default="")
    model_used: Mapped[str] = mapped_column(String(128), default="")
    sources_json: Mapped[str] = mapped_column(Text, default="[]")
    search_queries_json: Mapped[str] = mapped_column(Text, default="[]")
    sandbox_trace_json: Mapped[str] = mapped_column(Text, default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, index=True)


def build_engine(db_path: str | None = None):
    target = Path(db_path or settings.db_path)
    target.parent.mkdir(parents=True, exist_ok=True)
    return create_async_engine(f"sqlite+aiosqlite:///{target.as_posix()}", echo=False)


engine = build_engine()
AsyncSessionLocal = async_sessionmaker(engine, expire_on_commit=False, class_=AsyncSession)


async def init_db(target_engine=None) -> None:
    eng = target_engine or engine
    async with eng.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)
        # Non-destructive column migrations for existing SQLite databases
        res = await conn.exec_driver_sql("PRAGMA table_info(exam_questions)")
        cols = {row[1] for row in res.fetchall()}
        if "image_url" not in cols:
            await conn.exec_driver_sql("ALTER TABLE exam_questions ADD COLUMN image_url VARCHAR(512) DEFAULT ''")

        ures = await conn.exec_driver_sql("PRAGMA table_info(users)")
        ucols = {row[1] for row in ures.fetchall()}
        if "exam_category" not in ucols:
            await conn.exec_driver_sql("ALTER TABLE users ADD COLUMN exam_category VARCHAR(32) DEFAULT '考研'")
        if "target_school" not in ucols:
            await conn.exec_driver_sql("ALTER TABLE users ADD COLUMN target_school VARCHAR(128) DEFAULT ''")
        if "exam_target_date" not in ucols:
            await conn.exec_driver_sql("ALTER TABLE users ADD COLUMN exam_target_date VARCHAR(32) DEFAULT ''")
        if "diorama_weather_mode" not in ucols:
            await conn.exec_driver_sql("ALTER TABLE users ADD COLUMN diorama_weather_mode VARCHAR(16) DEFAULT 'auto'")

        ar_res = await conn.exec_driver_sql("PRAGMA table_info(annual_reports)")
        ar_cols = {row[1] for row in ar_res.fetchall()}
        if "month" not in ar_cols:
            await conn.exec_driver_sql("ALTER TABLE annual_reports ADD COLUMN month INTEGER DEFAULT 0")
        if "report_type" not in ar_cols:
            await conn.exec_driver_sql("ALTER TABLE annual_reports ADD COLUMN report_type VARCHAR(16) DEFAULT 'annual'")

        cmres = await conn.exec_driver_sql("PRAGMA table_info(chat_messages)")
        cmcols = {row[1] for row in cmres.fetchall()}
        if "sources_json" not in cmcols:
            await conn.exec_driver_sql("ALTER TABLE chat_messages ADD COLUMN sources_json TEXT DEFAULT '[]'")
        if "search_queries_json" not in cmcols:
            await conn.exec_driver_sql("ALTER TABLE chat_messages ADD COLUMN search_queries_json TEXT DEFAULT '[]'")
        if "sandbox_trace_json" not in cmcols:
            await conn.exec_driver_sql("ALTER TABLE chat_messages ADD COLUMN sandbox_trace_json TEXT DEFAULT ''")


async def get_db() -> AsyncGenerator[AsyncSession, None]:
    async with AsyncSessionLocal() as session:
        yield session
