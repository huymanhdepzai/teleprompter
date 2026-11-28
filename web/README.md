# W01 – Trang web soạn kịch bản

Trang tĩnh trên server riêng `teleppapp.com` (Nginx). Người dùng gõ/dán kịch bản trên máy tính, nội dung sang app qua
server chuyển tiếp `wss://teleppapp.com/ws` (thư mục `server/`). **Không dùng Firebase, máy chủ không lưu nội dung**:
kịch bản chỉ nằm trên điện thoại, nội dung mã hóa đầu cuối bằng khóa sau dấu `#` của link. Giao thức:
[`server/PROTOCOL.md`](../server/PROTOCOL.md).

```
web/
├── public/
│   ├── index.html, styles.css   Trang chờ (QR), trình soạn, thông báo
│   ├── app.js                   Kết nối server chuyển tiếp, ghép QR, trình soạn, bản nháp localStorage
│   ├── link.js                  Link + mã hóa AES-256-GCM (dùng chung với bộ test của server)
│   ├── config.js                relayUrl (để trống = wss://<tên miền>/ws), tốc độ mặc định
│   └── .well-known/assetlinks.json   Android App Links cho https://teleppapp.com/p/<id>
└── deploy/nginx/teleppapp.com.conf   Cấu hình Nginx (HTTPS, /p/**, /ws, assetlinks, headers)
```

Không có bước build: trang dùng `qrcode-generator` và `mammoth` (đọc .docx) qua CDN; mã hóa bằng WebCrypto của trình duyệt.

> Các file Firebase cũ (`firebase.json`, `firestore.rules`, `firestore.indexes.json`, `test/rules.test.js`,
> `package.json`) không còn được dùng từ khi chuyển sang cách C, có thể xóa.

## Luồng

| Cách | Diễn biến |
| --- | --- |
| Quét QR | Trang tạo cặp khóa tạm, hiện QR `…/p/<linkId>#k=<khóa>&h=<hostKey>` (đổi mã sau 3 phút). App quét → làm host phòng → trang hiện trình soạn |
| Gửi link | App tạo phòng tạm, gửi link `…/p/<linkId>#k=<khóa>`; trình duyệt mở link là vào soạn |
| Dùng kịch bản này | App lưu vào Room, tạo link riêng cho kịch bản, báo trang chuyển sang link đó (`moved`) |
| Link riêng | Mở lại bất cứ lúc nào khi app đang mở trên điện thoại; sửa hai chiều. App có nút "Tạo link mới" để vô hiệu link cũ |

Điện thoại offline: trang giữ bản nháp trong `localStorage`, báo "Chưa gửi – mở app trên điện thoại" và tự gửi khi điện
thoại kết nối lại.

## Chạy thử trên máy

```bash
cd server
npm install
STATIC_DIR=../web/public ALLOW_LOCAL_ORIGINS=1 npm start   # trang + /ws ở http://127.0.0.1:3000
npm test && npm run test:e2e                                # kiểm thử server, mã hóa, và trang trên Chrome thật
```

## Triển khai trên teleppapp.com

Xem [`DEPLOY.md`](../DEPLOY.md): clone repo vào `/opt/teleprompter` trên server, Nginx phục vụ thẳng `web/public`,
cập nhật bằng `bash server/deploy/update.sh`.

**App:** `tele.webHost=teleppapp.com` trong `gradle.properties` (QR, link, App Links và `wss://teleppapp.com/ws` đều lấy từ đây;
đặt `tele.relayUrl` nếu server chuyển tiếp ở địa chỉ khác), rồi build lại. Sau khi cài bản từ Play:
`adb shell pm get-app-links com.teleppapp.teleprompter` phải báo `teleppapp.com: verified`.
