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

# Cổng 3000 phải trống, hoặc đang do chính server chuyển tiếp giữ (không giành cổng của web khác).
if ss -tln | grep -q ':3000 ' && ! systemctl is-active --quiet teleppapp-relay; then
  echo "✗ Cổng 3000 đang bị chương trình khác dùng:"
  sudo ss -tlnp | grep ':3000 ' || true
  echo "  Đổi PORT trong server/deploy/teleppapp-relay.service và proxy_pass trong web/deploy/nginx/teleppapp.com.conf rồi chạy lại."
  exit 1
fi

echo "→ Cập nhật file systemd"
sudo cp "$REPO/server/deploy/teleppapp-relay.service" /etc/systemd/system/teleppapp-relay.service
sudo systemctl daemon-reload

echo "→ Khởi động lại server chuyển tiếp"
sudo systemctl enable teleppapp-relay >/dev/null 2>&1 || true
sudo systemctl restart teleppapp-relay

echo "→ Cập nhật Nginx (chỉ file teleppapp.com.conf; các web khác không bị đụng tới)"
# Nginx bản Debian/Ubuntu dùng sites-available + sites-enabled; bản nginx.org chỉ có conf.d.
if [ -d /etc/nginx/sites-available ]; then
  NGINX_CONF=/etc/nginx/sites-available/teleppapp.com.conf
else
  NGINX_CONF=/etc/nginx/conf.d/teleppapp.com.conf
fi
BACKUP="$(mktemp)"
HAD_OLD=0
if [ -f "$NGINX_CONF" ]; then sudo cp "$NGINX_CONF" "$BACKUP"; HAD_OLD=1; fi
sudo cp "$REPO/web/deploy/nginx/teleppapp.com.conf" "$NGINX_CONF"
if [ -d /etc/nginx/sites-enabled ]; then sudo ln -sf "$NGINX_CONF" /etc/nginx/sites-enabled/teleppapp.com.conf; fi
if ! sudo nginx -t; then
  # Cấu hình mới lỗi: trả lại file cũ để Nginx (và mọi web khác) vẫn chạy bình thường.
  if [ "$HAD_OLD" = 1 ]; then sudo cp "$BACKUP" "$NGINX_CONF"; else sudo rm -f "$NGINX_CONF" /etc/nginx/sites-enabled/teleppapp.com.conf; fi
  rm -f "$BACKUP"
  echo "✗ Cấu hình Nginx mới bị lỗi (xem dòng báo lỗi ở trên). Đã trả lại cấu hình cũ, Nginx chưa bị nạp lại."
  exit 1
fi
rm -f "$BACKUP"
sudo systemctl reload nginx

sleep 1
echo "→ Kiểm tra"
curl -fsS http://127.0.0.1:3000/healthz && echo
curl -fsSI https://teleppapp.com/ | head -1
echo "✓ Xong"
