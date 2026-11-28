# Nâng cấp giao diện v2 – "Studio Ember"

Ngày: 25/11/2026 · Phạm vi: 15 màn trong `screens/` + theme Compose + hệ chuyển động.
Bản v1 lưu nguyên ở `archive/v1/`.

---

## 1. Phân tích trải nghiệm v1

Người dùng chính là người bán hàng livestream, nhiều người **không rành công nghệ** (từ 18 đến 60+), hay mở app **ngay trước khi lên sóng**, khi đang hồi hộp và vội. Ai cũng cần ba việc: tìm đúng kịch bản, bấm phát, đọc được mà không phải nghĩ.

Nền tảng v1 đã tốt: chữ to, vùng chạm ≥ 44dp, lời văn đời thường. Các vấn đề nằm ở **cảm giác** và **thứ bậc thị giác**:

| # | Vấn đề ở v1 | Ảnh hưởng | Hướng xử lý ở v2 |
|---|---|---|---|
| 1 | Mọi khối đều có viền xám 1px: thẻ, ô tìm kiếm, nhóm cài đặt, nút phụ | Trông như bảng biểu, "thô cứng", nhiều đường kẻ làm rối mắt | Bỏ viền. Tách khối bằng **bóng rất mềm** và **nền chìm** (`--sunken`) |
| 2 | Trang chủ có 3 mảng gây chú ý cùng lúc: dải đen "đang chạy", nút ▶ cam đậm ở thẻ đầu, nút "Tạo mới" cam | Mắt không biết nhìn đâu trước. Nút ▶ thẻ đầu đậm, thẻ khác nhạt khiến người dùng tưởng hai nút khác chức năng | Đúng **một điểm nhấn mỗi màn**. Mọi nút ▶ trên thẻ cùng một kiểu tông nhạt |
| 3 | Dải đen "Cửa sổ nổi đang chạy" | Quá nặng trên nền sáng, trông như thông báo lỗi | Thẻ trắng nổi cao hơn, **vòng tiến độ** quanh **chấm đỏ đập nhẹ**, có nút tạm dừng ngay tại chỗ |
| 4 | Thanh trên cửa sổ nổi có 7 nút nhỏ (kéo, nhãn, −, số, +, chỉnh, đóng) | Khi đang live, tay run, dễ bấm nhầm. Quá nhiều thứ cho người mới | Còn 3 thứ: trạng thái, **viên "140 từ/ph"** (chạm để chỉnh), đóng. Kéo bằng **thanh nắm** hoặc **hai ngón** |
| 5 | Không có quy ước chuyển động | Đổi màn bị "giật", app có cảm giác rẻ | Hệ chuyển động có **hướng**, **nhẹ**, có **một khoảnh khắc nhấn** mỗi luồng (§4) |
| 6 | Nền xám lạnh `#F6F7F9` đi với cam đỏ | Hơi "văn phòng", tương phản nhiệt độ màu | Nền **trắng ngà ấm** `#F7F6F3`, cùng tông với cam |
| 7 | Màn xin quyền dùng hình tĩnh | Người lớn tuổi khó hình dung phải bật cái gì | Minh họa **tự diễn**: ngón tay chạm, công tắc bật lên |
| 8 | Tiêu đề nhóm cài đặt viết HOA | Chữ hoa khó đọc hơn với người lớn tuổi | Viết thường, đậm vừa |
| 9 | Chế độ Thẻ trên cửa sổ nổi chỉ có một thanh tiến độ liền | Không biết còn mấy thẻ | **Thanh chia đoạn**, mỗi thẻ một đoạn, đoạn hiện tại đầy dần |

---

## 2. Nguyên tắc thiết kế v2

1. **Một việc chính, một điểm nhấn.** Mỗi màn chỉ có một thứ dùng dải chuyển sắc Ember kèm bóng cam. Mọi thứ khác dùng tông nhạt hoặc trung tính.
2. **Phẳng nhưng có chiều sâu.** Không viền. Ba bậc độ nổi (`e1` thẻ, `e2` thẻ quan trọng/xem trước, `e3` sheet).
3. **Chữ trước, trang trí sau.** Giữ cỡ chữ tối thiểu 16sp cho nội dung, 13sp cho chú thích. Mọi chữ đạt ≥ 4.5:1. Dùng số đều cột (`tnum`).
4. **Nói rõ bằng chữ khi cần.** Icon luôn đi kèm nhãn hoặc `contentDescription`. Chế độ "Rất lớn" thay icon bằng nút có chữ ("Sửa", "Phát").
5. **Chuyển động để giải thích, không để khoe.** Mỗi chuyển động trả lời một câu: "cái này đến từ đâu", "mình vừa bấm được chưa", "đã xong chưa".
6. **Tôn trọng người nhạy cảm.** Có nút "Giảm chuyển động" trong Cài đặt và tôn trọng thiết lập hệ thống. Không có gì nhấp nháy bật/tắt.

---

## 3. Design tokens

Nguồn duy nhất là `theme/tokens.css`. Chạy `python tools/inject-tokens.py` để chép vào mọi màn. Bản Compose tương ứng:
`theme/Color.kt`, `theme/Shape.kt` (độ nổi, `teleShadow`, `emberShadow`), `theme/Type.kt`, `theme/Motion.kt`.

| Nhóm | Token | Giá trị | Dùng cho |
|---|---|---|---|
| Nền | `--bg` / `Background` | `#F7F6F3` | nền màn |
| | `--surface` | `#FFFFFF` | thẻ, sheet, nhóm |
| | `--sunken` / `Sunken` | `#EFEDE8` | ô tìm kiếm, rãnh phân đoạn, gợi ý |
| | `--hairline` | `#E8E5DF` | kẻ giữa các dòng trong nhóm |
| Chữ | `--ink` | `#16181D` | chữ chính |
| | `--ink-2` | `#5E6472` | chú thích (5.3:1) |
| Nhấn | `--ember` | `#D63A12` | màu thương hiệu |
| | `--ember-grad` | `#E24B1A → #D63A12 → #C8330D`, 135° | **chỉ** nút chính / nút phát |
| | `--ember-soft` | `#FCEDE6` | nút ▶ trên thẻ, chip AI, lựa chọn đang chọn |
| Độ nổi | `--e1` | 2 lớp, 4–5% | thẻ, chip, nhóm |
| | `--e2` | 2 lớp, 5–9% | thẻ "Đang phát", khung xem trước |
| | `--e3` | `0 -6 40` 16% | bottom sheet |
| | `--e-ember` | bóng cam 30% | nút chính |
| Bo góc | sm/md/lg/xl/pill | 12 / 16 / 20 / 28 / 999 | ô icon / ô nhập / thẻ / sheet / nút |
| Cửa sổ nổi | `--glass` | đen 74% + blur 18 | đang chạy (86% khi tạm dừng) |

---

## 4. Hệ chuyển động

### 4.1 Thời lượng và đường cong

| Token | ms | Đường cong | Dùng cho |
|---|---|---|---|
| Micro | 120 | Standard | co khi nhấn, đổi icon |
| Short | 200 | Exit | rời màn, mờ dần, đổi màu |
| Medium | 320 | Enter | vào màn, phân đoạn, công tắc |
| Long | 480 | Enter | sheet, minh họa, khoảnh khắc nhấn |
| Stagger | 45/mục | | danh sách hiện lần lượt, tối đa 8 mục |

`Standard = (0.2, 0, 0, 1)`: dùng chung.
`Enter = (0.05, 0.7, 0.1, 1)`: vào nhanh, dừng êm.
`Exit = (0.3, 0, 0.8, 0.15)`: rời đi gọn.
Lò xo mềm `damping 0.78` cho công tắc, thanh phân đoạn và icon Phát ⇄ Dừng.

### 4.2 Chuyển màn

| Loại | Vào | Ra | Ví dụ |
|---|---|---|---|
| Đi sâu (tiến) | trượt từ phải 8% + hiện dần, 320ms | lùi trái 4% + mờ, 200ms | Main → Editor, Settings |
| Quay lại | trượt từ trái 4% + hiện dần | trượt phải 8% + mờ | nút ← |
| Bước phụ / kết quả | nổi lên 1/12 chiều cao + hiện dần, 480ms | mờ | → Permission, OverlaySetup, AiPreview |
| Sheet | trượt từ đáy, lò xo không nảy; lớp phủ mờ 320ms + blur 3 | ngược lại, 200ms | CreateSheet |
| Đổi tại chỗ | trượt 1/16 + mờ chéo | | Văn bản ⇄ Thẻ, câu khảo sát, chờ ⇄ đã nhận |
| Cửa sổ nổi mở | phóng 0.92 → 1, lò xo mềm | thu 0.96 + mờ 160ms | Phát |

Hàm sẵn trong `Motion.kt`: `teleEnter/teleExit/telePopEnter/telePopExit`, `teleRiseEnter`, `teleSwap`, `OverlayOpen/OverlayClose`, `overlayCardSwap`.

### 4.3 Vi tương tác

- **Nhấn:** nút lớn co về 0.97, nút icon về 0.92, nhả ra bật lại bằng lò xo (`Modifier.pressScale`). Nút chính đồng thời thu bóng cam.
- **Công tắc:** núm trượt bằng lò xo, nền đổi màu 200ms.
- **Phân đoạn:** thanh trắng trượt theo lựa chọn bằng lò xo, chữ đổi đậm.
- **Phát ⇄ Dừng:** hai icon xoay 45° và mờ chéo nhau, không đổi cứng.
- **"Đã lưu":** dấu tích tự vẽ trong 420ms mỗi lần lưu.
- **Chấm đang phát:** vòng sáng lan 0 → 8dp, chu kỳ 1.8s.

### 4.4 Khoảnh khắc nhấn (mỗi luồng một cái)

| Màn | Khoảnh khắc |
|---|---|
| Onboarding | minh họa cửa sổ nổi **tự cuộn chữ**, dòng đang đọc có vạch cam |
| SetupLoading | vòng chạy 2.5s, ba bước tích xanh lần lượt, vòng hóa **dấu tích tự vẽ** |
| CreateSheet | sheet trượt lên, lựa chọn hiện lần lượt sau khi sheet dừng |
| AiPreview | thẻ AI **hiện lần lượt chậm hơn (90ms)** như đang được viết ra. Chỗ cần điền sáng nhẹ 2 lần |
| Permission | ngón tay chạm, **công tắc bật**, lặp lại |
| OverlayLive | cửa sổ phóng ra. Lần đầu có gợi ý **"Dùng hai ngón tay"**, tự ẩn sau 5 giây |
| WebPair | ba chấm nhún khi chờ, dải sáng chạy qua chữ đang nhận |

### 4.5 Giảm chuyển động

Khi bật Cài đặt › Dễ đọc › **Giảm chuyển động**, hoặc khi hệ thống đặt `ANIMATOR_DURATION_SCALE = 0`, mọi chuyển màn chỉ còn mờ dần 150ms, không trượt, không lò xo. Minh họa lặp chạy một lần rồi dừng. `LocalReduceMotion` trong `Motion.kt` là công tắc chung.

---

## 5. Thay đổi từng màn

| Màn | Thay đổi chính |
|---|---|
| **S07 Main** | Lời chào nhỏ + tiêu đề 30. Ô tìm kiếm nền chìm. Thẻ "Đang phát" trắng nổi `e2` có vòng tiến độ + nút dừng. Thẻ kịch bản không viền, có **tag loại** (Thẻ/Văn bản/AI) với icon, meta còn 1 dòng. Mọi nút ▶ cùng tông nhạt. Gợi ý máy tính có nút ẩn. Nút "Tạo kịch bản mới" dạng viên thuốc, chuyển sắc, là điểm nhấn duy nhất. |
| **S07 MainLarge** | Tiêu đề 36. Mỗi thẻ có hai nút **có chữ** "Sửa" / "Phát" cao 60. Nút tạo mới cao 68. |
| **S08 CreateSheet** | Lớp phủ mờ + blur, sheet bo 28. Thẻ "Tạo bằng AI" chuyển sắc có quầng sáng. Danh sách có mũi tên › để người dùng biết bấm được. |
| **S12 Editor** | Trạng thái "Đã lưu" thành viên xanh ở giữa thanh trên. Tên kịch bản 24. Phân đoạn có thanh trượt. Chế độ Thẻ: thẻ đánh số tròn, `[GIÁ]` tô vàng. Thanh dưới: nút tùy chỉnh 56 + nút phát chuyển sắc. |
| **S15 OverlayLive** | Kính mờ bo 24, **thanh nắm** ở giữa. Thanh trên chỉ còn trạng thái / tốc độ / đóng. Chữ thẻ 25/34. **Thanh tiến độ chia đoạn theo thẻ.** Nút phát chuyển sắc có bóng. Gợi ý cử chỉ hai ngón lần đầu. Khi tự mờ: thanh trên/dưới ẩn, chỉ còn chữ (giữ như bản đang chạy). |
| **S14 OverlaySetup** | Khung xem trước có nền "live" mờ, **đổi mượt** theo cỡ chữ / nền / màu. Cỡ chữ hiển thị "Aa" to dần. Tốc độ dạng bộ đếm trong rãnh chìm. Ô màu có vòng chọn. |
| **S09 Settings** | Nhóm không viền, tiêu đề nhóm viết thường. Thêm **Giảm chuyển động**. Mũi tên › nhạt. |
| **S17 Permission** | Minh họa tự diễn (ngón tay chạm → công tắc bật). Các bước nối bằng đường kẻ mảnh. |
| **S01 Onboarding** | Minh họa cửa sổ nổi tự cuộn. Nút "Bắt đầu" thay cho "Tiếp tục" (rõ là bước đầu). |
| **S02 Survey** | Thanh tiến trình chia 3 đoạn, đoạn mới **chạy đầy**. Lựa chọn là thẻ lớn 72, chọn thì nền cam nhạt + viền 2. Chưa chọn thì nút xám "Chọn một câu trả lời". |
| **S03 SetupLoading** | Như §4.4. |
| **S10 AiCreate** | Phân đoạn 2 dòng (tên + mô tả). Ô ý tưởng có viền cam khi đang gõ. Nút "Nói" có sóng nhẹ 3 lần để gợi ý. |
| **S11 AiPreview** | Thẻ AI hiện lần lượt. Hộp "còn chỗ cần điền" màu vàng nhạt. Hai nút: "Chỉnh sửa" (trắng) / "Phát ngay" (chuyển sắc). |
| **S18 WebPair** | Các bước trong một thẻ, địa chỉ web trong ô chìm có nút sao chép. Trạng thái chờ: ba chấm nhún. Đã nhận: thẻ nổi + dải sáng chạy qua chữ đang đến. |
| **W01 WebEditor** | Thanh trên kính mờ dính đầu trang. Cùng token với app. Ô kéo tệp sáng cam khi rê chuột. Phím tắt dạng `kbd`. |

---

## 6. Kiểm tra dễ dùng

- [x] Chữ nội dung ≥ 16sp, chú thích ≥ 13sp. Chữ trắng trên dải chuyển sắc ≥ 4.7:1.
- [x] Vùng chạm ≥ 44dp. Nút chính 56dp, chế độ Rất lớn 60–68dp.
- [x] Không dùng màu là tín hiệu duy nhất: trạng thái luôn có chữ ("Đang phát · 42%", "Đã lưu", "Cần bật").
- [x] Có "Giảm chuyển động". Không có gì nhấp nháy quá 3 lần/giây.
- [x] Mọi icon không có chữ đều có `aria-label` / `contentDescription`.
- [ ] Khi dựng: kiểm thử với TalkBack và cỡ chữ hệ thống 200%.

---

## 7. Thứ tự dựng vào app

1. Thay `ui/theme/` bằng 4 file trong `theme/`. Giữ tên cũ (đã đánh dấu `@Deprecated`) để app vẫn biên dịch.
2. Thêm chuyển màn vào `TeleNavHost` (`teleEnter`…) và `LocalReduceMotion` từ cài đặt.
3. Làm các thành phần dùng chung: nút chính chuyển sắc, thẻ không viền, phân đoạn có thanh trượt, công tắc, `pressScale`.
4. Làm từng màn theo luồng chính: Main → CreateSheet → Editor → OverlayLive → OverlaySetup → Settings → Permission → Onboarding/Survey/SetupLoading → AI → WebPair.
5. Cửa sổ nổi: gọn thanh trên, thêm thanh nắm, thanh tiến độ chia đoạn, gợi ý hai ngón (lưu cờ "đã xem" trong DataStore).
