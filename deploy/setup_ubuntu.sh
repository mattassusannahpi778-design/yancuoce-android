#!/usr/bin/env bash
set -euo pipefail

echo "=== [1/5] Mount 10G data disk (/dev/vdb1 -> /data) ==="
mkdir -p /data
if [ -b /dev/vdb1 ]; then
  if ! blkid /dev/vdb1 >/dev/null 2>&1; then
    mkfs.ext4 -F /dev/vdb1
  fi
  if ! mountpoint -q /data; then
    mount /dev/vdb1 /data
  fi
  if ! grep -q '/dev/vdb1' /etc/fstab; then
    echo '/dev/vdb1 /data ext4 defaults,nofail 0 2' >> /etc/fstab
  fi
fi
df -h / /data

echo "=== [2/5] Install Python 3.12 venv & git ==="
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq git python3-venv python3-pip curl

echo "=== [3/5] Clone / update YanCuoCe backend ==="
if [ -d /opt/yancuoce/.git ]; then
  git -C /opt/yancuoce pull --ff-only
else
  git clone https://github.com/mattassusannahpi778-design/yancuoce-android.git /opt/yancuoce
fi

python3 -m venv /opt/yancuoce/venv
/opt/yancuoce/venv/bin/pip install --upgrade pip -q
/opt/yancuoce/venv/bin/pip install -r /opt/yancuoce/backend/requirements.txt -q

echo "=== [4/5] Configure systemd service (yancuoce-api on :8000) ==="
cat >/etc/systemd/system/yancuoce-api.service <<'EOF'
[Unit]
Description=YanCuoCe Cloud FastAPI Service
After=network.target

[Service]
Type=simple
WorkingDirectory=/opt/yancuoce/backend
Environment=YANCUOCE_DB_PATH=/data/yancuoce.db
Environment=YANCUOCE_JWT_SECRET=yancuoce-hk-prod-secret-2026-9a8b7c6d5e4f
ExecStart=/opt/yancuoce/venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 8000
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now yancuoce-api
if command -v ufw >/dev/null 2>&1; then
  ufw allow 22/tcp >/dev/null 2>&1 || true
  ufw allow 8000/tcp >/dev/null 2>&1 || true
fi

echo "=== [5/5] Verify health ==="
sleep 2
curl -fsS http://127.0.0.1:8000/health && echo ""
echo "DEPLOY_SUCCESS: backend healthy on local port 8000"
