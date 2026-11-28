// Cấu hình trang W01 (cách C: đồng bộ qua server chuyển tiếp, không dùng Firebase).
window.TELE_CONFIG = {
  // Địa chỉ WebSocket của server chuyển tiếp. Để trống = cùng tên miền với trang: wss://<host>/ws.
  relayUrl: '',
  // Tốc độ mặc định của app (S09: 140 từ/phút) – dùng để ước tính thời lượng.
  defaultWpm: 140,
};
