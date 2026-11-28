# Floating Teleprompter – Gói bàn giao thiết kế (v2 "Studio Ember")

> **v2 (25/11/2026):** nâng cấp toàn bộ giao diện. Đọc `docs/nang-cap-giao-dien-v2.md` trước:
> phân tích UX, nguyên tắc, token, hệ chuyển động, thay đổi từng màn. Bản v1 nằm ở `archive/v1/`.
> Xem nhanh mọi màn: mở `index.html` bằng Chrome.

Gói này dùng để dựng app Android (Kotlin + Jetpack Compose) đúng theo thiết kế.
Đặt cả thư mục vào repo, ví dụ `docs/design/`, rồi trỏ Claude Code hoặc dev vào đây.

```
teleprompter-design/
├── README.md                       ← file này: bản đồ màn hình, luồng, cách đọc file
├── index.html                      ← xem tất cả màn cùng lúc (mở bằng Chrome)
├── docs/dac-ta-ung-dung.md         ← đặc tả đầy đủ: chức năng, dữ liệu, công nghệ, Firebase Spark
├── docs/nang-cap-giao-dien-v2.md   ← phân tích UX + quy ước giao diện, chuyển động v2
├── theme/
│   ├── tokens.css                  ← NGUỒN DUY NHẤT của màu, bóng, bo góc, chuyển động
│   ├── Color.kt · Type.kt · Shape.kt · Motion.kt   ← bản Compose, chép vào ui/theme/
├── tools/inject-tokens.py          ← chép tokens.css vào từng màn sau khi sửa
├── screens/                        ← nguồn thiết kế từng màn (HTML, mở thẳng bằng trình duyệt)
└── archive/v1/                     ← bản thiết kế trước nâng cấp
```

## Nguyên tắc thiết kế

- **Một giao diện duy nhất:** nền trắng ngà ấm `#F7F6F3`, màu chủ đạo đỏ cam `#D63A12`. Không có chế độ tối.
  Cửa sổ nổi luôn là kính tối mờ, vì nằm đè lên video.
- **Một điểm nhấn mỗi màn:** chỉ một thứ dùng dải chuyển sắc Ember + bóng cam (thường là nút chính).
- **Không viền:** khối tách bằng bóng mềm (3 bậc) và nền chìm, không dùng viền xám 1px.
- **Chuyển động nhẹ, có hướng:** xem `docs/nang-cap-giao-dien-v2.md` §4 và `theme/Motion.kt`. Có tùy chọn "Giảm chuyển động".
- **Dễ dùng cho mọi người:**
  - vùng chạm tối thiểu 44dp, nút chính cao 56dp;
  - chữ nội dung tối thiểu 16sp;
  - chữ phụ đạt độ tương phản ≥ 4.5:1;
  - tùy chọn "Cỡ chữ trong ứng dụng": Thường / Lớn / Rất lớn (xem `MainLarge`).
- **Font:** Be Vietnam Pro, 4 độ đậm 400/500/600/700.
- **Icon:** nét đơn (stroke 1.8–2.2), đầu tròn. Có thể thay bằng Material Symbols Rounded có hình tương đương.
- **Màn hình gốc:** khung 390×844 (dp). Riêng `WebEditor` là trang web 1280px, responsive.

## Bản đồ màn hình

| File | Mã đặc tả | Màn hình | Đi tới |
| --- | --- | --- | --- |
| `Onboarding.dc.html` | S01 | Chào mừng (chỉ lần đầu) | Survey |
| `Survey.dc.html` | S02 | 3 câu hỏi, mỗi câu một trang, có thanh tiến trình | SetupLoading (Hoàn tất hoặc Bỏ qua) |
| `SetupLoading.dc.html` | S03 | Đang thiết lập: áp dụng thiết lập mặc định theo câu trả lời | Main |
| `Main.dc.html` | S07 | Trang chủ: tìm kiếm, banner cửa sổ nổi đang chạy, danh sách kịch bản, nút ▶ phát nhanh | CreateSheet, Editor, OverlayLive, Settings, WebPair |
| `MainLarge.dc.html` | S07 (chữ rất lớn) | Trang chủ khi bật cỡ chữ "Rất lớn" | như Main |
| `CreateSheet.dc.html` | S08 | Bottom sheet chọn 1 trong 5 cách tạo kịch bản | AiCreate, WebPair, Editor |
| `AiCreate.dc.html` | S10 | Tạo bằng AI: loại nội dung, ý tưởng, nút "Nói", chip thêm nhanh, độ dài | AiPreview |
| `AiPreview.dc.html` | S11 | Xem trước kết quả AI; chỗ cần điền tô vàng | Editor, Permission/OverlayLive (Phát ngay) |
| `WebPair.dc.html` | S18 | Soạn trên máy tính: hướng dẫn 3 bước, quét QR, trạng thái đang nhận | Editor |
| `WebEditor.dc.html` | W01 | Trang web soạn kịch bản trên máy tính | (web) |
| `Editor.dc.html` | S12 | Soạn kịch bản: tab Văn bản / Thẻ, sửa cho dễ nói, tách thẻ | OverlaySetup, Permission/OverlayLive |
| `Permission.dc.html` | S17 | Xin quyền hiển thị trên ứng dụng khác (chỉ khi phát lần đầu) | OverlayLive, Editor (Để sau) |
| `OverlaySetup.dc.html` | S14 | Tùy chỉnh hiển thị có xem trước trực tiếp (bước không bắt buộc) | OverlayLive |
| `OverlayLive.dc.html` | S15/S16 | Cửa sổ nổi chế độ Thẻ khi đang live | Main (đóng) |
| `Settings.dc.html` | S09 | Cài đặt: Dễ đọc, cửa sổ nổi, quyền, trợ giúp | OverlaySetup, Permission |

Màn S04 (paywall), S05, S06 (quảng cáo) **không có trong MVP**.

## Luồng chính

1. **Lần đầu mở app:** Onboarding → Survey (3 câu) → SetupLoading → Main
2. **Tạo bằng AI rồi phát ngay:** Main → CreateSheet → AiCreate → AiPreview → (Permission nếu chưa cấp quyền) → OverlayLive
3. **Soạn trên máy tính:** Main → CreateSheet → WebPair ⇄ WebEditor (trình duyệt) → Editor → OverlayLive
4. **Phát nhanh kịch bản có sẵn:** Main → nút ▶ → OverlayLive (dùng thiết lập đã nhớ, bỏ qua Editor và OverlaySetup)

## Cách đọc file `.dc.html` (v2)

File vẫn giữ khung `<x-dc>` / `<helmet>` của công cụ thiết kế, nhưng **mở thẳng bằng Chrome là xem được**, kể cả hiệu ứng.
- Token và lớp dùng chung (`.btn-primary`, `.card`, `.seg`, `.switch`, `.rise`…) nằm trong `<style data-tokens>`, chép tự động từ `theme/tokens.css`. **Đừng sửa tay khối này.** Sửa `tokens.css` rồi chạy `python tools/inject-tokens.py`.
- Khối `<style>` thứ hai là phần riêng của màn: bố cục và khoảnh khắc chuyển động của màn đó.
- Trạng thái tương tác (chọn / bật / đổi chế độ) dùng `input` radio/checkbox + CSS `:has()`, không cần `support.js`. Khi dựng app, đó là `State` trong Compose.
- `.rise` với `--i: n` là hiện lần lượt: trễ `60 + n × 45ms`, tương đương `rememberStaggerDelay(n)`.
- Ghi chú cho người dựng (trạng thái chưa vẽ, nội dung các câu khảo sát…) nằm trong comment HTML hoặc khối `<script type="text/x-dc">`.
- `<a href="X.dc.html">` là điều hướng sang màn X. Đơn vị `px` = `dp` (cỡ chữ = `sp`).

## Gợi ý câu lệnh cho Claude Code

```
Đọc docs/design/README.md, docs/design/docs/nang-cap-giao-dien-v2.md và docs/design/theme/*.
Chép theme vào app/src/main/java/.../ui/theme và tạo TeleTheme dùng TeleLightColorScheme, TeleTypography, TeleShapes, TeleMotion.
Sau đó dựng màn hình theo docs/design/screens/Main.dc.html bằng Jetpack Compose + Material 3,
giữ đúng màu, cỡ chữ, khoảng cách, bo góc trong file. Đối chiếu chức năng với docs/design/docs/dac-ta-ung-dung.md (S07).
```

Làm từng màn một theo thứ tự trong bảng. Mỗi màn là một composable có preview `@Preview(widthDp = 390, heightDp = 844)`.

## Còn để ngỏ

- Tên miền mẫu `tele-vn.web.app` và các link `example.com` là giữ chỗ.
- "5 lượt AI mỗi ngày" là con số minh họa, nên đặt qua Remote Config.
- Chưa thiết kế: chế độ Văn bản cuộn trên cửa sổ nổi (dùng cùng khung kính mờ của S15, thay vùng thẻ bằng chữ cuộn), xoay ngang, trạng thái lỗi và trạng thái trống của từng màn.
