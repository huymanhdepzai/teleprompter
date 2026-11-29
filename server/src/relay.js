// Server chuyển tiếp cho chức năng soạn trên trình duyệt (cách C).
//
// - Không lưu gì xuống đĩa. Chỉ giữ trong bộ nhớ: phòng (linkId) nào đang có điện thoại (host)
//   và trình duyệt (guest) nào đang nối vào.
// - Nội dung đi qua dưới dạng chuỗi `data` đã mã hóa ở hai đầu (khóa nằm sau dấu # của link,
//   không bao giờ tới server). Server không đọc, không ghi log nội dung hay linkId.
// - Quyền làm host: chỉ ai biết hostKey mới làm host được, vì linkId = băm(hostKey).
//   Trình duyệt chỉ biết linkId nên không chiếm được vai điện thoại.
//
// Giao thức: xem ../PROTOCOL.md.

import http from 'node:http';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { WebSocketServer } from 'ws';

export const LINK_RE = /^[A-Za-z0-9_-]{22}$/;
export const HOST_KEY_RE = /^[A-Za-z0-9_-]{43}$/;

/** linkId = 22 ký tự đầu của base64url(SHA-256("tele-link-v1:" + hostKey)). */
export function linkIdFor(hostKey) {
  return crypto.createHash('sha256').update('tele-link-v1:' + hostKey).digest('base64url').slice(0, 22);
}

export const DEFAULTS = {
  port: 3000,
  host: '127.0.0.1',
  path: '/ws',
  /** Origin được phép (trình duyệt). Kết nối không có Origin (app Android) luôn được phép. */
  allowedOrigins: ['https://teleppapp.com'],
  /** Cho phép http://localhost:* và http://127.0.0.1:* (chạy thử trên máy). */
  allowLocalOrigins: false,
  /** Tin X-Real-IP / X-Forwarded-For khi kết nối đến từ Nginx trên cùng máy. */
  trustProxy: true,
  maxPayload: 512 * 1024,
  maxRoomsPerConn: 2000,
  maxJoinsPerConn: 4,
  maxGuestsPerRoom: 8,
  maxConnsPerIp: 30,
  joinsPerIpPerMinute: 60,
  /** Token bucket cho mỗi kết nối: tối đa `msgBurst` tin liên tiếp, nạp lại `msgPerSecond` tin/giây. */
  msgBurst: 40,
  msgPerSecond: 20,
  /** Vượt giới hạn tốc độ quá số lần này thì đóng kết nối. */
  maxRateViolations: 200,
  heartbeatMs: 30_000,
  /**
   * Nhớ (chỉ trong RAM) các linkId đã bị thu hồi (`unhost` kèm `kick`) trong bao lâu, để ai mở lại link cũ
   * thì nhận `closed` ngay thay vì tưởng điện thoại đang offline. Mất khi server khởi động lại.
   */
  closedRoomTtlMs: 30 * 24 * 60 * 60 * 1000,
  maxClosedRooms: 100_000,
  /** Thư mục trang web để phục vụ khi chạy thử trên máy; null = không phục vụ (Nginx làm). */
  staticDir: null,
};

const TYPES = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8',
  '.json': 'application/json', '.svg': 'image/svg+xml', '.png': 'image/png', '.ico': 'image/x-icon',
};

/** Đường dẫn theo ngôn ngữ của trang web (cùng danh sách với web/public/i18n.js và cấu hình Nginx). */
const LANG_PATH_RE = /^\/(vi|en|zh-tw|ja|ko|th|id|ms|hi|bn|ur|ar|tr|ru|uk|pl|de|nl|fr|es|it|pt-br)\/?$/i;

/** Chỉ dùng khi chạy thử trên máy (STATIC_DIR): phục vụ web/public, /p/* → index.html. Trên server thật Nginx làm việc này. */
function serveStatic(root, req, res) {
  const urlPath = decodeURIComponent((req.url || '/').split('?')[0]);
  let rel = urlPath.startsWith('/p/') || LANG_PATH_RE.test(urlPath) ? '/index.html' : urlPath;
  if (rel.endsWith('/')) rel += 'index.html';
  else if (!path.extname(rel)) rel += '.html';   // /privacy, /vi/terms (Nginx: try_files $uri.html)
  const base = path.resolve(root);
  const file = path.resolve(base, '.' + rel);
  if (!file.startsWith(base + path.sep)) { res.writeHead(403); res.end(); return; }
  fs.readFile(file, (err, buf) => {
    if (err) { res.writeHead(404, { 'Content-Type': 'text/plain' }); res.end('not found'); return; }
    res.writeHead(200, {
      'Content-Type': TYPES[path.extname(file)] || 'application/octet-stream',
      'Cache-Control': 'no-store',
      'Referrer-Policy': 'no-referrer',
    });
    res.end(buf);
  });
}

const isLocalOrigin = (o) => /^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(o);
const newGuestId = () => crypto.randomBytes(8).toString('base64url');

export function createRelay(options = {}) {
  const cfg = { ...DEFAULTS, ...options };

  /** room → { host: Conn | null, guests: Map<guestId, Conn> } */
  const rooms = new Map();
  /** ip → số kết nối đang mở */
  const connsPerIp = new Map();
  /** ip → { n, resetAt } số lần join trong phút hiện tại */
  const joinsPerIp = new Map();
  /** linkId đã thu hồi → hết hạn lúc nào. Map giữ thứ tự thêm vào nên phần tử đầu là cũ nhất. */
  const closedRooms = new Map();

  const markClosed = (id) => {
    closedRooms.delete(id);
    closedRooms.set(id, Date.now() + cfg.closedRoomTtlMs);
    while (closedRooms.size > cfg.maxClosedRooms) closedRooms.delete(closedRooms.keys().next().value);
  };
  const isClosed = (id) => {
    const exp = closedRooms.get(id);
    if (exp === undefined) return false;
    if (Date.now() < exp) return true;
    closedRooms.delete(id);
    return false;
  };

  const getRoom = (id) => {
    let r = rooms.get(id);
    if (!r) { r = { host: null, guests: new Map() }; rooms.set(id, r); }
    return r;
  };
  const dropIfEmpty = (id) => {
    const r = rooms.get(id);
    if (r && !r.host && r.guests.size === 0) rooms.delete(id);
  };

  const send = (conn, msg) => {
    if (conn.ws.readyState === conn.ws.OPEN) conn.ws.send(JSON.stringify(msg));
  };
  const fail = (conn, code, room) => send(conn, room ? { t: 'error', code, room } : { t: 'error', code });

  function clientIp(req) {
    const remote = req.socket.remoteAddress || '';
    const local = remote === '127.0.0.1' || remote === '::1' || remote === '::ffff:127.0.0.1';
    if (cfg.trustProxy && local) {
      const real = req.headers['x-real-ip'] || String(req.headers['x-forwarded-for'] || '').split(',')[0].trim();
      if (real) return real;
    }
    return remote;
  }

  function originAllowed(origin) {
    if (!origin) return true; // app Android (OkHttp) không gửi Origin
    if (cfg.allowedOrigins.includes(origin)) return true;
    return cfg.allowLocalOrigins && isLocalOrigin(origin);
  }

  function takeToken(conn) {
    const now = Date.now();
    conn.tokens = Math.min(cfg.msgBurst, conn.tokens + ((now - conn.refillAt) / 1000) * cfg.msgPerSecond);
    conn.refillAt = now;
    if (conn.tokens < 1) return false;
    conn.tokens -= 1;
    return true;
  }

  function allowJoin(ip) {
    const now = Date.now();
    let e = joinsPerIp.get(ip);
    if (!e || now >= e.resetAt) { e = { n: 0, resetAt: now + 60_000 }; joinsPerIp.set(ip, e); }
    e.n += 1;
    return e.n <= cfg.joinsPerIpPerMinute;
  }

  // ───────────── Xử lý từng loại tin ─────────────

  function onHost(conn, m) {
    const list = Array.isArray(m.rooms) ? m.rooms : [{ room: m.room, key: m.key }];
    for (const item of list) {
      const room = item?.room;
      const key = item?.key;
      if (typeof room !== 'string' || !LINK_RE.test(room)) { fail(conn, 'bad-room'); continue; }
      if (typeof key !== 'string' || !HOST_KEY_RE.test(key) || linkIdFor(key) !== room) { fail(conn, 'bad-key', room); continue; }
      if (!conn.hosted.has(room) && conn.hosted.size >= cfg.maxRoomsPerConn) { fail(conn, 'too-many-rooms', room); continue; }

      // Đúng khóa thì vẫn là chủ phòng: cho làm host lại và bỏ dấu thu hồi.
      closedRooms.delete(room);
      const r = getRoom(room);
      if (r.host && r.host !== conn) {
        // Cùng điện thoại kết nối lại (kết nối cũ chưa kịp đóng): kết nối mới thay chỗ.
        r.host.hosted.delete(room);
        send(r.host, { t: 'unhosted', room, reason: 'replaced' });
      }
      const wasOnline = !!r.host;
      r.host = conn;
      conn.hosted.add(room);
      send(conn, { t: 'hosted', room, guests: [...r.guests.keys()] });
      if (!wasOnline) for (const g of r.guests.values()) send(g, { t: 'host', room, online: true });
    }
  }

  function releaseHost(conn, room, kick) {
    const r = rooms.get(room);
    conn.hosted.delete(room);
    if (!r || r.host !== conn) return;
    r.host = null;
    if (kick) markClosed(room);
    for (const [gid, g] of r.guests) {
      if (kick) {
        g.joined.delete(room);
        r.guests.delete(gid);
        send(g, { t: 'closed', room });
      } else {
        send(g, { t: 'host', room, online: false });
      }
    }
    dropIfEmpty(room);
  }

  function onUnhost(conn, m) {
    if (typeof m.room !== 'string' || !conn.hosted.has(m.room)) { fail(conn, 'not-host', m.room); return; }
    releaseHost(conn, m.room, m.kick === true);
    send(conn, { t: 'unhosted', room: m.room, reason: 'request' });
  }

  function onJoin(conn, m) {
    const room = m.room;
    if (typeof room !== 'string' || !LINK_RE.test(room)) { fail(conn, 'bad-room'); return; }
    if (conn.joined.has(room)) { fail(conn, 'already-joined', room); return; }
    if (conn.joined.size >= cfg.maxJoinsPerConn) { fail(conn, 'too-many-rooms', room); return; }
    if (!allowJoin(conn.ip)) { fail(conn, 'rate-limited', room); return; }
    // Link đã bị thu hồi: báo ngay, không cho vào phòng chờ điện thoại.
    if (isClosed(room)) { send(conn, { t: 'closed', room }); return; }
    const r = getRoom(room);
    if (r.guests.size >= cfg.maxGuestsPerRoom) { dropIfEmpty(room); fail(conn, 'room-full', room); return; }

    const gid = newGuestId();
    r.guests.set(gid, conn);
    conn.joined.set(room, gid);
    send(conn, { t: 'joined', room, guest: gid, host: !!r.host });
    if (r.host) send(r.host, { t: 'guest', room, guest: gid });
  }

  function releaseGuest(conn, room) {
    const gid = conn.joined.get(room);
    conn.joined.delete(room);
    const r = rooms.get(room);
    if (!r || gid === undefined) return;
    r.guests.delete(gid);
    if (r.host) send(r.host, { t: 'guest-left', room, guest: gid });
    dropIfEmpty(room);
  }

  function onLeave(conn, m) {
    if (typeof m.room !== 'string' || !conn.joined.has(m.room)) { fail(conn, 'not-member', m.room); return; }
    releaseGuest(conn, m.room);
  }

  function onMsg(conn, m) {
    const room = m.room;
    if (typeof room !== 'string' || typeof m.data !== 'string') { fail(conn, 'bad-message'); return; }
    const r = rooms.get(room);

    if (conn.hosted.has(room) && r?.host === conn) {
      // Điện thoại → một trình duyệt (to) hoặc tất cả.
      if (m.to !== undefined) {
        const g = r.guests.get(m.to);
        if (!g) { fail(conn, 'no-guest', room); return; }
        send(g, { t: 'msg', room, from: 'host', data: m.data });
      } else {
        for (const g of r.guests.values()) send(g, { t: 'msg', room, from: 'host', data: m.data });
      }
      return;
    }

    const gid = conn.joined.get(room);
    if (gid !== undefined && r) {
      // Trình duyệt → điện thoại. Điện thoại offline thì báo để trình duyệt giữ nháp.
      if (!r.host) { fail(conn, 'host-offline', room); return; }
      send(r.host, { t: 'msg', room, from: gid, data: m.data });
      return;
    }
    fail(conn, 'not-member', room);
  }

  const handlers = { host: onHost, unhost: onUnhost, join: onJoin, leave: onLeave, msg: onMsg };

  // ───────────── HTTP + WebSocket ─────────────

  const server = http.createServer((req, res) => {
    if (req.method === 'GET' && req.url === '/healthz') {
      res.writeHead(200, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify({ ok: true, rooms: rooms.size, connections: wss.clients.size }));
      return;
    }
    if (cfg.staticDir && req.method === 'GET') { serveStatic(cfg.staticDir, req, res); return; }
    res.writeHead(404, { 'Content-Type': 'text/plain' });
    res.end('not found');
  });

  const wss = new WebSocketServer({ noServer: true, maxPayload: cfg.maxPayload });

  server.on('upgrade', (req, socket, head) => {
    const reject = (status, text) => {
      socket.write(`HTTP/1.1 ${status} ${text}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`);
      socket.destroy();
    };
    const path = (req.url || '').split('?')[0];
    if (path !== cfg.path) return reject(404, 'Not Found');
    if (!originAllowed(req.headers.origin)) return reject(403, 'Forbidden');
    const ip = clientIp(req);
    if ((connsPerIp.get(ip) || 0) >= cfg.maxConnsPerIp) return reject(429, 'Too Many Requests');
    wss.handleUpgrade(req, socket, head, (ws) => wss.emit('connection', ws, req, ip));
  });

  wss.on('connection', (ws, req, ip) => {
    connsPerIp.set(ip, (connsPerIp.get(ip) || 0) + 1);
    const conn = {
      ws, ip,
      hosted: new Set(),
      joined: new Map(),
      tokens: cfg.msgBurst,
      refillAt: Date.now(),
      violations: 0,
    };
    ws.isAlive = true;
    ws.on('pong', () => { ws.isAlive = true; });

    ws.on('message', (raw, isBinary) => {
      if (!takeToken(conn)) {
        conn.violations += 1;
        if (conn.violations > cfg.maxRateViolations) ws.close(1008, 'rate limit');
        else fail(conn, 'rate-limited');
        return;
      }
      if (isBinary) { fail(conn, 'bad-message'); return; }
      let m;
      try { m = JSON.parse(raw.toString()); } catch { fail(conn, 'bad-message'); return; }
      const h = m && typeof m === 'object' ? handlers[m.t] : undefined;
      if (!h) { fail(conn, 'bad-message'); return; }
      h(conn, m);
    });

    ws.on('close', () => {
      for (const room of [...conn.hosted]) releaseHost(conn, room, false);
      for (const room of [...conn.joined.keys()]) releaseGuest(conn, room);
      const n = (connsPerIp.get(ip) || 1) - 1;
      if (n <= 0) connsPerIp.delete(ip); else connsPerIp.set(ip, n);
    });
    ws.on('error', () => { /* lỗi socket: 'close' sẽ dọn dẹp */ });
  });

  // Ping định kỳ: kết nối không trả lời (điện thoại mất mạng đột ngột) bị đóng để báo host offline.
  const heartbeat = setInterval(() => {
    for (const ws of wss.clients) {
      if (ws.isAlive === false) { ws.terminate(); continue; }
      ws.isAlive = false;
      ws.ping();
    }
    const now = Date.now();
    for (const [ip, e] of joinsPerIp) if (now >= e.resetAt) joinsPerIp.delete(ip);
    for (const [id, exp] of closedRooms) { if (now < exp) break; closedRooms.delete(id); }
  }, cfg.heartbeatMs);
  heartbeat.unref();

  return {
    server,
    wss,
    stats: () => ({ rooms: rooms.size, connections: wss.clients.size }),
    listen(port = cfg.port, host = cfg.host) {
      return new Promise((resolve) => server.listen(port, host, () => resolve(server.address())));
    },
    close() {
      clearInterval(heartbeat);
      for (const ws of wss.clients) ws.terminate();
      return new Promise((resolve) => server.close(() => resolve()));
    },
  };
}
