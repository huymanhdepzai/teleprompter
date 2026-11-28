# Đặc tả ứng dụng Floating Teleprompter

Nov 24, 2026 · @Manh Nguyen

## Tổng quan

Ứng dụng là một teleprompter nổi trên Android: kịch bản cuộn trong một cửa sổ đè lên TikTok, Shopee Live, Facebook Live hoặc app Camera, để người nói nhìn gần ống kính mà không phải quay bằng camera riêng. Bản đặc tả này dựng lại app tham chiếu *Floating Teleprompter for Live & Video* (com.livestream.teleprompter.floating.tool, phiên bản 7.0) từ video quay màn hình ngày 24/11/2026, kèm đề xuất cải tiến.

**Người dùng mục tiêu:** người bán hàng livestream (TikTok Shop, Shopee Live, Facebook Live), creator video ngắn, giáo viên dạy online, người thuyết trình. Ưu tiên thị trường Việt Nam, giao diện tiếng Việt trước, tiếng Anh sau.

**Vấn đề cần giải quyết** (lấy từ khảo sát trong onboarding của app gốc): quên lời giữa chừng, phải nhìn lệch khỏi camera, cửa sổ nổi che giao diện app livestream, thiết lập mất thời gian.

**Phạm vi MVP**

- Tạo kịch bản bằng 5 cách: AI, viết tay, dán từ clipboard, nhập tệp, và soạn trên trình duyệt (máy tính hoặc điện thoại) rồi tự đồng bộ về app. Cách thứ năm là điểm khác biệt so với app gốc.
- Hai định dạng: văn bản cuộn và thẻ ý chính.
- Cửa sổ nổi chạy trên mọi app, có đếm ngược, tự mờ, tự lặp.
- Lưu kịch bản cục bộ, không cần tài khoản.
- Chưa kiếm tiền: không paywall, không quảng cáo. Kiến trúc chừa sẵn chỗ để thêm sau.

**Ngoài phạm vi MVP:** paywall và gói Pro, quảng cáo AdMob, cuộn theo giọng nói, đồng bộ đám mây, quay video trong app, remote Bluetooth, iOS. Những mục này nằm ở giai đoạn sau trong lộ trình.

**Quy ước trong tài liệu:** "đã thấy" là hành vi quan sát được trong video; "suy luận" là phán đoán từ giao diện, cần kiểm chứng bằng cách dùng thử hoặc dịch ngược APK; "đề xuất" là phần nên làm khác hoặc tốt hơn app gốc.

## Luồng màn hình

App có một luồng chính: tạo kịch bản → soạn → thiết lập → cửa sổ nổi. Onboarding chỉ chạy lần đầu.

&#91;embedded content: luồng màn hình · 5 cách tạo kịch bản\]

Năm cách tạo kịch bản đều đổ về S12; riêng AI đi qua bước xem trước S11, còn soạn trên trình duyệt đi qua màn chờ đồng bộ S18. Trên trang chủ, nút ▶ cạnh mỗi kịch bản bỏ qua S12 và S14, bật thẳng cửa sổ nổi với thiết lập đã nhớ. MVP chưa có paywall nên S03 dẫn thẳng tới trang chủ. App gốc chèn ở đoạn này S04 paywall, S05 hộp thoại rời paywall và S06 quảng cáo toàn màn hình.

## Đặc tả từng màn hình

Có 17 màn hình và trạng thái chính, chia thành 7 nhóm. Mỗi màn ghi thành phần, hành vi và quy tắc. Mốc thời gian (ví dụ 0:24) trỏ tới video tham chiếu.

### S01 — Chào mừng (0:00, đã thấy)

- Logo, tiêu đề "Chào mừng đến với Floating Teleprompter for Live & Video", một câu mô tả.
- 3 lợi ích đánh số 01–03: hiển thị trên mọi app; chế độ văn bản và thẻ; di chuyển, đổi kích thước bất cứ lúc nào.
- Nút "Tiếp tục" và dòng đồng ý ngầm với Chính sách bảo mật, Điều khoản (link mở trình duyệt).
- Chỉ hiện lần đầu. Cờ `onboardingDone` lưu trong DataStore.

### S02 — Khảo sát 3 bước (0:04–0:16, đã thấy)

| Bước | Câu hỏi | Lựa chọn |
| --- | --- | --- |
| 1/3 | Bạn dùng app để làm gì? | Livestream; Video ngắn (Reels, TikTok, Shorts); Thuyết trình & bài nói; Họp và hội thảo trực tuyến |
| 2/3 | Bạn tạo nội dung thường xuyên thế nào? | Hầu như mỗi ngày; Vài lần mỗi tuần; Thỉnh thoảng |
| 3/3 | Điểm khó chịu lớn nhất? | Quên lời giữa chừng; Phải nhìn lệch khỏi camera; Cửa sổ nổi che giao diện; Thiết lập mất quá nhiều thời gian |

- Chọn một đáp án (radio). "Tiếp tục" bị khóa cho đến khi đã chọn. Thanh tiến trình ở trên.
- **Đề xuất:** dùng câu trả lời để đặt giá trị mặc định thật. Ví dụ chọn Livestream thì định dạng mặc định là Thẻ và bật tự lặp; chọn "cửa sổ che giao diện" thì độ đục mặc định thấp hơn. Gửi câu trả lời lên Analytics để hiểu người dùng.

### S03 — Đang thiết lập (0:18–0:22, đã thấy)

- Vòng tiến trình 0→100% trong khoảng 4 giây, 3 dòng được tick lần lượt. Dòng 2 và 3 lấy từ câu trả lời bước 3 và bước 1.
- Suy luận: hoạt ảnh giả lập, không có xử lý thật. Chỉ nên giữ nếu thật sự áp dụng thiết lập mặc định như đề xuất ở S02. Trong MVP, S03 dẫn thẳng tới S07 (bỏ S04–S06).

### S04 — Paywall Pro (0:24, đã thấy · giai đoạn sau)

- Tiêu đề "Nói tự tin trước camera", 4 quyền lợi: hiển thị trên mọi ứng dụng; không giới hạn kịch bản & thẻ; không giới hạn tạo và viết lại bằng AI; không quảng cáo.
- Công tắc "Bật dùng thử miễn phí" (mặc định tắt). Bật thì chuyển sang offer có trial của gói tuần.
- Gói: 1 tuần 69.000 ₫ ("Lựa chọn tốt nhất", "Tiết kiệm 50%"); Trọn đời 1.088.000 ₫ ("Dùng mãi mãi", hỗ trợ 1:1).
- CTA "Trải nghiệm tuần đầu". Chân trang: Hủy bất cứ lúc nào / Nhắc trước 24h / An toàn Google Play.
- Giá phải lấy từ Play Billing (`ProductDetails.formattedPrice`), không viết cứng.

### S05 — Hộp thoại rời paywall (0:36, đã thấy · không làm)

- "Rời màn ưu đãi Pro? … Tiếp theo sẽ có quảng cáo ngắn". Nút chính "Ở lại", lựa chọn phụ "Tiếp tục xem quảng cáo".
- Sau đó hiện quảng cáo toàn màn hình (S06, dạng cài app của AdMob).
- **Đề xuất:** bỏ S05 và S06 khỏi onboarding. Không hiện quảng cáo trước khi người dùng thấy app.

### S07 — Trang chủ "Kịch bản" (0:50, 3:04, đã thấy)

- Thanh trên: tiêu đề, nút vương miện (mở S04; ẩn trong MVP), nút cài đặt (mở S09).
- **Trạng thái trống:** thẻ "Tạo kịch bản đầu tiên" và nút "Kịch bản mới".
- **Có dữ liệu:** ô tìm kiếm "Tìm kịch bản…"; mục "Tiếp tục chỉnh sửa"; mỗi thẻ ghi tiêu đề, loại (VĂN BẢN/THẺ), số từ, thời gian sửa và nút ▶ chạy nhanh. FAB "+ Kịch bản mới".
- Khi overlay đang chạy: banner "Cửa sổ nổi · Chạm để tiếp tục" ở đầu danh sách.
- App gốc có banner AdMob cố định ở đáy; MVP không có quảng cáo.
- **Đề xuất:** vuốt để xóa có Hoàn tác, nhân bản, đổi tên, ghim; sắp xếp theo ngày sửa.

### S08 — Bottom sheet "Tạo kịch bản mới" (0:54, đã thấy)

| Lựa chọn | Hành vi |
| --- | --- |
| Tạo bằng AI | Mở S10 |
| Soạn trên máy tính / trình duyệt | Mở S18 (đề xuất, không có trong app gốc) |
| Viết từ đầu | Tạo kịch bản rỗng, mở S12 (suy luận) |
| Dán từ khay nhớ tạm | Đọc `ClipboardManager`, tạo kịch bản, mở S12. Clipboard trống thì báo lỗi bằng Snackbar (suy luận) |
| Nhập từ tệp | Mở trình chọn tệp (`OpenDocument`) cho .txt .md .csv .docx .pdf, trích chữ, lấy tên tệp làm tiêu đề, mở S12 (suy luận) |

### S09 — Cài đặt (1:00–1:08, đã thấy)

| Nhóm | Mục | Mặc định |
| --- | --- | --- |
| Pro | Thẻ "Xem Pro & dùng thử miễn phí" | — |
| Giao diện | Nền đen tuyệt đối (AMOLED) | Tắt |
| Thiết lập mặc định | Cỡ chữ | 26 pt |
| Thiết lập mặc định | Độ đục nền | 65% |
| Thiết lập mặc định | Tốc độ cuộn (nút −/+) | 140 từ/phút |
| Thiết lập mặc định | Nhớ thiết lập cửa sổ nổi gần nhất | Bật |
| Điều khiển cửa sổ nổi | Tự mờ khi không dùng | Bật |
| Điều khiển cửa sổ nổi | Phản hồi rung | Bật |
| Điều khiển cửa sổ nổi | Tự xoay theo thiết bị | Tắt (đề xuất: Bật) |
| Quyền | Hiển thị trên ứng dụng khác | Hiện "Đã cấp" hoặc nút cấp |
| Quyền | Tối ưu pin | Hiện "Sẵn sàng" khi đã được loại trừ |
| Thông tin | Trợ giúp & FAQ, Phiên bản, Chính sách bảo mật, Góp ý và hỗ trợ, Chia sẻ ứng dụng | — |

**Đề xuất thêm:** Ngôn ngữ, Đánh giá app. Khi có Pro thì thêm Khôi phục giao dịch mua, Quản lý gói. Thẻ Pro ẩn trong MVP.

### S10 — Tạo bằng AI (1:14–1:54, đã thấy)

- Mô tả: "Mô tả ý tưởng của bạn. AI sẽ tạo kịch bản sẵn sàng để phát trực tiếp".
- Segmented button định dạng: Văn bản cuộn / Thẻ phát trực tiếp.
- Ô nhập nhiều dòng, tối đa 2000 ký tự, bộ đếm "n/2000". Gợi ý: "nội dung, giá, ưu đãi, độ dài, phong cách…".
- Nút trong ô: "+" (suy luận: chèn mẫu gợi ý), mic (nhập bằng giọng nói), dán, xóa.
- Nút "Tạo kịch bản với AI" bị khóa khi ô trống.
- Khi gửi: hộp thoại "Đang viết kịch bản…" có nút Hủy (hủy coroutine). Thời gian phản hồi quan sát được khoảng 2 giây.
- Lỗi mạng hoặc hết lượt miễn phí: chưa thấy trong video. Đề xuất: Snackbar có nút Thử lại; hết lượt thì báo số lượt còn lại và giờ làm mới.

### S11 — Xem trước kịch bản AI (1:56, đã thấy)

- Hiển thị kết quả chỉ để đọc, chưa lưu.
- 3 nút: "Tạo lại" (gọi lại API cùng input, tính một lượt AI), "Sửa ý tưởng" (quay về S10, giữ input), "Dùng kịch bản này" (lưu vào DB, mở S12).
- Tiêu đề tự sinh từ input (ví dụ "Video giới thiệu kem đánh răng").

### S12 — Soạn kịch bản (2:02–2:10, 3:06, đã thấy)

- Thanh trên: ←, "Soạn kịch bản", nút "✦ AI" (mở S13), "Tiếp tục" (mở S14). Trạng thái "Đã lưu" hiện dưới tiêu đề thanh trên.
- Tiêu đề sửa được (biểu tượng bút chì).
- Tab **Văn bản**: ô soạn thảo cỡ chữ lớn, undo/redo. Tự lưu sau khoảng 500 ms ngừng gõ (suy luận từ nhãn "Đã lưu").
- Tab **Thẻ**: danh sách thẻ "Thẻ n", mỗi thẻ có ô "Nhập ý chính…", bộ đếm từ, nút lên/xuống, nhân bản, xóa. Nút "+ Thêm ý".
- Hai tab lưu nội dung riêng; tab đang chọn quyết định overlay chạy dạng nào.
- **Đề xuất:** nút "Tách thành thẻ" (chia theo đoạn hoặc câu, hoặc nhờ AI tóm ý); kéo thả để sắp xếp thẻ; hiển thị thời lượng ước tính = số từ ÷ tốc độ.

### S13 — Tối ưu để dễ nói (3:08, đã thấy)

- Bottom sheet, cam kết: "AI giữ nguyên dữ kiện và không thêm giá hay con số bạn chưa viết".
- Chọn định dạng đầu ra (Văn bản cuộn / Thẻ). Ô yêu cầu tùy chọn (để trống thì AI chỉ sửa cho dễ nói).
- Nút "Tối ưu kịch bản". Kết quả nên qua màn xem trước giống S11 và ghi đè có Hoàn tác.

### S14 — Thiết lập cửa sổ nổi (2:12–2:40, đã thấy)

| Nhóm | Tham số | Phạm vi / giá trị |
| --- | --- | --- |
| Xem trước | Khung cuộn thật, cập nhật tức thì theo mọi tham số | — |
| Kiểu hiển thị | Tiêu chuẩn / Ngang | 2 lựa chọn |
| Cuộn | Tốc độ (slider + nút −/+) | Khoảng 60–600 từ/phút (video thấy 140–325) |
| Cuộn | Tự phát khi mở cửa sổ nổi | Bật/Tắt |
| Cuộn | Đếm ngược trước khi chạy | Ngay / 3s / 5s / 10s |
| Nâng cao | Cỡ chữ | 14–100 pt |
| Nâng cao | Độ đục nền | 30–100% |
| Nâng cao | Căn chỉnh | Trái / Giữa / Phải |
| Nâng cao | Kiểu chữ (độ đậm) | 3 mức |
| Nâng cao | Màu chữ | Khoảng 5 màu: trắng, kem, xanh bạc hà, xanh nhạt… |
| Nâng cao | Tự xoay theo thiết bị | Bật/Tắt |
| Nâng cao | Nhớ thiết lập này | Bật/Tắt; có nút "Đặt lại" |

- Dòng tóm tắt: "Văn bản / Tiêu chuẩn / 220 / 26pt / 65%".
- Nút "Bật cửa sổ nổi": kiểm tra quyền overlay → nếu chưa có thì mở màn giải thích rồi chuyển sang `ACTION_MANAGE_OVERLAY_PERMISSION` → khởi động `OverlayService`.
- Chế độ Thẻ có bộ thiết lập riêng (chưa thấy trong video).

### S15 — Cửa sổ nổi khi chạy (2:42–4:14, đã thấy)

- Đếm ngược 3-2-1 cỡ lớn giữa khung (nếu bật).
- Vùng chữ cuộn, hai vạch xanh ở mép trái và phải đánh dấu dòng đang đọc (khoảng 1/3 chiều cao). Thanh tiến trình mảnh phía dưới.
- Thanh điều khiển: ✕ đóng; ⏮ lùi (văn bản: về câu trước; thẻ: thẻ trước); ⏯ dừng/phát; ⏭ tiến; ✥ kéo để di chuyển; ⚙ chỉnh nhanh (tốc độ, cỡ chữ, độ đục).
- Tự mờ: sau khoảng 3 giây không chạm, nền và thanh điều khiển giảm alpha, chỉ còn chữ. Chạm để hiện lại.
- Phản hồi rung khi bấm nút (nếu bật).
- Chạy được trên màn hình chính, app Camera khi đang quay, app livestream. Toast "Cửa sổ nổi đã tiếp tục" khi phát lại.
- **Đề xuất:** kéo góc để đổi kích thước; vuốt dọc trên vùng chữ để cuộn tay; chạm đúp để dừng/phát; thu nhỏ thành bong bóng; chế độ gương (mirror).

### S16 — Hết kịch bản (2:58, 3:36, đã thấy)

- Panel "Đã hết kịch bản — Tự chạy lại sau 8 giây" đếm lùi từng giây. Nút "Bắt đầu lại" và "Kết thúc".
- Hết đếm thì quay về đầu và chạy tiếp, có đếm ngược nếu bật. "Kết thúc" thì dừng và giữ cửa sổ.
- **Đề xuất:** cho chọn thời gian chờ (Tắt / 5 / 8 / 15 giây) và số vòng lặp.

### S17 — Xin quyền (chưa thấy, bắt buộc phải có)

- **Quyền overlay:** màn giải thích có hình minh họa, nút "Cấp quyền" mở cài đặt hệ thống; khi quay lại app thì kiểm tra `Settings.canDrawOverlays()` trong `onResume`.
- **Thông báo (Android 13+):** cần cho thông báo thường trực của foreground service; từ chối vẫn chạy được, nhưng người dùng không thấy thông báo điều khiển.
- **Tối ưu pin:** xin `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` kèm hướng dẫn riêng cho Xiaomi, Oppo, Vivo, Samsung (bật Tự khởi động, khóa app trong đa nhiệm).
- **Micro:** chỉ xin khi bấm nút mic ở S10.

### S18 — Soạn trên trình duyệt (đề xuất, điểm khác biệt)

Người dùng gõ hoặc dán kịch bản trên máy tính. Nội dung tự hiện trong app sau khoảng 1 giây, không phải gửi file hay copy qua Zalo. Đây là cách thứ năm trong S08, đặt ngay dưới "Tạo bằng AI".

&#91;embedded content: ghép điện thoại với máy tính · 9 bước\]

Máy tính và điện thoại không nói chuyện trực tiếp với nhau. Cả hai cùng đọc và ghi một phiên tạm trên server, phiên bị xóa ngay khi app nhận xong.

**Hai cách ghép**

| Cách | Phù hợp | Luồng |
| --- | --- | --- |
| Quét QR (mặc định) | Soạn trên máy tính | Máy tính mở trang web cố định, trang hiện QR; trong app bấm "Quét mã QR" |
| Gửi link | Soạn trên điện thoại khác, máy tính bảng, hoặc nhờ người khác viết hộ | App tạo link một lần dùng → Sao chép / Chia sẻ (Zalo "Cloud của tôi", email, Messenger) / Mở trên máy này |

**Thành phần màn hình**

- Hướng dẫn 3 bước: (1) trên máy tính, mở trang `<tên miền của bạn>`; (2) quét mã QR trên màn hình; (3) gõ hoặc dán, kịch bản tự hiện ở đây.
- Nút chính "Quét mã QR". Dùng Google code scanner của ML Kit: không cần xin quyền camera.
- Nút phụ "Gửi link cho chính mình" → bottom sheet có link, Sao chép, Chia sẻ, Mở trên máy này.
- Trạng thái theo thời gian thực: Chờ kết nối → Đã kết nối (hiện tên trình duyệt và hệ điều hành, ví dụ "Chrome trên Windows") → Đang nhận (tiêu đề, số từ, 3 dòng đầu cập nhật khi gõ) → máy tính bấm "Xong" hoặc người dùng bấm "Dùng kịch bản này" → lưu vào Room, mở S12.
- "Hủy" đóng và xóa phiên. Phiên hết hạn sau 30 phút không hoạt động; khi đó hiện nút "Tạo phiên mới".
- Mất mạng: giữ nội dung đã nhận, báo "Đang kết nối lại". Người dùng vẫn dùng được phần đã nhận.

**Giai đoạn 2**

- **Ghép một lần:** nhớ trình duyệt đã ghép. Lần sau mở trang là soạn được ngay, kịch bản mới tự vào danh sách trong app.
- **Sửa khi đang live:** sửa trên máy tính thì cửa sổ nổi cập nhật ngay, giữ vị trí đang đọc. Ví dụ trợ lý đổi giá flash sale giữa buổi live mà người nói không phải chạm vào điện thoại. Đây là tính năng app gốc và các app teleprompter trên di động khó bắt chước nhanh.

### W01 — Trang web soạn kịch bản (đề xuất)

- Trang tĩnh trên Firebase Hosting, giao diện cho cả máy tính và điện thoại, tiếng Việt, không cần đăng nhập.
- **Trang chờ:** mã QR lớn, tự tạo phiên mới khi phiên cũ hết hạn. App quét xong thì trang tự chuyển sang trình soạn, không cần tải lại. Khi quét QR không được, dùng cách Gửi link. Mã 6 số để giai đoạn sau.
- **Trình soạn:**
  - Ô tiêu đề; hai tab Văn bản / Thẻ giống S12.
  - Ô soạn lớn; dán từ Word, Google Docs và ChatGPT giữ xuống dòng, bỏ định dạng.
  - Tab Thẻ: mỗi dòng một thẻ, hoặc nút thêm thẻ.
  - Đếm từ và thời lượng ước tính theo tốc độ mặc định của app (ví dụ "230 từ · khoảng 1 phút 40 giây").
  - Kéo thả tệp .txt, .md, .docx để đọc ngay trên trình duyệt.
  - Tự gửi sau 1 giây ngừng gõ; chỉ báo "Đã sang điện thoại ✓".
  - Nút "Xong" (hoặc Ctrl+Enter) đánh dấu hoàn tất và khóa phiên.
- Giới hạn 50.000 ký tự mỗi kịch bản. Mất kết nối thì giữ bản nháp trong `localStorage` và gửi lại khi có mạng.
- MVP chưa có nút AI trên web.

## Mô hình dữ liệu

Kịch bản và thẻ lưu trong Room (SQLite) trên máy. Thiết lập lưu trong Preferences DataStore. Không cần backend riêng ngoài proxy AI.

**Bảng `scripts`**

| Cột | Kiểu | Ghi chú |
| --- | --- | --- |
| id | TEXT (UUID) | Khóa chính |
| title | TEXT | Mặc định "Kịch bản không tên" hoặc tên tệp |
| body | TEXT | Nội dung dạng văn bản cuộn |
| mode | TEXT | `TEXT` hoặc `CARDS`, dạng dùng khi chạy overlay |
| source | TEXT | `AI`, `MANUAL`, `CLIPBOARD`, `FILE` |
| wordCount | INTEGER | Tính lại mỗi lần lưu |
| lastPosition | INTEGER | Vị trí ký tự hoặc chỉ số thẻ khi dừng, để chạy tiếp |
| overlayConfigJson | TEXT, nullable | Thiết lập riêng khi bật "Nhớ thiết lập này" |
| pinned | INTEGER | 0/1 (đề xuất) |
| createdAt, updatedAt | INTEGER | Epoch ms, sắp xếp theo `updatedAt` |

**Bảng `cards`**

| Cột | Kiểu | Ghi chú |
| --- | --- | --- |
| id | TEXT (UUID) | Khóa chính |
| scriptId | TEXT | Khóa ngoại, xóa theo kịch bản (`CASCADE`) |
| position | INTEGER | Thứ tự; đánh lại khi lên/xuống |
| text | TEXT | Ý chính |

Tìm kiếm dùng bảng FTS4 trên `title` và `body`, hoặc `LIKE` khi số kịch bản ít. Tiếng Việt nên chuẩn hóa bỏ dấu trước khi so khớp để "kem danh rang" tìm ra "kem đánh răng".

**`OverlayConfig`** (data class, lưu JSON bằng kotlinx.serialization)

| Trường | Kiểu | Mặc định |
| --- | --- | --- |
| layout | `STANDARD` / `LANDSCAPE` | STANDARD |
| wpm | Int | 140 |
| autoPlay | Boolean | true |
| countdownSec | 0 / 3 / 5 / 10 | 3 |
| fontSizeSp | Int (14–100) | 26 |
| bgAlpha | Float (0,30–1,0) | 0,65 |
| align | `START` / `CENTER` / `END` | CENTER |
| fontWeight | `NORMAL` / `MEDIUM` / `BOLD` | MEDIUM |
| textColor | Long (ARGB) | Trắng |
| autoRotate | Boolean | true (app gốc: false) |
| x, y, width, height | Int (px) | Vị trí và kích thước cửa sổ lần cuối |

**DataStore (thiết lập chung)**

- `onboardingDone`, `surveyAnswers` (3 giá trị)
- `amoledBlack`, `rememberLastOverlay`, `autoDim`, `haptics`
- `defaultOverlayConfig` (JSON), `lastOverlayConfig` (JSON)
- `aiCreditsUsedToday`, `aiCreditsResetAt` — chỉ để hiển thị; giới hạn thật kiểm tra ở server
- `isPro` (cache), nguồn sự thật là Play Billing (giai đoạn sau; MVP luôn false)

**Quy tắc tính**

- Số từ = số cụm phân cách bởi khoảng trắng. Tiếng Việt mỗi âm tiết là một "từ", nên 140 từ/phút tương đương nhịp nói chậm.
- Thời lượng ước tính (giây) = số từ ÷ wpm × 60.
- Tốc độ cuộn (px/giây) = chiều cao nội dung đã dàn trang (px) ÷ thời lượng (giây). Tính lại khi đổi cỡ chữ, chiều rộng cửa sổ hoặc wpm.

**Firestore `webSessions/{sessionId}`** — chỉ dùng cho S18/W01, là dữ liệu tạm

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| sessionId | string | ID tài liệu, ngẫu nhiên 128 bit, không đoán được; trong MVP đây cũng là chìa khóa ghép |
| pairCode | string | Giai đoạn sau (cần Cloud Functions để chống dò mã); MVP không dùng |
| pairToken | string | Giai đoạn sau: token dùng một lần, server chỉ lưu bản băm; MVP không dùng |
| appUid, webUid | string | UID ẩn danh (Firebase Auth) của hai đầu; chỉ hai UID này được đọc/ghi |
| status | string | waiting → paired → done → consumed |
| title, body | string | Tổng tối đa 50.000 ký tự |
| cards | array of string | Dùng khi người dùng soạn ở tab Thẻ |
| mode | string | TEXT hoặc CARDS |
| clientInfo | string | Ví dụ "Chrome trên Windows", hiển thị ở S18 |
| updatedAt, expiresAt | timestamp | expiresAt = lần sửa cuối + 30 phút; Rules chặn ghi sau mốc này; TTL tự xóa cần Blaze nên để giai đoạn sau |

App xóa tài liệu ngay sau khi chép vào Room. Cột `source` của bảng `scripts` thêm giá trị `WEB`.

## Công nghệ và kiến trúc

Đề xuất làm **Android native bằng Kotlin + Jetpack Compose**, vì cửa sổ nổi chạy trong một Service của hệ thống, phần Flutter làm khó và nặng hơn. App gốc chỉ 13 MB, Android 8.0 trở lên, bản arm64. Con số này khớp với một app native nhỏ.

### Suy luận từ app gốc

| Quan sát | Công nghệ suy ra |
| --- | --- |
| Chữ nổi trên Camera, TikTok, màn hình chính | Quyền `SYSTEM_ALERT_WINDOW`, cửa sổ `TYPE_APPLICATION_OVERLAY` thêm qua `WindowManager` |
| Overlay vẫn chạy khi rời app; mục "Tối ưu pin" trong Cài đặt | Foreground Service có thông báo thường trực; xin bỏ qua tối ưu pin |
| Giao diện Material 3: segmented button, bottom sheet, switch | Jetpack Compose Material 3 (hoặc View Material Components) |
| Tốc độ tính theo từ/phút; thanh tiến trình | Đếm từ, quy đổi ra px/giây dựa trên chiều cao chữ đã dàn trang |
| AI trả về sau khoảng 2 giây, có nút Hủy | Gọi API LLM trên đám mây qua mạng, không chạy trên máy |
| Nhập .docx, .pdf | Thư viện đọc tài liệu (giải nén XML cho .docx, PDFBox cho .pdf) |
| Banner, quảng cáo toàn màn hình có ⓘ; quyền advertising ID | Google AdMob |
| Gói tuần và trọn đời; "An toàn Google Play" | Google Play Billing: subscription + sản phẩm mua một lần |
| Trang web `*.web.app`; chính sách trên GitHub Pages | Firebase Hosting, khả năng cao dùng thêm Firebase Analytics/Crashlytics |
| Phiên bản 7.0 (tháng 11/2026), trước đó 5.5 (tháng 8/2026) | Phát hành nhanh, nhiều bản cập nhật |

### Stack đề xuất

| Lớp | Thư viện |
| --- | --- |
| Ngôn ngữ, UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Kiến trúc | MVVM + Repository, Hilt, Coroutines + Flow |
| Lưu trữ | Room (kịch bản, thẻ), Preferences DataStore (thiết lập), kotlinx.serialization |
| Overlay | `LifecycleService` foreground + `WindowManager` + `ComposeView` |
| Nhập tệp | Storage Access Framework (`ActivityResultContracts.OpenDocument`); .docx: `ZipInputStream` + `XmlPullParser` đọc `word/document.xml`; .pdf: PdfBox-Android; .csv: mỗi dòng một thẻ |
| Giọng nói | `SpeechRecognizer` / `RecognizerIntent` với `vi-VN` |
| AI | Firebase AI Logic (Gemini) có App Check, hoặc proxy riêng trên Cloud Functions / Cloudflare Workers |
| Kiếm tiền | Play Billing Library (hoặc RevenueCat), AdMob + UMP (form đồng ý) — giai đoạn sau |
| Đo lường | Firebase Analytics, Crashlytics, Remote Config (đổi paywall, giới hạn AI) |
| Phát hành | R8 + obfuscation, Android App Bundle, Play App Signing |

### Gói Firebase: MVP chạy trên Spark

Bản MVP dùng gói Spark miễn phí: không cần thẻ thanh toán, không mua tên miền. Vượt mức miễn phí thì dịch vụ báo lỗi đến hết ngày, chứ không phát sinh tiền.

| Dịch vụ | MVP (Spark) | Giai đoạn sau (Blaze) |
| --- | --- | --- |
| Hosting | Địa chỉ miễn phí `<tên-dự-án>.web.app`, chọn ID dự án ngắn | Tên miền riêng (mua) |
| Firestore | Mức miễn phí hằng ngày | Trả phần vượt |
| Auth ẩn danh, Analytics, Crashlytics, Remote Config | Miễn phí | Miễn phí |
| App Check | Play Integrity cho app, reCAPTCHA v3 cho web | Có thể đổi sang reCAPTCHA Enterprise |
| Ghép phiên | Security Rules; `sessionId` ngẫu nhiên làm chìa khóa | Cloud Functions: token dùng một lần, mã 6 số có giới hạn số lần thử |
| Dọn phiên | App và trang web tự xóa | TTL policy tự xóa |
| AI | Bậc miễn phí của Gemini Developer API qua Firebase AI Logic; giới hạn tốc độ; bộ đếm lượt trên máy | Bậc trả phí; quota mỗi máy kiểm tra ở server |

Chuyển sang Blaze khi phát hành công khai hoặc khi chạm giới hạn bậc miễn phí. Blaze vẫn giữ các mức miễn phí; đặt cảnh báo ngân sách ngay khi chuyển.

### Cách làm cửa sổ nổi

1. `OverlayService` kế thừa `LifecycleService` và gọi `startForeground()` ngay trong `onCreate`. Trên Android 14+, khai báo `foregroundServiceType="specialUse"` kèm lý do trong manifest, và giải trình trong Play Console.
2. Tạo `ComposeView`, gắn `setViewTreeLifecycleOwner`, `setViewTreeSavedStateRegistryOwner`, `setViewTreeViewModelStoreOwner`. Nếu thiếu, Compose sẽ crash khi chạy trong Service.
3. `WindowManager.LayoutParams`: `TYPE_APPLICATION_OVERLAY`; cờ `FLAG_NOT_FOCUSABLE` (để không chiếm bàn phím của app bên dưới), `FLAG_NOT_TOUCH_MODAL`, `FLAG_LAYOUT_NO_LIMITS`; `PixelFormat.TRANSLUCENT`.
4. Kéo di chuyển: nút ✥ nhận `pointerInput` → cập nhật `params.x/y` → `windowManager.updateViewLayout()`. Giới hạn trong màn hình. Lưu vị trí khi thả tay.
5. Cuộn mượt: vòng lặp `withFrameNanos` cộng `offset += pxPerSec × dt`, vẽ chữ đã đo sẵn bằng `TextMeasurer`, dùng `graphicsLayer { translationY }` để không phải dàn trang lại mỗi khung hình.
6. Tự mờ: hẹn giờ 3 giây sau lần chạm cuối thì hạ alpha của nền và thanh điều khiển. Nếu muốn chạm xuyên qua vùng chữ để bấm nút của app livestream: bật `FLAG_NOT_TOUCHABLE`. Từ Android 12, chạm xuyên qua chỉ được cho phép khi độ đục của cửa sổ không vượt quá 0,8.
7. Xoay màn hình: nghe `onConfigurationChanged` trong Service, tính lại kích thước và vị trí. Đây là lỗi xoay ngang mà app gốc bị người dùng phàn nàn.
8. Giao tiếp Activity ↔ Service: một `OverlayController` singleton (Hilt) giữ `StateFlow<OverlayState>`. Trang chủ đọc state đó để hiện banner "Chạm để tiếp tục". Thông báo thường trực có nút Dừng/Phát/Đóng.
9. Điện thoại Xiaomi, Oppo, Vivo có công tắc "Hiển thị cửa sổ bật lên" riêng và hay tắt dịch vụ nền. Cần màn hướng dẫn theo hãng máy và kiểm thử trên máy thật.

### Soạn trên trình duyệt (S18, W01)

MVP chạy trên gói Spark: Hosting cho trang web, Firestore để đồng bộ thời gian thực, Auth ẩn danh để mỗi đầu có UID riêng. Không có Cloud Functions: mọi kiểm tra quyền nằm trong Security Rules.

1. **Tạo phiên:** đầu mở trước tự tạo tài liệu `webSessions/{sessionId}`.
   - ID ngẫu nhiên 128 bit: `crypto.getRandomValues` trên web, `SecureRandom` trên app.
   - Ghi UID của mình vào `webUid` (ghép bằng QR) hoặc `appUid` (gửi link); `status = waiting`; `expiresAt` = thời điểm tạo + 30 phút.
2. **Nội dung QR/link:** `https://<tên-dự-án>.web.app/p/<sessionId>`.
   - Ai có ID thì ghép được, nên ID chính là chìa khóa: không ghi vào log, không gửi lên Analytics.
   - Android App Links khai báo ngay trên tên miền web.app (đặt `/.well-known/assetlinks.json` trên Hosting).
3. **Ghép:** đầu còn lại ghi UID của mình vào ô UID đang trống và đổi `status = paired`. Rules chỉ cho phép khi ô đó còn trống, `status == waiting` và chưa hết hạn. Như vậy chỉ người quét đầu tiên ghép được. MVP không có mã 6 số, vì không có server thì không chặn được việc dò mã.
4. **Đồng bộ:** web gộp các lần gõ trong 1 giây thành một lần ghi; mỗi lần ghi gia hạn `expiresAt`. App nghe bằng `addSnapshotListener`, chuyển thành `callbackFlow` cho ViewModel.
5. **Security Rules:**
   - Chỉ `appUid` và `webUid` được đọc/ghi. Tạo mới chỉ khi người tạo ghi đúng UID của mình.
   - Không ai sửa được UID đã có. Chặn ghi sau `expiresAt` hoặc khi `status == consumed`. Nội dung tối đa 50.000 ký tự.
   - App Check: Play Integrity cho app, reCAPTCHA v3 cho web.
6. **Kết thúc và dọn dẹp** (không có TTL):
   - App chép kịch bản vào Room rồi xóa tài liệu.
   - Trang web xóa phiên cũ của chính nó khi tạo phiên mới.
   - Mỗi lần mở, app xóa các phiên của mình đã hết hạn (truy vấn `appUid == uid` và `expiresAt < now`).
   - Phiên bỏ dở còn sót chỉ nằm im và không ai ghi được nữa.
7. **Thư viện:**
   - App: Firebase BoM (Auth, Firestore, App Check, AI Logic); ML Kit `GmsBarcodeScanning` để quét QR mà không cần quyền camera.
   - Web: HTML/TypeScript nhẹ (hoặc Vite + Preact), Firebase JS SDK, thư viện tạo QR, mammoth.js để đọc .docx.

**Chi phí:** 0 đồng trên Spark. Mỗi kịch bản chỉ tốn vài chục lượt đọc và ghi Firestore, nên mức miễn phí hằng ngày đủ cho thử nghiệm và giai đoạn đầu. Theo dõi mức dùng trong Firebase Console. Đến giai đoạn sau, chuyển Blaze để dùng Cloud Functions (token một lần, mã 6 số) và TTL.

**Phương án không dùng server** (không khuyên dùng làm chính): app tự mở một web server nhỏ (Ktor hoặc NanoHTTPD), máy tính vào `http://192.168.x.x:8080`. Ưu điểm: riêng tư, không tốn phí. Nhược điểm: hai máy phải cùng Wi-Fi, mạng công ty hay quán cà phê thường chặn kết nối giữa các máy, người dùng phải gõ địa chỉ IP, và Android dễ tắt server khi app chạy nền.

### Phương án Flutter

Nếu muốn dùng Flutter: màn hình trong app làm bằng Flutter, còn cửa sổ nổi viết native bằng Kotlin và nối qua Platform Channel. Các plugin overlay phổ biến chạy một Flutter engine thứ hai trong Service: tốn RAM, khởi động chậm và khó chia sẻ state. Với app mà cửa sổ nổi là lõi như app này, làm native cả app đơn giản hơn.

## AI: tạo và tối ưu kịch bản

App có hai lệnh AI: **Tạo** (từ ý tưởng, S10) và **Tối ưu** (từ kịch bản có sẵn, S13). Cả hai dùng chung một endpoint và trả về JSON có cấu trúc, để app chèn thẳng vào DB mà không phải bóc tách văn bản.

### Luồng gọi qua server (giai đoạn sau, gói Blaze)

1. App gửi `{action, format, input, instruction?, locale}` kèm token App Check và mã cài đặt (hoặc ID đăng nhập ẩn danh của Firebase Auth).
2. Server kiểm tra quota: vài lượt mỗi ngày cho mỗi máy để kiểm soát chi phí, vì MVP chưa có gói Pro. Số lượt đặt qua Remote Config.
3. Server gọi mô hình nhỏ và nhanh (ví dụ dòng Gemini Flash), bật chế độ JSON theo schema, nhiệt độ khoảng 0,7 cho Tạo và 0,3 cho Tối ưu.
4. Trả về JSON. App hiện S11 (xem trước). Chỉ lưu khi người dùng bấm "Dùng kịch bản này".

### MVP trên gói Spark

Trong MVP, app gọi thẳng Gemini qua Firebase AI Logic, dùng bậc miễn phí của Gemini Developer API. Không có server riêng.

- **Bảo vệ:** App Check (Play Integrity) để chỉ app thật gọi được; đặt giới hạn số yêu cầu mỗi người dùng trong Firebase AI Logic.
- **Giới hạn lượt:** đếm trên máy bằng DataStore, ví dụ 5 lượt/ngày. Bản crack có thể vượt bộ đếm này. Nhưng Spark không gắn tài khoản thanh toán nên không phát sinh tiền: tệ nhất là hết hạn mức miễn phí và AI tạm ngưng.
- **Kiểm tra con số mới** của lệnh Tối ưu: làm trên app thay vì server.
- **Prompt hệ thống** nằm trong app, chấp nhận việc có thể bị đọc ra.
- **Đánh đổi:** bậc miễn phí giới hạn tốc độ và loại model. Theo điều khoản Gemini API, dữ liệu gửi qua bậc miễn phí có thể được Google dùng để cải thiện sản phẩm. Kiểm tra lại điều khoản hiện hành và ghi rõ trong Chính sách bảo mật.

Không đặt API key trong APK: app gốc đã bị crack, nên key nằm trong APK sẽ bị lấy. Dùng Firebase AI Logic có App Check, hoặc proxy riêng giữ key ở server.

### Schema đầu ra

```json
{
  "title": "Kem đánh răng thảo dược – live tối",
  "format": "TEXT",
  "body": "Đoạn 1...\n\nĐoạn 2...",
  "cards": ["Mở đầu: chào, hỏi đã thử loại này chưa", "Công dụng chính: ...", "Giá + ưu đãi", "Chốt đơn: bấm giỏ hàng số ..."],
  "estimatedSeconds": 75
}
```

Luôn trả cả `body` và `cards`. Nhờ vậy chuyển qua lại hai tab Văn bản/Thẻ không tốn thêm lượt AI. Đây là điểm app gốc chưa làm.

### Prompt hệ thống (bản nháp)

```text
Bạn viết kịch bản nói cho người Việt đọc trên teleprompter khi livestream bán hàng hoặc quay video ngắn.
Quy tắc:
- Viết để NÓI, không để đọc: câu ngắn dưới 20 chữ, xưng hô gần gũi theo yêu cầu (mặc định "mình – các bạn").
- Chỉ dùng dữ kiện người dùng cung cấp. KHÔNG bịa giá, số liệu, chứng nhận, công dụng y tế. Thiếu thì để chỗ trống dạng [GIÁ].
- Với livestream bán hàng, theo cấu trúc: mở đầu giữ chân → vấn đề khách gặp → sản phẩm và công dụng → giá, ưu đãi, thời hạn → kêu gọi chốt đơn → nhắc lại cho người mới vào.
- Với video ngắn: 3 giây đầu phải có câu móc.
- Thẻ: mỗi thẻ tối đa 12 chữ, là ý để liếc, không phải câu hoàn chỉnh.
- Độ dài theo yêu cầu; mặc định 60–90 giây ở 140 từ/phút.
Chỉ trả về JSON đúng schema.
```

Lệnh Tối ưu thêm: "Giữ nguyên mọi dữ kiện, tên, giá, con số. Chỉ sửa câu chữ cho dễ nói và tách ý." Sau khi nhận kết quả, server so khớp các con số trong đầu ra với đầu vào. Có con số mới xuất hiện thì gắn cờ cảnh báo để app tô vàng chỗ đó. Như vậy lời cam kết "không bịa giá" có kiểm tra thật, không chỉ nhờ prompt.

### Chi phí

Mỗi lượt khoảng 500–1.000 token đầu vào (prompt hệ thống + ý tưởng) và 400–800 token đầu ra (kịch bản 100–250 chữ cộng thẻ). Với mô hình loại Flash, chi phí mỗi lượt thường chỉ bằng một phần nhỏ của 1 xu Mỹ. Cần tra bảng giá hiện hành trước khi chốt quota. Rủi ro chi phí chính không nằm ở người dùng bình thường, mà ở bot và bản crack gọi API hàng loạt. App Check là bắt buộc ngay từ MVP. Quota phía server trở thành bắt buộc khi chuyển sang Blaze, vì lúc đó vượt mức là mất tiền thật.

## Kiếm tiền (giai đoạn sau)

MVP chưa làm paywall và quảng cáo; phần dưới giữ làm kế hoạch cho sau. Để sau này thêm vào không phải sửa nhiều, MVP chỉ cần một `EntitlementRepository` trả `isPro = false` (mọi chỗ kiểm tra quyền đi qua nó) và đặt giới hạn lượt AI ngay từ đầu (MVP: bộ đếm trên máy và giới hạn của Firebase AI Logic; sau này chuyển lên server).

App gốc kết hợp gói Pro và quảng cáo, nhưng đặt quảng cáo quá sớm và giá cao. Review 1 sao trên Google Play chê đúng hai điểm này. Đề xuất giữ mô hình freemium, nhưng sửa chỗ đặt quảng cáo và bậc giá.

### Miễn phí và Pro

| Tính năng | Miễn phí | Pro |
| --- | --- | --- |
| Cửa sổ nổi, mọi tuỳ chỉnh cơ bản | Có | Có |
| Số kịch bản lưu | 3 (đề xuất) | Không giới hạn |
| Lượt AI (Tạo + Tối ưu) | 3/ngày (đề xuất) | Không giới hạn, có trần chống lạm dụng |
| Nhập .docx, .pdf | Có | Có |
| Tự lặp, chế độ Thẻ | Có | Có |
| Quảng cáo | Banner ở trang chủ | Không |
| Cuộn theo giọng nói (giai đoạn 2) | Không | Có |

Giới hạn số lượt và số kịch bản đặt qua Remote Config để đổi mà không phải phát hành bản mới.

### Gói và giá

| Gói | App gốc | Đề xuất |
| --- | --- | --- |
| Tuần | 69.000 ₫ | Bỏ, hoặc chỉ để làm mốc so sánh |
| Tháng | Không có | Khoảng 49.000–79.000 ₫, có 3 ngày dùng thử |
| Năm | Không có | Khoảng 299.000–399.000 ₫, đánh dấu "Tiết kiệm nhất" |
| Trọn đời | 1.088.000 ₫ | Khoảng 499.000–699.000 ₫ |

Mức giá đề xuất chỉ là điểm bắt đầu để thử A/B, không phải số liệu thị trường. Người bán hàng livestream nhỏ nhạy cảm về giá; gói tháng giúp họ dễ thử hơn gói tuần.

### Tích hợp Play Billing

- Subscription `pro_sub` gồm 2 base plan (`monthly`, `yearly`); offer dùng thử gắn vào `monthly`. Sản phẩm mua một lần `pro_lifetime`.
- Khi mở app: `queryPurchasesAsync` để khôi phục trạng thái. Gọi `acknowledgePurchase` trong 3 ngày, nếu không Google tự hoàn tiền.
- Xác minh giao dịch phía server qua Google Play Developer API và nhận Real-time Developer Notifications. Server là nơi cấp quyền dùng AI không giới hạn. Như vậy bản crack "mở khóa Pro" chỉ gỡ được quảng cáo, không dùng AI miễn phí được.
- RevenueCat làm sẵn các bước trên và có paywall A/B. Đổi lại, họ thu phí khi doanh thu vượt mức miễn phí.

### Paywall

- Hiện paywall khi người dùng chạm giới hạn (kịch bản thứ 4, lượt AI thứ 4) hoặc bấm vương miện. Có thể hiện một lần sau onboarding, nhưng nút ✕ phải rõ ràng.
- Bỏ hộp thoại "Tiếp theo sẽ có quảng cáo" (S05).
- Hiển thị giá quy đổi theo tháng và điều khoản gia hạn ngay cạnh nút mua, đúng chính sách subscription của Google Play.

### Quảng cáo

- AdMob banner thích ứng (adaptive) ở trang chủ. Có thể thêm một quảng cáo có thưởng để "xem quảng cáo nhận thêm 1 lượt AI".
- **Không bao giờ** hiện quảng cáo khi cửa sổ nổi đang chạy, hay ngay trước khi bật nó. Người dùng đang lên sóng trực tiếp.
- Dùng Google UMP để hiện form đồng ý khi có người dùng ở vùng có quy định. Khai báo advertising ID trong Data Safety (xem phần sau).

## Yêu cầu phi chức năng, quyền và Data Safety

Cửa sổ nổi phải mượt và không bị hệ thống tắt giữa buổi live. Đây là yêu cầu quan trọng hơn mọi tính năng khác.

### Chỉ tiêu

| Chỉ tiêu | Mục tiêu |
| --- | --- |
| Android tối thiểu | 8.0 (API 26), target API mới nhất mà Google Play yêu cầu |
| Kích thước tải về | Dưới 15 MB (app gốc 13 MB); PdfBox là phần nặng nhất, cân nhắc tải theo nhu cầu |
| Cuộn | 60 fps ổn định trên máy tầm trung; không giật khi app bên dưới đang quay video |
| Độ bền | Chạy liên tục 2 giờ livestream không bị tắt, trên Samsung, Xiaomi, Oppo, Vivo |
| Pin | Cửa sổ nổi tốn thêm dưới 3% pin mỗi giờ; tạm dừng vòng vẽ khi không phát |
| Mở app | Dưới 1 giây tới trang chủ (khởi động nguội) |
| Ngoại tuyến | Mọi tính năng trừ AI chạy không cần mạng |
| Ngôn ngữ | Tiếng Việt, tiếng Anh; chuỗi trong `strings.xml` |
| Khả năng truy cập | Nút tối thiểu 48 dp, có `contentDescription`, độ tương phản chữ đạt chuẩn |

### Quyền trong manifest

| Quyền | Lý do |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | Vẽ cửa sổ nổi trên app khác |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Giữ dịch vụ overlay chạy nền (Android 14+) |
| `POST_NOTIFICATIONS` | Thông báo thường trực có nút điều khiển (Android 13+) |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Tránh bị tắt khi live lâu; cần giải trình với Google Play |
| `RECORD_AUDIO` | Nhập ý tưởng bằng giọng nói; giai đoạn 2 dùng cho cuộn theo giọng |
| `VIBRATE` | Phản hồi rung |
| `INTERNET`, `ACCESS_NETWORK_STATE` | AI (sau này thêm quảng cáo, Billing) |
| `com.google.android.gms.permission.AD_ID` | AdMob (tự thêm qua SDK) — giai đoạn sau |
| `com.android.vending.BILLING` | Play Billing (tự thêm qua thư viện) — giai đoạn sau |

Không cần quyền đọc bộ nhớ, vì nhập tệp đi qua Storage Access Framework.

### Data Safety trên Google Play

App gốc khai "không thu thập, không chia sẻ dữ liệu", nhưng có AdMob và advertising ID. Khai như vậy nhiều khả năng sai. Nên khai đúng ngay từ đầu:

| Dữ liệu | Thu thập bởi | Mục đích |
| --- | --- | --- |
| ID thiết bị hoặc ID khác (advertising ID) | AdMob | Quảng cáo, phân tích (chỉ khi thêm AdMob) |
| Tương tác trong app, chẩn đoán sự cố | Firebase Analytics, Crashlytics | Phân tích, sửa lỗi |
| Lịch sử mua | Google Play Billing | Quản lý quyền Pro (chỉ khi thêm Pro) |
| Nội dung do người dùng tạo (ý tưởng gửi cho AI) | Server AI của bạn và nhà cung cấp mô hình | Chức năng app; không lưu lâu dài |

Kịch bản lưu trên máy và không tải lên, trừ khi người dùng soạn trên trình duyệt. Khi đó nội dung đi qua Firestore và bị xóa ngay sau khi app nhận, phiên bỏ dở bị khóa ghi sau 30 phút và được dọn khi app hoặc trang web mở lại; khai báo trong Data Safety là "Nội dung do người dùng tạo, được thu thập tạm thời, không chia sẻ". Ngoài trường hợp đó, nội dung chỉ rời máy khi người dùng bấm nút AI. MVP dùng bậc miễn phí của Gemini API, nơi dữ liệu có thể được dùng để cải thiện sản phẩm của Google; ghi rõ điều này trong Chính sách bảo mật. Ghi rõ điều này trong Chính sách bảo mật, vì người bán hàng thường nhập giá và chương trình khuyến mãi vào kịch bản.

## Lộ trình và kiểm thử

Một người làm bán thời gian có thể ra bản đầu trong khoảng 10 tuần (gồm cả soạn trên trình duyệt, chưa gồm paywall và quảng cáo). Đây là ước tính, nên điều chỉnh sau giai đoạn 1. Cửa sổ nổi làm trước vì đó là phần rủi ro kỹ thuật lớn nhất.

&#91;embedded content: lộ trình 5 giai đoạn · 2 cổng kiểm tra\]

Không sang giai đoạn 2 khi cửa sổ nổi còn bị hệ thống tắt trên máy thật. Tài khoản nhà phát triển cá nhân mới phải qua thử nghiệm kín trước khi Google Play cho phát hành công khai; cần kiểm tra lại điều kiện hiện hành trong Play Console.

### Danh sách kiểm thử

**Cửa sổ nổi**

- [ ] Chạy trên TikTok Live, Shopee Live, Facebook Live, app Camera gốc và YouTube
- [ ] Kéo ra mép màn hình, xoay ngang/dọc, khóa máy rồi mở lại, có cuộc gọi đến
- [ ] Chạy 2 giờ liên tục với pin dưới 20% và chế độ tiết kiệm pin bật
- [ ] Thu hồi quyền overlay khi đang chạy: app không crash, báo cho người dùng
- [ ] Tốc độ 140 từ/phút với kịch bản 140 từ chạy hết trong khoảng 60 giây

**Nội dung**

- [ ] Nhập .docx có bảng và định dạng, .pdf nhiều trang, .pdf scan (phải báo không đọc được), .csv có dấu phẩy trong ô
- [ ] Dán khi clipboard trống hoặc chứa 50.000 ký tự
- [ ] Tiếng Việt có dấu hiển thị đúng ở mọi cỡ chữ; tìm kiếm không dấu vẫn ra kết quả

**AI**

- [ ] AI khi mất mạng, khi hết lượt, khi bấm Hủy giữa chừng
- [ ] Tối ưu không thêm con số mới (thử 20 kịch bản có giá)
- [ ] Bộ đếm trên máy và giới hạn của Firebase AI Logic chặn đúng khi gọi liên tục; app báo rõ khi bậc miễn phí hết hạn mức

**Soạn trên trình duyệt**

- [ ] Ghép bằng QR từ Chrome, Edge, Safari trên Windows và macOS; ghép bằng link từ Zalo "Cloud của tôi"
- [ ] Gõ 1.000 từ liên tục: app nhận đủ, độ trễ dưới 2 giây
- [ ] Mất mạng ở một đầu rồi có lại: không mất nội dung
- [ ] Ghép vào phiên đã có người ghép, ghi vào phiên đã hết hạn, đọc phiên của người khác: đều bị Security Rules từ chối (kiểm bằng Firebase Emulator)
- [ ] Sau khi dùng kịch bản, tài liệu Firestore đã bị xóa
