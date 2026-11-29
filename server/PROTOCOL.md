# Giao thức server chuyển tiếp (cách C)

Điện thoại giữ bản gốc kịch bản (Room). Server chỉ chuyển tiếp tin giữa điện thoại (**host**) và trình duyệt
(**guest**) qua WebSocket `wss://teleppapp.com/ws`, không lưu gì. Nội dung được mã hóa ở hai đầu.

## Link

```
https://teleppapp.com/p/<linkId>#k=<khóa nội dung>
```

| Thành phần | Tạo ở đâu | Ai biết | Dùng để |
| --- | --- | --- | --- |
| `hostKey` | Điện thoại, 32 byte ngẫu nhiên, base64url (43 ký tự) | Chỉ điện thoại | Chứng minh quyền làm host |
| `linkId` | `base64url(SHA-256("tele-link-v1:" + hostKey))`, 22 ký tự đầu | Điện thoại, trình duyệt, server | Tên phòng |
| `k` | Điện thoại, 32 byte ngẫu nhiên, base64url | Điện thoại, trình duyệt (sau dấu `#`, không gửi lên server) | Khóa AES-256-GCM cho nội dung |

Mỗi kịch bản lưu `hostKey` + `k` trong Room. Thu hồi link = tạo cặp mới và gửi `unhost` kèm `kick: true` cho phòng cũ.

**Ghép bằng QR** (trang chờ trên máy tính): trình duyệt tự tạo một cặp tạm `hostKey`/`k`, hiện QR
`https://teleppapp.com/p/<linkId>#k=<k>&h=<hostKey>` và vào phòng đó với vai guest. Điện thoại quét QR, làm host phòng
tạm. Khi người dùng lưu kịch bản, điện thoại tạo link riêng mới, gửi `moved` (bên dưới) để trình duyệt chuyển sang
link đó, rồi `unhost` phòng tạm với `kick: true`. Trang chờ đổi mã QR mỗi 3 phút nếu chưa ai quét.

## Tin giữa client và server (JSON, chưa mã hóa)

Client → server:

| Tin | Ai gửi | Ý nghĩa |
| --- | --- | --- |
| `{t:"host", room, key}` hoặc `{t:"host", rooms:[{room,key},…]}` | Điện thoại | Làm host các phòng; server kiểm tra `linkId = băm(key)`. Kết nối mới cùng khóa thay kết nối cũ |
| `{t:"unhost", room, kick?}` | Điện thoại | Thôi làm host; `kick: true` đuổi mọi trình duyệt ra (thu hồi link) |
| `{t:"join", room}` | Trình duyệt | Vào phòng |
| `{t:"leave", room}` | Trình duyệt | Rời phòng |
| `{t:"msg", room, to?, data}` | Cả hai | Chuyển `data` (chuỗi đã mã hóa). Điện thoại có thể gửi riêng `to: guestId`, bỏ trống = gửi mọi trình duyệt |

Server → client:

| Tin | Gửi cho | Ý nghĩa |
| --- | --- | --- |
| `{t:"hosted", room, guests:[id…]}` | Điện thoại | Đã làm host; danh sách trình duyệt đang chờ |
| `{t:"unhosted", room, reason}` | Điện thoại | `replaced` (kết nối khác cùng khóa đã thay) hoặc `request` |
| `{t:"guest", room, guest}` / `{t:"guest-left", room, guest}` | Điện thoại | Trình duyệt vào / rời |
| `{t:"joined", room, guest, host}` | Trình duyệt | Đã vào phòng; `host` = điện thoại có đang online |
| `{t:"host", room, online}` | Trình duyệt | Điện thoại online / offline |
| `{t:"closed", room}` | Trình duyệt | Link đã bị thu hồi. Cũng là trả lời cho `join` vào link đã thu hồi: server nhớ linkId bị `unhost` kèm `kick` trong 30 ngày (chỉ trong RAM, mất khi khởi động lại); host lại đúng khóa thì bỏ dấu này |
| `{t:"msg", room, from, data}` | Cả hai | `from` = `"host"` hoặc id trình duyệt |
| `{t:"error", code, room?}` | Cả hai | Xem bảng lỗi |

| Mã lỗi | Khi nào |
| --- | --- |
| `bad-message` | Không phải JSON, loại tin lạ, tin binary |
| `bad-room`, `bad-key` | `linkId` sai định dạng, khóa không khớp |
| `host-offline` | Trình duyệt gửi khi điện thoại chưa kết nối: giữ nháp và gửi lại khi nhận `{t:"host", online:true}` |
| `not-member`, `not-host`, `no-guest`, `already-joined` | Gửi vào phòng mình không thuộc về |
| `room-full`, `too-many-rooms`, `rate-limited` | Vượt giới hạn (mặc định 8 trình duyệt/phòng, 20 tin/giây) |

Tin lớn hơn 512 KB làm server đóng kết nối với mã 1009.

## Nội dung mã hóa (`data`)

`data = base64url(iv[12 byte] ‖ AES-256-GCM(khóa k, iv, JSON, AAD = linkId))`. iv ngẫu nhiên cho mỗi tin.

JSON bên trong:

| Tin | Hướng | Nội dung |
| --- | --- | --- |
| `{type:"hello", browser, os, client}` | Trình duyệt → điện thoại | Gửi mỗi khi thấy điện thoại online. `browser`, `os` là tên riêng không dịch (ví dụ `"Chrome"`, `"Windows"`; rỗng = không nhận ra); app ghép thành câu theo ngôn ngữ của máy. `client` (ví dụ `"Chrome · Windows"`) chỉ để app bản cũ hiện được, không chứa chữ của ngôn ngữ nào |
| `{type:"state", title, body, cards, mode, rev, linked}` | Điện thoại → trình duyệt | Toàn bộ kịch bản; trả lời mỗi `hello` và gửi sau mỗi lần sửa trên máy. `rev` = mốc sửa trên điện thoại; `linked` = link riêng của kịch bản đã lưu (false = phiên ghép tạm) |
| `{type:"edit", title, body, cards, mode, baseRev}` | Trình duyệt → điện thoại | Bản sửa (gộp gõ trong 1 giây). Hai bên cùng sửa: bản đến sau thắng; `baseRev` để dành cho việc báo xung đột sau này |
| `{type:"saved", rev}` | Điện thoại → trình duyệt | Đã lưu vào Room, để trang hiện "Đã sang điện thoại ✓" |
| `{type:"done"}` | Trình duyệt → điện thoại | Người dùng bấm "Xong" |
| `{type:"moved", url}` | Điện thoại → trình duyệt | Chuyển sang link riêng của kịch bản (sau khi ghép bằng QR) |

Giới hạn giữ nguyên như trước: 50.000 ký tự mỗi kịch bản, 500 thẻ, tiêu đề 120 ký tự; kiểm tra ở cả hai đầu.
