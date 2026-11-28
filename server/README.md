# Server chuyển tiếp – soạn kịch bản trên trình duyệt (cách C)

Tiến trình Node.js nhỏ, chuyển tin WebSocket giữa trình duyệt và điện thoại. Không có cơ sở dữ liệu, không ghi
nội dung xuống đĩa, không đọc được nội dung (mã hóa ở hai đầu). Giao thức: [PROTOCOL.md](PROTOCOL.md).

```
server/
├── src/relay.js                    Logic chuyển tiếp, giới hạn, kiểm tra Origin
├── src/index.js                    Điểm chạy (đọc biến môi trường)
├── test/relay.test.js              Bộ kiểm thử (npm test)
└── deploy/teleppapp-relay.service  File systemd
```

## Chạy thử trên máy

```bash
cd server
npm install
npm test                              # 21 ca: server + mã hóa của trang web + luồng QR → link riêng
npm run test:e2e                      # 17 kiểm tra trên Chrome thật (headless) với "điện thoại giả"
STATIC_DIR=../web/public ALLOW_LOCAL_ORIGINS=1 npm start
# → mở http://127.0.0.1:3000 (trang web + /ws trên cùng cổng, không cần Nginx)
```

Mã hóa của app Android được kiểm bằng `./gradlew :app:testDebugUnitTest` (WebCryptoTest dùng chung bộ số mẫu
với `test/link.test.js`, bảo đảm hai bên mã hóa giống nhau từng byte).

## Biến môi trường

| Biến | Mặc định | Ý nghĩa |
| --- | --- | --- |
| `PORT` | `3000` | Cổng nghe |
| `HOST` | `127.0.0.1` | Chỉ nghe nội bộ; Nginx chuyển `/ws` vào |
| `ALLOWED_ORIGINS` | `https://teleppapp.com` | Origin trình duyệt được phép, cách nhau dấu phẩy. App Android không gửi Origin nên luôn được nhận |
| `ALLOW_LOCAL_ORIGINS` | tắt | `1` = cho phép `http://localhost:*`, chỉ dùng khi chạy thử |
| `TRUST_PROXY` | bật | Lấy IP thật từ `X-Real-IP` khi kết nối đến từ Nginx trên cùng máy. `0` = tắt |
| `STATIC_DIR` | trống | Chỉ khi chạy thử: phục vụ luôn trang web từ thư mục này. Trên server thật để trống, Nginx phục vụ trang |

## Triển khai trên server

Xem [`DEPLOY.md`](../DEPLOY.md). Tóm tắt: clone repo vào `/opt/teleprompter`, tạo user hệ thống `teleppapp`,
rồi `bash /opt/teleprompter/server/deploy/update.sh` (cài thư viện, cài file systemd `deploy/teleppapp-relay.service`,
khởi động lại, nạp lại Nginx). Xem log: `journalctl -u teleppapp-relay -f`; server không ghi linkId hay nội dung vào log.
