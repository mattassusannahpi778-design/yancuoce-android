#!/usr/bin/env bash
set -euo pipefail

echo "=========================================="
echo "  研错策 · 真实 Linux 容器沙箱一键部署"
echo "=========================================="

if ! command -v docker >/dev/null 2>&1; then
  echo "[1/3] 检测到未安装 Docker，正在安装 Docker Engine..."
  apt-get update -y
  apt-get install -y docker.io
  systemctl enable --now docker
else
  echo "[1/3] Docker 已就绪: $(docker --version)"
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
echo "[2/3] 正在构建隔离 Linux 沙箱镜像 yancuoce-linux-sandbox:latest (Python + Matplotlib + SymPy + NumPy + SciPy + Graphviz + Node/KaTeX + 中文字体)..."
docker build -t yancuoce-linux-sandbox:latest "$SCRIPT_DIR"

echo "[3/3] 正在验证 Linux 沙箱容器只读隔离 + /work 真实绘图写入自检..."
echo '{"mode":"python","code":"import sympy as sp, matplotlib.pyplot as plt; x=sp.Symbol(\"x\",positive=True); print(\"sympy=\", sp.integrate(sp.exp(-x)*sp.sin(x),(x,0,sp.oo))); plt.plot([0,1],[0,1]); plt.savefig(\"ok.png\")"}' | docker run --rm -i --network=none --memory=512m --cpus=1.0 --pids-limit=64 --read-only --tmpfs /tmp:rw,noexec,nosuid,size=128m,mode=1777 --tmpfs /work:rw,noexec,nosuid,size=64m,uid=10001,gid=10001,mode=1777 yancuoce-linux-sandbox:latest | head -c 300
echo ""

if systemctl is-active --quiet yancuoce-api; then
  echo "正在重启 yancuoce-api 以启用 Docker Linux 沙箱..."
  systemctl restart yancuoce-api
fi

echo "✅ Linux 容器沙箱已全部就绪！"
