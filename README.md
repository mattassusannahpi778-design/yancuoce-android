# 研错策 (YanCuoCe) — 考研精准错题智能归类与复盘系统

> 原生 Android (Kotlin + Jetpack Compose) + 云端 FastAPI 账号同步/真题下发/多模态大模型中转 + GitHub Releases 确认式 OTA 自动更新流水线。

## 核心能力一览

1. **校准粒度三级考点归类 + 同类题再错语义警戒**
   - 当用户在「真题演练」或「拍题/录题」中明确点击 **「认定好错题 · 收藏并 AI 归类」** 时，云端大模型先读取用户已有三级考点库，按 `章节 → 核心考点 → 具体题型/解题方法与易错陷阱` 精准定级（绝不泛化为“二重积分”，也不窄化为单一题号）。
   - 二阶段语义相似度守卫自动关联历史同类题，立即弹出 **“同类题再错警戒”** 并支持一键进入 **「双列并排对比复盘视图」**，同时支持用户手动微调名称与合并考点。
2. **完整考研学习闭环**
   - **离线 KaTeX 数学公式引擎**：本地内置 `assets/katex/`，无网也能毫秒级出版级渲染 $\iint_D$、矩阵、分步推导，自动同步浅色纸感 / 深曜石护眼暗黑双主题。
   - **拍题暗房交互裁切 + 多模态识图**：支持拍照/相册选图 → 四角自由框选裁切 → Qwen-VL / GLM-4V / Gemini / DeepSeek 识图还原 LaTeX。
   - **FSRS-4.5 间隔重复复习 + AI 错因诊断 + 同考点变式巩固题**。
   - **A4 打印级 PDF 错题卷导出** & **AES-256-GCM 本地隐私加密备份 (.yccbak)**。
3. **确认式 APK 自动更新（OTA，告别反复手工下载）**
   - 每次开发验证完成后，运行 `release/publish_release.ps1`（经你手动确认 `[Y/N]`）自动签名构建、生成含 `SHA-256` 校验码与国内加速镜像回退 (`ghfast.top` / `gh-proxy.com`) 的 `version.json`，并推送 Tag 触发 `.github/workflows/release-apk.yml` 发布到 GitHub Releases `latest`。
   - 用户手机端打开 App 自动检测更新、流式下载进度条、强校验 SHA-256 后直接通过 `FileProvider` 原地覆盖安装。

## 快速启动云端后端

```powershell
cd E:\错题系统开发\backend
# 配置大模型 API Key（支持 DeepSeek / 通义千问VL / 智谱 / Gemini / 任意 OpenAI 兼容接口）
copy .env.example .env
# 启动服务
D:\yancuoce_venv\Scripts\uvicorn.exe app.main:app --host 0.0.0.0 --port 8000
```

## 管理员批量导入真题

- **JSON 导入**：`POST /api/v1/exams/import/json`
- **Markdown 导入**：`POST /api/v1/exams/import/markdown`（亦可在 App 内「真题 → 导入真题」直接导入）
- **PDF 解析导入**：`POST /api/v1/exams/import/pdf`（multipart 上传 PDF 自动切题）

## 确认式一键发版到用户手机

```powershell
# 1. 本地确认构建签名 APK + 生成 version.json（加 -PushGitTag 可自动推送触发 GitHub Releases）
powershell -ExecutionPolicy Bypass -File E:\错题系统开发\release\publish_release.ps1 `
  -VersionName "1.0.1" -VersionCode 2 -GithubRepo "你的GitHub用户名/你的仓库名" `
  -Changelog @("新增 2025 数学二真题库", "优化偏心圆极坐标 AI 诊断精度")
```
