#!/usr/bin/env bash
set -euo pipefail

echo "=== [1/6] Verify 10G data disk (/data) ==="
mkdir -p /data/ota /data/sub2api
if [ -b /dev/vdb1 ] && ! mountpoint -q /data; then
  blkid /dev/vdb1 >/dev/null 2>&1 || mkfs.ext4 -F /dev/vdb1
  mount /dev/vdb1 /data
  grep -q '/dev/vdb1' /etc/fstab || echo '/dev/vdb1 /data ext4 defaults,nofail 0 2' >> /etc/fstab
fi

echo "=== [2/6] Install Docker Compose & Caddy (official HTTPS) ==="
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq ca-certificates curl gnupg lsb-release debian-keyring debian-archive-keyring apt-transport-https ufw

if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sh
  systemctl enable --now docker
fi

if ! command -v caddy >/dev/null 2>&1; then
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | tee /etc/apt/sources.list.d/caddy-stable.list >/dev/null
  apt-get update -qq
  apt-get install -y -qq caddy
fi

echo "=== [3/6] Bind YanCuoCe backend strictly to 127.0.0.1:8000 ==="
git -C /opt/yancuoce pull --ff-only || true
cat >/etc/systemd/system/yancuoce-api.service <<'EOF'
[Unit]
Description=YanCuoCe Cloud FastAPI Service (Localhost behind Caddy HTTPS)
After=network.target

[Service]
Type=simple
WorkingDirectory=/opt/yancuoce/backend
Environment=YANCUOCE_DB_PATH=/data/yancuoce.db
Environment=YANCUOCE_OTA_DIR=/data/ota
Environment=YANCUOCE_JWT_SECRET=yancuoce-hk-prod-secret-2026-9a8b7c6d5e4f
ExecStart=/opt/yancuoce/venv/bin/uvicorn app.main:app --host 127.0.0.1 --port 8000 --proxy-headers --forwarded-allow-ips=127.0.0.1
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF
systemctl daemon-reload
systemctl enable --now yancuoce-api
systemctl restart yancuoce-api

echo "=== [4/6] Pull & deploy latest Wei-Shaw/sub2api (127.0.0.1:8080) ==="
mkdir -p /opt/sub2api
curl -fsSL https://raw.githubusercontent.com/Wei-Shaw/sub2api/main/deploy/docker-compose.yml -o /opt/sub2api/docker-compose.yml

if [ ! -f /opt/sub2api/.env ]; then
  PG_PASS="$(openssl rand -hex 16)"
  RD_PASS="$(openssl rand -hex 16)"
  JWT_SEC="$(openssl rand -hex 32)"
  ADMIN_PASS="Sub2@$(openssl rand -hex 6)"
  cat >/opt/sub2api/.env <<EOF
BIND_HOST=127.0.0.1
SERVER_PORT=8080
SERVER_MODE=release
RUN_MODE=standard
TZ=Asia/Shanghai
POSTGRES_USER=sub2api
POSTGRES_PASSWORD=${PG_PASS}
POSTGRES_DB=sub2api
REDIS_PASSWORD=${RD_PASS}
JWT_SECRET=${JWT_SEC}
JWT_EXPIRE_HOUR=168
ADMIN_EMAIL=admin@hk9.ccwu.cc
ADMIN_PASSWORD=${ADMIN_PASS}
EOF
  chmod 600 /opt/sub2api/.env
fi

cd /opt/sub2api
docker compose pull
docker compose up -d

echo "=== [5/6] Configure Caddy Automatic HTTPS for sub2api & acegrad ==="
cat >/etc/caddy/Caddyfile <<'EOF'
sub2api.hk9.ccwu.cc {
    encode zstd gzip
    reverse_proxy 127.0.0.1:8080 {
        flush_interval -1
    }
}

acegrad.hk9.ccwu.cc {
    encode zstd gzip
    reverse_proxy 127.0.0.1:8000 {
        flush_interval -1
    }
}
EOF
systemctl enable --now caddy
systemctl reload caddy || systemctl restart caddy

echo "=== [6/6] Harden UFW Firewall (ONLY 22, 80, 443 open!) ==="
ufw --force reset >/dev/null
ufw default deny incoming
ufw default allow outgoing
ufw allow 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable
ufw status numbered

echo ""
echo "============================================================"
echo "  ALL SERVICES DEPLOYED & HARDENED (ONLY 22 / 80 / 443 OPEN)"
echo "============================================================"
echo "  Sub2API 网址 : https://sub2api.hk9.ccwu.cc"
grep -E '^ADMIN_EMAIL=|^ADMIN_PASSWORD=' /opt/sub2api/.env | sed 's/^/  Sub2API /'
echo "  研错策后端   : https://acegrad.hk9.ccwu.cc"
echo "============================================================"
