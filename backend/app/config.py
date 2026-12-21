import os
from dataclasses import dataclass, field
from pathlib import Path


@dataclass
class Settings:
    app_name: str = "YanCuoCe Cloud API"
    version: str = "1.0.0"
    db_path: str = os.getenv(
        "YANCUOCE_DB_PATH",
        str(Path(__file__).resolve().parent.parent / "data" / "yancuoce.db"),
    )
    jwt_secret: str = os.getenv(
        "YANCUOCE_JWT_SECRET",
        "yancuoce-dev-secret-change-in-production-9f4e2a7c1b8d",
    )
    jwt_algorithm: str = "HS256"
    jwt_expire_hours: int = int(os.getenv("YANCUOCE_JWT_EXPIRE_HOURS", "720"))

    # Default cloud LLM configuration (OpenAI-compatible multimodal endpoint)
    llm_api_key: str = os.getenv("LLM_API_KEY", "")
    llm_base_url: str = os.getenv("LLM_BASE_URL", "https://api.deepseek.com/v1")
    llm_model: str = os.getenv("LLM_MODEL", "deepseek-chat")
    llm_vision_model: str = os.getenv("LLM_VISION_MODEL", "qwen-vl-max")

    # OTA Release metadata directory (synced with release/dist)
    ota_dir: str = os.getenv(
        "YANCUOCE_OTA_DIR",
        str(Path(__file__).resolve().parent.parent.parent / "release" / "dist"),
    )
    ota_github_repo: str = os.getenv("YANCUOCE_GITHUB_REPO", "mattassusannahpi778-design/yancuoce-android")
    ota_mirrors: list[str] = field(
        default_factory=lambda: [
            "https://ghfast.top/",
            "https://gh-proxy.com/",
        ]
    )


settings = Settings()
