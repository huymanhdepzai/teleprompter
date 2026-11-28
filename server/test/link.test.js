// Kiểm thử web/public/link.js (mã hóa đầu cuối) và luồng ghép QR → link riêng qua server chuyển tiếp.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import WebSocket from 'ws';
import { createRelay, linkIdFor as serverLinkId } from '../src/relay.js';
import {
  randomKey, linkIdFor, importKey, seal, open, parseFragment, parseLink, b64uDecode, b64uEncode,
} from '../../web/public/link.js';

// Bộ số mẫu dùng chung với app Android (WebCryptoTest.kt): đổi ở đây thì đổi cả bên đó.
export const VECTOR = {
  hostKey: 'AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8',
  key: 'ICEiIyQlJicoKSorLC0uLzAxMjM0NTY3ODk6Ozw9Pj8',
  iv: 'QEFCQ0RFRkdISUpL',
  plain: '{"type":"edit","title":"Giá [GIÁ]","body":"Chào cả nhà 👋","cards":[],"mode":"TEXT","baseRev":7}',
};

test('linkIdFor của web khớp server', async () => {
  for (let i = 0; i < 5; i++) {
    const k = randomKey();
    assert.match(k, /^[A-Za-z0-9_-]{43}$/);
    assert.equal(await linkIdFor(k), serverLinkId(k));
  }
});

test('seal/open hai chiều, sai phòng hoặc sai khóa thì không mở được', async () => {
  const key = await importKey(randomKey());
  const data = await seal(key, 'room-A', { type: 'hello', client: 'Chrome trên Windows' });
  assert.deepEqual(await open(key, 'room-A', data), { type: 'hello', client: 'Chrome trên Windows' });
  await assert.rejects(open(key, 'room-B', data));
  await assert.rejects(open(await importKey(randomKey()), 'room-A', data));
  const bytes = b64uDecode(data);
  bytes[bytes.length - 1] ^= 1;
  await assert.rejects(open(key, 'room-A', b64uEncode(bytes)));
});

test('nội dung lớn (50.000 ký tự tiếng Việt) mã hóa được', async () => {
  const key = await importKey(randomKey());
  const body = 'Chào cả nhà, giá chỉ [GIÁ]. '.repeat(1800).slice(0, 50000);
  const data = await seal(key, 'r', { type: 'edit', body });
  assert.equal((await open(key, 'r', data)).body, body);
});

test('bộ số mẫu cho app Android', async () => {
  const room = await linkIdFor(VECTOR.hostKey);
  const key = await importKey(VECTOR.key);
  const data = await seal(key, room, JSON.parse(VECTOR.plain), b64uDecode(VECTOR.iv));
  // In ra để chép sang WebCryptoTest.kt khi đổi bộ số mẫu.
  console.log(`# vector room=${room} data=${data}`);
  assert.deepEqual(await open(key, room, data), JSON.parse(VECTOR.plain));
});

test('parseFragment / parseLink', () => {
  const k = randomKey();
  const h = randomKey();
  assert.deepEqual(parseFragment(`#k=${k}&h=${h}`), { k, h });
  assert.deepEqual(parseFragment('#k=ngan'), { k: null, h: null });
  const id = 'A'.repeat(22);
  assert.deepEqual(parseLink(`https://teleppapp.com/p/${id}#k=${k}`), { room: id, k, h: null });
  assert.equal(parseLink(`https://teleppapp.com/p/${id}`), null);
  assert.equal(parseLink(`https://teleppapp.com/x/${id}#k=${k}`), null);
});

// ───────── Luồng đầy đủ qua server: QR → soạn → Dùng kịch bản này → link riêng ─────────

let relay;
let url;
before(async () => {
  relay = createRelay({ allowedOrigins: [], maxConnsPerIp: 1000, joinsPerIpPerMinute: 10_000 });
  const a = await relay.listen(0, '127.0.0.1');
  url = `ws://127.0.0.1:${a.port}/ws`;
});
after(() => relay.close());

function client() {
  return new Promise((resolve) => {
    const ws = new WebSocket(url);
    const inbox = [];
    const waiters = [];
    ws.on('message', (raw) => {
      const m = JSON.parse(raw.toString());
      const i = waiters.findIndex((w) => w.pred(m));
      if (i >= 0) waiters.splice(i, 1)[0].resolve(m); else inbox.push(m);
    });
    ws.once('open', () => resolve({
      send: (o) => ws.send(JSON.stringify(o)),
      next: (pred) => {
        const i = inbox.findIndex(pred);
        if (i >= 0) return Promise.resolve(inbox.splice(i, 1)[0]);
        return new Promise((res, rej) => { waiters.push({ pred, resolve: res }); setTimeout(() => rej(new Error('timeout')), 2000); });
      },
      close: () => ws.close(),
    }));
  });
}

test('QR → soạn → Dùng kịch bản này → trình duyệt chuyển sang link riêng', async () => {
  // Trình duyệt tạo mã QR.
  const qrHost = randomKey();
  const qrK = randomKey();
  const qrRoom = await linkIdFor(qrHost);
  const qrKey = await importKey(qrK);
  const browser = await client();
  browser.send({ t: 'join', room: qrRoom });
  assert.equal((await browser.next((m) => m.t === 'joined')).host, false);

  // Điện thoại quét QR: đọc h, k từ link rồi làm host.
  const scanned = parseLink(`https://teleppapp.com/p/${qrRoom}#k=${qrK}&h=${qrHost}`);
  assert.equal(await linkIdFor(scanned.h), scanned.room);
  const phone = await client();
  phone.send({ t: 'host', room: scanned.room, key: scanned.h });
  const hosted = await phone.next((m) => m.t === 'hosted');
  assert.equal(hosted.guests.length, 1);
  await browser.next((m) => m.t === 'host' && m.online);

  // Trình duyệt chào, điện thoại trả state rỗng.
  browser.send({ t: 'msg', room: qrRoom, data: await seal(qrKey, qrRoom, { type: 'hello', client: 'Chrome trên Windows' }) });
  const hello = await phone.next((m) => m.t === 'msg');
  assert.equal((await open(qrKey, qrRoom, hello.data)).client, 'Chrome trên Windows');
  phone.send({ t: 'msg', room: qrRoom, to: hello.from, data: await seal(qrKey, qrRoom, { type: 'state', title: '', body: '', cards: [], mode: 'TEXT', rev: 0, linked: false }) });
  assert.equal((await open(qrKey, qrRoom, (await browser.next((m) => m.t === 'msg')).data)).type, 'state');

  // Trình duyệt gửi bản sửa, điện thoại xác nhận.
  browser.send({ t: 'msg', room: qrRoom, data: await seal(qrKey, qrRoom, { type: 'edit', title: 'Live tối nay', body: 'Chào cả nhà', cards: [], mode: 'TEXT', baseRev: 0 }) });
  const edit = await open(qrKey, qrRoom, (await phone.next((m) => m.t === 'msg')).data);
  assert.equal(edit.body, 'Chào cả nhà');
  phone.send({ t: 'msg', room: qrRoom, to: hello.from, data: await seal(qrKey, qrRoom, { type: 'saved', rev: 1 }) });
  assert.equal((await open(qrKey, qrRoom, (await browser.next((m) => m.t === 'msg')).data)).rev, 1);

  // "Dùng kịch bản này": điện thoại tạo link riêng, gửi moved, rời phòng tạm.
  const permHost = randomKey();
  const permK = randomKey();
  const permRoom = await linkIdFor(permHost);
  phone.send({ t: 'host', room: permRoom, key: permHost });
  await phone.next((m) => m.t === 'hosted' && m.room === permRoom);
  phone.send({ t: 'msg', room: qrRoom, data: await seal(qrKey, qrRoom, { type: 'moved', url: `https://teleppapp.com/p/${permRoom}#k=${permK}` }) });
  const moved = await open(qrKey, qrRoom, (await browser.next((m) => m.t === 'msg')).data);
  const next = parseLink(moved.url);
  assert.equal(next.room, permRoom);
  assert.equal(next.h, null);

  browser.send({ t: 'leave', room: qrRoom });
  browser.send({ t: 'join', room: permRoom });
  assert.equal((await browser.next((m) => m.t === 'joined' && m.room === permRoom)).host, true);
  phone.send({ t: 'unhost', room: qrRoom });

  // Link riêng: nội dung mã hóa bằng khóa mới, khóa cũ không mở được.
  const permKey = await importKey(permK);
  browser.send({ t: 'msg', room: permRoom, data: await seal(permKey, permRoom, { type: 'hello', client: 'x' }) });
  const m2 = await phone.next((m) => m.t === 'msg' && m.room === permRoom);
  assert.equal((await open(permKey, permRoom, m2.data)).type, 'hello');
  await assert.rejects(open(qrKey, permRoom, m2.data));

  browser.close();
  phone.close();
});
