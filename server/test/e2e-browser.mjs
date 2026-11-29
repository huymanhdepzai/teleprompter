// Kiểm thử đầu-cuối: trang web thật (Chrome headless) ↔ server chuyển tiếp ↔ "điện thoại giả" (Node).
// Chạy: npm run test:e2e   (đặt CHROME=<đường dẫn chrome> nếu Chrome không ở chỗ mặc định trên Windows)
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url));
const require = createRequire(path.join(here, '../package.json'));
const WebSocket = require('ws');
const { createRelay } = await import(pathToFileURL(path.join(here, '../src/relay.js')).href);
const L = await import(pathToFileURL(path.join(here, '../../web/public/link.js')).href);

const PORT = 3456;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const log = (...a) => console.log('•', ...a);
let failures = 0;
const check = (cond, label) => { console.log(cond ? '  ✓' : '  ✗', label); if (!cond) failures++; };

const relay = createRelay({ staticDir: path.join(here, '../../web/public'), allowLocalOrigins: true, heartbeatMs: 5000 });
await relay.listen(PORT, '127.0.0.1');

const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'tele-e2e-'));
const chrome = spawn(process.env.CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe', [
  '--headless=new', '--remote-debugging-port=9333', `--user-data-dir=${profile}`, '--no-first-run', '--disable-gpu', '--lang=vi', '--accept-lang=vi',
  `http://127.0.0.1:${PORT}/`,
], { stdio: 'ignore' });

// ── CDP ──
let target;
for (let i = 0; i < 50 && !target; i++) {
  await sleep(200);
  try { target = (await (await fetch('http://127.0.0.1:9333/json')).json()).find((t) => t.type === 'page'); } catch { /* chưa sẵn */ }
}
const cdp = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((r) => cdp.once('open', r));
let seq = 0;
const pendingCdp = new Map();
cdp.on('message', (raw) => { const m = JSON.parse(raw); if (m.id && pendingCdp.has(m.id)) { pendingCdp.get(m.id)(m); pendingCdp.delete(m.id); } });
const call = (method, params = {}) => new Promise((r) => { const id = ++seq; pendingCdp.set(id, r); cdp.send(JSON.stringify({ id, method, params })); });
const evalJs = async (expr) => (await call('Runtime.evaluate', { expression: expr, returnByValue: true, awaitPromise: true })).result?.result?.value;
const waitFor = async (expr, label, ms = 8000) => {
  const end = Date.now() + ms;
  while (Date.now() < end) { const v = await evalJs(expr); if (v) return v; await sleep(100); }
  check(false, `hết giờ chờ: ${label}`);
  return null;
};
const typeInto = async (sel, text) => { await evalJs(`document.querySelector(${JSON.stringify(sel)}).focus()`); await call('Input.insertText', { text }); };

// ── Điện thoại giả ──
function phoneConnect() {
  const ws = new WebSocket(`ws://127.0.0.1:${PORT}/ws`);
  const inbox = [];
  const waiters = [];
  ws.on('message', (raw) => {
    const m = JSON.parse(raw.toString());
    const i = waiters.findIndex((w) => w.pred(m));
    if (i >= 0) waiters.splice(i, 1)[0].res(m); else inbox.push(m);
  });
  const p = {
    ws,
    open: new Promise((r) => ws.once('open', r)),
    send: (o) => ws.send(JSON.stringify(o)),
    next: (pred, ms = 8000) => {
      const i = inbox.findIndex(pred);
      if (i >= 0) return Promise.resolve(inbox.splice(i, 1)[0]);
      return new Promise((res, rej) => { waiters.push({ pred, res }); setTimeout(() => rej(new Error('phone timeout')), ms); });
    },
  };
  return p;
}
async function nextWire(phone, room, keyStr, type) {
  const key = await L.importKey(keyStr);
  for (;;) {
    const m = await phone.next((x) => x.t === 'msg' && x.room === room);
    const w = await L.open(key, room, m.data);
    if (w.type === type) return { from: m.from, w };
  }
}
async function sendWire(phone, room, keyStr, obj, to) {
  const data = await L.seal(await L.importKey(keyStr), room, obj);
  phone.send(to ? { t: 'msg', room, to, data } : { t: 'msg', room, data });
}

try {
  log('A. Ghép bằng QR');
  const qrUrl = await waitFor(`document.getElementById('qr')?.dataset.url`, 'mã QR');
  const scanned = L.parseLink(qrUrl);
  check(!!scanned?.h && (await L.linkIdFor(scanned.h)) === scanned.room, 'QR chứa hostKey khớp linkId');
  let phone = phoneConnect(); await phone.open;
  phone.send({ t: 'host', room: scanned.room, key: scanned.h });
  const hello = await nextWire(phone, scanned.room, scanned.k, 'hello');
  check(hello.w.browser === 'Chrome' && hello.w.os === 'Windows' && !/trên/.test(hello.w.client), `trình duyệt chào: browser="${hello.w.browser}" os="${hello.w.os}" client="${hello.w.client}"`);
  await sendWire(phone, scanned.room, scanned.k, { type: 'state', title: '', body: '', cards: [], mode: 'TEXT', rev: 0, linked: false }, hello.from);
  await waitFor(`!document.getElementById('view-editor').hidden`, 'trình soạn hiện ra');
  check(true, 'trình soạn hiện ra sau khi điện thoại trả state');

  await typeInto('#title', 'Live tối nay');
  await typeInto('#body', 'Chào cả nhà, giá chỉ [GIÁ].');
  let edit = await nextWire(phone, scanned.room, scanned.k, 'edit');
  while (!edit.w.body.includes('[GIÁ]')) edit = await nextWire(phone, scanned.room, scanned.k, 'edit');
  check(edit.w.body === 'Chào cả nhà, giá chỉ [GIÁ].' && edit.w.title === 'Live tối nay', 'điện thoại nhận bản sửa (gộp gõ ~1 giây)');
  await sendWire(phone, scanned.room, scanned.k, { type: 'saved', rev: 1 }, edit.from);
  check(!!await waitFor(`document.getElementById('sync').textContent.includes('Đã sang điện thoại')`, 'báo đã gửi'), 'trang báo "Đã sang điện thoại ✓"');

  log('B. Dùng kịch bản này → link riêng');
  const permHost = L.randomKey(); const permK = L.randomKey(); const perm = await L.linkIdFor(permHost);
  phone.send({ t: 'host', room: perm, key: permHost });
  await phone.next((m) => m.t === 'hosted' && m.room === perm);
  await sendWire(phone, scanned.room, scanned.k, { type: 'moved', url: `https://teleppapp.com/p/${perm}#k=${permK}` });
  const hello2 = await nextWire(phone, perm, permK, 'hello');
  check(true, 'trình duyệt vào link riêng và chào lại');
  phone.send({ t: 'unhost', room: scanned.room });
  await sendWire(phone, perm, permK, { type: 'state', title: 'Live tối nay', body: 'Chào cả nhà, giá chỉ [GIÁ].', cards: [], mode: 'TEXT', rev: 100, linked: true }, hello2.from);
  check(await waitFor(`location.pathname === '/p/${perm}' && location.hash === '#k=${permK}'`, 'đổi URL'), 'thanh địa chỉ đổi sang link riêng');
  check(await waitFor(`!document.getElementById('linked-card').hidden`, 'thẻ link riêng'), 'hiện thẻ "Link riêng của kịch bản này"');

  log('C. Điện thoại sửa → trang tự cập nhật');
  await sendWire(phone, perm, permK, { type: 'state', title: 'Live tối nay', body: 'Giá mới: 199k', cards: [], mode: 'TEXT', rev: 101, linked: true }, hello2.from);
  check(await waitFor(`document.getElementById('body').value === 'Giá mới: 199k'`, 'nội dung mới'), 'ô soạn hiện bản điện thoại vừa sửa');

  log('D. Điện thoại offline → nháp giữ lại, có mạng thì tự gửi');
  phone.ws.close();
  check(await waitFor(`document.getElementById('pill-text').textContent.includes('chưa mở app')`, 'báo điện thoại offline'), 'trang báo "Điện thoại chưa mở app"');
  await evalJs(`(() => { const b = document.getElementById('body'); b.focus(); b.setSelectionRange(b.value.length, b.value.length); })()`);
  await call('Input.insertText', { text: ' – tặng quà' });
  check(await waitFor(`document.getElementById('sync').textContent.startsWith('Chưa gửi')`, 'báo chưa gửi'), 'trang báo "Chưa gửi – mở app trên điện thoại"');
  phone = phoneConnect(); await phone.open;
  phone.send({ t: 'host', room: perm, key: permHost });
  const hello3 = await nextWire(phone, perm, permK, 'hello');
  await sendWire(phone, perm, permK, { type: 'state', title: 'Live tối nay', body: 'Giá mới: 199k', cards: [], mode: 'TEXT', rev: 101, linked: true }, hello3.from);
  const edit3 = await nextWire(phone, perm, permK, 'edit');
  check(edit3.w.body === 'Giá mới: 199k – tặng quà', `bản nháp được gửi khi điện thoại quay lại: "${edit3.w.body}"`);
  await sendWire(phone, perm, permK, { type: 'saved', rev: 102 }, edit3.from);

  log('E. Tải lại trang (link riêng) → lấy lại nội dung từ điện thoại');
  await call('Page.reload');
  const hello4 = await nextWire(phone, perm, permK, 'hello');
  await sendWire(phone, perm, permK, { type: 'state', title: 'Live tối nay', body: 'Giá mới: 199k – tặng quà', cards: ['Ý 1', 'Ý 2'], mode: 'CARDS', rev: 102, linked: true }, hello4.from);
  check(await waitFor(`document.getElementById('tab-cards').getAttribute('aria-pressed') === 'true' && document.querySelectorAll('#cards .card-input').length === 2`, 'tab Thẻ'), 'sau khi tải lại: hiện đúng 2 thẻ từ điện thoại');

  log('F. Tạo link mới (thu hồi) → trang báo link hết tác dụng');
  phone.send({ t: 'unhost', room: perm, kick: true });
  check(await waitFor(`document.getElementById('msg-title').textContent.includes('không còn dùng được') && !document.getElementById('view-message').hidden`, 'thông báo thu hồi'), 'trang báo "Link này không còn dùng được"');
  const permUrl = `http://127.0.0.1:${PORT}/p/${perm}#k=${permK}`;
  const revokedShown = `document.getElementById('msg-title').textContent.includes('không còn dùng được') && !document.getElementById('view-message').hidden`;
  // Đang ở đúng URL này nên tải lại trang để mở lại link như người dùng.
  await call('Page.reload'); await sleep(500);
  check(await waitFor(revokedShown, 'mở lại link cũ'), 'mở lại link đã thu hồi: báo "không còn dùng được", không phải "Đang chờ điện thoại"');
  // Trình duyệt chưa từng thấy link này (không có dấu trong localStorage): server báo closed.
  await evalJs(`localStorage.clear()`);
  await call('Page.reload'); await sleep(500);
  check(await waitFor(revokedShown, 'server báo thu hồi'), 'máy khác mở link đã thu hồi: server báo "không còn dùng được"');

  log('G. Link thiếu khóa / mã QR mở bằng trình duyệt');
  await call('Page.navigate', { url: `http://127.0.0.1:${PORT}/p/${perm}` });
  check(await waitFor(`document.getElementById('msg-title').textContent.includes('Link không đầy đủ')`, 'link thiếu khóa'), 'link thiếu phần #k báo "Link không đầy đủ"');
  await call('Page.navigate', { url: qrUrl.replace('https://teleppapp.com', `http://127.0.0.1:${PORT}`) });
  check(await waitFor(`document.getElementById('msg-title').textContent.includes('dành cho app')`, 'mã cho app'), 'mở link mã QR bằng trình duyệt báo "Mã này dành cho app"');
  phone.ws.close();

  log('H. Đa ngôn ngữ (22 ngôn ngữ giống app)');
  const base = `http://127.0.0.1:${PORT}`;
  await call('Page.navigate', { url: `${base}/?lang=en` });
  check(await waitFor(`document.documentElement.lang === 'en' && document.getElementById('qr-title').textContent === 'Scan with the app' && document.getElementById('qr-expiry').textContent.startsWith('Code valid')`, 'tiếng Anh'),
    '?lang=en: trang chờ hiện tiếng Anh (cả chữ tĩnh lẫn đồng hồ mã QR)');
  check(await evalJs(`document.querySelector('.qr-path b').textContent === 'New script'`), 'tên nút trong app lấy đúng từ strings.xml của app (New script)');
  await call('Page.navigate', { url: `${base}/?lang=ar` });
  check(await waitFor(`document.documentElement.dir === 'rtl' && document.documentElement.lang === 'ar'`, 'tiếng Ả Rập'), '?lang=ar: trang chuyển sang chiều phải sang trái');
  await call('Page.navigate', { url: `${base}/p/${perm}#k=${permK}&lang=zh-TW` });
  check(await waitFor(`document.documentElement.lang === 'zh-TW' && document.getElementById('msg-title').textContent === '這個連結已無法使用'`, 'link từ app có lang'),
    'link từ app kèm &lang=zh-TW: báo lỗi bằng tiếng Trung phồn thể');
  // Đường dẫn theo ngôn ngữ.
  await call('Page.navigate', { url: `${base}/` });
  check(await waitFor(`location.pathname === '/vi' && document.documentElement.lang === 'vi'`, 'tự chọn ngôn ngữ'), 'mở "/": tự chọn theo trình duyệt và đổi địa chỉ sang /vi');
  await call('Page.navigate', { url: `${base}/ko` });
  check(await waitFor(`location.pathname === '/ko' && document.documentElement.lang === 'ko'`, '/ko'), 'mở /ko: hiện tiếng Hàn');
  await call('Page.navigate', { url: `${base}/zh-TW` });
  check(await waitFor(`location.pathname === '/zh-tw' && document.documentElement.lang === 'zh-TW'`, '/zh-TW'), 'mở /zh-TW: đổi về /zh-tw, tiếng Trung phồn thể');
  // Đổi ngôn ngữ bằng bảng chọn: chữ và địa chỉ đổi ngay, không tải lại trang.
  await call('Page.navigate', { url: `${base}/vi` });
  await waitFor(`document.querySelectorAll('#lang-list a').length === 22 && document.getElementById('qr-title').textContent === 'Quét mã bằng app'`, 'tiếng Việt');
  await evalJs(`window.__noReload = 1; document.getElementById('lang-button').click()`);
  check(await evalJs(`!document.getElementById('lang-panel').hidden && document.querySelector('#lang-list [aria-current]').dataset.lang === 'vi'`), 'bấm nút ngôn ngữ: mở bảng, đánh dấu ngôn ngữ đang dùng');
  await evalJs(`document.querySelector('#lang-list a[data-lang="ja"]').click()`);
  check(await waitFor(`document.getElementById('qr-title').textContent === 'アプリで読み取る' && location.pathname === '/ja' && window.__noReload === 1 && document.getElementById('lang-panel').hidden`, 'đổi sang tiếng Nhật'),
    'chọn 日本語: chữ đổi ngay, địa chỉ thành /ja, không tải lại trang');
  check(await evalJs(`localStorage.getItem('tele.lang') === 'ja'`), 'lựa chọn ngôn ngữ được nhớ cho lần sau');
  await call('Page.navigate', { url: `${base}/` });
  check(await waitFor(`location.pathname === '/ja'`, 'nhớ lựa chọn'), 'mở lại "/": vào thẳng ngôn ngữ đã chọn');
} catch (e) {
  console.log('LỖI', e);
  failures++;
} finally {
  cdp.close();
  chrome.kill();
  await relay.close();
  console.log(failures ? `\n${failures} kiểm tra KHÔNG đạt` : '\nTất cả kiểm tra đạt');
  process.exit(failures ? 1 : 0);
}
