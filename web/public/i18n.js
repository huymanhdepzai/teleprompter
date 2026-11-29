// Đa ngôn ngữ cho trang web: cùng 22 ngôn ngữ với app Android (bản dịch: web/i18n/src, ghép bằng web/i18n/build.mjs).
// Chọn ngôn ngữ theo thứ tự: ?lang= hoặc #…&lang= trong địa chỉ → lựa chọn đã lưu → ngôn ngữ trình duyệt → tiếng Anh.
// HTML đánh dấu: data-i18n (chữ), data-i18n-html (có thẻ <b>, <kbd>…), data-i18n-attr="placeholder:khóa;aria-label:khóa".

export const APP_NAME = 'Floating Teleprompter On Screen';

/** Mã ngôn ngữ và tên tự gọi (hiện trong ô chọn ngôn ngữ). */
export const LANGS = [
  ['vi', 'Tiếng Việt'], ['en', 'English'], ['zh-TW', '繁體中文'], ['ja', '日本語'], ['ko', '한국어'],
  ['th', 'ไทย'], ['id', 'Bahasa Indonesia'], ['ms', 'Bahasa Melayu'], ['hi', 'हिन्दी'], ['bn', 'বাংলা'],
  ['ur', 'اردو'], ['ar', 'العربية'], ['tr', 'Türkçe'], ['ru', 'Русский'], ['uk', 'Українська'],
  ['pl', 'Polski'], ['de', 'Deutsch'], ['nl', 'Nederlands'], ['fr', 'Français'], ['es', 'Español'],
  ['it', 'Italiano'], ['pt-BR', 'Português (Brasil)'],
];
const CODES = new Set(LANGS.map(([c]) => c));
const RTL = new Set(['ar', 'ur']);
const LS_LANG = 'tele.lang';

let dict = {};
export let lang = 'vi';

/** Mã BCP 47 bất kỳ → ngôn ngữ trang hỗ trợ (null nếu không có). */
export function matchLang(tag) {
  if (!tag) return null;
  const t = String(tag).trim().replace('_', '-');
  const lower = t.toLowerCase();
  const exact = LANGS.find(([c]) => c.toLowerCase() === lower);
  if (exact) return exact[0];
  const base = lower.split('-')[0];
  if (base === 'zh') return 'zh-TW';          // chỉ có chữ Phồn thể: người đọc Giản thể vẫn đọc được
  if (base === 'pt') return 'pt-BR';
  if (base === 'in') return 'id';             // mã cũ của tiếng Indonesia (Android dùng "in")
  if (base === 'nb' || base === 'no') return null;
  return CODES.has(base) ? base : null;
}

function pickLang() {
  const q = new URLSearchParams(location.search).get('lang')
    || new URLSearchParams(location.hash.replace(/^#/, '')).get('lang');
  let saved = null;
  try { saved = localStorage.getItem(LS_LANG); } catch { /* chế độ riêng tư */ }
  for (const cand of [q, saved, ...(navigator.languages || []), navigator.language]) {
    const m = matchLang(cand);
    if (m) return m;
  }
  return 'en';
}

async function load(code) {
  const res = await fetch(`/locales/${code}.json`, { cache: 'no-cache' });
  if (!res.ok) throw new Error(`locale ${code}: ${res.status}`);
  return res.json();
}

/** Gọi một lần trước khi vẽ trang. Lỗi tải bản dịch thì giữ chữ tiếng Việt có sẵn trong HTML. */
export async function initI18n() {
  lang = pickLang();
  try { dict = await load(lang); } catch { lang = 'vi'; dict = {}; }
  applyI18n();
}

/** Chữ theo ngôn ngữ đang dùng; {tên} thay bằng vars, {app} = tên app. Thiếu khóa trả lại chính khóa. */
export function t(key, vars = {}) {
  const s = dict[key];
  if (s === undefined) return key;
  return s.replace(/\{(\w+)\}/g, (m, k) => {
    if (k in vars) return String(vars[k]);
    if (k in GLOBALS) return GLOBALS[k]();
    return m;
  });
}

/** Số theo cách viết của ngôn ngữ đang dùng (50.000 / 50,000 / ٥٠٬٠٠٠…). */
export const fmtNumber = (n) => Number(n).toLocaleString(lang);

/** Biến dùng chung cho mọi chuỗi (giới hạn giống app: 50.000 ký tự, 500 thẻ). */
const GLOBALS = {
  app: () => APP_NAME,
  maxChars: () => fmtNumber(50000),
  maxCards: () => fmtNumber(500),
};

/** "vài giây trước", "3 phút trước", "1 giờ trước"… theo ngôn ngữ (Intl.RelativeTimeFormat). */
export function fmtAgo(ms) {
  const s = Math.max(0, Math.round(ms / 1000));
  if (s < 45) return t('time.justNow');
  const rtf = new Intl.RelativeTimeFormat(lang, { numeric: 'auto' });
  const m = Math.round(s / 60);
  return m < 60 ? rtf.format(-m, 'minute') : rtf.format(-Math.round(m / 60), 'hour');
}

/** Gắn chữ vào các phần tử có data-i18n* (cả trang hoặc trong root). */
export function applyI18n(root = document) {
  const html = document.documentElement;
  html.lang = lang;
  html.dir = RTL.has(lang) ? 'rtl' : 'ltr';
  if (!Object.keys(dict).length) { html.classList.remove('i18n-pending'); return; }
  root.querySelectorAll('[data-i18n]').forEach((el) => { el.textContent = t(el.dataset.i18n); });
  // Bản dịch là tệp của chính trang (web/public/locales), chỉ chứa <b>, <kbd>, <span class="…">.
  root.querySelectorAll('[data-i18n-html]').forEach((el) => { el.innerHTML = t(el.dataset.i18nHtml); });
  root.querySelectorAll('[data-i18n-attr]').forEach((el) => {
    el.dataset.i18nAttr.split(';').forEach((pair) => {
      const [attr, key] = pair.split(':').map((x) => x.trim());
      if (attr && key) el.setAttribute(attr, t(key));
    });
  });
  if (root === document) {
    document.title = t('meta.title');
    document.querySelector('meta[name="description"]')?.setAttribute('content', t('meta.description'));
    document.querySelector('meta[property="og:title"]')?.setAttribute('content', t('meta.ogTitle'));
    document.querySelector('meta[property="og:description"]')?.setAttribute('content', t('meta.ogDescription'));
    const sel = document.getElementById('lang-select');
    if (sel) sel.value = lang;
  }
  html.classList.remove('i18n-pending');
}

/** Đổi ngôn ngữ ngay trên trang (không tải lại, không mất phiên ghép): phát sự kiện "langchange" để vẽ lại phần động. */
export async function setLang(code) {
  if (!CODES.has(code) || code === lang) return;
  const next = await load(code);
  lang = code;
  dict = next;
  try { localStorage.setItem(LS_LANG, code); } catch { /* bỏ qua */ }
  applyI18n();
  window.dispatchEvent(new CustomEvent('langchange', { detail: code }));
}

/** Đổ danh sách ngôn ngữ vào ô chọn và nghe thay đổi. */
export function bindLangSelect(sel) {
  if (!sel) return;
  sel.innerHTML = '';
  for (const [code, name] of LANGS) {
    const o = document.createElement('option');
    o.value = code;
    o.textContent = name;
    o.lang = code;
    sel.appendChild(o);
  }
  sel.value = lang;
  sel.addEventListener('change', () => { setLang(sel.value).catch(() => { sel.value = lang; }); });
}
