# Floating Teleprompter On Screen

Teleprompter nổi cho Android (Kotlin + Jetpack Compose) kèm trang web soạn kịch bản (W01).
Thiết kế: `teleprompter-design/` · Đặc tả: `teleprompter-design/docs/dac-ta-ung-dung.md`.

```
app/     Ứng dụng Android – màn S01–S18, cửa sổ nổi (OverlayService), Room, DataStore, AI (Firebase AI Logic)
web/     Trang soạn trên máy tính – xem web/README.md
server/  Server chuyển tiếp WebSocket cho trang soạn (không lưu nội dung, mã hóa hai đầu) – xem server/README.md
```

## Build app

Cần JDK 17+ và Android SDK (API 36).

```bash
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

Không có `app/google-services.json` app vẫn chạy: AI dùng bản mô phỏng ngoại tuyến (`DemoAiEngine`).
"Soạn trên máy tính" không cần Firebase: nó dùng server chuyển tiếp `server/` trên tên miền `tele.webHost`.

1. AI: thêm app Android `com.teleppapp.teleprompter` (dự án hiện tại: `ai-gemi-510309`) vào dự án Firebase, tải `google-services.json` vào `app/`; bật Firebase AI Logic (Gemini Developer API) và App Check (Play Integrity).
2. Chỉnh `gradle.properties`: `tele.webHost` (mặc định `teleppapp.com`), `tele.aiDailyLimit`, `tele.aiModel`.
3. Triển khai trang web và server chuyển tiếp theo `web/README.md` và `server/README.md`.
