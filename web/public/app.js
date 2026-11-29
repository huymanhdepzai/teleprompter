// W01 – Trang web soạn kịch bản (Floating Teleprompter On Screen) – cách C.
// Máy tính và điện thoại nói chuyện qua server chuyển tiếp wss://<host>/ws; server không lưu gì.
// Kịch bản chỉ nằm trên điện thoại (và bản nháp ở máy này). Nội dung được mã hóa đầu cuối bằng khóa
// nằm sau dấu # của link, server không đọc được. Giao thức: server/PROTOCOL.md.
import { randomKey, linkIdFor, importKey, seal, open, parseFragment, parseLink } from './link.js';
import { initI18n, t, fmtNumber, fmtAgo, bindLangPicker, langPath, lang } from './i18n.js';

// Nạp bản dịch trước khi vẽ bất cứ gì (22 ngôn ngữ giống app; xem i18n.js).
await initI18n();
bindLangPicker();

const CFG = window.TELE_CONFIG || {};
const RELAY_URL = CFG.relayUrl || `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws`;
const QR_MS = 3 * 60 * 1000;         // mã QR đổi sau 3 phút nếu chưa ai quét
const SAVE_DEBOUNCE_MS = 1000;       // gộp các lần gõ trong 1 giây thành một lần gửi
const ACK_TIMEOUT_MS = 8000;         // điện thoại không xác nhận trong 8 giây = chưa gửi được
const MAX_CHARS = 50000;
const MAX_CARDS = 500;
const MAX_FILE_BYTES = 5 * 1024 * 1024;
const WPM = CFG.defaultWpm || 140;
const LS_DRAFT = 'tele.draft';
const MAMMOTH_URL = 'https://cdn.jsdelivr.net/npm/mammoth@1.8.0/mammoth.browser.min.js';

const $ = (id) => document.getElementById(id);
/** Thoát ký tự đặc biệt khi chèn chữ (bản dịch, tên…) vào HTML. */
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

// ───────────────────────── Trạng thái ─────────────────────────
let ws = null;
let wsOpen = false;
let reconnectTimer = null;
let backoffMs = 1000;

let room = null;             // linkId đang vào
let roomKey = null;          // CryptoKey của phòng
let roomKeyStr = null;
let kind = null;             // 'qr' = mã QR trang tự tạo; 'link' = link từ điện thoại
let hostOnline = false;
let linked = false;          // link riêng của một kịch bản đã lưu trên điện thoại
let rev = 0;                 // phiên bản kịch bản trên điện thoại

let qrUrl = null;
let qrCreatedAt = 0;
let qrTicker = null;

let editorLoaded = false;
let locked = false;
let saveTimer = null;
let editVer = 0;
const pending = [];          // editVer của các bản đã gửi, chờ điện thoại xác nhận
let ackTimer = null;
let lastSentAt = 0;
let finishing = false;

/** Nội dung đang soạn. Hai tab lưu riêng, giống S12; `mode` là tab đang chọn. */
const model = { title: '', body: '', cards: [], mode: 'TEXT' };

// ───────────────────────── Tiện ích ─────────────────────────
/**
 * Trình duyệt và hệ điều hành dưới dạng tên riêng, không dịch (rỗng = không nhận ra).
 * App ghép thành câu theo ngôn ngữ của điện thoại ("Chrome trên Windows", "Windows 上的 Chrome"…).
 * `client` chỉ để app bản cũ vẫn hiện được: không chứa chữ của ngôn ngữ nào.
 */
function clientInfo() {
  const ua = navigator.userAgent;
  const browser =
    /Edg\//.test(ua) ? 'Edge' :
    /OPR\/|Opera/.test(ua) ? 'Opera' :
    /coc_coc_browser/i.test(ua) ? 'Cốc Cốc' :
    /Firefox\//.test(ua) ? 'Firefox' :
    /SamsungBrowser/.test(ua) ? 'Samsung Internet' :
    /Chrome\/|CriOS/.test(ua) ? 'Chrome' :
    /Safari\//.test(ua) ? 'Safari' : '';
  const os =
    /Windows/.test(ua) ? 'Windows' :
    /iPhone|iPad|iPod/.test(ua) ? 'iOS' :
    /Mac OS X|Macintosh/.test(ua) ? 'macOS' :
    /Android/.test(ua) ? 'Android' :
    /CrOS/.test(ua) ? 'ChromeOS' :
    /Linux/.test(ua) ? 'Linux' : '';
  return { browser, os, client: [browser, os].filter(Boolean).join(' · ').slice(0, 80) };
}

/** Số từ = số cụm phân cách bởi khoảng trắng (tiếng Việt: mỗi âm tiết một từ). */
const wordCount = (s) => (s.trim() ? s.trim().split(/\s+/).length : 0);

function formatDuration(sec) {
  const m = Math.floor(sec / 60);
  const s = Math.round(sec % 60);
  return `${m}:${String(s).padStart(2, '0')}`;
}

/** Dán từ Word, Google Docs, ChatGPT: giữ xuống dòng, bỏ định dạng. */
function normalizeText(raw) {
  return raw
    .replace(/\r\n?/g, '\n')
    .replace(/[   ]/g, ' ')
    .replace(/[​-‍﻿]/g, '')
    .replace(/\t/g, ' ')
    .replace(/^[ ]*#{1,6}[ ]+/gm, '')        // tiêu đề markdown
    .replace(/\*\*(.+?)\*\*/g, '$1')        // **đậm**
    .replace(/__(.+?)__/g, '$1')
    .replace(/[ ]+$/gm, '')
    .replace(/\n{3,}/g, '\n\n');
}

const totalChars = () => model.title.length + model.body.length + model.cards.reduce((n, c) => n + c.length, 0);
const hasContent = (m = model) => !!(m.body.trim() || m.cards.some((c) => c.trim()));

function toast(text, ms = 3200) {
  const t = $('toast');
  t.textContent = text;
  t.hidden = false;
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => { t.hidden = true; }, ms);
}

/** Dữ liệu điện thoại gửi sang, đã kiểm tra kiểu và giới hạn. */
function cleanState(s) {
  return {
    title: typeof s.title === 'string' ? s.title.slice(0, 120) : '',
    body: typeof s.body === 'string' ? s.body.slice(0, MAX_CHARS) : '',
    cards: Array.isArray(s.cards) ? s.cards.slice(0, MAX_CARDS).map(String) : [],
    mode: s.mode === 'CARDS' ? 'CARDS' : 'TEXT',
  };
}

// ───────────────────────── Bản nháp localStorage ─────────────────────────
// Điện thoại chưa kết nối / mất mạng thì giữ bản nháp và gửi lại khi điện thoại quay lại.
function saveDraft(sent) {
  try {
    localStorage.setItem(LS_DRAFT, JSON.stringify({ ...model, room, sent, linked, savedAt: Date.now() }));
  } catch { /* bộ nhớ đầy: bỏ qua */ }
}
function readDraft() {
  try {
    const d = JSON.parse(localStorage.getItem(LS_DRAFT) || 'null');
    if (!d || typeof d.body !== 'string' || !Array.isArray(d.cards)) return null;
    return d;
  } catch { return null; }
}
function markDraftUnsent() {
  const d = readDraft();
  if (d) { d.sent = false; localStorage.setItem(LS_DRAFT, JSON.stringify(d)); }
}
const clearDraft = () => localStorage.removeItem(LS_DRAFT);

// Link riêng đã bị thu hồi mà máy này từng thấy: mở lại thì báo ngay, kể cả khi server đã khởi động lại và quên.
const LS_CLOSED = 'tele.closedLinks';
const MAX_CLOSED = 50;
function readClosed() {
  try { const a = JSON.parse(localStorage.getItem(LS_CLOSED) || '[]'); return Array.isArray(a) ? a : []; } catch { return []; }
}
function rememberClosed(id) {
  const list = readClosed().filter((x) => x !== id);
  list.push(id);
  try { localStorage.setItem(LS_CLOSED, JSON.stringify(list.slice(-MAX_CLOSED))); } catch { /* bỏ qua */ }
}
const unsentDraftHere = () => { const d = readDraft(); return d && d.sent === false && d.room === room && hasContent(d) ? d : null; };

// ───────────────────────── Giao diện chung ─────────────────────────
const VIEWS = ['view-loading', 'view-pair', 'view-editor', 'view-message'];
function showView(id) {
  VIEWS.forEach((v) => { $(v).hidden = v !== id; });
  document.body.dataset.view = id;
  if (id !== 'view-pair') $('qr-jump').hidden = true;
  // Ô thẻ vẽ khi trình soạn còn ẩn thì chưa đo được chiều cao: đo lại khi trình soạn hiện ra.
  if (id === 'view-editor') fitAllCards();
  // Đổi màn thì việc có báo về điện thoại hay không cũng đổi.
  updateConnNotice();
}

// Trang chờ dài: khi cuộn khỏi mã QR thì hiện nút "Hiện mã QR" trên thanh trên.
if ('IntersectionObserver' in window) {
  new IntersectionObserver(([e]) => {
    $('qr-jump').hidden = e.isIntersecting || $('view-pair').hidden;
  }, { threshold: 0.25 }).observe($('qr'));
}
$('qr-jump').addEventListener('click', (e) => {
  e.preventDefault();
  $('qr-card').scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'center' });
  $('qr-card').focus({ preventScroll: true });
});

function setPill(kindName, text) {
  const pill = $('pill');
  if (!kindName) { pill.hidden = true; return; }
  pill.hidden = false;
  pill.className = `pill pill-${kindName}`;
  $('pill-text').textContent = text;
}

// ───────────────────────── Thông báo kết nối (góc trên bên phải) ─────────────────────────
// Một khung duy nhất, thay nội dung theo trạng thái:
//  - Sự cố (mất mạng / máy chủ / điện thoại): hiện tới khi hết sự cố (người dùng có thể đóng).
//    Máy chủ và điện thoại chờ vài giây mới báo, để chập chờn rồi tự nối lại thì không làm phiền.
//  - Hết sự cố đã báo: đổi sang thông báo xanh, tự tắt sau vài giây.
const ICON_WIFI_OFF = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3l18 18"/><path d="M8.5 16.4a5 5 0 0 1 7 0M5 12.9a10 10 0 0 1 5.2-2.7M14.6 10.3A10 10 0 0 1 19 12.9M2 9.3a15 15 0 0 1 4.3-2.8M11 5.1a15 15 0 0 1 11 4.2"/><circle cx="12" cy="20" r="0.6" fill="currentColor"/></svg>';
const ICON_CLOUD = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 18a4.5 4.5 0 0 1-.6-9A6 6 0 0 1 18 8.5a4.5 4.5 0 0 1-.5 9.5z"/><path class="spin-arc" d="M12 10.5a2.5 2.5 0 1 0 2.4 3.2"/></svg>';
const ICON_PHONE = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="7" y="2.5" width="10" height="19" rx="2.5"/><path d="M11 18.5h2"/></svg>';
const ICON_CHECK = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>';

// Chữ lấy theo khóa conn.<loại>.title / .text / .ok (i18n).
const CONN_PROBLEMS = {
  net: { tone: 'bad', icon: ICON_WIFI_OFF, delay: 0 },
  relay: { tone: 'warn', icon: ICON_CLOUD, delay: 2500 },
  phone: { tone: 'warn', icon: ICON_PHONE, delay: 3000 },
  phoneNever: { tone: 'warn', icon: ICON_PHONE, delay: 3000 },
};
let connContent = null;      // nội dung khung đang hiện (để vẽ lại khi đổi ngôn ngữ)

let connLevel = 'init';      // trạng thái lần trước: ok | net | relay | phone | phoneNever
let connShown = null;        // sự cố đang hiện trên khung (để biết cần báo "đã khôi phục")
let connTimer = null;        // chờ trước khi báo sự cố
let connHideTimer = null;
let phoneSeen = false;       // điện thoại đã online ít nhất một lần trong phiên này

function currentConnLevel() {
  if (!navigator.onLine) return 'net';
  if (!wsOpen) return 'relay';
  // Chỉ báo về điện thoại khi đang ở trình soạn (trang chờ QR / chờ điện thoại đã tự giải thích).
  if (!$('view-editor').hidden && !hostOnline) return phoneSeen ? 'phone' : 'phoneNever';
  return 'ok';
}

/** titleKey / textKey: khóa bản dịch (textKey rỗng = chỉ có tiêu đề). */
function renderConnText() {
  if (!connContent) return;
  const box = $('conn-notice');
  box.querySelector('.conn-title').textContent = t(connContent.titleKey);
  box.querySelector('.conn-text').textContent = connContent.textKey ? t(connContent.textKey) : '';
  box.querySelector('.conn-text').hidden = !connContent.textKey;
}

function showConnNotice({ tone, icon, titleKey, textKey }, autoHideMs = 0) {
  const box = $('conn-notice');
  clearTimeout(connHideTimer);
  box.className = `conn-notice conn-${tone}`;
  box.querySelector('.conn-icon').innerHTML = icon;
  connContent = { titleKey, textKey };
  renderConnText();
  // Đặt ngay dưới thanh trên (trên điện thoại thanh trên có thể xuống 2 dòng).
  const bar = document.querySelector('.topbar');
  if (bar) box.style.top = `${Math.max(0, Math.round(bar.getBoundingClientRect().bottom)) + 10}px`;
  box.hidden = false;
  // Chạy lại hiệu ứng trượt vào khi đổi nội dung.
  box.classList.remove('enter'); void box.offsetWidth; box.classList.add('enter');
  if (autoHideMs) connHideTimer = setTimeout(hideConnNotice, autoHideMs);
}

function hideConnNotice() {
  clearTimeout(connHideTimer);
  $('conn-notice').hidden = true;
}
$('conn-notice').querySelector('.conn-close').addEventListener('click', hideConnNotice);

function updateConnNotice() {
  if (hostOnline) phoneSeen = true;
  const level = currentConnLevel();
  if (level === connLevel) return;
  const prev = connLevel;
  connLevel = level;
  clearTimeout(connTimer);

  if (level === 'ok') {
    // Rời trình soạn (link bị thu hồi…) thì hết báo về điện thoại nhưng không phải là "đã kết nối lại".
    const recovered = connShown && (!connShown.startsWith('phone') || hostOnline);
    if (recovered) showConnNotice({ tone: 'ok', icon: ICON_CHECK, titleKey: `conn.${connShown}.ok`, textKey: '' }, 3500);
    else if (connShown) hideConnNotice();
    connShown = null;
    return;
  }
  const p = CONN_PROBLEMS[level];
  const show = () => { connShown = level; showConnNotice({ ...p, titleKey: `conn.${level}.title`, textKey: `conn.${level}.text` }); };
  // Đang hiện một sự cố khác thì đổi ngay; chưa hiện gì thì chờ hết thời gian ân hạn.
  if (connShown || !p.delay) show(); else connTimer = setTimeout(show, p.delay);
}

/** Trạng thái kết nối trên thanh trên. */
function renderStatus() {
  updateConnNotice();
  if (!$('view-pair').hidden) { setPill('wait', t('pill.waiting')); return; }
  if (!$('view-editor').hidden || waitingPhone) {
    if (!navigator.onLine) setPill('off', t('pill.offline'));
    else if (!wsOpen) setPill('off', t('pill.reconnecting'));
    else if (!hostOnline) setPill('off', t('pill.noApp'));
    else setPill('ok', linked ? t('pill.linked') : t('pill.connected'));
  }
  renderSync();
}

const ICON_OK = '<svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#067647" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>';
const ICON_WARN = '<svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#8A6100" stroke-width="2" stroke-linecap="round"><path d="M12 8v5M12 16.5v.5"/><circle cx="12" cy="12" r="9"/></svg>';

let waitingPhone = false;

/**
 * Hiện màn thông báo. [build] trả về { ok, title, text, action, onAction, action2, onAction2 }; được gọi lại khi
 * đổi ngôn ngữ để vẽ lại chữ theo ngôn ngữ mới.
 */
let lastMessage = null;
function showMessage(build) {
  stopQr();
  waitingPhone = false;
  lastMessage = build;
  renderMessage(build());
  $('sync').textContent = '';
  showView('view-message');
}

function renderMessage({ ok = false, title, text, action, onAction, action2, onAction2 }) {
  $('msg-icon').className = `msg-icon ${ok ? 'ok' : 'warn'}`;
  $('msg-icon').innerHTML = ok ? ICON_OK : ICON_WARN;
  $('msg-title').textContent = title;
  $('msg-text').textContent = text || '';
  const b1 = $('msg-action');
  const b2 = $('msg-action2');
  b1.hidden = !action; b1.textContent = action || ''; b1.onclick = onAction || null;
  b2.hidden = !action2; b2.textContent = action2 || ''; b2.onclick = onAction2 || null;
}

/** Mở link riêng khi điện thoại chưa kết nối và máy này không có bản nháp: chờ điện thoại. */
function showWaitingPhone() {
  showMessage(() => ({
    title: t('msg.waiting.title'),
    text: t('msg.waiting.text'),
  }));
  waitingPhone = true;
  renderStatus();
}

// ───────────────────────── Kết nối server chuyển tiếp ─────────────────────────
function connectRelay() {
  clearTimeout(reconnectTimer);
  if (ws) return;
  try { ws = new WebSocket(RELAY_URL); } catch { scheduleReconnect(); return; }
  ws.onopen = () => {
    wsOpen = true;
    backoffMs = 1000;
    if (room) relaySend({ t: 'join', room });
    renderStatus();
  };
  ws.onmessage = (e) => {
    let m;
    try { m = JSON.parse(e.data); } catch { return; }
    onRelay(m);
  };
  ws.onclose = () => {
    ws = null;
    wsOpen = false;
    hostOnline = false;
    if (pending.length) { pending.length = 0; clearTimeout(ackTimer); markDraftUnsent(); }
    renderStatus();
    scheduleReconnect();
  };
  ws.onerror = () => { /* onclose sẽ kết nối lại */ };
}

function scheduleReconnect() {
  clearTimeout(reconnectTimer);
  reconnectTimer = setTimeout(connectRelay, backoffMs);
  backoffMs = Math.min(backoffMs * 2, 15000);
}

function relaySend(m) {
  if (!ws || !wsOpen) return false;
  ws.send(JSON.stringify(m));
  return true;
}

/** Mã hóa rồi gửi cho điện thoại trong phòng hiện tại. */
async function sendToPhone(obj) {
  const r = room;
  const key = roomKey;
  if (!r || !key) return false;
  const data = await seal(key, r, obj);
  return r === room && relaySend({ t: 'msg', room: r, data });
}

/** Vào phòng (rời phòng cũ nếu có). */
async function enterRoom(id, k, newKind) {
  const key = await importKey(k);
  if (room && room !== id) relaySend({ t: 'leave', room });
  room = id;
  roomKey = key;
  roomKeyStr = k;
  kind = newKind;
  hostOnline = false;
  rev = 0;
  if (!relaySend({ t: 'join', room })) connectRelay();
}

function leaveRoom() {
  if (room) relaySend({ t: 'leave', room });
  room = null;
  roomKey = null;
  roomKeyStr = null;
  hostOnline = false;
}

function onRelay(m) {
  switch (m.t) {
    case 'joined':
      if (m.room === room) setHost(!!m.host);
      break;
    case 'host':
      if (m.room === room) setHost(!!m.online);
      break;
    case 'closed':
      if (m.room === room) onClosed();
      break;
    case 'msg':
      if (m.room === room && m.from === 'host' && typeof m.data === 'string') onPhoneMessage(m.room, m.data);
      break;
    case 'error':
      onRelayError(m);
      break;
    default:
  }
}

function setHost(on) {
  hostOnline = on;
  if (on) {
    // Điện thoại trả lời "hello" bằng toàn bộ kịch bản (state).
    sendToPhone({ type: 'hello', ...clientInfo() });
  } else if (pending.length) {
    pending.length = 0;
    clearTimeout(ackTimer);
    markDraftUnsent();
  }
  renderStatus();
}

function onRelayError(m) {
  if (m.room && m.room !== room) return;
  switch (m.code) {
    case 'host-offline':
      hostOnline = false;
      pending.length = 0;
      clearTimeout(ackTimer);
      markDraftUnsent();
      renderStatus();
      break;
    case 'room-full':
      showMessage(() => ({
        title: t('msg.roomFull.title'),
        text: t('msg.roomFull.text'),
        action: t('action.retry'), onAction: () => location.reload(),
      }));
      break;
    default:
      console.warn('relay', m.code);
  }
}

async function onPhoneMessage(r, data) {
  let msg;
  try { msg = await open(roomKey, r, data); } catch { return; }   // sai khóa hoặc bị sửa: bỏ qua
  if (r !== room || !msg || typeof msg !== 'object') return;
  switch (msg.type) {
    case 'state': onState(msg); break;
    case 'saved': onSaved(msg); break;
    case 'moved': onMoved(msg); break;
    default:
  }
}

// ───────────────────────── Cách 1: mã QR (mặc định) ─────────────────────────
/** Tạo cặp khóa tạm, hiện mã QR và chờ điện thoại quét. */
async function startQr() {
  stopQr();
  linked = false;
  editorLoaded = false;
  // Trang chủ mang đuôi ngôn ngữ (/vi, /en…); rời link riêng hoặc bỏ phần #… chứa khóa.
  if (location.pathname !== langPath(lang) || location.hash.includes('=')) history.replaceState(null, '', langPath(lang));
  const hostKey = randomKey();
  const k = randomKey();
  const id = await linkIdFor(hostKey);
  await enterRoom(id, k, 'qr');
  qrUrl = `${location.origin}/p/${id}#k=${k}&h=${hostKey}`;
  qrCreatedAt = Date.now();
  showPair();
}

function renderQr(url) {
  const box = $('qr');
  box.classList.remove('expired');
  box.dataset.url = url;   // cho kiểm thử tự động đọc nội dung mã QR
  if (window.qrcode) {
    const qr = window.qrcode(0, 'M');
    qr.addData(url);
    qr.make();
    box.innerHTML = qr.createSvgTag({ cellSize: 8, margin: 2, scalable: true });
  } else {
    box.textContent = url;
  }
}

function showPair() {
  waitingPhone = false;
  renderQr(qrUrl);
  $('qr-renew').hidden = true;
  $('qr-renew').onclick = renewQr;
  showView('view-pair');
  renderStatus();
  clearInterval(qrTicker);
  const tick = () => {
    const left = qrCreatedAt + QR_MS - Date.now();
    $('qr-progress').style.transform = `scaleX(${Math.max(0, Math.min(1, left / QR_MS))})`;
    if (left <= 0) {
      // Mã hết hạn: tự tạo mã mới khi người dùng đang xem trang; tab ẩn thì chờ quay lại.
      clearInterval(qrTicker); qrTicker = null;
      $('qr').classList.add('expired');
      if (document.visibilityState !== 'visible') {
        $('qr-expiry').textContent = t('qr.expired');
        $('qr-renew').hidden = false;
        return;
      }
      renewQr();
      return;
    }
    $('qr-expiry').textContent = t('qr.valid', { time: formatDuration(Math.ceil(left / 1000)) });
  };
  tick();
  qrTicker = setInterval(tick, 1000);
}

function stopQr() {
  clearInterval(qrTicker);
  qrTicker = null;
}

function renewQr() {
  $('qr-renew').hidden = true;
  $('qr-expiry').textContent = t('qr.creating');
  startQr().catch(() => {
    $('qr-expiry').textContent = t('qr.failed');
    $('qr-renew').hidden = false;
  });
}

// Quay lại tab khi mã QR đã hết hạn: tạo mã mới ngay.
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible' && !$('view-pair').hidden && !$('qr-renew').hidden) renewQr();
});

// ───────────────────────── Tin từ điện thoại ─────────────────────────
/** Toàn bộ kịch bản trên điện thoại. */
function onState(s) {
  rev = Number(s.rev) || 0;
  const wasLinked = linked;
  linked = s.linked === true;
  const server = cleanState(s);
  if (kind === 'qr' && !$('view-pair').hidden) {
    stopQr();
    toast(t('toast.paired'));
  }
  if (!editorLoaded) {
    loadEditor(server);
    renderStatus();
    return;
  }
  if (linked !== wasLinked) renderLinked();
  if (locked) return;
  // Máy này còn bản chưa gửi (mất mạng / điện thoại offline): gửi bản này lên thay vì nhận bản điện thoại.
  if (unsentDraftHere()) { save(); return; }
  applyRemote(server);
  renderStatus();
}

/** Điện thoại đã lưu bản vừa gửi. */
function onSaved(msg) {
  const ver = pending.shift();
  if (ver === undefined) return;
  rev = Number(msg.rev) || rev;
  clearTimeout(ackTimer);
  if (pending.length) armAckTimer();
  if (ver === editVer && saveTimer === null && pending.length === 0) saveDraft(true);
  lastSentAt = Date.now();
  renderSync();
}

/** Điện thoại đã lưu kịch bản và chuyển sang link riêng của nó. */
async function onMoved(msg) {
  const next = typeof msg.url === 'string' ? parseLink(msg.url) : null;
  if (!next || next.h) return;
  const d = readDraft();
  if (d && d.room === room) { d.room = next.room; d.linked = true; try { localStorage.setItem(LS_DRAFT, JSON.stringify(d)); } catch { /* bỏ qua */ } }
  history.replaceState(null, '', `/p/${next.room}#k=${next.k}`);
  linked = true;
  editorLoaded = false;
  locked = false;
  pending.length = 0;
  clearTimeout(ackTimer);
  await enterRoom(next.room, next.k, 'link');
  toast(t('toast.moved'), 6000);
}

/** Điện thoại đóng phòng: hủy kết nối, xóa kịch bản, hoặc tạo link mới cho kịch bản. */
function onClosed() {
  // kind 'link' = link riêng của kịch bản (kể cả khi vừa mở lại link đã thu hồi, chưa kịp nhận state).
  const wasLinked = linked || kind === 'link';
  const closedRoom = room;
  leaveRoom();
  setPill(null);
  const keep = hasContent();
  if (keep) saveDraft(false);
  if (wasLinked) {
    rememberClosed(closedRoom);
    showLinkRevoked(keep);
    return;
  }
  showMessage(() => ({
    title: t('msg.ended.title'),
    text: keep
      ? t('msg.ended.textKeep')
      : t('msg.ended.text'),
    action: t('action.repair'), onAction: () => newSession(false),
    action2: keep ? t('action.newScript') : null, onAction2: () => newSession(true),
  }));
}

function showLinkRevoked(keep) {
  showMessage(() => ({
    title: t('msg.revoked.title'),
    text: t('msg.revoked.text')
      + (keep ? ' ' + t('msg.revoked.keep') : ''),
    action: t('action.composeNew'), onAction: () => location.assign('/'),
  }));
}

/** Áp bản điện thoại vừa sửa. Trang đang có thay đổi chưa gửi thì giữ bản trang (lần gửi sau ghi đè). */
function applyRemote(server) {
  if (saveTimer !== null || pending.length > 0) return;
  const same = server.title === model.title.trim() && server.body === model.body && server.mode === model.mode
    && JSON.stringify(server.cards) === JSON.stringify(model.cards.map((c) => c.trim()).filter(Boolean));
  if (same) return;
  const body = $('body');
  const focused = document.activeElement === body;
  const s0 = body.selectionStart;
  const s1 = body.selectionEnd;
  Object.assign(model, server);
  if (document.activeElement !== $('title')) $('title').value = model.title;
  body.value = model.body;
  if (focused) body.setSelectionRange(Math.min(s0, body.value.length), Math.min(s1, body.value.length));
  renderMode();
  if (!$('cards').contains(document.activeElement)) renderCards();
  renderStats();
  saveDraft(true);
  toast(t('toast.updated'));
}

function renderLinked() {
  const on = linked && !!room;
  $('linked-card').hidden = !on;
  $('done').hidden = on;
  $('done-hint').hidden = on;
  if (on) { const url = `${location.origin}/p/${room}#k=${roomKeyStr}`; $('linked-url').textContent = url; $('linked-url').title = url; }
}

function newSession(clear) {
  if (clear) { clearDraft(); Object.assign(model, { title: '', body: '', cards: [], mode: 'TEXT' }); }
  showView('view-loading');
  startQr().catch(() => showMessage(() => ({ title: t('msg.qrFailed.title'), text: t('msg.qrFailed.text'), action: t('action.reload'), onAction: () => location.reload() })));
}

// ───────────────────────── Khởi động ─────────────────────────
async function boot() {
  connectRelay();
  const m = location.pathname.match(/^\/p\/([A-Za-z0-9_-]{22})\/?$/);
  if (m) {
    const { k, h } = parseFragment(location.hash);
    if (h) {
      showMessage(() => ({
        title: t('msg.forApp.title'),
        text: t('msg.forApp.text'),
        action: t('msg.forApp.action'), onAction: () => newSession(false),
      }));
      return;
    }
    if (!k) { showBadLink(); return; }
    if (readClosed().includes(m[1])) { showLinkRevoked(false); return; }
    await enterRoom(m[1], k, 'link');
    // Có bản nháp chưa gửi của link này: soạn tiếp ngay, gửi khi điện thoại kết nối.
    const d = unsentDraftHere();
    if (d) {
      linked = d.linked === true;
      loadEditor({ title: '', body: '', cards: [], mode: 'TEXT' });
      renderStatus();
    } else {
      showWaitingPhone();
    }
    return;
  }
  if (location.pathname.startsWith('/p/')) { showBadLink(); return; }
  await startQr();
}

function showBadLink() {
  showMessage(() => ({
    title: t('msg.badLink.title'),
    text: t('msg.badLink.text'),
    action: t('action.composeNew'), onAction: () => newSession(false),
  }));
}

// ───────────────────────── Trình soạn ─────────────────────────
function loadEditor(server) {
  editorLoaded = true;
  waitingPhone = false;
  const draft = readDraft();
  let restored = false;
  if (draft && !draft.sent && hasContent(draft)
      && (draft.room === room || (!hasContent(server) && !draft.linked && !linked))) {
    // Bản nháp chưa gửi (mất mạng, tải lại trang, hoặc ghép lại sau khi phiên cũ kết thúc).
    Object.assign(model, { title: draft.title || '', body: draft.body, cards: draft.cards, mode: draft.mode === 'CARDS' ? 'CARDS' : 'TEXT' });
    restored = true;
  } else {
    Object.assign(model, server);
  }
  $('title').value = model.title;
  $('body').value = model.body;
  setEditable(true);
  renderMode();
  renderCards();
  renderStats();
  renderLinked();
  showView('view-editor');
  if (restored) {
    toast(t('toast.restored'));
    onEdit();
  }
}

function setEditable(on) {
  locked = !on;
  $('title').disabled = !on;
  $('body').disabled = !on;
  $('done').disabled = !on;
  $('file').disabled = !on;
  $('add-card').disabled = !on;
  document.querySelectorAll('#cards .card-input, #cards button').forEach((el) => { el.disabled = !on; });
}

function renderMode() {
  const cards = model.mode === 'CARDS';
  $('tab-text').setAttribute('aria-pressed', String(!cards));
  $('tab-cards').setAttribute('aria-pressed', String(cards));
  $('pane-text').hidden = cards;
  $('pane-cards').hidden = !cards;
  $('split-cards').hidden = !(cards && model.cards.every((c) => !c.trim()) && model.body.trim());
  // Thẻ vẽ lúc đang ẩn thì chưa đo được chiều cao: đo lại khi hiện tab Thẻ.
  if (cards) fitAllCards();
}

function renderStats() {
  const text = model.mode === 'CARDS' ? model.cards.join(' ') : model.body;
  const words = wordCount(text);
  $('stat-words').textContent = fmtNumber(words);
  $('stat-time').textContent = formatDuration(words / WPM * 60);
  $('stat-time-label').textContent = t('stats.time', { wpm: fmtNumber(WPM) });
  const total = totalChars();
  const over = total > MAX_CHARS;
  $('limit').hidden = !over && total < MAX_CHARS * 0.9;
  $('limit').textContent = over
    ? t('limit.over', { n: fmtNumber(total), max: fmtNumber(MAX_CHARS) })
    : t('limit.count', { n: fmtNumber(total), max: fmtNumber(MAX_CHARS) });
}

const ICON_UP = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 15l6-6 6 6"/></svg>';
const ICON_DOWN = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9l6 6 6-6"/></svg>';
const ICON_DEL = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M5 7h14M10 11v6M14 11v6M6 7l1 12a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1l1-12M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>';

function renderCards(focusIndex = -1, caretEnd = true) {
  const list = $('cards');
  list.textContent = '';
  if (model.cards.length === 0) model.cards.push('');
  model.cards.forEach((text, i) => {
    const li = document.createElement('li');
    li.className = 'card-item';
    li.innerHTML = `
      <span class="card-no">${esc(t('card.no', { n: fmtNumber(i + 1) }))}</span>
      <textarea class="card-input" rows="1" maxlength="300" placeholder="${esc(t('card.placeholder'))}" aria-label="${esc(t('card.no', { n: fmtNumber(i + 1) }))}"></textarea>
      <span class="card-tools">
        <button type="button" class="icon-btn" data-act="up" aria-label="${esc(t('card.up', { n: fmtNumber(i + 1) }))}" ${i === 0 ? 'disabled' : ''}>${ICON_UP}</button>
        <button type="button" class="icon-btn" data-act="down" aria-label="${esc(t('card.down', { n: fmtNumber(i + 1) }))}" ${i === model.cards.length - 1 ? 'disabled' : ''}>${ICON_DOWN}</button>
        <button type="button" class="icon-btn" data-act="del" aria-label="${esc(t('card.delete', { n: fmtNumber(i + 1) }))}">${ICON_DEL}</button>
      </span>`;
    const input = li.querySelector('.card-input');
    input.value = text;
    input.dataset.index = String(i);
    li.querySelectorAll('button').forEach((b) => { b.dataset.index = String(i); });
    list.appendChild(li);
    fitCard(input);
  });
  if (locked) setEditable(false);
  if (focusIndex >= 0) {
    const input = list.querySelectorAll('.card-input')[focusIndex];
    if (input) {
      input.focus();
      const pos = caretEnd ? input.value.length : 0;
      input.setSelectionRange(pos, pos);
    }
  }
}

/** Ô thẻ tự cao theo nội dung để ý dài xuống dòng và hiện đủ (mỗi thẻ vẫn là một đoạn, Enter tách thẻ). */
function fitCard(el) {
  if (!el.offsetParent) return;   // đang ẩn: đo lại khi hiện (showView, renderMode)
  el.style.height = 'auto';
  el.style.height = `${el.scrollHeight}px`;
}
function fitAllCards() { document.querySelectorAll('#cards .card-input').forEach(fitCard); }

function insertCards(at, texts) {
  const space = MAX_CARDS - model.cards.length;
  if (space <= 0) { toast(t('cards.max', { max: fmtNumber(MAX_CARDS) })); return; }
  model.cards.splice(at, 0, ...texts.slice(0, space));
}

function onEdit() {
  editVer++;
  saveDraft(false);
  renderStats();
  renderSync();
  clearTimeout(saveTimer);
  saveTimer = setTimeout(save, SAVE_DEBOUNCE_MS);
}

function armAckTimer() {
  clearTimeout(ackTimer);
  ackTimer = setTimeout(() => {
    if (!pending.length) return;
    pending.length = 0;
    markDraftUnsent();
    renderSync();
    toast(t('toast.sendFailed'));
  }, ACK_TIMEOUT_MS);
}

/** Tự gửi sau 1 giây ngừng gõ. Điện thoại chưa kết nối thì giữ bản nháp, gửi khi điện thoại quay lại. */
async function save() {
  clearTimeout(saveTimer);
  saveTimer = null;
  if (!room || locked) return false;
  if (totalChars() > MAX_CHARS) { renderSync(); return false; }
  if (!wsOpen || !hostOnline) { markDraftUnsent(); renderSync(); return false; }
  const ver = editVer;
  pending.push(ver);
  armAckTimer();
  renderSync();
  const sent = await sendToPhone({
    type: 'edit',
    title: model.title.trim().slice(0, 120),
    body: model.body,
    cards: model.cards.map((c) => c.trim()).filter(Boolean),
    mode: model.mode,
    baseRev: rev,
  });
  if (!sent) {
    pending.splice(pending.indexOf(ver), 1);
    markDraftUnsent();
    renderSync();
    return false;
  }
  return true;
}

/** "Xong" (hoặc Ctrl+Enter): báo điện thoại là đã soạn xong. */
async function finish() {
  if (locked || finishing || !room) return;
  // Link riêng tự lưu; Ctrl + Enter chỉ gửi ngay.
  if (linked) { if (await save()) toast(t('toast.sent')); return; }
  if (!hasContent()) { toast(t('toast.empty')); return; }
  if (totalChars() > MAX_CHARS) { toast(t('toast.tooLong', { max: fmtNumber(MAX_CHARS) })); return; }
  if (!wsOpen || !hostOnline) { toast(t('toast.noPhone')); return; }
  finishing = true;
  $('done').disabled = true;
  const ok = await save() && await sendToPhone({ type: 'done' });
  finishing = false;
  if (ok) showDone();
  else if (!locked) $('done').disabled = false;
}

function showDone() {
  setEditable(false);
  clearTimeout(saveTimer);
  saveTimer = null;
  const words = wordCount(model.mode === 'CARDS' ? model.cards.join(' ') : model.body);
  showMessage(() => ({
    ok: true,
    title: t('msg.done.title'),
    text: t('msg.done.text', { title: model.title.trim() || t('editor.untitled'), words: fmtNumber(words) }),
  }));
  setPill('ok', t('pill.connected'));
}

/** "vài giây trước", "3 phút trước"… theo ngôn ngữ đang dùng. */
const relativeTime = (ms) => fmtAgo(Date.now() - ms);

function renderSync() {
  const el = $('sync');
  if ($('view-editor').hidden) { el.textContent = ''; return; }
  if (totalChars() > MAX_CHARS) { el.textContent = t('sync.tooLong', { max: fmtNumber(MAX_CHARS) }); return; }
  if (!navigator.onLine) { el.textContent = t('sync.offline'); return; }
  if (!wsOpen) { el.textContent = t('sync.reconnecting'); return; }
  if (!hostOnline) { el.textContent = t('sync.noPhone'); return; }
  if (pending.length > 0 || saveTimer !== null) { el.textContent = t('sync.sending'); return; }
  el.textContent = lastSentAt ? t('sync.sent', { time: relativeTime(lastSentAt) }) : '';
}

// ───────────────────────── Nhập tệp (.txt, .md, .docx) ─────────────────────────
function loadScript(src) {
  return new Promise((resolve, reject) => {
    const s = document.createElement('script');
    s.src = src; s.onload = resolve; s.onerror = reject;
    document.head.appendChild(s);
  });
}

async function readFileText(file) {
  const name = file.name.toLowerCase();
  if (file.size > MAX_FILE_BYTES) throw new Error(t('file.tooBig'));
  if (name.endsWith('.docx')) {
    if (!window.mammoth) await loadScript(MAMMOTH_URL);
    const { value } = await window.mammoth.extractRawText({ arrayBuffer: await file.arrayBuffer() });
    return value;
  }
  if (name.endsWith('.txt') || name.endsWith('.md') || file.type.startsWith('text/')) return file.text();
  if (name.endsWith('.doc')) throw new Error(t('file.oldDoc'));
  throw new Error(t('file.type'));
}

async function importFile(file) {
  if (!file || locked) return;
  try {
    const text = normalizeText(await readFileText(file)).trim();
    if (!text) { toast(t('file.empty')); return; }
    if (!model.title.trim()) {
      model.title = file.name.replace(/\.[^.]+$/, '').slice(0, 120);
      $('title').value = model.title;
    }
    if (model.mode === 'CARDS') {
      const lines = text.split('\n').map((l) => l.replace(/^\s*[-*•]\s*/, '').trim()).filter(Boolean);
      model.cards = model.cards.filter((c) => c.trim());
      insertCards(model.cards.length, lines);
      renderCards();
    } else {
      model.body = model.body.trim() ? `${model.body.trimEnd()}\n\n${text}` : text;
      $('body').value = model.body;
    }
    renderMode();
    onEdit();
    toast(t('file.read', { name: file.name }));
  } catch (e) {
    toast(e?.message || t('file.failed'));
  }
}

// ───────────────────────── Sự kiện ─────────────────────────
function bindEvents() {
  $('title').addEventListener('input', (e) => { model.title = e.target.value; onEdit(); });

  const body = $('body');
  body.addEventListener('input', () => { model.body = body.value; onEdit(); renderMode(); });
  body.addEventListener('paste', (e) => {
    const raw = e.clipboardData?.getData('text/plain');
    if (raw == null) return;
    e.preventDefault();
    body.setRangeText(normalizeText(raw), body.selectionStart, body.selectionEnd, 'end');
    model.body = body.value;
    onEdit();
  });

  const setMode = (mode) => {
    if (locked || model.mode === mode) return;
    model.mode = mode;
    renderMode();
    if (mode === 'CARDS') renderCards();
    onEdit();
  };
  $('tab-text').addEventListener('click', () => setMode('TEXT'));
  $('tab-cards').addEventListener('click', () => setMode('CARDS'));

  // Thẻ
  const list = $('cards');
  list.addEventListener('input', (e) => {
    const i = Number(e.target.dataset.index);
    if (Number.isNaN(i)) return;
    // Thẻ là một đoạn liền: nếu lọt ký tự xuống dòng (gõ tắt, kéo thả) thì đổi thành dấu cách.
    if (e.target.value.includes('\n')) {
      const pos = e.target.selectionStart;
      e.target.value = e.target.value.replace(/\r?\n/g, ' ');
      e.target.setSelectionRange(pos, pos);
    }
    model.cards[i] = e.target.value;
    fitCard(e.target);
    onEdit();
  });
  // Khung thẻ đổi độ rộng (xoay máy, kéo cửa sổ) hoặc font web tải xong thì số dòng mỗi thẻ đổi: đo lại.
  if ('ResizeObserver' in window) {
    let lastWidth = 0;
    new ResizeObserver(([e]) => {
      const w = Math.round(e.contentRect.width);
      if (w !== lastWidth) { lastWidth = w; fitAllCards(); }
    }).observe(list);
  } else {
    window.addEventListener('resize', fitAllCards);
  }
  document.fonts?.ready.then(fitAllCards);
  list.addEventListener('keydown', (e) => {
    if (!e.target.matches('.card-input')) return;
    const i = Number(e.target.dataset.index);
    if (e.key === 'Enter' && !e.ctrlKey && !e.metaKey && !e.isComposing) {
      e.preventDefault();
      const input = e.target;
      const before = input.value.slice(0, input.selectionStart);
      const after = input.value.slice(input.selectionEnd);
      model.cards[i] = before;
      insertCards(i + 1, [after]);
      renderCards(i + 1, false);
      onEdit();
    } else if (e.key === 'Backspace' && e.target.value === '' && model.cards.length > 1) {
      e.preventDefault();
      model.cards.splice(i, 1);
      renderCards(Math.max(0, i - 1));
      onEdit();
    }
  });
  list.addEventListener('paste', (e) => {
    if (!e.target.matches('.card-input')) return;
    const raw = e.clipboardData?.getData('text/plain') || '';
    const lines = normalizeText(raw).split('\n').map((l) => l.replace(/^\s*[-*•]\s*/, '').trim()).filter(Boolean);
    if (lines.length <= 1) return;   // một dòng: dán bình thường
    e.preventDefault();
    const i = Number(e.target.dataset.index);
    const input = e.target;
    const before = input.value.slice(0, input.selectionStart);
    const after = input.value.slice(input.selectionEnd);
    model.cards[i] = before + lines[0];
    const rest = lines.slice(1);
    if (after) rest[rest.length - 1] += after;
    insertCards(i + 1, rest);
    renderCards(i + rest.length);
    onEdit();
  });
  list.addEventListener('click', (e) => {
    const btn = e.target.closest('button[data-act]');
    if (!btn || locked) return;
    const i = Number(btn.dataset.index);
    const c = model.cards;
    if (btn.dataset.act === 'up' && i > 0) { [c[i - 1], c[i]] = [c[i], c[i - 1]]; renderCards(i - 1); }
    else if (btn.dataset.act === 'down' && i < c.length - 1) { [c[i + 1], c[i]] = [c[i], c[i + 1]]; renderCards(i + 1); }
    else if (btn.dataset.act === 'del') { c.splice(i, 1); renderCards(Math.min(i, c.length - 1)); }
    else return;
    onEdit();
  });
  $('add-card').addEventListener('click', () => {
    if (locked) return;
    const last = model.cards.length - 1;
    if (last >= 0 && !model.cards[last].trim()) { renderCards(last); return; }
    insertCards(model.cards.length, ['']);
    renderCards(model.cards.length - 1);
    onEdit();
  });
  $('split-cards').addEventListener('click', () => {
    // Tách theo đoạn; nếu chỉ có một đoạn thì tách theo câu.
    let parts = model.body.split(/\n\s*\n/).map((p) => p.replace(/\s+/g, ' ').trim()).filter(Boolean);
    if (parts.length <= 1) parts = model.body.split(/(?<=[.!?…])\s+|\n+/).map((p) => p.trim()).filter(Boolean);
    model.cards = [];
    insertCards(0, parts);
    renderCards(0);
    renderMode();
    onEdit();
  });

  // Tệp: chọn hoặc kéo thả
  $('file').addEventListener('change', (e) => { importFile(e.target.files?.[0]); e.target.value = ''; });
  const drop = $('drop');
  ['dragenter', 'dragover'].forEach((t) => drop.addEventListener(t, (e) => { e.preventDefault(); drop.classList.add('over'); }));
  ['dragleave', 'drop'].forEach((t) => drop.addEventListener(t, () => drop.classList.remove('over')));
  drop.addEventListener('drop', (e) => { e.preventDefault(); importFile(e.dataTransfer?.files?.[0]); });
  // Thả tệp vào ô soạn cũng được.
  ['body', 'cards'].forEach((id) => {
    $(id).addEventListener('dragover', (e) => { if (e.dataTransfer?.types?.includes('Files')) e.preventDefault(); });
    $(id).addEventListener('drop', (e) => {
      if (!e.dataTransfer?.files?.length) return;
      e.preventDefault();
      importFile(e.dataTransfer.files[0]);
    });
  });

  $('done').addEventListener('click', finish);
  $('linked-copy').addEventListener('click', async () => {
    const btn = $('linked-copy');
    try {
      await navigator.clipboard.writeText($('linked-url').textContent);
      // Phản hồi ngay trên nút: xanh + "Đã chép" trong 2 giây.
      btn.classList.add('done');
      btn.querySelector('.copy-label').textContent = t('copied');
      clearTimeout(btn.timer);
      btn.timer = setTimeout(() => { btn.classList.remove('done'); btn.querySelector('.copy-label').textContent = t('copy'); }, 2000);
    } catch { toast(t('copy.failed')); }
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && !$('view-editor').hidden) {
      e.preventDefault();
      finish();
    }
  });

  // Đổi ngôn ngữ ngay trên trang: chữ tĩnh đã được i18n.js gắn lại, ở đây vẽ lại phần do code tạo ra.
  window.addEventListener('langchange', () => {
    if (!$('view-message').hidden && lastMessage) renderMessage(lastMessage());
    if (editorLoaded && !$('cards').contains(document.activeElement)) renderCards();
    if (editorLoaded) renderStats();
    renderConnText();
    renderStatus();
  });

  // Mạng
  window.addEventListener('offline', renderStatus);
  window.addEventListener('online', () => {
    if (!wsOpen) { backoffMs = 1000; ws?.close(); connectRelay(); }
    renderStatus();
  });

  // Rời trang khi còn nội dung chưa gửi.
  window.addEventListener('beforeunload', (e) => {
    if (!$('view-editor').hidden && (pending.length > 0 || readDraft()?.sent === false)) {
      e.preventDefault();
      e.returnValue = '';
    }
  });

  setInterval(renderSync, 15000);
}

bindEvents();
boot().catch((e) => {
  console.warn('start', e);
  showMessage(() => ({
    title: t('msg.crypto.title'),
    text: t('msg.crypto.text'),
    action: t('action.reload'), onAction: () => location.reload(),
  }));
});
