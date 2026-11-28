import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import WebSocket from 'ws';
import { createRelay, linkIdFor } from '../src/relay.js';

let relay;
let base;

before(async () => {
  relay = createRelay({
    allowedOrigins: ['https://teleppapp.com'],
    maxGuestsPerRoom: 2,
    maxConnsPerIp: 1000,
    joinsPerIpPerMinute: 10_000,
    maxPayload: 64 * 1024,
  });
  const addr = await relay.listen(0, '127.0.0.1');
  base = `127.0.0.1:${addr.port}`;
});

after(() => relay.close());

const newHostKey = () => crypto.randomBytes(32).toString('base64url');
const newLink = () => { const key = newHostKey(); return { key, room: linkIdFor(key) }; };

/** Client thử: hàng đợi tin nhận được, next(pred) lấy tin đầu tiên khớp. */
function connect(headers = {}, path = '/ws') {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(`ws://${base}${path}`, { headers });
    const inbox = [];
    const waiters = [];
    ws.on('message', (raw) => {
      const m = JSON.parse(raw.toString());
      const i = waiters.findIndex((w) => w.pred(m));
      if (i >= 0) { const [w] = waiters.splice(i, 1); clearTimeout(w.timer); w.resolve(m); } else inbox.push(m);
    });
    const c = {
      ws,
      send: (o) => ws.send(typeof o === 'string' ? o : JSON.stringify(o)),
      next(pred = () => true, ms = 2000) {
        const i = inbox.findIndex(pred);
        if (i >= 0) return Promise.resolve(inbox.splice(i, 1)[0]);
        return new Promise((res, rej) => {
          const w = { pred, resolve: res, timer: setTimeout(() => { waiters.splice(waiters.indexOf(w), 1); rej(new Error('timeout chờ tin')); }, ms) };
          waiters.push(w);
        });
      },
      /** Không có tin nào khớp trong ms mili giây. */
      async none(pred = () => true, ms = 150) {
        await new Promise((r) => setTimeout(r, ms));
        assert.equal(inbox.filter(pred).length, 0, `có tin không mong đợi: ${JSON.stringify(inbox.filter(pred))}`);
      },
      closed: () => new Promise((r) => (ws.readyState === WebSocket.CLOSED ? r() : ws.once('close', (code) => r(code)))),
      close: () => ws.close(),
    };
    ws.once('open', () => resolve(c));
    ws.once('unexpected-response', (_req, res) => reject(Object.assign(new Error('upgrade bị từ chối'), { status: res.statusCode })));
    ws.once('error', reject);
  });
}

const is = (t, extra = {}) => (m) => m.t === t && Object.entries(extra).every(([k, v]) => m[k] === v);

test('healthz trả số phòng, không trả linkId', async () => {
  const res = await fetch(`http://${base}/healthz`);
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.equal(typeof body.rooms, 'number');
});

test('đường dẫn khác /ws bị từ chối', async () => {
  await assert.rejects(connect({}, '/other'), (e) => e.status === 404);
});

test('Origin lạ bị từ chối; không có Origin (app) và Origin đúng được nhận', async () => {
  await assert.rejects(connect({ Origin: 'https://evil.example' }), (e) => e.status === 403);
  const app = await connect();
  const web = await connect({ Origin: 'https://teleppapp.com' });
  app.close(); web.close();
});

test('linkIdFor ổn định, 22 ký tự base64url', () => {
  const key = 'A'.repeat(43);
  assert.equal(linkIdFor(key), linkIdFor(key));
  assert.match(linkIdFor(key), /^[A-Za-z0-9_-]{22}$/);
});

test('host sai khóa bị từ chối, không chiếm được phòng', async () => {
  const { room } = newLink();
  const c = await connect();
  c.send({ t: 'host', room, key: newHostKey() });
  assert.deepEqual(await c.next(), { t: 'error', code: 'bad-key', room });
  c.send({ t: 'host', room: 'ngan', key: newHostKey() });
  assert.equal((await c.next()).code, 'bad-room');
  c.close();
});

test('trình duyệt vào trước, điện thoại vào sau: báo online và chuyển tin hai chiều', async () => {
  const { key, room } = newLink();
  const web = await connect({ Origin: 'https://teleppapp.com' });
  web.send({ t: 'join', room });
  const joined = await web.next(is('joined'));
  assert.equal(joined.host, false);

  // Điện thoại chưa online: tin của trình duyệt bị báo lỗi để giữ nháp.
  web.send({ t: 'msg', room, data: 'nhap' });
  assert.deepEqual(await web.next(is('error')), { t: 'error', code: 'host-offline', room });

  const phone = await connect();
  phone.send({ t: 'host', room, key });
  const hosted = await phone.next(is('hosted'));
  assert.deepEqual(hosted.guests, [joined.guest]);
  assert.deepEqual(await web.next(is('host')), { t: 'host', room, online: true });

  web.send({ t: 'msg', room, data: 'ciphertext-1' });
  assert.deepEqual(await phone.next(is('msg')), { t: 'msg', room, from: joined.guest, data: 'ciphertext-1' });

  phone.send({ t: 'msg', room, data: 'state-1' });
  assert.deepEqual(await web.next(is('msg')), { t: 'msg', room, from: 'host', data: 'state-1' });

  phone.close();
  assert.deepEqual(await web.next(is('host')), { t: 'host', room, online: false });
  web.close();
});

test('điện thoại gửi riêng cho một trình duyệt hoặc cho tất cả', async () => {
  const { key, room } = newLink();
  const phone = await connect();
  phone.send({ t: 'host', room, key });
  await phone.next(is('hosted'));

  const a = await connect();
  const b = await connect();
  a.send({ t: 'join', room });
  b.send({ t: 'join', room });
  const ga = (await a.next(is('joined'))).guest;
  await b.next(is('joined'));
  assert.equal((await phone.next(is('guest'))).t, 'guest');
  await phone.next(is('guest'));

  phone.send({ t: 'msg', room, to: ga, data: 'chi-a' });
  assert.equal((await a.next(is('msg'))).data, 'chi-a');
  await b.none(is('msg'));

  phone.send({ t: 'msg', room, data: 'tat-ca' });
  assert.equal((await a.next(is('msg'))).data, 'tat-ca');
  assert.equal((await b.next(is('msg'))).data, 'tat-ca');

  phone.send({ t: 'msg', room, to: 'khong-co', data: 'x' });
  assert.equal((await phone.next(is('error'))).code, 'no-guest');

  a.close();
  assert.deepEqual(await phone.next(is('guest-left')), { t: 'guest-left', room, guest: ga });
  b.close(); phone.close();
});

test('phòng đầy thì trình duyệt thứ ba bị từ chối', async () => {
  const { room } = newLink();
  const a = await connect(); const b = await connect(); const c = await connect();
  a.send({ t: 'join', room }); await a.next(is('joined'));
  b.send({ t: 'join', room }); await b.next(is('joined'));
  c.send({ t: 'join', room });
  assert.deepEqual(await c.next(), { t: 'error', code: 'room-full', room });
  a.close(); b.close(); c.close();
});

test('kết nối mới của điện thoại thay kết nối cũ', async () => {
  const { key, room } = newLink();
  const web = await connect();
  web.send({ t: 'join', room }); await web.next(is('joined'));

  const old = await connect();
  old.send({ t: 'host', room, key }); await old.next(is('hosted'));
  await web.next(is('host', { online: true }));

  const fresh = await connect();
  fresh.send({ t: 'host', room, key }); await fresh.next(is('hosted'));
  assert.deepEqual(await old.next(is('unhosted')), { t: 'unhosted', room, reason: 'replaced' });
  // Không báo offline/online thừa cho trình duyệt.
  await web.none(is('host'));

  // Kết nối cũ đóng không làm phòng mất host.
  old.close(); await old.closed();
  await web.none(is('host'));
  web.send({ t: 'msg', room, data: 'van-toi' });
  assert.equal((await fresh.next(is('msg'))).data, 'van-toi');
  web.close(); fresh.close();
});

test('host nhiều phòng trong một tin; thu hồi link đuổi trình duyệt ra', async () => {
  const l1 = newLink(); const l2 = newLink();
  const phone = await connect();
  phone.send({ t: 'host', rooms: [{ room: l1.room, key: l1.key }, { room: l2.room, key: l2.key }] });
  await phone.next(is('hosted', { room: l1.room }));
  await phone.next(is('hosted', { room: l2.room }));

  const web = await connect();
  web.send({ t: 'join', room: l1.room }); await web.next(is('joined'));

  phone.send({ t: 'unhost', room: l1.room, kick: true });
  assert.deepEqual(await web.next(is('closed')), { t: 'closed', room: l1.room });
  assert.deepEqual(await phone.next(is('unhosted')), { t: 'unhosted', room: l1.room, reason: 'request' });

  // Trình duyệt bị đuổi không gửi được nữa.
  web.send({ t: 'msg', room: l1.room, data: 'x' });
  assert.equal((await web.next(is('error'))).code, 'not-member');
  web.close(); phone.close();
});

test('mở lại link đã thu hồi thì nhận closed ngay, không phải chờ điện thoại', async () => {
  const { key, room } = newLink();
  const phone = await connect();
  phone.send({ t: 'host', room, key }); await phone.next(is('hosted'));
  const web = await connect();
  web.send({ t: 'join', room }); await web.next(is('joined'));
  phone.send({ t: 'unhost', room, kick: true });
  await web.next(is('closed'));
  web.close();

  // Mở lại link cũ (cả khi điện thoại đã offline): báo closed, không vào phòng.
  phone.close(); await phone.closed();
  const again = await connect();
  again.send({ t: 'join', room });
  assert.deepEqual(await again.next(), { t: 'closed', room });
  again.send({ t: 'msg', room, data: 'x' });
  assert.equal((await again.next(is('error'))).code, 'not-member');

  // Chủ phòng thật (đúng khóa) host lại thì link dùng được lại.
  const phone2 = await connect();
  phone2.send({ t: 'host', room, key }); await phone2.next(is('hosted'));
  again.send({ t: 'join', room });
  assert.equal((await again.next(is('joined'))).host, true);
  again.close(); phone2.close();
});

test('điện thoại thôi host không kèm kick thì link vẫn chờ điện thoại', async () => {
  const { key, room } = newLink();
  const phone = await connect();
  phone.send({ t: 'host', room, key }); await phone.next(is('hosted'));
  phone.send({ t: 'unhost', room }); await phone.next(is('unhosted'));
  const web = await connect();
  web.send({ t: 'join', room });
  assert.equal((await web.next(is('joined'))).host, false);
  web.close(); phone.close();
});

test('người lạ không gửi được vào phòng mình chưa join', async () => {
  const { key, room } = newLink();
  const phone = await connect();
  phone.send({ t: 'host', room, key }); await phone.next(is('hosted'));
  const stranger = await connect();
  stranger.send({ t: 'msg', room, data: 'x' });
  assert.equal((await stranger.next(is('error'))).code, 'not-member');
  await phone.none(is('msg'));
  stranger.close(); phone.close();
});

test('tin hỏng, loại lạ, binary đều báo bad-message', async () => {
  const c = await connect();
  c.send('khong phai json');
  assert.equal((await c.next()).code, 'bad-message');
  c.send({ t: 'la' });
  assert.equal((await c.next()).code, 'bad-message');
  c.ws.send(Buffer.from([1, 2, 3]), { binary: true });
  assert.equal((await c.next()).code, 'bad-message');
  c.close();
});

test('tin quá lớn làm đóng kết nối (1009)', async () => {
  const c = await connect();
  c.send({ t: 'msg', room: 'x', data: 'a'.repeat(70 * 1024) });
  assert.equal(await c.closed(), 1009);
});

test('gửi quá nhanh bị báo rate-limited', async () => {
  const c = await connect();
  for (let i = 0; i < 80; i++) c.send({ t: 'leave', room: 'x' });
  await c.next(is('error', { code: 'rate-limited' }));
  c.close();
});

test('dọn phòng khi mọi người rời đi', async () => {
  const before = relay.stats().rooms;
  const { key, room } = newLink();
  const phone = await connect();
  phone.send({ t: 'host', room, key }); await phone.next(is('hosted'));
  const web = await connect();
  web.send({ t: 'join', room }); await web.next(is('joined'));
  assert.equal(relay.stats().rooms, before + 1);
  web.send({ t: 'leave', room });
  await phone.next(is('guest-left'));
  phone.close(); await phone.closed();
  await new Promise((r) => setTimeout(r, 50));
  assert.equal(relay.stats().rooms, before);
  web.close();
});
