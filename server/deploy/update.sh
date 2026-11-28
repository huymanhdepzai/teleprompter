#!/usr/bin/env bash
# Cập nhật trang web + server chuyển tiếp trên server sau khi đã push code mới lên git.
# Chạy trên server:  bash /opt/teleprompter/server/deploy/update.sh
set -euo pipefail

REPO="$(cd "$(dirname "$0")/../.." && pwd)"
echo "→ Thư mục: $REPO"

echo "→ Lấy code mới"
git -C "$REPO" pull --ff-only

echo "→ Cài thư viện cho server chuyển tiếp"
(cd "$REPO/server" && npm ci --omit=dev --no-audit --no-fund)

echo "→ Cập nhật file systemd và Nginx"
sudo cp "$REPO/server/deploy/teleppapp-relay.service" /etc/systemd/system/teleppapp-relay.service
# Nginx bản Debian/Ubuntu dùng sites-available + sites-enabled; bản nginx.org chỉ có conf.d.
if [ -d /etc/nginx/sites-available ]; then
  sudo cp "$REPO/web/deploy/nginx/teleppapp.com.conf" /etc/nginx/sites-available/teleppapp.com.conf
  sudo ln -sf /etc/nginx/sites-available/teleppapp.com.conf /etc/nginx/sites-enabled/teleppapp.com.conf
else
  sudo cp "$REPO/web/deploy/nginx/teleppapp.com.conf" /etc/nginx/conf.d/teleppapp.com.conf
fi
sudo systemctl daemon-reload

echo "→ Khởi động lại server chuyển tiếp"
sudo systemctl enable teleppapp-relay >/dev/null 2>&1 || true
sudo systemctl restart teleppapp-relay

echo "→ Nạp lại Nginx"
sudo nginx -t
sudo systemctl reload nginx

sleep 1
echo "→ Kiểm tra"
curl -fsS http://127.0.0.1:3000/healthz && echo
curl -fsSI https://teleppapp.com/ | head -1
echo "✓ Xong"
