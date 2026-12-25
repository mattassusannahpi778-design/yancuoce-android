"""
Calibrated 3-Level Taxonomy Classification, Semantic Recurrence Clustering,
Multimodal Vision OCR, Deep Error Diagnosis, and Isomorphic Variant Generation.
"""

from __future__ import annotations

import json
import math
import re
from dataclasses import dataclass, field
from typing import Any

import httpx

from .config import settings
from .linux_sandbox import (
    compile_html_in_sandbox,
    run_graphviz_in_sandbox,
    run_python_in_sandbox,
)


@dataclass
class DualLlmConfig:
    """
    Three completely independent cloud model API channels + Tavily Web Search (Admin-managed):
      1) OCR Channel: Photo -> LaTeX formula + diagram bounding box extraction (optionally exposed in Q&A too!)
      2) Analysis Channel: 3-level taxonomy classification, recurrence clustering, diagnosis & annual reports
      3) Chat Channel: Multi-model Q&A pool where Admin assigns per-model thinking_level & capability description
      4) Web Search: Tavily API key (server-side only) enabling real-time web grounding for ALL Q&A models
    """

    ocr_base_url: str = ""
    ocr_api_key: str = ""
    ocr_model: str = ""
    ocr_thinking_level: str = "low"  # default | minimal | low | medium | high
    ocr_include_in_chat: bool = True
    ocr_model_description: str = ""

    analysis_base_url: str = ""
    analysis_api_key: str = ""
    analysis_model: str = ""
    analysis_thinking_level: str = "medium"  # default | minimal | low | medium | high

    chat_base_url: str = ""
    chat_api_key: str = ""
    chat_models: list[dict[str, str]] = field(default_factory=list)

    tavily_api_key: str = ""

    def effective_ocr(self) -> tuple[str, str, str, str]:
        base = (self.ocr_base_url or settings.llm_base_url or "https://dashscope.aliyuncs.com/compatible-mode/v1").strip().rstrip("/")
        key = (self.ocr_api_key or settings.llm_api_key or "").strip()
        model = (self.ocr_model or settings.llm_vision_model or "qwen-vl-max").strip()
        level = (self.ocr_thinking_level or "default").strip().lower()
        return base, key, model, level

    def effective_analysis(self) -> tuple[str, str, str, str]:
        base = (self.analysis_base_url or settings.llm_base_url or "https://api.deepseek.com/v1").strip().rstrip("/")
        key = (self.analysis_api_key or settings.llm_api_key or "").strip()
        model = (self.analysis_model or settings.llm_model or "deepseek-chat").strip()
        level = (self.analysis_thinking_level or "default").strip().lower()
        return base, key, model, level

    def normalized_chat_models(self) -> list[dict[str, str]]:
        out: list[dict[str, str]] = []
        seen: set[str] = set()
        for item in self.chat_models or []:
            if not isinstance(item, dict):
                continue
            m = str(item.get("model") or "").strip()
            if not m or m in seen:
                continue
            seen.add(m)
            lvl = str(item.get("thinking_level") or "default").strip().lower()
            if lvl not in {"default", "minimal", "low", "medium", "high"}:
                lvl = "default"
            label = str(item.get("label") or "").strip() or m
            desc = str(item.get("description") or "").strip()[:120]
            out.append({
                "model": m,
                "label": label,
                "description": desc,
                "thinking_level": lvl,
                "source_channel": "chat",
            })
        return out

    def list_public_chat_models(self) -> list[dict[str, str]]:
        """
        Return the complete Q&A model roster visible to users:
          - Channel 3 enabled models (each with Admin's description + thinking_level)
          - Plus Channel 1 (OCR) model when `ocr_include_in_chat` is True and Channel 1 has a model configured
        """
        roster = self.normalized_chat_models()
        if self.ocr_include_in_chat:
            _, ocr_key, ocr_model, ocr_level = self.effective_ocr()
            if ocr_model and (ocr_key or self.ocr_model.strip()):
                # Avoid duplicate model ID only if same channel; allow Channel 1 explicitly even if distinct provider
                if not any(x["model"] == ocr_model and x["source_channel"] == "ocr" for x in roster):
                    roster.append({
                        "model": ocr_model,
                        "label": ocr_model,
                        "description": (self.ocr_model_description or "").strip()[:120],
                        "thinking_level": ocr_level if ocr_level in {"default", "minimal", "low", "medium", "high"} else "default",
                        "source_channel": "ocr",
                    })
        return roster

    def effective_chat(
        self,
        selected_model: str | None = None,
        source_channel: str | None = None,
    ) -> tuple[str, str, str, str]:
        """
        Resolve Q&A endpoint, key, model, and Admin-mapped thinking_level:
          - Supports selecting Channel 1 (OCR) model when `ocr_include_in_chat` is enabled
          - Supports selecting any Admin-enabled Channel 3 model with its bound thinking_level
          - Falls back to Channel 2 only if neither Channel 3 nor Channel 1 Q&A models are configured
        """
        req_m = (selected_model or "").strip()
        req_ch = (source_channel or "").strip().lower()

        # 1. Explicit Channel 1 selection (or matching Channel 1 model when not in Channel 3)
        if self.ocr_include_in_chat:
            ocr_base, ocr_key, ocr_model, ocr_level = self.effective_ocr()
            if req_ch == "ocr" and (not req_m or req_m.lower() == ocr_model.lower()):
                return ocr_base, ocr_key, ocr_model, ocr_level

        # 2. Channel 3 multi-model lookup
        models = self.normalized_chat_models()
        c_base = (self.chat_base_url or "").strip().rstrip("/")
        c_key = (self.chat_api_key or "").strip()
        if models:
            matched = next((x for x in models if x["model"] == req_m), None)
            if matched is None and req_m:
                matched = next((x for x in models if x["model"].lower() == req_m.lower()), None)
            if matched is not None:
                ana_base, ana_key, _, _ = self.effective_analysis()
                return c_base or ana_base, c_key or ana_key, matched["model"], matched["thinking_level"]

        # 3. If requested model matches Channel 1 model (even without source_channel hint)
        if self.ocr_include_in_chat and req_m:
            ocr_base, ocr_key, ocr_model, ocr_level = self.effective_ocr()
            if req_m.lower() == ocr_model.lower():
                return ocr_base, ocr_key, ocr_model, ocr_level

        # 4. Default to first Channel 3 model if present, else Channel 1 if enabled, else Channel 2
        if models:
            ana_base, ana_key, _, _ = self.effective_analysis()
            first = models[0]
            return c_base or ana_base, c_key or ana_key, first["model"], first["thinking_level"]
        if c_base or c_key:
            ana_base, ana_key, ana_model, ana_level = self.effective_analysis()
            return c_base or ana_base, c_key or ana_key, ana_model, ana_level
        if self.ocr_include_in_chat:
            ocr_base, ocr_key, ocr_model, ocr_level = self.effective_ocr()
            if ocr_key:
                return ocr_base, ocr_key, ocr_model, ocr_level
        return self.effective_analysis()


def normalize_latex_for_katex(text: str) -> str:
    """
    Sanitize & normalize LLM-emitted LaTeX so offline KaTeX never renders garbled symbols:
      - Converts \\[ ... \\] -> $$ ... $$ and \\( ... \\) -> $ ... $
      - Fixes stray Chinese commas/brackets inside math spans
      - Normalizes common non-standard commands
    """
    if not text:
        return ""
    s = text.replace("\\[", "$$").replace("\\]", "$$")
    s = s.replace("\\(", "$").replace("\\)", "$")
    s = s.replace("\\\\frac", "\\frac").replace("\\\\iint", "\\iint").replace("\\\\int", "\\int")
    return s.strip()


# Backwards-compatible alias
LlmConfigOverride = DualLlmConfig


def _char_ngrams(text: str, n: int = 2) -> dict[str, int]:
    cleaned = re.sub(r"[\s，。；、：！？（）()\[\]{}\$\\\\^_+\-=<>/*.,:;\"'`]+", "", text.lower())
    if not cleaned:
        return {}
    if len(cleaned) < n:
        return {cleaned: 1}
    counts: dict[str, int] = {}
    for i in range(len(cleaned) - n + 1):
        g = cleaned[i : i + n]
        counts[g] = counts.get(g, 0) + 1
    return counts


def _cosine_sim(a: dict[str, int], b: dict[str, int]) -> float:
    if not a or not b:
        return 0.0
    dot = sum(v * b.get(k, 0) for k, v in a.items())
    if dot == 0:
        return 0.0
    norm_a = math.sqrt(sum(v * v for v in a.values()))
    norm_b = math.sqrt(sum(v * v for v in b.values()))
    return dot / (norm_a * norm_b)


def compute_pattern_similarity(
    cand_chapter: str,
    cand_topic: str,
    cand_pattern: str,
    cand_sig: str,
    existing: dict[str, Any],
) -> float:
    """
    Hybrid structural + lexical similarity for Level-3 pattern deduplication.
    Prevents fragmenting identical exam patterns under slightly different wording.
    """
    pat_sim = _cosine_sim(
        _char_ngrams(cand_pattern + " " + cand_sig, 2),
        _char_ngrams(
            f"{existing.get('specific_pattern', '')} {existing.get('canonical_signature', '')}", 2
        ),
    )
    topic_sim = _cosine_sim(
        _char_ngrams(cand_topic, 2),
        _char_ngrams(existing.get("core_topic", ""), 2),
    )
    chapter_bonus = 0.12 if existing.get("chapter", "") == cand_chapter else 0.0
    return round(min(1.0, pat_sim * 0.72 + topic_sim * 0.22 + chapter_bonus), 4)


def find_best_existing_pattern(
    cand_chapter: str,
    cand_topic: str,
    cand_pattern: str,
    cand_sig: str,
    existing_nodes: list[dict[str, Any]],
    threshold: float = 0.56,
) -> tuple[dict[str, Any] | None, float]:
    best_node = None
    best_score = 0.0
    for node in existing_nodes:
        score = compute_pattern_similarity(cand_chapter, cand_topic, cand_pattern, cand_sig, node)
        if score > best_score:
            best_score = score
            best_node = node
    if best_node is not None and best_score >= threshold:
        return best_node, best_score
    return None, best_score


def _extract_json_block(raw: str) -> dict[str, Any]:
    text = raw.strip()
    fence = re.search(r"```(?:json)?\s*(\{.*?\})\s*```", text, re.S)
    if fence:
        text = fence.group(1)
    else:
        start = text.find("{")
        end = text.rfind("}")
        if start != -1 and end != -1 and end > start:
            text = text[start : end + 1]
    return json.loads(text)


def _is_native_gemini_url(base_url: str) -> bool:
    u = base_url.lower().rstrip("/")
    return "generativelanguage.googleapis.com" in u and not u.endswith("/openai")


async def list_available_models(base_url: str, api_key: str) -> list[str]:
    """
    Auto-fetch available model IDs from either:
      - Google Gemini native v1beta (`GET {base_url}/models?key={api_key}`)
      - OpenAI-compatible endpoints (`GET {base_url}/models` with Bearer token)
    """
    clean_base = base_url.strip().rstrip("/")
    clean_key = api_key.strip()
    if not clean_base or not clean_key:
        raise ValueError("请先填写 Base URL 与 API Key")

    async with httpx.AsyncClient(timeout=20.0) as client:
        if _is_native_gemini_url(clean_base):
            resp = await client.get(f"{clean_base}/models", params={"key": clean_key})
            resp.raise_for_status()
            raw_models = resp.json().get("models", [])
            names = [
                m["name"].removeprefix("models/")
                for m in raw_models
                if "generateContent" in (m.get("supportedGenerationMethods") or [])
            ]
            # Sort newest Gemini 3.5 / 3.1 / 3 / 2.5 models first
            def rank(n: str) -> tuple[int, str]:
                if "gemini-3.5" in n:
                    return (0, n)
                if "gemini-3.1" in n:
                    return (1, n)
                if "gemini-3-" in n:
                    return (2, n)
                if "gemini-2.5" in n:
                    return (3, n)
                return (4, n)

            return sorted(dict.fromkeys(names), key=rank)
        else:
            resp = await client.get(
                f"{clean_base}/models",
                headers={"Authorization": f"Bearer {clean_key}"},
            )
            resp.raise_for_status()
            data = resp.json().get("data", [])
            names = [m["id"] for m in data if isinstance(m, dict) and m.get("id")]
            return sorted(dict.fromkeys(names))


async def _call_gemini_native(
    base_url: str,
    api_key: str,
    model: str,
    messages: list[dict[str, Any]],
    temperature: float = 0.2,
    thinking_level: str = "default",
    json_mode: bool = True,
) -> str:
    """
    Native Google Gemini REST API (`.../v1beta/models/{model}:generateContent?key=...`).
    Supports systemInstruction, multimodal inlineData (JPEG/PNG base64), thinkingConfig.thinkingLevel, and JSON output.
    """
    model_name = model.removeprefix("models/").strip()
    url = f"{base_url.rstrip('/')}/models/{model_name}:generateContent"

    system_texts: list[str] = []
    contents: list[dict[str, Any]] = []

    for msg in messages:
        role = msg.get("role", "user")
        content = msg.get("content", "")
        if role == "system":
            if isinstance(content, str) and content.strip():
                system_texts.append(content.strip())
            continue

        parts: list[dict[str, Any]] = []
        if isinstance(content, str):
            parts.append({"text": content})
        elif isinstance(content, list):
            for item in content:
                if item.get("type") == "text":
                    parts.append({"text": item.get("text", "")})
                elif item.get("type") == "image_url":
                    img_url = item.get("image_url", {}).get("url", "")
                    if img_url.startswith("data:") and ";base64," in img_url:
                        header, b64 = img_url.split(";base64,", 1)
                        mime = header.removeprefix("data:") or "image/jpeg"
                        parts.append({"inlineData": {"mimeType": mime, "data": b64}})
        if parts:
            contents.append({"role": "model" if role == "assistant" else "user", "parts": parts})

    gen_cfg: dict[str, Any] = {
        "temperature": temperature,
    }
    if json_mode:
        gen_cfg["responseMimeType"] = "application/json"
    clean_level = (thinking_level or "default").strip().lower()
    if clean_level in {"minimal", "low", "medium", "high"}:
        gen_cfg["thinkingConfig"] = {"thinkingLevel": clean_level.upper()}

    payload: dict[str, Any] = {
        "contents": contents,
        "generationConfig": gen_cfg,
    }
    if system_texts:
        payload["systemInstruction"] = {"parts": [{"text": "\n\n".join(system_texts)}]}

    async with httpx.AsyncClient(timeout=90.0) as client:
        resp = await client.post(url, params={"key": api_key}, json=payload)
        # Fallback if a specific model does not support thinkingConfig
        if resp.status_code == 400 and "thinkingConfig" in gen_cfg:
            gen_cfg.pop("thinkingConfig", None)
            resp = await client.post(url, params={"key": api_key}, json=payload)
        resp.raise_for_status()
        data = resp.json()
        candidates = data.get("candidates") or []
        if not candidates:
            raise RuntimeError(f"Gemini returned no candidates: {str(data)[:200]}")
        parts = candidates[0].get("content", {}).get("parts", [])
        visible_texts = [p.get("text", "") for p in parts if isinstance(p, dict) and p.get("text") and not p.get("thought")]
        if visible_texts:
            return "\n".join(visible_texts)
        return "\n".join(p.get("text", "") for p in parts if isinstance(p, dict) and p.get("text"))


async def _call_direct_llm(
    *,
    base_url: str,
    api_key: str,
    model: str,
    thinking_level: str,
    messages: list[dict[str, Any]],
    temperature: float = 0.2,
    json_mode: bool = True,
) -> str:
    if not api_key:
        raise RuntimeError("NO_LLM_API_KEY")

    if _is_native_gemini_url(base_url):
        return await _call_gemini_native(
            base_url,
            api_key,
            model,
            messages,
            temperature=temperature,
            thinking_level=thinking_level,
            json_mode=json_mode,
        )

    url = f"{base_url}/chat/completions"
    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
    }
    payload: dict[str, Any] = {
        "model": model,
        "messages": messages,
        "temperature": temperature,
    }
    if thinking_level in {"minimal", "low", "medium", "high"}:
        payload["reasoning_effort"] = "low" if thinking_level == "minimal" else thinking_level
    async with httpx.AsyncClient(timeout=90.0) as client:
        resp = await client.post(url, headers=headers, json=payload)
        if resp.status_code == 400 and "reasoning_effort" in payload:
            payload.pop("reasoning_effort", None)
            resp = await client.post(url, headers=headers, json=payload)
        resp.raise_for_status()
        data = resp.json()
        return data["choices"][0]["message"]["content"]


async def _call_openai_chat(
    messages: list[dict[str, Any]],
    override: DualLlmConfig,
    use_vision: bool = False,
    temperature: float = 0.2,
    json_mode: bool = True,
) -> str:
    base_url, api_key, model, thinking_level = override.effective_ocr() if use_vision else override.effective_analysis()
    return await _call_direct_llm(
        base_url=base_url,
        api_key=api_key,
        model=model,
        thinking_level=thinking_level,
        messages=messages,
        temperature=temperature,
        json_mode=json_mode,
    )


# ---------------------------------------------------------------------------
# Calibrated Domain Rulebook (used as instant fallback when no live API key)
# ---------------------------------------------------------------------------
CALIBRATED_RULES: list[dict[str, Any]] = [
    {
        "keywords": ["二重积分", "\\iint", "x^2+y^2", "极坐标", "2x", "2y", "2ax", "2ay", "r\\cos", "r\\sin"],
        "min_hits": 2,
        "subject": "考研数学",
        "chapter": "高等数学 · 二重积分",
        "core_topic": "极坐标变换与积分区域定限",
        "specific_pattern": "偏心圆极坐标定限与对称区域奇偶性化简",
        "canonical_signature": "偏心圆 x^2+y^2<=2ax 极坐标上限 2a*cos(theta) 奇偶性 轮换对称",
        "trap_summary": "易将偏心圆极径上限错写为常数 a 而漏写 2a\\cos\\theta，或忽略关于 x 轴对称区域的奇函数消元与雅可比因子 r。",
        "diagnosis": "本题核心失分点集中在两点：①未先利用积分区域关于坐标轴的对称性消去奇函数项，导致计算量暴增；②转化极坐标时对偏心圆边界 $r = 2a\\cos\\theta$（或 $2a\\sin\\theta$）的极角范围 $[-\\frac{\\pi}{2},\\frac{\\pi}{2}]$ 与极径上限判定出错，或遗漏面积微元中的雅可比因子 $r$。",
        "solution": "1. **对称性先手化简**：观察区域 $D$ 关于 $x$ 轴（或 $y$ 轴）对称，将被积函数拆分为奇偶部分，奇函数积分为 $0$。\n2. **偏心圆极坐标定限**：令 $x = r\\cos\\theta, y = r\\sin\\theta$，由 $x^2+y^2 \\le 2ax$ 得 $0 \\le r \\le 2a\\cos\\theta$，且 $\\cos\\theta \\ge 0 \\Rightarrow \\theta \\in [-\\frac{\\pi}{2}, \\frac{\\pi}{2}]$。\n3. **带入雅可比因子计算**：$$\\iint_D f(x,y)\\,dx\\,dy = \\int_{-\\pi/2}^{\\pi/2} d\\theta \\int_0^{2a\\cos\\theta} f(r\\cos\\theta, r\\sin\\theta)\\, r\\,dr$$\n4. 结合华里士公式（Wallis formula）快速算出三角函数定积分。",
        "variant": {
            "stem_latex": "计算二重积分 $I = \\iint_D (x + 2y)\\sqrt{x^2 + y^2}\\,dx\\,dy$，其中积分区域 $D = \\{(x,y) \\mid x^2 + y^2 \\le 4x,\\; y \\ge 0\\}$。",
            "answer_latex": "$\\frac{512}{15} + \\frac{128}{5} = \\frac{896}{15}$",
            "analysis_latex": "令 $x = r\\cos\\theta, y = r\\sin\\theta$，区域 $D$ 为上半偏心圆：$0 \\le \\theta \\le \\frac{\\pi}{2}$，$0 \\le r \\le 4\\cos\\theta$。注意不要漏掉雅可比因子 $r$：\n$$I = \\int_0^{\\pi/2} (\\cos\\theta + 2\\sin\\theta)\\,d\\theta \\int_0^{4\\cos\\theta} r^3\\,dr = 64 \\int_0^{\\pi/2} (\\cos^5\\theta + 2\\cos^4\\theta\\sin\\theta)\\,d\\theta$$\n由华里士公式 $\\int_0^{\\pi/2}\\cos^5\\theta\\,d\\theta = \\frac{8}{15}$，而 $\\int_0^{\\pi/2}2\\cos^4\\theta\\sin\\theta\\,d\\theta = \\frac{2}{5}$，故 $I = 64(\\frac{8}{15}+\\frac{2}{5}) = \\frac{896}{15}$。",
        },
    },
    {
        "keywords": ["二重积分", "\\iint", "交换积分次序", "次序", "e^{y^2}", "sin(y^2)", "\\int_0^1"],
        "min_hits": 2,
        "subject": "考研数学",
        "chapter": "高等数学 · 二重积分",
        "core_topic": "直角坐标交换积分次序",
        "specific_pattern": "不可积初等函数的累次积分换序与分块定限",
        "canonical_signature": "交换积分次序 不可积被积函数 e^{y^2} 画草图定限",
        "trap_summary": "未画出积分区域草图直接盲换上下限，导致分段点漏判或曲线反函数支路选错。",
        "diagnosis": "当内层积分出现 $\\int e^{y^2}dy$、$\\int \\frac{\\sin x}{x}dx$ 等无初等原函数的结构时，必须先画草图交换积分次序；常见错误是反解边界曲线时弄错正负支或丢失交点分段。",
        "solution": "1. 由原累次积分写出不等式组并绘制平面草图。\n2. 确定新外层变量的起止点，并检查是否需要在曲线交点处拆分为两个子区域。\n3. 换序后内层对原外层变量积出多项式，恰好凑出外层微分。",
        "variant": {
            "stem_latex": "计算累次积分 $I = \\int_0^1 dx \\int_{\\sqrt{x}}^1 e^{y^3}\\,dy$。",
            "answer_latex": "$\\frac{e - 1}{3}$",
            "analysis_latex": "原区域满足 $0 \\le x \\le 1, \\sqrt{x} \\le y \\le 1$，等价于 $0 \\le y \\le 1, 0 \\le x \\le y^2$。交换积分次序得：\n$$I = \\int_0^1 e^{y^3}\\,dy \\int_0^{y^2} dx = \\int_0^1 y^2 e^{y^3}\\,dy = \\left.\\frac{1}{3}e^{y^3}\\right|_0^1 = \\frac{e-1}{3}$$",
        },
    },
    {
        "keywords": ["中值定理", "罗尔", "拉格朗日", "柯西", "\\xi", "f'(\\xi)", "辅助函数", "证明存在"],
        "min_hits": 2,
        "subject": "考研数学",
        "chapter": "高等数学 · 一元函数微分学",
        "core_topic": "微分中值定理证明",
        "specific_pattern": "含单中值导数等式的微分方程还原构造辅助函数",
        "canonical_signature": "中值定理 罗尔定理 构造辅助函数 积分因子 微分方程还原",
        "trap_summary": "凭感觉瞎猜辅助函数而非用微分方程还原法，且常漏写闭区间连续、开区间可导的定理前置条件。",
        "diagnosis": "面对含 $f'(\\xi)$ 与 $f(\\xi)$ 混合的证明题，直接硬凑辅助函数极易卡壳；应将 $\\xi$ 换回 $x$ 视为一阶线性微分方程求通解中的常数表达式，即可一步精准构造 $F(x)$。",
        "solution": "1. **微分方程还原法**：将结论中的 $\\xi$ 改写为 $x$，化为标准一阶线性微分方程形式，求其积分因子 $\\mu(x)$。\n2. **构造辅助函数**：令 $F(x) = \\mu(x) f(x)$（或等价乘积/商形式）。\n3. **核验罗尔定理三条件**：连续、可导、端点值相等 $F(a)=F(b)$，得出存在 $\\xi \\in (a,b)$ 使 $F'(\\xi)=0$。",
        "variant": {
            "stem_latex": "设函数 $f(x)$ 在 $[0,1]$ 上连续，在 $(0,1)$ 内可导，且 $f(0) = 0$，$f(1) = e^{-1}$。证明：存在 $\\xi \\in (0,1)$，使得 $f'(\\xi) + f(\\xi) = e^{-\\xi}$。",
            "answer_latex": "构造辅助函数 $F(x) = e^x f(x) - x$，由罗尔定理即证。",
            "analysis_latex": "将结论改写为 $e^x(f'(x)+f(x)) - 1 = 0$，即 $(e^x f(x) - x)' = 0$。令 $F(x) = e^x f(x) - x$，显然 $F(x)$ 在 $[0,1]$ 连续、$(0,1)$ 可导，且 $F(0)=0, F(1)=e\\cdot e^{-1}-1=0$，由罗尔定理存在 $\\xi \\in (0,1)$ 使 $F'(\\xi)=0$，即 $e^\\xi(f'(\\xi)+f(\\xi)) - 1 = 0$。",
        },
    },
    {
        "keywords": ["微分方程", "y''", "y'", "特征方程", "特解", "通解", "二阶常系数", "非齐次"],
        "min_hits": 2,
        "subject": "考研数学",
        "chapter": "高等数学 · 常微分方程",
        "core_topic": "二阶常系数非齐次线性微分方程",
        "specific_pattern": "自由项指数与特征根重合时的特解设法与叠加原理",
        "canonical_signature": "二阶常系数非齐次 特征根重数 k 特解形式 x^k 叠加原理",
        "trap_summary": "设特解 $y^*$ 时忘记检查 $\\lambda$ 是否为特征方程的单根或重根，导致漏乘 $x$ 或 $x^2$，算出来系数全抵消。",
        "diagnosis": "解题失误通常出现在未先判定右端指数项参数 $\\lambda$ 与齐次特征根的重数 $k$，导致特解形式设错；另外当自由项为多项式与三角/指数和时需按叠加原理拆分。",
        "solution": "1. 先求特征方程 $r^2 + pr + q = 0$ 的根，写出齐次通解 $Y$。\n2. 判定自由项对应参数 $\\lambda$ 在特征根中的重数 $k \\in \\{0,1,2\\}$。\n3. 设特解 $y^* = x^k Q_m(x) e^{\\lambda x}$，代入原方程比较同类项定系数。\n4. 写出通解 $y = Y + y^*$ 并带入初值定常数。",
        "variant": {
            "stem_latex": "求二阶常系数非齐次线性微分方程 $y'' - 4y' + 4y = (2x + 1)e^{2x}$ 的通解。",
            "answer_latex": "$y = (C_1 + C_2 x)e^{2x} + \\left(\\frac{1}{3}x^3 + \\frac{1}{2}x^2\\right)e^{2x}$",
            "analysis_latex": "特征方程 $(r-2)^2=0$ 有二重根 $r_1=r_2=2$，故 $\\lambda=2$ 为二重特征根（$k=2$）。设特解 $y^* = x^2(ax+b)e^{2x} = (ax^3+bx^2)e^{2x}$，代入化简得 $(6ax + 2b)e^{2x} = (2x+1)e^{2x}$，解得 $a=\\frac{1}{3}, b=\\frac{1}{2}$。",
        },
    },
    {
        "keywords": ["特征值", "二次型", "正交变换", "实对称", "规范形", "正定", "合同", "相似", "矩阵"],
        "min_hits": 2,
        "subject": "线性代数",
        "chapter": "线性代数 · 特征值与二次型",
        "core_topic": "实对称矩阵正交对角化与二次型标准形",
        "specific_pattern": "重特征值特征向量施密特正交化与参数矩阵反求",
        "canonical_signature": "实对称矩阵 正交变换 重特征值 正交化 单位化 秩与迹",
        "trap_summary": "不同特征值的特征向量已天然正交，但二重特征值内部的线性无关特征向量往往忘记施密特正交化，或忘记最后统一单位化。",
        "diagnosis": "常见误区：①忽略实对称矩阵不同特征值对应特征向量必然正交的性质，白做冗余计算；②对二重特征值求得的两个特征向量未做施密特正交化就直接拼入正交矩阵 $Q$；③遗漏利用 $\\text{tr}(A)=\\sum\\lambda_i$ 与 $|A|=\\prod\\lambda_i$ 快速反求参数。",
        "solution": "1. 利用秩、迹或已知特征向量反求矩阵参数与全部特征值。\n2. 对单特征值求单位特征向量；对重特征值先求基础解系，再执行施密特正交化并单位化。\n3. 组装正交矩阵 $Q$，使 $Q^T A Q = \\Lambda$。",
        "variant": {
            "stem_latex": "已知三阶实对称矩阵 $A$ 的特征值为 $\\lambda_1 = 6, \\lambda_2 = \\lambda_3 = 0$，且属于 $\\lambda_1 = 6$ 的一个特征向量为 $\\alpha_1 = (1, -1, 2)^T$，求矩阵 $A$。",
            "answer_latex": "$A = \\begin{pmatrix} 1 & -1 & 2 \\\\ -1 & 1 & -2 \\\\ 2 & -2 & 4 \\end{pmatrix}$",
            "analysis_latex": "因 $A$ 为实对称矩阵且仅有一个非零特征值 $\\lambda_1 = 6$，将 $\\alpha_1$ 单位化得 $q_1 = \\frac{1}{\\sqrt{6}}(1,-1,2)^T$。由谱分解定理 $A = \\lambda_1 q_1 q_1^T = 6 \\cdot \\frac{1}{6}\\alpha_1\\alpha_1^T = \\alpha_1\\alpha_1^T$。",
        },
    },
    {
        "keywords": ["信号量", "PV", "P(", "V(", "死锁", "互斥", "同步", "缓冲区", "生产者", "消费者", "临界区"],
        "min_hits": 2,
        "subject": "408 计算机专业基础",
        "chapter": "操作系统 · 进程同步与死锁",
        "core_topic": "PV 操作与信号量同步互斥建模",
        "specific_pattern": "多条件同步下互斥与资源信号量 P 操作顺序防死锁",
        "canonical_signature": "PV操作 信号量 同步先于互斥 P(empty) P(mutex) 防死锁",
        "trap_summary": "把互斥信号量 P(mutex) 写在资源同步信号量 P(empty)/P(full) 之前，导致持有锁阻塞并引发循环等待死锁。",
        "diagnosis": "408 PV 大题最高频失分点是 **P 操作嵌套顺序颠倒**：若先执行 `P(mutex)` 再执行 `P(empty)`，当缓冲区满时生产者占着锁睡眠，消费者无法进入临界区取走数据，必然死锁！正确铁律是：先申请资源/同步信号量，再申请互斥锁 `mutex`。",
        "solution": "1. **梳理角色与同步关系**：明确前驱后继约束（每条有向边对应一个初值为 0 的同步信号量）与有限资源池（初值为容量 $N$）。\n2. **互斥锁最内层原则**：所有涉及共享缓冲区的 `P(mutex)` 必须紧贴临界区之前，`V(mutex)` 紧贴临界区之后。\n3. **边界走查**：模拟资源为 0 和资源满载两种极端调度序列，验证不会死锁。",
        "variant": {
            "stem_latex": "某单车道桥梁仅允许同向车辆同时通行，最多同时承载 3 辆车。试用信号量与 PV 操作描述南北方向车辆安全过桥且不发生死锁的同步互斥逻辑（无需考虑饥饿）。",
            "answer_latex": "设置 `bridge=1`（桥面方向互斥）、`cap=3`（承重上限）、计数器 `north_cnt=0, south_cnt=0` 及对应互斥锁 `m_n=1, m_s=1`；第一辆北向车先 `P(bridge)`，每辆车上桥前均需 `P(cap)`（注意 `P(cap)` 与方向锁的嵌套关系避免死锁）。",
            "analysis_latex": "本题考察读者-写者变体与有限容量叠加。关键点在于：对同向第一辆车争夺 `bridge` 权时，不能在持有 `m_n` 之外再与 `cap` 形成交叉等待；放行承重 `P(cap)` 应放在获得方向通行的临界保护之后或独立控制每辆上桥车，确保释放顺序无环。",
        },
    },
    {
        "keywords": ["二叉树", "平衡二叉树", "AVL", "B树", "红黑树", "哈夫曼", "拓扑排序", "Dijkstra", "最短路径", "KMP"],
        "min_hits": 1,
        "subject": "408 计算机专业基础",
        "chapter": "数据结构 · 树与图算法",
        "core_topic": "经典树/图结构性质与边界推导",
        "specific_pattern": "树高/节点数极值递推与旋转调整边界分析",
        "canonical_signature": "AVL 斐波那契递推 B树关键字下界 图算法复杂度 边界条件",
        "trap_summary": "混淆根节点与非根节点的关键字下界，或把 AVL 最少节点递推式 $N_h = N_{h-1}+N_{h-2}+1$ 的初值 $N_1=1, N_2=2$ 记错。",
        "diagnosis": "数据结构大题和选择题常在边界定义（高度从 0 还是 1 计、B 树根节点至少 1 个关键字而非 $\\lceil m/2 \\rceil - 1$）以及算法适用前提（如 Dijkstra 不支持负权边）上设坑。",
        "solution": "1. 先写出题目中明确的高度/阶数定义，核对极值初值。\n2. 画小型特例（如 $h=1,2,3$ 或 $m=3$）校验递推公式。\n3. 结合时间与空间复杂度分析写出最终结论。",
        "variant": {
            "stem_latex": "一棵高度为 $6$ 的平衡二叉树（AVL 树，规定单个根节点高度为 $1$），至少包含多少个节点？",
            "answer_latex": "$20$ 个节点",
            "analysis_latex": "由 AVL 最少节点递推关系 $N_h = N_{h-1} + N_{h-2} + 1$，且 $N_1 = 1, N_2 = 2$，依次得：$N_3 = 4, N_4 = 7, N_5 = 12, N_6 = 20$。",
        },
    },
]


def _match_local_rule(subject: str, stem: str, hint_chapter: str = "", hint_topic: str = "", hint_pattern: str = "") -> dict[str, Any]:
    text = f"{subject} {stem} {hint_chapter} {hint_topic} {hint_pattern}"
    best_rule = None
    best_hits = 0
    for rule in CALIBRATED_RULES:
        hits = sum(1 for kw in rule["keywords"] if kw.lower() in text.lower())
        if hits >= rule["min_hits"] and hits > best_hits:
            best_hits = hits
            best_rule = rule

    if best_rule:
        return best_rule

    # Generic calibrated fallback using hints if provided
    resolved_subject = subject or "考研数学"
    return {
        "subject": resolved_subject,
        "chapter": hint_chapter or f"{resolved_subject} · 核心专题",
        "core_topic": hint_topic or "综合计算与结构分析",
        "specific_pattern": hint_pattern or "条件转化与隐含约束提取陷阱",
        "canonical_signature": f"{hint_chapter} {hint_topic} {hint_pattern} {stem[:60]}",
        "trap_summary": "忽略题干隐含定义域/边界约束，直接套用常规公式导致漏解或增根。",
        "diagnosis": "本题出错的核心原因在于对题设隐含条件的转化不够彻底，建议按“题干条件拆解 → 对应定理/公式适用条件核验 → 分步化简验算”三步复盘。",
        "solution": "1. 提取题干中的所有显式与隐式条件，明确待求目标。\n2. 将问题归约到核心考点的标准结构。\n3. 逐步推导并回代检验边界条件与量纲/符号正确性。",
        "variant": {
            "stem_latex": f"【同类巩固变式】基于考点「{hint_pattern or '条件转化与隐含约束'}」，尝试改变边界参数并重新推导：设函数 $g(x)$ 满足原题对称结构，求其在修正区间上的极值与积分主部。",
            "answer_latex": "先校验边界约束再分段化简，确保每步等价变形无漏根。",
            "analysis_latex": "本题与原错题共享相同的核心考点与易错陷阱，重点检验你在换参条件下能否第一时间识别结构并避免重复踩坑。",
        },
    }


async def classify_mistake(
    subject: str,
    stem_latex: str,
    user_wrong_note: str,
    existing_nodes: list[dict[str, Any]],
    override: LlmConfigOverride,
    image_base64: str | None = None,
    hint_chapter: str = "",
    hint_core_topic: str = "",
    hint_pattern: str = "",
) -> dict[str, Any]:
    """
    Classify a newly collected mistake into a calibrated 3-level taxonomy:
      Level 1: chapter (章节)
      Level 2: core_topic (核心考点)
      Level 3: specific_pattern (具体题型/解法方法与易错陷阱)
    And match against `existing_nodes` to catch recurring mistakes!
    """
    existing_catalog_str = json.dumps(
        [
            {
                "id": n["id"],
                "chapter": n["chapter"],
                "core_topic": n["core_topic"],
                "specific_pattern": n["specific_pattern"],
                "trap_summary": n.get("trap_summary", ""),
                "mistake_count": n.get("mistake_count", 0),
            }
            for n in existing_nodes[:60]
        ],
        ensure_ascii=False,
    )

    system_prompt = (
        "你是顶级的考研命题分析与错题归类专家。用户刚刚明确将一道题标记为【好错题并收藏】。\n"
        "你的核心任务是：给出【粒度精准校准】的三级知识点归类，并在用户已有分类库中精准识别是否属于【同类题再次做错】。\n\n"
        "【粒度校准铁律】\n"
        "- Level 1 chapter（章节）：考纲一级章节，例如「高等数学 · 二重积分」「操作系统 · 进程同步与死锁」。\n"
        "- Level 2 core_topic（核心考点）：考纲二级考点，例如「极坐标变换与积分区域定限」「PV 操作与信号量同步互斥建模」。\n"
        "- Level 3 specific_pattern（具体题型/解法方法与易错陷阱）：**绝不能太宽泛**（禁止只写“二重积分计算”或“PV操作”），也**绝不能太狭窄**（禁止带入具体年份、具体常数如“x^2+y^2<=2x”）。必须提炼出可跨题复用的结构性题型+易错陷阱，长度 10~24 字，例如：「偏心圆极坐标定限与对称区域奇偶性化简」「多条件同步下互斥与资源信号量 P 操作顺序防死锁」。\n\n"
        "【语义查重聚类铁律】\n"
        "如果该题考查的核心解法与陷阱与【已有分类库】中的某条 specific_pattern 本质一致（即使题干数字、函数形式、表述不同），你【必须】复用那条记录，在 matched_existing_pattern_id 填入其 id，并保持三层名称一致，以便系统触发“同类题再次做错”警示！\n\n"
        "严格输出 JSON 对象，不要输出任何额外解释：\n"
        "{\n"
        '  "subject": "学科名",\n'
        '  "chapter": "一级章节",\n'
        '  "core_topic": "二级核心考点",\n'
        '  "specific_pattern": "三级精准题型与陷阱（10-24字）",\n'
        '  "canonical_signature": "5-8个核心数学/专业关键词",\n'
        '  "trap_summary": "一句话点出这类题最致命的通用陷阱",\n'
        '  "matched_existing_pattern_id": "若命中已有分类填其id，否则填null",\n'
        '  "match_confidence": 0.92,\n'
        '  "error_cause_diagnosis": "结合用户错因笔记的精准诊断（支持KaTeX公式）",\n'
        '  "ai_solution_latex": "分步标准解析（使用 $...$ 和 $$...$$ 包裹LaTeX公式）"\n'
        "}"
    )

    user_text = (
        f"学科：{subject}\n"
        f"题干（LaTeX）：{stem_latex}\n"
        f"用户错因笔记：{user_wrong_note or '（用户暂未填写具体错因）'}\n"
        f"已有分类库：{existing_catalog_str}\n"
    )

    llm_result: dict[str, Any] | None = None
    used_live_llm = False
    _, analysis_key, _, _ = override.effective_analysis()
    if analysis_key:
        try:
            messages = [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_text},
            ]
            raw = await _call_openai_chat(messages, override, use_vision=False)
            llm_result = _extract_json_block(raw)
            used_live_llm = True
        except Exception:
            llm_result = None

    if llm_result is None:
        rule = _match_local_rule(subject, stem_latex, hint_chapter, hint_core_topic, hint_pattern)
        llm_result = {
            "subject": rule["subject"],
            "chapter": rule["chapter"],
            "core_topic": rule["core_topic"],
            "specific_pattern": rule["specific_pattern"],
            "canonical_signature": rule["canonical_signature"],
            "trap_summary": rule["trap_summary"],
            "matched_existing_pattern_id": None,
            "match_confidence": 0.88,
            "error_cause_diagnosis": rule["diagnosis"],
            "ai_solution_latex": rule["solution"],
        }

    # Stage 2: Deterministic Semantic Deduplication Safety Net
    matched_id = llm_result.get("matched_existing_pattern_id")
    existing_by_id = {n["id"]: n for n in existing_nodes}
    matched_node = existing_by_id.get(matched_id) if matched_id else None
    sim_score = float(llm_result.get("match_confidence") or 0.85)

    if matched_node is None and existing_nodes:
        # Check exact specific_pattern match first
        for n in existing_nodes:
            if n["specific_pattern"].strip() == str(llm_result.get("specific_pattern", "")).strip():
                matched_node = n
                sim_score = 1.0
                break
        if matched_node is None:
            matched_node, sim_score = find_best_existing_pattern(
                str(llm_result.get("chapter", "")),
                str(llm_result.get("core_topic", "")),
                str(llm_result.get("specific_pattern", "")),
                str(llm_result.get("canonical_signature", "")),
                existing_nodes,
                threshold=0.54,
            )

    if matched_node is not None:
        llm_result["matched_existing_pattern_id"] = matched_node["id"]
        llm_result["chapter"] = matched_node["chapter"]
        llm_result["core_topic"] = matched_node["core_topic"]
        llm_result["specific_pattern"] = matched_node["specific_pattern"]
        llm_result["match_confidence"] = round(max(sim_score, 0.78), 3)
    else:
        llm_result["matched_existing_pattern_id"] = None

    llm_result["error_cause_diagnosis"] = normalize_latex_for_katex(str(llm_result.get("error_cause_diagnosis", "")))
    llm_result["ai_solution_latex"] = normalize_latex_for_katex(str(llm_result.get("ai_solution_latex", "")))
    llm_result["used_live_llm"] = used_live_llm
    return llm_result


async def extract_question_from_image(
    image_base64: str,
    subject_hint: str,
    override: DualLlmConfig,
) -> dict[str, Any]:
    """
    Channel 1 (OCR & Diagram Extraction API):
    Extracts clean KaTeX-ready Markdown/LaTeX stem + options AND detects if the photo
    contains a geometric/function/tree diagram (`diagram_bbox` in [ymin, xmin, ymax, xmax] 0..1000).
    """
    system_prompt = (
        "你是考研数理与408专业课高精视觉识题与配图定位引擎（API 通道 1）。\n"
        "请将图片中的错题精准还原为 Markdown + KaTeX LaTeX 文本：\n"
        "1) 所有数学公式行内必须用 $...$，独立公式用 $$...$$，严禁出现乱码或未闭合括号。\n"
        "2) 若图中包含几何图形、函数坐标系、电路/树/图结构等配图，请将 has_diagram 设为 true，并给出配图区域归一化坐标 diagram_bbox: [ymin, xmin, ymax, xmax]（范围 0~1000），以便客户端精准裁切保留原图。\n"
        "严格输出 JSON：\n"
        '{"subject": "考研数学|线性代数|408 计算机专业基础", "stem_latex": "完整题干(KaTeX)", "options": ["A. ..."], "has_diagram": false, "diagram_bbox": null, "diagram_note": "配图简要说明"}'
    )
    _, ocr_key, _, _ = override.effective_ocr()
    if ocr_key and image_base64:
        try:
            messages = [
                {"role": "system", "content": system_prompt},
                {
                    "role": "user",
                    "content": [
                        {"type": "text", "text": f"学科提示：{subject_hint or '自动判断'}，请精准识图还原公式并定位配图。"},
                        {
                            "type": "image_url",
                            "image_url": {"url": f"data:image/jpeg;base64,{image_base64}"},
                        },
                    ],
                },
            ]
            raw = await _call_openai_chat(messages, override, use_vision=True)
            parsed = _extract_json_block(raw)
            parsed["stem_latex"] = normalize_latex_for_katex(str(parsed.get("stem_latex", "")))
            parsed["used_live_llm"] = True
            return parsed
        except Exception:
            pass

    return {
        "subject": subject_hint or "考研数学",
        "stem_latex": (
            "设积分区域 $D = \\{(x,y) \\mid x^2 + y^2 \\le 2x,\\; y \\ge 0\\}$，"
            "计算二重积分 $I = \\iint_D (x + y)\\,dx\\,dy$。"
        ),
        "options": [],
        "has_diagram": bool(image_base64),
        "diagram_bbox": [100, 100, 900, 900] if image_base64 else None,
        "diagram_note": "已通过【识题提取通道】处理图片（管理员在后台配置视觉模型 Key 后将实时识别手写/印刷公式并自动裁切保留配图）。",
        "used_live_llm": False,
    }


async def diagnose_mistake(
    subject: str,
    stem_latex: str,
    specific_pattern: str,
    user_wrong_note: str,
    override: DualLlmConfig,
) -> dict[str, Any]:
    """Channel 2 (Analysis API): Deep error-cause diagnosis & structured step-by-step LaTeX walkthrough."""
    _, analysis_key, _, _ = override.effective_analysis()
    if analysis_key:
        try:
            prompt = (
                "你是考研名师，请针对以下错题给出深度错因诊断与分步解析，输出严格 JSON：\n"
                '{"error_cause": "精准错因诊断", "key_trap": "一句话防再错铁律", '
                '"step_by_step_latex": "分步标准解析(用$...$/$$...$$)", '
                '"checklist": ["下一次遇到此类题的检查项1", "检查项2", "检查项3"]}\n\n'
                f"学科：{subject}\n归类题型：{specific_pattern}\n题干：{stem_latex}\n用户错因：{user_wrong_note}"
            )
            raw = await _call_openai_chat([{"role": "user", "content": prompt}], override, use_vision=False)
            res = _extract_json_block(raw)
            res["error_cause"] = normalize_latex_for_katex(str(res.get("error_cause", "")))
            res["step_by_step_latex"] = normalize_latex_for_katex(str(res.get("step_by_step_latex", "")))
            res["used_live_llm"] = True
            return res
        except Exception:
            pass

    rule = _match_local_rule(subject, stem_latex, hint_pattern=specific_pattern)
    return {
        "error_cause": rule["diagnosis"],
        "key_trap": rule["trap_summary"],
        "step_by_step_latex": rule["solution"],
        "checklist": [
            "动笔前先花 10 秒识别是否触发「" + rule["specific_pattern"] + "」结构",
            "逐项核对边界条件、符号方向与定理前提（连续/可导/正交/互斥顺序）",
            "算完后用特值或对称性做 5 秒快速量纲/正负号验算",
        ],
        "used_live_llm": False,
    }


async def generate_variant_problem(
    subject: str,
    stem_latex: str,
    chapter: str,
    core_topic: str,
    specific_pattern: str,
    override: DualLlmConfig,
) -> dict[str, Any]:
    """Channel 2 (Analysis API): Generate a brand-new isomorphic practice problem testing the EXACT same Level-3 pattern."""
    _, analysis_key, _, _ = override.effective_analysis()
    if analysis_key:
        try:
            prompt = (
                "你是考研真题命题组专家。请针对下面这道错题所属的精准考点，命制一道【全新但同构】的变式巩固题：\n"
                "要求：1) 改变数值/函数外衣，绝不抄袭原题；2) 必须精准触发同一个易错陷阱；3) 难度贴合考研真题。\n"
                "严格输出 JSON：\n"
                '{"stem_latex": "新题干(KaTeX LaTeX)", "answer_latex": "简洁标准答案", "analysis_latex": "完整分步解析", "target_pattern": "考查的精准题型"}\n\n'
                f"学科：{subject}\n三级考点：{chapter} -> {core_topic} -> {specific_pattern}\n原错题：{stem_latex}"
            )
            raw = await _call_openai_chat([{"role": "user", "content": prompt}], override, use_vision=False, temperature=0.55)
            res = _extract_json_block(raw)
            res["stem_latex"] = normalize_latex_for_katex(str(res.get("stem_latex", "")))
            res["answer_latex"] = normalize_latex_for_katex(str(res.get("answer_latex", "")))
            res["analysis_latex"] = normalize_latex_for_katex(str(res.get("analysis_latex", "")))
            res["target_pattern"] = res.get("target_pattern") or specific_pattern
            res["used_live_llm"] = True
            return res
        except Exception:
            pass

    rule = _match_local_rule(subject, stem_latex, chapter, core_topic, specific_pattern)
    v = rule["variant"]
    return {
        "stem_latex": v["stem_latex"],
        "answer_latex": v["answer_latex"],
        "analysis_latex": v["analysis_latex"],
        "target_pattern": specific_pattern or rule["specific_pattern"],
        "used_live_llm": False,
    }


async def generate_annual_report(
    summary: dict[str, Any],
    override: DualLlmConfig,
) -> dict[str, Any]:
    """
    Channel 2 (Analysis API):
    Generates an editorial Bilibili / QQ Music Wrapped-style Annual Study Report
    from the user's strictly preserved full-year study telemetry & mistake mastery archive.
    """
    year = int(summary.get("year") or 2026)
    month = int(summary.get("month") or 0)
    is_monthly = 1 <= month <= 12
    period_title = f"{year}年{month}月" if is_monthly else f"{year}年"
    period_kind = "月度" if is_monthly else "年度"
    target_school = str(summary.get("target_school") or "理想院校")
    exam_category = str(summary.get("exam_category") or "考研")
    total_hours = round(float(summary.get("total_seconds", 0)) / 3600.0, 1)
    active_days = int(summary.get("active_days") or 0)
    longest_streak = int(summary.get("longest_streak") or 0)
    late_night_hours = round(float(summary.get("late_night_seconds", 0)) / 3600.0, 1)
    total_mistakes = int(summary.get("total_mistakes") or 0)
    cleared_mistakes = int(summary.get("cleared_mistakes") or 0)

    _, analysis_key, _, _ = override.effective_analysis()
    if analysis_key:
        try:
            system_prompt = (
                f"你是「研错策 · 深夜加油站」的{period_kind}学习报告主笔（高质感叙事风格）。\n"
                f"请你基于用户 {period_title} 严格留存的真实学习数据，写一份有温度、有洞察、绝不空洞鸡汤的{period_kind}学习回顾。\n"
                "必须严格引用用户给出的真实数字（小时、天数、目标院校、最常挑灯的时段、攻克的错题考点），不能胡编数据。\n"
                "严格输出 JSON 对象，不要输出任何额外文字：\n"
                "{\n"
                f'  "year_keyword": "2-4字{period_kind}关键词（如：破晓夜行、静水深流、逐光者）",\n'
                f'  "persona_title": "专属{period_kind}人格称号（6-10字，如：深夜加油站守灯人）",\n'
                '  "persona_badge": "一句话人设副标（12-22字）",\n'
                f'  "headline_summary": "{period_kind}开篇总述（50-90字，带真实核心数据）",\n'
                f'  "time_story": "关于{period_title}在线时长、节奏与深夜高光时段的真实叙事（70-120字）",\n'
                f'  "mistake_battle_story": "关于{period_title}错题沉淀、薄弱章节与攻克硬骨头考点的复盘（70-120字）",\n'
                '  "highlights": [\n'
                '    {"title": "高光维度1", "metric": "真实数字", "note": "一句话点睛"},\n'
                '    {"title": "高光维度2", "metric": "真实数字", "note": "一句话点睛"},\n'
                '    {"title": "高光维度3", "metric": "真实数字", "note": "一句话点睛"}\n'
                "  ],\n"
                f'  "letter_to_future": "写给下一阶段冲刺目标院校的务实寄语与行动建议（60-100字）"\n'
                "}"
            )
            user_prompt = f"以下是用户 {period_title} 严格留存的真实学习档案（JSON）：\n" + json.dumps(
                summary, ensure_ascii=False, indent=2
            )
            raw = await _call_openai_chat(
                [
                    {"role": "system", "content": system_prompt},
                    {"role": "user", "content": user_prompt},
                ],
                override,
                use_vision=False,
                temperature=0.65,
            )
            res = _extract_json_block(raw)
            res["year"] = year
            res["month"] = month
            res["report_type"] = "monthly" if is_monthly else "annual"
            res["period_label"] = f"{year}年{month}月 月报" if is_monthly else f"{year} 年度报告"
            res["used_live_llm"] = True
            return res
        except Exception:
            pass

    # Calibrated high-craft offline fallback (still 100% grounded in the user's real numbers)
    peak_hour = summary.get("peak_hour_label") or "21:00"
    peak_month = summary.get("peak_month_label") or (f"{year}-{month:02d}" if is_monthly else f"{year}-12")
    top_chapters = summary.get("top_chapters") or []
    top_ch_str = "、".join(top_chapters[:2]) if top_chapters else "核心高频难点"

    return {
        "year": year,
        "month": month,
        "report_type": "monthly" if is_monthly else "annual",
        "period_label": f"{year}年{month}月 月报" if is_monthly else f"{year} 年度报告",
        "year_keyword": "稳扎稳打" if is_monthly else ("静水深流" if active_days >= 30 else "点亮微光"),
        "persona_title": f"{month}月破雾行者" if is_monthly else "深夜加油站守灯人",
        "persona_badge": f"在 {peak_hour} 最专注的 {exam_category} 逐光者",
        "headline_summary": (
            f"{period_title}，你在研错策深夜加油站真实点亮了 {active_days} 天，累计专注 {total_hours} 小时，"
            f"沉淀 {total_mistakes} 道高价值错题并攻克 {cleared_mistakes} 道，向着「{target_school}」稳步推进。"
        ),
        "time_story": (
            f"{period_title}最长连续打卡 {longest_streak} 天，黄金发力时段集中在 {peak_hour}；"
            f"在 22:00 之后的深夜时段累计投入 {late_night_hours} 小时，每一分钟都被完整铭刻。"
        ),
        "mistake_battle_story": (
            f"在错题图谱中，你围绕「{top_ch_str}」展开了最密集的攻坚战。"
            "比起盲目刷题，你把每一次踩坑都沉淀成了可复用的避坑护城河。"
        ),
        "highlights": [
            {"title": f"{period_kind}真实在线", "metric": f"{total_hours} 小时", "note": f"覆盖 {active_days} 个真实学习日"},
            {"title": "黄金专注时段", "metric": peak_hour, "note": f"深夜陪伴累计 {late_night_hours} 小时"},
            {"title": "错题攻坚战果", "metric": f"{cleared_mistakes}/{total_mistakes} 题", "note": f"重点突破 {top_ch_str}"},
        ],
        "letter_to_future": (
            f"暴雨终会放晴，霓虹永远为你亮着。愿你带着{period_title}留存的踏实积累，在下一阶段稳步攻克「{top_ch_str}」，奔赴「{target_school}」。"
        ),
        "used_live_llm": False,
    }


def extract_html_artifact(text: str) -> str | None:
    """
    Detect and extract a standalone interactive HTML document emitted by an AI persona
    (either inside a ```html ... ``` fenced block or raw <!DOCTYPE html>...</html>).
    """
    if not text:
        return None
    fenced = re.findall(r"```html\s*([\s\S]*?)```", text, flags=re.IGNORECASE)
    for block in reversed(fenced):
        candidate = block.strip()
        if len(candidate) >= 60 and ("<html" in candidate.lower() or "<svg" in candidate.lower() or "<canvas" in candidate.lower() or "<script" in candidate.lower() or "<style" in candidate.lower()):
            if "<html" not in candidate.lower():
                candidate = (
                    "<!DOCTYPE html><html lang='zh-CN'><head><meta charset='utf-8'>"
                    "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                    "<style>body{margin:0;padding:16px;font-family:system-ui,-apple-system,'PingFang SC','Microsoft YaHei UI',sans-serif;background:#F6F4EE;color:#141518;line-height:1.65;}</style>"
                    f"</head><body>{candidate}</body></html>"
                )
            return candidate
    raw_doc = re.search(r"(<!DOCTYPE\s+html[\s\S]*?</html>)", text, flags=re.IGNORECASE)
    if raw_doc:
        return raw_doc.group(1).strip()
    return None


async def plan_web_search_queries(
    user_text: str,
    *,
    base_url: str,
    api_key: str,
    model: str,
) -> list[str]:
    """
    Decompose a conversational or multi-part user question into 1-3 crisp, high-recall
    search engine queries (removing filler like '联网搜索', expanding abbreviations like
    'AA榜' -> 'Artificial Analysis Intelligence Index leaderboard', and adding English
    queries for global benchmarks/releases). Falls back cleanly to deterministic splitting.
    """
    from datetime import datetime, timedelta, timezone as _tz

    today_str = datetime.now(_tz(timedelta(hours=8))).strftime("%Y-%m-%d")
    cleaned = re.sub(r"^(请帮我|请|帮我)?\s*(联网搜索|联网查询|上网查一下|查一下|搜一下)[，,：:\s]*", "", (user_text or "").strip())
    if not cleaned:
        return []

    # Try fast LLM query decomposition first (minimal thinking, ~1s)
    if api_key and base_url and model:
        try:
            planner_messages = [
                {
                    "role": "system",
                    "content": (
                        f"你是高精度多语种搜索引擎拆词器。当前日期：{today_str}。\n"
                        "将用户问题拆解为 2 到 3 条精准、互补的搜索关键词（去掉「联网搜索」「请告诉我」等口语指令）。\n"
                        "规则：\n"
                        "1. 多子问题必须拆开成独立查询，确保每个子问题至少有 1 条专属关键词；\n"
                        "2. 涉及国际 AI 榜单、模型发布或缩写（如「AA榜」= Artificial Analysis Intelligence Index、「Kimi」= Moonshot AI Kimi），"
                        "必须至少给出 1 条精准英文检索词（例如 `Artificial Analysis Intelligence Index leaderboard Chinese models score 2026`）以命中官方英文榜单页面；\n"
                        "3. 严格只输出 JSON：{\"queries\": [\"query1\", \"query2\", \"query3\"]}"
                    ),
                },
                {"role": "user", "content": cleaned[:600]},
            ]
            raw = await _call_direct_llm(
                base_url=base_url,
                api_key=api_key,
                model=model,
                thinking_level="minimal",
                messages=planner_messages,
                temperature=0.0,
                json_mode=True,
            )
            parsed = _extract_json_block(raw)
            qs = [str(q).strip()[:200] for q in (parsed.get("queries") or []) if str(q).strip()]
            # Guarantee English official leaderboard query if user mentions AA榜 and planner forgot
            if re.search(r"AA榜|Artificial\s*Analysis", cleaned, re.I) and not any("artificial analysis" in q.lower() for q in qs):
                qs.append(f"Artificial Analysis Intelligence Index leaderboard China models score {today_str[:4]}")
            if qs:
                return list(dict.fromkeys(qs))[:3]
        except Exception:
            pass

    # Deterministic fallback: split compound questions by `？`/`?`/`以及`/`还有`
    parts = [p.strip(" ，,。；;、") for p in re.split(r"[？?]|以及|还有|另外", cleaned) if p.strip(" ，,。；;、")]
    expanded: list[str] = []
    for p in parts[:3]:
        if re.search(r"AA榜|Artificial\s*Analysis", p, re.I):
            expanded.append(f"Artificial Analysis Intelligence Index leaderboard China LLM models score {today_str[:4]}")
            expanded.append(f"Artificial Analysis AA榜 中国大模型排名 分数 {today_str[:4]}")
        else:
            expanded.append(p[:180])
    return list(dict.fromkeys(expanded))[:3] or [cleaned[:200]]


async def tavily_web_search(
    query: str,
    api_key: str,
    max_results: int = 6,
    search_depth: str = "advanced",
) -> tuple[list[dict[str, str]], str]:
    """
    Execute real-time web search via Tavily Search API (`POST https://api.tavily.com/search`).
    Uses `search_depth="advanced"`, `chunks_per_source=3`, and `include_answer="advanced"`
    for deep multi-chunk retrieval of rankings, scores & latest releases.
    """
    clean_q = (query or "").strip()
    clean_key = (api_key or "").strip()
    if not clean_q or not clean_key:
        return [], ""
    payload: dict[str, Any] = {
        "api_key": clean_key,
        "query": clean_q[:380],
        "search_depth": search_depth,
        "chunks_per_source": 3,
        "max_results": max(1, min(8, int(max_results))),
        "include_answer": "advanced",
        "include_raw_content": False,
    }
    async with httpx.AsyncClient(timeout=25.0) as client:
        resp = await client.post("https://api.tavily.com/search", json=payload)
        if resp.status_code in (400, 422):
            payload.pop("chunks_per_source", None)
            payload["include_answer"] = True
            resp = await client.post("https://api.tavily.com/search", json=payload)
        resp.raise_for_status()
        data = resp.json()
        answer_text = str(data.get("answer") or "").strip()[:1100]
        out: list[dict[str, str]] = []
        for item in data.get("results") or []:
            if not isinstance(item, dict):
                continue
            title = str(item.get("title") or "").strip()
            url = str(item.get("url") or "").strip()
            content = str(item.get("content") or "").strip()
            score = float(item.get("score") or 0.0)
            if url and (title or content):
                out.append({
                    "title": title or url,
                    "url": url,
                    "snippet": content[:1400],
                    "score": score,
                })
        return out, answer_text


async def multi_query_tavily_search(
    queries: list[str],
    api_key: str,
    max_total_results: int = 8,
) -> tuple[list[dict[str, str]], list[str]]:
    """Run decomposed Tavily queries in parallel, deduplicate by URL, and rank by relevance."""
    import asyncio as _asyncio

    clean_qs = [q.strip() for q in queries if q and q.strip()][:3]
    if not clean_qs or not (api_key or "").strip():
        return [], []

    tasks = [tavily_web_search(q, api_key, max_results=5, search_depth="advanced") for q in clean_qs]
    results = await _asyncio.gather(*tasks, return_exceptions=True)

    seen_urls: set[str] = set()
    merged: list[dict[str, str]] = []
    answers: list[str] = []
    first_error: Exception | None = None

    for q, res in zip(clean_qs, results):
        if isinstance(res, Exception):
            if first_error is None:
                first_error = res
            continue
        items, ans = res
        if ans:
            answers.append(f"检索「{q}」摘要：{ans}")
        for it in items:
            u = it["url"]
            if u in seen_urls:
                continue
            seen_urls.add(u)
            merged.append(it)

    if not merged and not answers and first_error is not None:
        raise first_error

    merged.sort(key=lambda x: float(x.get("score") or 0.0), reverse=True)
    return merged[:max_total_results], answers


def _extract_sandbox_blocks(text: str) -> list[tuple[str, str]]:
    """Extract <sandbox_python>...</sandbox_python> and <sandbox_dot>...</sandbox_dot> tool calls."""
    blocks: list[tuple[str, str]] = []
    if not text:
        return blocks
    for m in re.finditer(r"<sandbox_(python|dot)>\s*([\s\S]*?)\s*</sandbox_\1>", text, flags=re.IGNORECASE):
        kind = m.group(1).lower()
        code = m.group(2).strip()
        if code:
            blocks.append((kind, code))
    # Also tolerate fenced ```sandbox-python / ```sandbox-dot blocks
    if not blocks:
        for m in re.finditer(r"```sandbox-(python|dot)\s*([\s\S]*?)```", text, flags=re.IGNORECASE):
            kind = m.group(1).lower()
            code = m.group(2).strip()
            if code:
                blocks.append((kind, code))
    return blocks[:3]


def _substitute_sandbox_images(text: str, images: list[dict[str, Any]]) -> str:
    if not text or not images:
        return text
    out = text
    for idx, img in enumerate(images, start=1):
        uri = str(img.get("data_uri") or "")
        if uri:
            out = out.replace(f"{{{{SANDBOX_IMG_{idx}}}}}", uri)
    return out


async def chat_with_persona(
    *,
    system_prompt: str,
    render_mode: str,
    history: list[dict[str, Any]],
    user_text: str,
    image_base64: str | None,
    override: DualLlmConfig,
    preferred_channel: str = "chat",
    selected_model: str | None = None,
    source_channel: str | None = None,
    enable_web_search: bool = False,
    temperature: float = 0.45,
) -> dict[str, Any]:
    """
    Multi-turn Q&A engine backed by Admin-managed Channel 3 + optional Channel 1 (with per-model thinking_level mapping):
      - When `system_prompt` is empty (常规模式), ZERO system prompt is injected — the model answers purely on its own.
      - When `system_prompt` is provided (简介重点模式), sends the Linux-Sandbox-enabled prompt and runs a
        REAL multi-turn Linux Container Sandbox Agent Loop (<sandbox_python> / <sandbox_dot> -> execute in Linux
        -> capture Matplotlib/Graphviz figures & SymPy stdout -> compile final self-contained KaTeX HTML!).
      - When `enable_web_search` is True and Tavily API key is configured, performs real-time web retrieval
        and injects numbered verifiable snippets so ANY model can answer with live citations.
    """
    if source_channel in {"ocr", "chat"}:
        base_url, api_key, model, thinking_level = override.effective_chat(selected_model, source_channel=source_channel)
    elif preferred_channel == "ocr":
        base_url, api_key, model, thinking_level = override.effective_ocr()
    else:
        base_url, api_key, model, thinking_level = override.effective_chat(selected_model)

    web_sources: list[dict[str, str]] = []
    web_answers: list[str] = []
    search_queries: list[str] = []
    web_search_note = ""
    if enable_web_search and user_text.strip():
        if override.tavily_api_key.strip():
            try:
                search_queries = await plan_web_search_queries(
                    user_text.strip(),
                    base_url=base_url,
                    api_key=api_key,
                    model=model,
                )
                web_sources, web_answers = await multi_query_tavily_search(
                    search_queries,
                    override.tavily_api_key,
                    max_total_results=8,
                )
            except Exception as exc:
                web_search_note = f"（联网检索暂时不可用：{str(exc)[:80]}，以下基于模型自身知识作答）"
        else:
            web_search_note = "（管理员尚未在设置页配置 Tavily API Key，本次未执行联网检索）"

    messages: list[dict[str, Any]] = []
    clean_sys = (system_prompt or "").strip()
    if clean_sys:
        messages.append({"role": "system", "content": clean_sys})

    # Keep last 16 turns for rich multi-turn context without blowing token limits
    for item in history[-16:]:
        r = item.get("role", "user")
        c = (item.get("content") or "").strip()
        if c:
            messages.append({"role": "assistant" if r == "assistant" else "user", "content": c})

    effective_user_text = user_text.strip()
    if web_sources or web_answers:
        from datetime import datetime, timedelta, timezone as _tz

        today_str = datetime.now(_tz(timedelta(hours=8))).strftime("%Y-%m-%d")
        sections: list[str] = [f"【实时联网检索结果 · {today_str} | 检索词：{' / '.join(search_queries)}】"]
        if web_answers:
            sections.append("【引擎直出摘要】\n" + "\n".join(web_answers))
        if web_sources:
            refs_lines = []
            for idx, src in enumerate(web_sources, start=1):
                refs_lines.append(f"[{idx}] {src['title']} ({src['url']})\n{src['snippet']}")
            sections.append("【网页正文片段】\n" + "\n\n".join(refs_lines))
        effective_user_text = (
            "\n\n".join(sections)
            + "\n\n请严格基于以上最新实时检索资料完整回答下方问题，对每个关键数据、版本名和分数标注对应引用编号 [1]、[2]；如某子问题确无最新检索数据，再明确区分说明：\n"
            + effective_user_text
        )

    if image_base64:
        clean_b64 = image_base64.split(",", 1)[1] if "," in image_base64 else image_base64
        messages.append(
            {
                "role": "user",
                "content": [
                    {"type": "text", "text": effective_user_text or "请看图回答。"},
                    {"type": "image_url", "image_url": {"url": f"data:image/png;base64,{clean_b64}"}},
                ],
            }
        )
    else:
        messages.append({"role": "user", "content": effective_user_text})

    try:
        reply_text = await _call_direct_llm(
            base_url=base_url,
            api_key=api_key,
            model=model,
            thinking_level=thinking_level,
            messages=messages,
            temperature=temperature,
            json_mode=False,
        )

        # Real Linux Container Sandbox Agentic Execution Loop (max 2 tool rounds)
        sandbox_steps: list[dict[str, Any]] = []
        sandbox_images: list[dict[str, Any]] = []
        for _round in range(2):
            blocks = _extract_sandbox_blocks(reply_text)
            if not blocks:
                break
            obs_lines: list[str] = []
            for kind, code in blocks:
                if kind == "dot":
                    res = await run_graphviz_in_sandbox(code)
                else:
                    res = await run_python_in_sandbox(code)
                step_imgs = res.get("images") or []
                img_placeholders: list[str] = []
                for im in step_imgs:
                    sandbox_images.append(im)
                    img_placeholders.append(f"{{{{SANDBOX_IMG_{len(sandbox_images)}}}}} ({im.get('name', 'fig')})")
                sandbox_steps.append({
                    "kind": kind,
                    "runtime": res.get("runtime", "local_python"),
                    "ok": bool(res.get("ok")),
                    "elapsed_ms": int(res.get("elapsed_ms", 0)),
                    "code": code[:2500],
                    "stdout": str(res.get("stdout") or "")[:1500],
                    "stderr": str(res.get("stderr") or "")[:1000],
                    "image_count": len(step_imgs),
                })
                obs = [f"[Linux 沙箱执行结果 · {kind} · {'成功' if res.get('ok') else '报错'} · {res.get('elapsed_ms', 0)}ms]"]
                if res.get("stdout"):
                    obs.append(f"stdout:\n{res['stdout'][:1200]}")
                if res.get("stderr"):
                    obs.append(f"stderr:\n{res['stderr'][:900]}")
                if img_placeholders:
                    obs.append("已生成高清图像占位符（请直接嵌入到 <img src=\"...\" /> 中）：" + ", ".join(img_placeholders))
                obs_lines.append("\n".join(obs))

            messages.append({"role": "assistant", "content": reply_text})
            messages.append({
                "role": "user",
                "content": (
                    "\n\n".join(obs_lines)
                    + "\n\n请基于以上 Linux 沙箱真实执行结果与图像占位符，直接输出最终完整回答"
                    "（若为简介重点模式，请将全部结论、推导与 <img src=\"{{SANDBOX_IMG_1}}\" /> 排版为一个完整的 ```html ... ``` 视觉知识卡片，不再输出 <sandbox_python>/<sandbox_dot> 标签）。"
                ),
            })
            reply_text = await _call_direct_llm(
                base_url=base_url,
                api_key=api_key,
                model=model,
                thinking_level=thinking_level,
                messages=messages,
                temperature=temperature,
                json_mode=False,
            )

        reply_text = _substitute_sandbox_images(reply_text, sandbox_images)
        final_content = reply_text.strip()
        if web_search_note:
            final_content = f"{web_search_note}\n\n{final_content}"

        html_artifact = extract_html_artifact(reply_text)
        # If the sandbox generated real figures but the AI forgot to wrap HTML or embed them, attach cleanly
        if html_artifact and sandbox_images:
            html_artifact = _substitute_sandbox_images(html_artifact, sandbox_images)
            for idx, im in enumerate(sandbox_images, start=1):
                uri = str(im.get("data_uri") or "")
                if uri and uri not in html_artifact:
                    fig_tag = f'<div style="margin:12px 0;text-align:center;"><img src="{uri}" alt="Linux沙箱图表{idx}" style="max-width:100%;border-radius:10px;border:1px solid #DCD8CC;" /></div>'
                    if "</body>" in html_artifact.lower():
                        html_artifact = re.sub(r"</body>", fig_tag + "</body>", html_artifact, count=1, flags=re.IGNORECASE)
                    else:
                        html_artifact += fig_tag

        used_linux_katex = False
        if html_artifact:
            html_artifact, used_linux_katex = await compile_html_in_sandbox(html_artifact)

        sandbox_trace = None
        if sandbox_steps or used_linux_katex:
            sandbox_trace = {
                "runtime": sandbox_steps[-1]["runtime"] if sandbox_steps else ("docker_linux" if used_linux_katex else "local_python"),
                "used_linux_katex": used_linux_katex,
                "total_elapsed_ms": sum(s.get("elapsed_ms", 0) for s in sandbox_steps),
                "image_count": len(sandbox_images),
                "steps": sandbox_steps,
            }

        return {
            "content": final_content,
            "html_artifact": html_artifact,
            "sandbox_trace": sandbox_trace,
            "model_used": model,
            "thinking_level_used": thinking_level,
            "sources": [{"title": s["title"], "url": s["url"]} for s in web_sources],
            "search_queries": search_queries,
            "used_live_llm": True,
        }
    except Exception as exc:
        err_msg = str(exc)[:180]
        return {
            "content": (
                f"云端大模型调用暂不可达（`{err_msg}`）。\n\n"
                "请管理员在「设置 → 云端三通道模型配置」中检查对应通道的 Base URL、API Key 与模型配置。"
            ),
            "html_artifact": None,
            "sandbox_trace": None,
            "model_used": model or "offline",
            "thinking_level_used": thinking_level,
            "sources": [],
            "search_queries": search_queries,
            "used_live_llm": False,
        }
