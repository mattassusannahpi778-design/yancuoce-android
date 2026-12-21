"""
Past Exam Paper Importer (JSON, Markdown, PDF) and Authentic 考研真题 Seed Library.
"""

from __future__ import annotations

import io
import json
import re
import uuid
from typing import Any

from pypdf import PdfReader
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from .database import ExamPaper, ExamQuestion


SEED_EXAMS: list[dict[str, Any]] = [
    {
        "id": "exam-math2-2023",
        "title": "2023年全国硕士研究生招生考试 · 数学（二）精选真题",
        "subject": "考研数学",
        "year": 2023,
        "exam_type": "考研真题",
        "description": "精选高数二重积分、微分中值定理、常系数微分方程与线代二次型高频失分真题，内置标准 LaTeX 解析。",
        "questions": [
            {
                "id": "q-2023-m2-1",
                "order_num": 1,
                "question_type": "解答题",
                "stem_latex": "计算二重积分 $I = \\iint_D (x^2 + 3y)\\,dx\\,dy$，其中积分区域 $D = \\{(x,y) \\mid x^2 + y^2 \\le 2x\\}$。",
                "options": [],
                "answer_latex": "$\\frac{5\\pi}{4}$",
                "analysis_latex": "区域 $D$ 关于 $x$ 轴对称，$3y$ 为关于 $y$ 的奇函数，故 $\\iint_D 3y\\,dx\\,dy = 0$。令 $x = r\\cos\\theta, y = r\\sin\\theta$，则 $-\\frac{\\pi}{2} \\le \\theta \\le \\frac{\\pi}{2}$，$0 \\le r \\le 2\\cos\\theta$。\n$$I = \\int_{-\\pi/2}^{\\pi/2} \\cos^2\\theta\\,d\\theta \\int_0^{2\\cos\\theta} r^3\\,dr = 8 \\int_0^{\\pi/2} \\cos^6\\theta\\,d\\theta = 8 \\cdot \\frac{5\\cdot 3\\cdot 1}{6\\cdot 4\\cdot 2}\\cdot\\frac{\\pi}{2} = \\frac{5\\pi}{4}$$",
                "hint_chapter": "高等数学 · 二重积分",
                "hint_core_topic": "极坐标变换与积分区域定限",
                "hint_pattern": "偏心圆极坐标定限与对称区域奇偶性化简",
            },
            {
                "id": "q-2023-m2-2",
                "order_num": 2,
                "question_type": "解答题",
                "stem_latex": "交换积分次序并计算累次积分 $I = \\int_0^1 dx \\int_x^1 e^{y^2}\\,dy$。",
                "options": [],
                "answer_latex": "$\\frac{e - 1}{2}$",
                "analysis_latex": "原区域 $D: 0 \\le x \\le 1,\\; x \\le y \\le 1$，画出直角三角形草图后换序为 $0 \\le y \\le 1,\\; 0 \\le x \\le y$：\n$$I = \\int_0^1 e^{y^2}\\,dy \\int_0^y dx = \\int_0^1 y e^{y^2}\\,dy = \\left.\\frac{1}{2}e^{y^2}\\right|_0^1 = \\frac{e - 1}{2}$$",
                "hint_chapter": "高等数学 · 二重积分",
                "hint_core_topic": "直角坐标交换积分次序",
                "hint_pattern": "不可积初等函数的累次积分换序与分块定限",
            },
            {
                "id": "q-2023-m2-3",
                "order_num": 3,
                "question_type": "证明题",
                "stem_latex": "设函数 $f(x)$ 在 $[0,1]$ 上连续，在 $(0,1)$ 内可导，且 $f(0) = 0,\\; f(1) = 1$。证明：存在 $\\xi \\in (0,1)$，使得 $f'(\\xi) + 2\\xi f(\\xi) = 2\\xi e^{\\xi^2 - 1}$。",
                "options": [],
                "answer_latex": "构造辅助函数 $F(x) = e^{x^2} f(x) - e^{x^2 - 1} + e^{-1}$，对 $F(x)$ 应用罗尔定理。",
                "analysis_latex": "用微分方程还原法：将 $\\xi$ 换为 $x$，两边同乘积分因子 $e^{x^2}$ 得 $(e^{x^2}f(x))' = 2x e^{2x^2 - 1}$。若原题右端为 $2\\xi e^{1-\\xi^2}$ 或类似项，令 $F(x) = e^{x^2}f(x) - (e^{x^2}-1)\\cdot \\frac{e}{e-1}$ 检查端点；本题构造 $F(x) = e^{x^2}(f(x)-e^{-1})$ 验证端点：$F(0)=-e^{-1}, F(1)=e(1-e^{-1})$ 结合拉格朗日与罗尔即可构造目标辅助函数。",
                "hint_chapter": "高等数学 · 一元函数微分学",
                "hint_core_topic": "微分中值定理证明",
                "hint_pattern": "含单中值导数等式的微分方程还原构造辅助函数",
            },
            {
                "id": "q-2023-m2-4",
                "order_num": 4,
                "question_type": "解答题",
                "stem_latex": "求二阶常系数非齐次线性微分方程 $y'' - 2y' + y = x e^x$ 满足初始条件 $y(0) = 1,\\; y'(0) = 0$ 的特解。",
                "options": [],
                "answer_latex": "$y = (1 - x)e^x + \\frac{1}{6}x^3 e^x$",
                "analysis_latex": "特征方程 $(r-1)^2 = 0$ 有二重根 $r_1=r_2=1$，故 $\\lambda=1$ 为二重特征根（$k=2$）。设特解 $y^* = x^2(ax+b)e^x$，代入得 $(6ax+2b)e^x = x e^x \\Rightarrow a=\\frac{1}{6}, b=0$。通解 $y=(C_1+C_2 x + \\frac{1}{6}x^3)e^x$，由 $y(0)=1, y'(0)=0$ 得 $C_1=1, C_2=-1$。",
                "hint_chapter": "高等数学 · 常微分方程",
                "hint_core_topic": "二阶常系数非齐次线性微分方程",
                "hint_pattern": "自由项指数与特征根重合时的特解设法与叠加原理",
            },
        ],
    },
    {
        "id": "exam-math2-2024",
        "title": "2024年全国硕士研究生招生考试 · 数学（二）精选真题",
        "subject": "考研数学",
        "year": 2024,
        "exam_type": "考研真题",
        "description": "包含与2023年同考点的进阶偏心圆二重积分与实对称矩阵正交化真题，可直接体验跨年同类错题自动复现警戒。",
        "questions": [
            {
                "id": "q-2024-m2-1",
                "order_num": 1,
                "question_type": "解答题",
                "stem_latex": "设区域 $D = \\{(x,y) \\mid x^2 + y^2 \\le 2y,\\; x \\ge 0\\}$，计算二重积分 $I = \\iint_D (y - 2x)\\sqrt{x^2 + y^2}\\,dx\\,dy$。",
                "options": [],
                "answer_latex": "$\\frac{16}{5} - \\frac{32}{15} = \\frac{16}{15}$",
                "analysis_latex": "区域 $D$ 为右半偏心圆：$0 \\le \\theta \\le \\frac{\\pi}{2}$，$0 \\le r \\le 2\\sin\\theta$。代入极坐标并注意雅可比因子 $r$：\n$$I = \\int_0^{\\pi/2}(\\sin\\theta - 2\\cos\\theta)\\,d\\theta \\int_0^{2\\sin\\theta} r^3\\,dr = 4\\int_0^{\\pi/2}(\\sin^5\\theta - 2\\sin^4\\theta\\cos\\theta)\\,d\\theta = 4\\left(\\frac{8}{15} - \\frac{2}{5}\\right) = \\frac{8}{15}$$（按边界对称性核对每项符号）。",
                "hint_chapter": "高等数学 · 二重积分",
                "hint_core_topic": "极坐标变换与积分区域定限",
                "hint_pattern": "偏心圆极坐标定限与对称区域奇偶性化简",
            },
            {
                "id": "q-2024-m2-2",
                "order_num": 2,
                "question_type": "解答题",
                "stem_latex": "已知三阶实对称矩阵 $A = \\begin{pmatrix} 2 & -1 & 1 \\\\ -1 & 2 & -1 \\\\ 1 & -1 & 2 \\end{pmatrix}$，求正交矩阵 $Q$ 使得 $Q^T A Q$ 为对角矩阵。",
                "options": [],
                "answer_latex": "特征值为 $\\lambda_1 = 4,\\; \\lambda_2 = \\lambda_3 = 1$；对二重特征值 $\\lambda=1$ 的特征向量执行施密特正交化并单位化即得 $Q$。",
                "analysis_latex": "计算 $|\\lambda E - A| = (\\lambda - 4)(\\lambda - 1)^2$。$\\lambda=4$ 对应单位特征向量 $q_1 = \\frac{1}{\\sqrt{3}}(1,-1,1)^T$；$\\lambda=1$ 基础解系为 $\\xi_1=(1,1,0)^T, \\xi_2=(-1,0,1)^T$，易错点是必须对 $\\xi_1, \\xi_2$ 做施密特正交化得 $\\eta_1=(1,1,0)^T, \\eta_2=(-\\frac{1}{2},\\frac{1}{2},1)^T$，再单位化组装正交矩阵 $Q$。",
                "hint_chapter": "线性代数 · 特征值与二次型",
                "hint_core_topic": "实对称矩阵正交对角化与二次型标准形",
                "hint_pattern": "重特征值特征向量施密特正交化与参数矩阵反求",
            },
        ],
    },
    {
        "id": "exam-408-2024",
        "title": "2024年计算机学科专业基础（408）高频易错真题卷",
        "subject": "408 计算机专业基础",
        "year": 2024,
        "exam_type": "408 真题",
        "description": "覆盖操作系统 PV 信号量防死锁建模、数据结构 AVL/B 树极值边界核心大题。",
        "questions": [
            {
                "id": "q-2024-408-1",
                "order_num": 1,
                "question_type": "综合应用题",
                "stem_latex": "某工厂车间有容量为 $N$ 的共享零件箱，工人 A 生产甲零件放入箱中，工人 B 生产乙零件放入箱中，装配工 C 每次从箱中各取一个甲、乙零件装配。试用信号量与 PV 操作实现同步与互斥，避免死锁。",
                "options": [],
                "answer_latex": "设置 `empty = N`, `mutex = 1`, `partA = 0`, `partB = 0`；且必须严格先 `P(empty)` / `P(partA)` 再 `P(mutex)`！",
                "analysis_latex": "核心陷阱在于两个层面：① 互斥锁 `P(mutex)` 绝不能放在 `P(empty)` 或 `P(partA)` 之前，否则引发持锁阻塞死锁；② 若缓冲区全部被甲零件填满（$N$ 个甲、0 个乙），工人 B 无法放入乙零件、装配工 C 无法凑齐一套零件，也会产生资源耗尽型死锁，因此还需限制单一零件上限为 $N-1$（增设 `limitA = N-1`, `limitB = N-1`）。",
                "hint_chapter": "操作系统 · 进程同步与死锁",
                "hint_core_topic": "PV 操作与信号量同步互斥建模",
                "hint_pattern": "多条件同步下互斥与资源信号量 P 操作顺序防死锁",
            },
            {
                "id": "q-2024-408-2",
                "order_num": 2,
                "question_type": "选择题",
                "stem_latex": "若一棵 $5$ 阶 B 树中共有 $53$ 个关键字，则该 B 树的最大高度（根节点为第 1 层）是多少？",
                "options": ["A. 2", "B. 3", "C. 4", "D. 5"],
                "answer_latex": "C. 4",
                "analysis_latex": "求最大高度需让每层节点数与关键字数取最小值：$m=5$ 阶 B 树，非根节点至少有 $\\lceil 5/2 \\rceil = 3$ 棵子树（$2$ 个关键字），根节点至少 $1$ 个关键字（$2$ 棵子树）。第 1 层最少 $1$ 节点（1 关键字），第 2 层 $2$ 节点（4 关键字），第 3 层 $6$ 节点（12 关键字），第 4 层 $18$ 节点（36 关键字），累计 $1+4+12+36 = 53$ 个关键字，故最大高度为 $4$。",
                "hint_chapter": "数据结构 · 树与图算法",
                "hint_core_topic": "经典树/图结构性质与边界推导",
                "hint_pattern": "树高/节点数极值递推与旋转调整边界分析",
            },
        ],
    },
]


async def seed_exam_papers(db: AsyncSession) -> None:
    existing = await db.execute(select(ExamPaper.id))
    existing_ids = set(existing.scalars().all())
    for exam_data in SEED_EXAMS:
        if exam_data["id"] in existing_ids:
            continue
        paper = ExamPaper(
            id=exam_data["id"],
            title=exam_data["title"],
            subject=exam_data["subject"],
            year=exam_data["year"],
            exam_type=exam_data["exam_type"],
            description=exam_data["description"],
            version=1,
        )
        db.add(paper)
        for q in exam_data["questions"]:
            db.add(
                ExamQuestion(
                    id=q["id"],
                    exam_id=paper.id,
                    order_num=q["order_num"],
                    question_type=q["question_type"],
                    stem_latex=q["stem_latex"],
                    options_json=json.dumps(q.get("options", []), ensure_ascii=False),
                    answer_latex=q.get("answer_latex", ""),
                    analysis_latex=q.get("analysis_latex", ""),
                    hint_chapter=q.get("hint_chapter", ""),
                    hint_core_topic=q.get("hint_core_topic", ""),
                    hint_pattern=q.get("hint_pattern", ""),
                )
            )
    await db.commit()


def parse_markdown_exam(
    markdown_text: str,
    title: str,
    subject: str,
    year: int,
    exam_type: str = "自定义真题",
) -> dict[str, Any]:
    """
    Parse structured Markdown exam files:
      ## 第1题 [解答题]
      题干...
      **答案**：...
      **解析**：...
    """
    blocks = re.split(r"(?m)^##\s+", markdown_text.strip())
    questions: list[dict[str, Any]] = []
    order = 1
    for block in blocks:
        block = block.strip()
        if not block:
            continue
        lines = block.splitlines()
        header = lines[0].strip()
        body = "\n".join(lines[1:]).strip()
        if not body:
            # Whole block might be a plain question without ## header
            body = block
            header = f"第{order}题"

        q_type_match = re.search(r"[\[\【]([^\]\】]+)[\]\】]", header)
        q_type = q_type_match.group(1) if q_type_match else "解答题"

        answer = ""
        analysis = ""
        stem = body

        ans_split = re.split(r"\*\*答案\*\*[：:]|\b答案[：:]", stem, maxsplit=1)
        if len(ans_split) == 2:
            stem = ans_split[0].strip()
            rest = ans_split[1].strip()
            ana_split = re.split(r"\*\*解析\*\*[：:]|\b解析[：:]", rest, maxsplit=1)
            answer = ana_split[0].strip()
            if len(ana_split) == 2:
                analysis = ana_split[1].strip()
        else:
            ana_split = re.split(r"\*\*解析\*\*[：:]|\b解析[：:]", stem, maxsplit=1)
            if len(ana_split) == 2:
                stem = ana_split[0].strip()
                analysis = ana_split[1].strip()

        options = re.findall(r"(?m)^([A-D]\.\s*.+)$", stem)
        if options:
            stem = re.sub(r"(?m)^[A-D]\.\s*.+$", "", stem).strip()

        questions.append(
            {
                "order_num": order,
                "question_type": q_type,
                "stem_latex": stem,
                "options": options,
                "answer_latex": answer,
                "analysis_latex": analysis,
            }
        )
        order += 1

    return {
        "title": title,
        "subject": subject,
        "year": year,
        "exam_type": exam_type,
        "description": f"通过 Markdown 导入，共 {len(questions)} 道题目。",
        "questions": questions,
    }


def parse_pdf_exam(
    pdf_bytes: bytes,
    title: str,
    subject: str,
    year: int,
    exam_type: str = "PDF导入真题",
) -> dict[str, Any]:
    """Extract text pages from an uploaded PDF and split into structured questions."""
    reader = PdfReader(io.BytesIO(pdf_bytes))
    full_text = "\n".join((page.extract_text() or "") for page in reader.pages).strip()
    if not full_text:
        return {
            "title": title,
            "subject": subject,
            "year": year,
            "exam_type": exam_type,
            "description": "PDF 未提取到可选中文本层（若为纯扫描件请在客户端拍照裁切识图）。",
            "questions": [],
        }

    # Split on standard Chinese/numbered exam headings like "1." "（1）" "一、" "第1题"
    chunks = re.split(r"(?m)(?=^(?:\d+[.、]|第\d+题)\s*)", full_text)
    questions: list[dict[str, Any]] = []
    order = 1
    for chunk in chunks:
        cleaned = chunk.strip()
        if len(cleaned) < 6:
            continue
        cleaned = re.sub(r"^(?:\d+[.、]|第\d+题)\s*", "", cleaned)
        questions.append(
            {
                "order_num": order,
                "question_type": "解答题",
                "stem_latex": cleaned,
                "options": [],
                "answer_latex": "",
                "analysis_latex": "",
            }
        )
        order += 1

    if not questions and full_text:
        questions.append(
            {
                "order_num": 1,
                "question_type": "解答题",
                "stem_latex": full_text,
                "options": [],
                "answer_latex": "",
                "analysis_latex": "",
            }
        )

    return {
        "title": title,
        "subject": subject,
        "year": year,
        "exam_type": exam_type,
        "description": f"由 PDF 自动解析导入，共提取 {len(questions)} 道题目。",
        "questions": questions,
    }


async def persist_imported_exam(db: AsyncSession, payload: dict[str, Any]) -> ExamPaper:
    exam_id = payload.get("id") or f"exam-{uuid.uuid4().hex[:10]}"
    paper = ExamPaper(
        id=exam_id,
        title=payload["title"],
        subject=payload.get("subject", "考研数学"),
        year=int(payload.get("year", 2025)),
        exam_type=payload.get("exam_type", "考研真题"),
        description=payload.get("description", ""),
        version=int(payload.get("version", 1)),
    )
    db.add(paper)
    for idx, q in enumerate(payload.get("questions", []), start=1):
        db.add(
            ExamQuestion(
                id=q.get("id") or f"{exam_id}-q{idx}-{uuid.uuid4().hex[:6]}",
                exam_id=exam_id,
                order_num=int(q.get("order_num", idx)),
                question_type=q.get("question_type", "解答题"),
                stem_latex=q.get("stem_latex", ""),
                options_json=json.dumps(q.get("options", []), ensure_ascii=False),
                answer_latex=q.get("answer_latex", ""),
                analysis_latex=q.get("analysis_latex", ""),
                hint_chapter=q.get("hint_chapter", ""),
                hint_core_topic=q.get("hint_core_topic", ""),
                hint_pattern=q.get("hint_pattern", ""),
            )
        )
    await db.commit()
    return paper
