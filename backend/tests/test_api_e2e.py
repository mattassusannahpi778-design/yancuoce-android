import os
import tempfile
from pathlib import Path

import pytest
from fastapi.testclient import TestClient


@pytest.fixture(scope="module")
def client():
    tmp = tempfile.mkdtemp(prefix="yancuoce_test_")
    os.environ["YANCUOCE_DB_PATH"] = str(Path(tmp) / "test.db")
    # Import after env override so DB points to temp directory
    from app.database import build_engine, AsyncSessionLocal
    import app.database as db_mod
    import app.main as main_mod

    test_engine = build_engine(os.environ["YANCUOCE_DB_PATH"])
    db_mod.engine = test_engine
    db_mod.AsyncSessionLocal = db_mod.async_sessionmaker(
        test_engine, expire_on_commit=False, class_=db_mod.AsyncSession
    )
    main_mod.AsyncSessionLocal = db_mod.AsyncSessionLocal

    with TestClient(main_mod.app) as c:
        yield c


def test_full_cloud_workflow(client: TestClient):
    # 1. Health check
    r = client.get("/health")
    assert r.status_code == 200
    assert r.json()["status"] == "ok"

    # 2. Register & Login
    reg = client.post(
        "/api/v1/auth/register",
        json={
            "username": "kaoyan_hero",
            "email": "hero@kaoyan.cn",
            "password": "StrongPassword123",
            "display_name": "研途破壁人",
            "target_exam": "考研数学二 + 408",
        },
    )
    assert reg.status_code == 200, reg.text
    token = reg.json()["access_token"]
    headers = {"Authorization": f"Bearer {token}"}

    me = client.get("/api/v1/auth/me", headers=headers)
    assert me.status_code == 200
    assert me.json()["username"] == "kaoyan_hero"

    # 3. Exam library starts clean (no fake demo papers) & import is strictly Admin-only
    exams = client.get("/api/v1/exams").json()["exams"]
    assert exams == []

    # Regular user MUST be rejected (403) when trying to import exams
    forbid_import = client.post(
        "/api/v1/exams/import/markdown",
        headers=headers,
        json={
            "title": "普通用户非法导入测试",
            "subject": "考研数学",
            "year": 2025,
            "markdown": "## 第1题 [解答题]\n测试",
        },
    )
    assert forbid_import.status_code == 403

    # Admin login & authorized exam import + delete
    admin_boot = client.post(
        "/api/v1/auth/login",
        json={"account": "admin", "password": "admin123456"},
    )
    assert admin_boot.status_code == 200
    admin_boot_headers = {"Authorization": f"Bearer {admin_boot.json()['access_token']}"}

    md_import = client.post(
        "/api/v1/exams/import/markdown",
        headers=admin_boot_headers,
        json={
            "title": "2025 数学二冲刺押题卷",
            "subject": "考研数学",
            "year": 2025,
            "markdown": (
                "## 第1题 [解答题]\n"
                "计算二重积分 $\\iint_D x\\,dx\\,dy$，其中 $D: x^2 + y^2 \\le 6x$。\n"
                "**答案**：$27\\pi$\n"
                "**解析**：偏心圆极坐标定限 $0 \\le r \\le 6\\cos\\theta$。\n"
            ),
        },
    )
    assert md_import.status_code == 200
    assert md_import.json()["question_count"] == 1
    imported_exam_id = md_import.json()["exam_id"]
    assert len(client.get("/api/v1/exams").json()["exams"]) == 1
    del_resp = client.delete(f"/api/v1/exams/{imported_exam_id}", headers=admin_boot_headers)
    assert del_resp.status_code == 200
    assert client.get("/api/v1/exams").json()["exams"] == []

    # 4. Collect Mistake #1 (2023 eccentric-circle double integral) -> creates calibrated Level-3 node
    c1 = client.post(
        "/api/v1/ai/classify-and-collect",
        headers=headers,
        json={
            "source_type": "exam",
            "source_exam_id": "exam-math2-2023",
            "source_question_id": "q-2023-m2-1",
            "subject": "考研数学",
            "stem_latex": "计算二重积分 $I = \\iint_D (x^2 + 3y)\\,dx\\,dy$，其中 $D = \\{(x,y) \\mid x^2 + y^2 \\le 2x\\}$。",
            "user_wrong_note": "把 r 上限写成 2 了，忘了 2cos(theta)",
            "correct_answer_latex": "$\\frac{5\\pi}{4}$",
        },
    )
    assert c1.status_code == 200, c1.text
    d1 = c1.json()
    assert d1["recurrence_alert"]["is_recurring"] is False
    assert d1["recurrence_alert"]["recurrence_count"] == 1
    node1_id = d1["taxonomy_node"]["id"]
    assert "偏心圆" in d1["taxonomy_node"]["specific_pattern"]
    assert d1["taxonomy_node"]["specific_pattern"] != "二重积分"  # Not too broad!

    # 5. Collect Mistake #2 (2024 DIFFERENT numbers & boundary y-axis eccentric circle)
    # MUST match the SAME Level-3 pattern and trigger recurrence alert!
    c2 = client.post(
        "/api/v1/ai/classify-and-collect",
        headers=headers,
        json={
            "source_type": "exam",
            "source_exam_id": "exam-math2-2024",
            "source_question_id": "q-2024-m2-1",
            "subject": "考研数学",
            "stem_latex": "设区域 $D = \\{(x,y) \\mid x^2 + y^2 \\le 2y,\\; x \\ge 0\\}$，计算二重积分 $\\iint_D (y - 2x)\\sqrt{x^2 + y^2}\\,dx\\,dy$。",
            "user_wrong_note": "又忘了极坐标雅可比因子 r",
        },
    )
    assert c2.status_code == 200, c2.text
    d2 = c2.json()
    assert d2["taxonomy_node"]["id"] == node1_id
    assert d2["recurrence_alert"]["is_recurring"] is True
    assert d2["recurrence_alert"]["recurrence_count"] == 2
    assert d1["mistake"]["id"] in d2["recurrence_alert"]["previous_mistake_ids"]

    # 6. Collect Mistake #3 (swap order of integration — ALSO 二重积分, MUST NOT collide with eccentric circle!)
    c3 = client.post(
        "/api/v1/ai/classify-and-collect",
        headers=headers,
        json={
            "source_type": "exam",
            "subject": "考研数学",
            "stem_latex": "交换积分次序并计算累次积分 $I = \\int_0^1 dx \\int_x^1 e^{y^2}\\,dy$。",
            "user_wrong_note": "上下限画反了",
        },
    )
    assert c3.status_code == 200
    d3 = c3.json()
    assert d3["taxonomy_node"]["id"] != node1_id
    assert d3["taxonomy_node"]["chapter"] == d1["taxonomy_node"]["chapter"]
    assert d3["recurrence_alert"]["is_recurring"] is False

    # 7. AI Deep Diagnosis & Variant Problem Generation
    diag = client.post(
        "/api/v1/ai/diagnose",
        headers=headers,
        json={
            "mistake_id": d2["mistake"]["id"],
            "subject": "考研数学",
            "stem_latex": d2["mistake"]["stem_latex"],
            "specific_pattern": d2["taxonomy_node"]["specific_pattern"],
            "user_wrong_note": "忘了雅可比因子",
        },
    )
    assert diag.status_code == 200
    assert len(diag.json()["checklist"]) >= 3

    var = client.post(
        "/api/v1/ai/variant",
        headers=headers,
        json={
            "subject": "考研数学",
            "stem_latex": d2["mistake"]["stem_latex"],
            "chapter": d2["taxonomy_node"]["chapter"],
            "core_topic": d2["taxonomy_node"]["core_topic"],
            "specific_pattern": d2["taxonomy_node"]["specific_pattern"],
        },
    )
    assert var.status_code == 200
    assert "\\iint" in var.json()["stem_latex"]

    # 8. FSRS Review Submission
    rev = client.post(
        f"/api/v1/mistakes/{d2['mistake']['id']}/review",
        headers=headers,
        json={"rating": 3, "time_spent_sec": 95},
    )
    assert rev.status_code == 200
    assert rev.json()["interval_days"] >= 1.0
    assert rev.json()["mistake"]["fsrs_reps"] == 1

    # 9. Taxonomy Rename & Multi-Device Sync Pull
    upd = client.patch(
        f"/api/v1/taxonomy/{d3['taxonomy_node']['id']}",
        headers=headers,
        json={"trap_summary": "必须先在坐标平面画出三角形草图再交换次序"},
    )
    assert upd.status_code == 200
    assert "草图" in upd.json()["node"]["trap_summary"]

    pull = client.get("/api/v1/sync/pull", headers=headers)
    assert pull.status_code == 200
    assert len(pull.json()["mistakes"]) == 3
    assert len(pull.json()["taxonomy_nodes"]) == 2

    # 10. OTA Latest Manifest (must resolve v1.0.4+ even when YANCUOCE_OTA_DIR is empty & prepend server proxy URL)
    ota = client.get("/api/v1/ota/latest", headers={"x-forwarded-proto": "https"})
    assert ota.status_code == 200
    ota_json = ota.json()
    assert ota_json["versionCode"] >= 5
    assert "downloadUrls" in ota_json
    assert ota_json["downloadUrls"][0].startswith("https://")
    assert ota_json["downloadUrls"][0].endswith("/api/v1/ota/download/yancuoce-release.apk")

    # 11. Role-Based Access Control: Regular user CANNOT modify cloud models (403)
    forbidden = client.get("/api/v1/admin/llm-config", headers=headers)
    assert forbidden.status_code == 403

    # 12. Admin login + Dual-Channel LLM Hot-Swap (Channel 1 OCR + Channel 2 Analysis)
    admin_login = client.post(
        "/api/v1/auth/login",
        json={"account": "admin", "password": "admin123456"},
    )
    assert admin_login.status_code == 200
    assert admin_login.json()["user"]["role"] == "admin"
    admin_headers = {"Authorization": f"Bearer {admin_login.json()['access_token']}"}

    upd_cfg = client.put(
        "/api/v1/admin/llm-config",
        headers=admin_headers,
        json={
            "ocr_base_url": "https://dashscope.aliyuncs.com/compatible-mode/v1",
            "ocr_model": "qwen-vl-max-latest",
            "analysis_base_url": "https://api.deepseek.com/v1",
            "analysis_model": "deepseek-reasoner",
        },
    )
    assert upd_cfg.status_code == 200
    assert upd_cfg.json()["ocr_model"] == "qwen-vl-max-latest"
    assert upd_cfg.json()["analysis_model"] == "deepseek-reasoner"

    # 13. Channel 1 OCR & Diagram Extraction Endpoint
    ocr_resp = client.post(
        "/api/v1/ai/ocr-extract",
        headers=headers,
        json={"image_base64": "aGVsbG8=", "subject_hint": "考研数学"},
    )
    assert ocr_resp.status_code == 200
    assert "$I = \\iint_D" in ocr_resp.json()["stem_latex"]
    assert ocr_resp.json()["has_diagram"] is True

    # 14. Admin Uniqueness: renaming admin to 樱落万花 and re-running seed_default_admin MUST NOT create a second admin
    rename_resp = client.put(
        "/api/v1/auth/password",
        headers=admin_headers,
        json={
            "old_password": "admin123456",
            "new_username": "樱落万花",
            "display_name": "樱落万花",
        },
    )
    assert rename_resp.status_code == 200, rename_resp.text

    import asyncio
    from sqlalchemy import select
    import app.main as main_mod
    from app.database import User

    async def _verify_single_admin():
        async with main_mod.AsyncSessionLocal() as db:
            await main_mod.seed_default_admin(db)
            admins = (await db.execute(select(User).where(User.role == "admin"))).scalars().all()
            assert len(admins) == 1
            assert admins[0].username == "樱落万花"
            # Even if a duplicate default admin existed, seed_default_admin self-heals and deletes it!
            db.add(
                User(
                    id="u-rogue-admin",
                    username="admin",
                    email="rogue-admin@yancuoce.app",
                    password_hash="x",
                    display_name="系统管理员",
                    role="admin",
                )
            )
            await db.commit()
            await main_mod.seed_default_admin(db)
            admins_after = (await db.execute(select(User).where(User.role == "admin"))).scalars().all()
            assert len(admins_after) == 1
            assert admins_after[0].username == "樱落万花"

    asyncio.run(_verify_single_admin())
