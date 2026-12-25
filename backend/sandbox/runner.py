#!/usr/bin/env python3
"""
Sandboxed code & visual chart runner executed inside the isolated Linux container.
Accepts a JSON payload on stdin:
  {"mode": "python" | "graphviz" | "probe", "code": "..."}
Emits a JSON result on stdout:
  {"ok": bool, "stdout": str, "stderr": str, "images": [{"name": str, "mime": str, "data_uri": str}]}
"""
from __future__ import annotations

import base64
import io
import json
import os
import shutil
import subprocess
import sys
import traceback
from pathlib import Path

WORK_DIR = Path(os.environ.get("SANDBOX_WORK_DIR", os.getcwd())).resolve()


def _configure_matplotlib():
    try:
        import matplotlib

        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        from matplotlib import font_manager

        available = {f.name for f in font_manager.fontManager.ttflist}
        preferred = [
            "WenQuanYi Zen Hei",
            "Noto Sans CJK SC",
            "Source Han Sans SC",
            "Microsoft YaHei",
            "SimHei",
            "DejaVu Sans",
        ]
        chosen = [f for f in preferred if f in available]
        if chosen:
            plt.rcParams["font.sans-serif"] = chosen + ["DejaVu Sans"]
        plt.rcParams["axes.unicode_minus"] = False
        plt.rcParams["figure.dpi"] = 160
        plt.rcParams["savefig.dpi"] = 160
        plt.rcParams["figure.facecolor"] = "#FFFFFF"
        plt.rcParams["axes.facecolor"] = "#FAF8F3"
        plt.rcParams["axes.edgecolor"] = "#C9C3B4"
        plt.rcParams["grid.color"] = "#E3DFD3"
        plt.rcParams["grid.linestyle"] = "--"
        plt.rcParams["grid.alpha"] = 0.75
        return plt
    except Exception:
        return None


def _resolve_writable_work_dir() -> Path:
    for cand in (WORK_DIR, Path("/tmp/ycc_work")):
        try:
            cand.mkdir(parents=True, exist_ok=True)
            probe = cand / ".wprobe"
            probe.write_text("1", encoding="utf-8")
            probe.unlink(missing_ok=True)
            return cand
        except Exception:
            continue
    return Path("/tmp")


def _collect_images(work_dir: Path, before_files: set[str]) -> list[dict[str, str]]:
    images: list[dict[str, str]] = []
    for p in sorted(work_dir.iterdir()):
        if not p.is_file() or p.name in before_files:
            continue
        ext = p.suffix.lower()
        if ext not in {".png", ".svg", ".jpg", ".jpeg", ".webp"}:
            continue
        raw = p.read_bytes()
        if not raw or len(raw) > 4 * 1024 * 1024:
            continue
        if ext == ".svg":
            mime = "image/svg+xml"
        elif ext in {".jpg", ".jpeg"}:
            mime = "image/jpeg"
        elif ext == ".webp":
            mime = "image/webp"
        else:
            mime = "image/png"
        b64 = base64.b64encode(raw).decode("ascii")
        images.append({
            "name": p.name,
            "mime": mime,
            "data_uri": f"data:{mime};base64,{b64}",
            "size_bytes": len(raw),
        })
    return images


def run_python(code: str) -> dict:
    active_dir = _resolve_writable_work_dir()
    os.chdir(active_dir)
    before = {p.name for p in active_dir.iterdir()}
    plt = _configure_matplotlib()

    stdout_buf = io.StringIO()
    stderr_buf = io.StringIO()
    old_out, old_err = sys.stdout, sys.stderr
    sys.stdout, sys.stderr = stdout_buf, stderr_buf
    ok = True
    try:
        glb = {"__name__": "__main__", "WORK_DIR": str(active_dir)}
        exec(compile(code, "<sandbox_python>", "exec"), glb, glb)
        # Auto-export any open matplotlib figures that weren't explicitly saved
        if plt is not None:
            fignums = list(plt.get_fignums())
            after_now = {p.name for p in active_dir.iterdir()} - before
            has_img = any(Path(n).suffix.lower() in {".png", ".svg", ".jpg"} for n in after_now)
            if fignums and not has_img:
                for idx, num in enumerate(fignums, start=1):
                    fig = plt.figure(num)
                    out_path = active_dir / f"figure_{idx}.png"
                    fig.savefig(out_path, bbox_inches="tight", dpi=160)
            plt.close("all")
    except Exception:
        ok = False
        traceback.print_exc(file=stderr_buf)
        if plt is not None:
            try:
                plt.close("all")
            except Exception:
                pass
    finally:
        sys.stdout, sys.stderr = old_out, old_err

    images = _collect_images(active_dir, before)
    return {
        "ok": ok,
        "stdout": stdout_buf.getvalue()[:8000],
        "stderr": stderr_buf.getvalue()[:4000],
        "images": images,
    }


def run_graphviz(dot_code: str) -> dict:
    dot_bin = shutil.which("dot")
    if not dot_bin:
        return {"ok": False, "stdout": "", "stderr": "graphviz `dot` binary not installed", "images": []}
    # Inject CJK font defaults if the author didn't specify a fontname
    clean_dot = dot_code.strip()
    if "fontname" not in clean_dot and "{" in clean_dot:
        clean_dot = clean_dot.replace(
            "{",
            '{\n  graph [fontname="WenQuanYi Zen Hei,Microsoft YaHei,Sans-Serif", bgcolor="transparent", pad="0.2"];\n'
            '  node [fontname="WenQuanYi Zen Hei,Microsoft YaHei,Sans-Serif", style="filled,rounded", fillcolor="#FFFFFF", color="#1A4B8C", fontcolor="#141518"];\n'
            '  edge [fontname="WenQuanYi Zen Hei,Microsoft YaHei,Sans-Serif", color="#4F545E", fontcolor="#4F545E"];\n',
            1,
        )
    proc = subprocess.run(
        [dot_bin, "-Tsvg"],
        input=clean_dot.encode("utf-8"),
        capture_output=True,
        timeout=15,
    )
    if proc.returncode != 0:
        return {
            "ok": False,
            "stdout": "",
            "stderr": proc.stderr.decode("utf-8", errors="replace")[:3000],
            "images": [],
        }
    svg_bytes = proc.stdout
    b64 = base64.b64encode(svg_bytes).decode("ascii")
    return {
        "ok": True,
        "stdout": f"Rendered SVG diagram ({len(svg_bytes)} bytes)",
        "stderr": "",
        "images": [
            {
                "name": "diagram.svg",
                "mime": "image/svg+xml",
                "data_uri": f"data:image/svg+xml;base64,{b64}",
                "size_bytes": len(svg_bytes),
            }
        ],
    }


def run_probe() -> dict:
    tools = {}
    for mod in ("numpy", "scipy", "sympy", "matplotlib", "networkx", "PIL", "cairosvg"):
        try:
            m = __import__(mod)
            tools[mod] = getattr(m, "__version__", "ok")
        except Exception:
            tools[mod] = None
    tools["python"] = sys.version.split()[0]
    tools["graphviz_dot"] = bool(shutil.which("dot"))
    tools["node"] = bool(shutil.which("node"))
    tools["katex_cli"] = bool(shutil.which("katex")) or Path("/usr/local/lib/node_modules/katex").exists()
    return {"ok": True, "stdout": json.dumps(tools, ensure_ascii=False), "stderr": "", "images": []}


def main() -> None:
    raw = sys.stdin.read()
    try:
        req = json.loads(raw) if raw.strip() else {"mode": "probe"}
    except Exception as exc:
        print(json.dumps({"ok": False, "stdout": "", "stderr": f"Invalid JSON: {exc}", "images": []}))
        return

    mode = req.get("mode", "python")
    code = str(req.get("code") or "")
    if mode == "probe":
        res = run_probe()
    elif mode == "graphviz":
        res = run_graphviz(code)
    else:
        res = run_python(code)
    print(json.dumps(res, ensure_ascii=False))


if __name__ == "__main__":
    main()
