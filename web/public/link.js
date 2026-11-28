// Link và mã hóa đầu cuối cho trang soạn (cách C). Giao thức: server/PROTOCOL.md.
// Dùng WebCrypto nên chạy được cả trên trình duyệt lẫn Node 18+ (để kiểm thử).

const enc = new TextEncoder();
const dec = new TextDecoder();

export const LINK_RE = /^[A-Za-z0-9_-]{22}$/;
export const KEY_RE = /^[A-Za-z0-9_-]{43}$/;

export function b64uEncode(bytes) {
  let s = '';
  for (let i = 0; i < bytes.length; i += 0x8000) s += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
  return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export function b64uDecode(str) {
  const s = str.replace(/-/g, '+').replace(/_/g, '/');
  const bin = atob(s + '==='.slice((s.length + 3) % 4));
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

/** 32 byte ngẫu nhiên, base64url (43 ký tự): dùng cho hostKey và khóa nội dung k. */
export const randomKey = () => b64uEncode(crypto.getRandomValues(new Uint8Array(32)));

/** linkId = 22 ký tự đầu của base64url(SHA-256("tele-link-v1:" + hostKey)). */
export async function linkIdFor(hostKey) {
  const h = await crypto.subtle.digest('SHA-256', enc.encode('tele-link-v1:' + hostKey));
  return b64uEncode(new Uint8Array(h)).slice(0, 22);
}

export async function importKey(k) {
  const raw = b64uDecode(k);
  if (raw.length !== 32) throw new Error('bad key');
  return crypto.subtle.importKey('raw', raw, 'AES-GCM', false, ['encrypt', 'decrypt']);
}

/** data = base64url(iv[12] ‖ AES-256-GCM(JSON, AAD = linkId)). `iv` chỉ truyền khi kiểm thử. */
export async function seal(key, room, obj, iv = crypto.getRandomValues(new Uint8Array(12))) {
  const ct = new Uint8Array(await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: enc.encode(room), tagLength: 128 }, key, enc.encode(JSON.stringify(obj)),
  ));
  const out = new Uint8Array(12 + ct.length);
  out.set(iv, 0);
  out.set(ct, 12);
  return b64uEncode(out);
}

/** Giải mã; sai khóa, sai phòng hoặc bị sửa thì ném lỗi. */
export async function open(key, room, data) {
  const bytes = b64uDecode(data);
  if (bytes.length < 12 + 16) throw new Error('short');
  const plain = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv: bytes.subarray(0, 12), additionalData: enc.encode(room), tagLength: 128 }, key, bytes.subarray(12),
  );
  return JSON.parse(dec.decode(plain));
}

/** Đọc phần sau dấu #: k = khóa nội dung, h = hostKey (chỉ có trong mã QR cho app). */
export function parseFragment(hash) {
  const p = new URLSearchParams(String(hash || '').replace(/^#/, ''));
  const k = p.get('k');
  const h = p.get('h');
  return { k: k && KEY_RE.test(k) ? k : null, h: h && KEY_RE.test(h) ? h : null };
}

/** Đọc link https://<host>/p/<linkId>#k=…[&h=…]; sai định dạng trả null. */
export function parseLink(url) {
  let u;
  try { u = new URL(url); } catch { return null; }
  const m = u.pathname.match(/^\/p\/([A-Za-z0-9_-]{22})\/?$/);
  if (!m) return null;
  const { k, h } = parseFragment(u.hash);
  if (!k) return null;
  return { room: m[1], k, h };
}
