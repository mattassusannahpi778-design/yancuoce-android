# YanCuoCe Real Linux Execution & Visual Rendering Sandbox
# Base: Debian 12 (Bookworm) Slim Linux
# Pre-installed: Python 3 + Matplotlib/NumPy/SciPy/SymPy/NetworkX/Pillow/CairoSVG,
#                Graphviz (dot/neato/circo), Node.js + KaTeX CLI, CJK Chinese Fonts.
FROM python:3.11-slim-bookworm

ENV DEBIAN_FRONTEND=noninteractive \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    MPLBACKEND=Agg \
    MPLCONFIGDIR=/tmp/mpl

RUN apt-get update && apt-get install -y --no-install-recommends \
      graphviz \
      libcairo2 \
      libpango-1.0-0 \
      libpangocairo-1.0-0 \
      fonts-wqy-zenhei \
      fonts-dejavu-core \
      nodejs \
      npm \
      ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Scientific math verification & publication-grade plotting libraries
RUN pip install --no-cache-dir \
      numpy==2.1.3 \
      scipy==1.14.1 \
      sympy==1.13.3 \
      matplotlib==3.9.2 \
      pillow==11.0.0 \
      networkx==3.4.2 \
      cairosvg==2.7.1

# Server-side KaTeX math renderer inside Linux
RUN npm install -g katex@0.16.11 --omit=dev && npm cache clean --force

# Rebuild font cache so matplotlib & graphviz immediately pick up WenQuanYi Zen Hei CJK fonts
RUN fc-cache -fv

WORKDIR /opt/sandbox
COPY runner.py /opt/sandbox/runner.py
COPY katex_compile.mjs /opt/sandbox/katex_compile.mjs

# Non-root unprivileged sandbox user
RUN useradd -m -u 10001 -s /bin/bash sandbox && mkdir -p /work && chown -R sandbox:sandbox /work /opt/sandbox
USER sandbox
WORKDIR /work

ENTRYPOINT ["python3", "/opt/sandbox/runner.py"]
