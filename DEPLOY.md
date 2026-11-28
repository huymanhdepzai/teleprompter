# Triển khai trang web + server chuyển tiếp lên teleppapp.com (qua git)

Trên server chỉ cần hai thư mục `web/` và `server/`. Cả hai chạy thẳng từ thư mục `git clone`:

| Phần | Chạy từ | Do ai phục vụ |
| --- | --- | --- |
| Trang web (tĩnh) | `/opt/teleprompter/web/public` | Nginx |
| Server chuyển tiếp | `/opt/teleprompter/server` | Node.js, giữ chạy bằng systemd (`teleppapp-relay`), Nginx chuyển `/ws` vào `127.0.0.1:3000` |

Không có bước build, không có cơ sở dữ liệu. Cập nhật về sau = `git push` trên máy bạn, rồi chạy `update.sh` trên server.

## 1. Trên máy của bạn: đưa code lên git

```bash
cd C:\teleprompter
git init
git add .
git status            # kiểm tra: KHÔNG có google-services.json, *.jks, keystore.properties, local.properties, node_modules
git commit -m "Soạn trên trình duyệt qua server chuyển tiếp"
git branch -M main
git remote add origin <địa chỉ repo, ví dụ git@github.com:ten-ban/teleprompter.git>
git push -u origin main
```

Repo nên để **private**. Server cần quyền đọc repo: trên GitHub dùng *Deploy key* (bước 2).

## 2. Trên server (Termius): lần đầu

Thay `<user>` bằng user SSH của bạn. Các lệnh dưới đây giả định Ubuntu/Debian.

**a) Cài phần mềm** (bỏ qua cái đã có; kiểm bằng `git --version`, `node -v` (cần 18+), `nginx -v`, `certbot --version`):

```bash
sudo apt update
sudo apt install -y git nginx certbot
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
sudo apt install -y nodejs
```

**b) Cho server đọc được repo private** (GitHub → repo → Settings → Deploy keys):

```bash
ssh-keygen -t ed25519 -f ~/.ssh/teleprompter_deploy -N ""
cat ~/.ssh/teleprompter_deploy.pub        # dán vào Deploy keys, chỉ quyền đọc
cat >> ~/.ssh/config <<'EOF'
Host github.com
  IdentityFile ~/.ssh/teleprompter_deploy
EOF
```

**c) Clone, chỉ lấy `web/` và `server/`:**

```bash
sudo mkdir -p /opt/teleprompter && sudo chown <user>:<user> /opt/teleprompter
git clone --filter=blob:none --sparse <địa chỉ repo> /opt/teleprompter
cd /opt/teleprompter
git sparse-checkout set web server
ls                                         # web  server  (+ vài file ở gốc)
```

Clone vào thư mục khác `/opt/teleprompter` thì sửa đường dẫn trong `web/deploy/nginx/teleppapp.com.conf`
(`root`) và `server/deploy/teleppapp-relay.service` (`WorkingDirectory`), rồi commit lại.

**d) User chạy server chuyển tiếp:**

```bash
sudo useradd --system --no-create-home --shell /usr/sbin/nologin teleppapp
```

**e) Chứng chỉ HTTPS** (DNS `teleppapp.com` phải đã trỏ về IP server). Lần đầu dùng một cấu hình tạm chỉ có cổng 80:

```bash
sudo mkdir -p /var/www/letsencrypt
# Nginx bản nginx.org (chỉ có /etc/nginx/conf.d):
F=/etc/nginx/conf.d/teleppapp.com.conf
# Nginx bản Ubuntu (có sites-available) thì dùng: F=/etc/nginx/sites-available/teleppapp.com.conf
# và sau đó: sudo ln -sf $F /etc/nginx/sites-enabled/
echo "server {" | sudo tee $F
echo "  listen 80;" | sudo tee -a $F
echo "  server_name teleppapp.com;" | sudo tee -a $F
echo "  location /.well-known/acme-challenge/ { root /var/www/letsencrypt; }" | sudo tee -a $F
echo "}" | sudo tee -a $F
sudo nginx -t && sudo systemctl reload nginx
sudo certbot certonly --webroot -w /var/www/letsencrypt -d teleppapp.com
```

Certbot tự gia hạn chứng chỉ; cấu hình đầy đủ vẫn giữ đường dẫn `acme-challenge` cho việc này.

**f) Bật mọi thứ** (chép cấu hình đầy đủ, cài thư viện, chạy server chuyển tiếp):

```bash
bash /opt/teleprompter/server/deploy/update.sh
```

Kết quả đúng: `{"ok":true,...}` và `HTTP/2 200`. Mở https://teleppapp.com thấy mã QR là xong.

## 3. Cập nhật về sau

Trên máy bạn: `git add . && git commit -m "..." && git push`. Trên server:

```bash
bash /opt/teleprompter/server/deploy/update.sh
```

Script lấy code mới, cài thư viện, chép lại cấu hình Nginx + systemd, khởi động lại server chuyển tiếp và nạp lại Nginx.
Khởi động lại không mất dữ liệu: server không lưu gì, điện thoại và trình duyệt tự kết nối lại.

## Kiểm tra và xử lý sự cố

```bash
systemctl status teleppapp-relay --no-pager      # server chuyển tiếp có chạy không
journalctl -u teleppapp-relay -n 50              # log (không chứa linkId hay nội dung)
curl -I https://teleppapp.com/.well-known/assetlinks.json   # 200, application/json (App Links)
sudo nginx -t                                    # cấu hình Nginx có lỗi không
```

| Hiện tượng | Nguyên nhân thường gặp |
| --- | --- |
| Trang báo "Đang kết nối lại…" mãi | Server chuyển tiếp không chạy, hoặc Nginx thiếu `location = /ws` (chạy lại `update.sh`) |
| `nginx -t` báo không thấy chứng chỉ | Chưa làm bước 2e |
| `npm ci` lỗi | Node cũ hơn 18, hoặc thiếu `server/package-lock.json` trong repo |
| Quét QR được nhưng app báo hết hạn | Trang và app không cùng tên miền: kiểm `tele.webHost=teleppapp.com` trong `gradle.properties` rồi build lại app |
