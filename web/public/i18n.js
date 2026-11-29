// Đa ngôn ngữ cho trang web: cùng 22 ngôn ngữ với app Android (bản dịch: web/i18n/src, ghép bằng web/i18n/build.mjs).
// Mỗi ngôn ngữ có đường dẫn riêng: /vi, /en, /zh-tw… (Nginx trả cùng index.html).
// Chọn ngôn ngữ theo thứ tự: ?lang= hoặc #…&lang= → đuôi đường dẫn → lựa chọn đã lưu → ngôn ngữ trình duyệt → tiếng Anh.
// Mở "/" thì địa chỉ tự đổi sang /<mã>. Link ghép /p/<id> giữ nguyên dạng để app Android đọc được.
// HTML đánh dấu: data-i18n (chữ), data-i18n-html (có thẻ <b>, <kbd>…), data-i18n-attr="placeholder:khóa;aria-label:khóa".

export const APP_NAME = 'Floating Teleprompter On Screen';

/** Mã ngôn ngữ và tên tự gọi (hiện trong bảng chọn ngôn ngữ). */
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

/** Đường dẫn trang chủ của một ngôn ngữ: "/vi", "/zh-tw", "/pt-br". */
export const langPath = (code) => `/${code.toLowerCase()}`;

/** "/vi", "/zh-TW/" → mã ngôn ngữ; đường dẫn khác → null. */
export function langFromPath(path) {
  const m = String(path).match(/^\/([A-Za-z]{2}(?:-[A-Za-z]{2})?)\/?$/);
  return m ? LANGS.find(([c]) => c.toLowerCase() === m[1].toLowerCase())?.[0] ?? null : null;
}

/** Ở trang chủ thì địa chỉ mang đuôi của ngôn ngữ đang dùng (giữ neo #mục, bỏ ?lang=). */
function syncPath() {
  if (location.pathname !== '/' && !langFromPath(location.pathname)) return;
  const hash = location.hash.includes('=') ? '' : location.hash;
  const url = langPath(lang) + hash;
  if (location.pathname + location.search + location.hash !== url) history.replaceState(null, '', url);
}

function pickLang() {
  const q = new URLSearchParams(location.search).get('lang')
    || new URLSearchParams(location.hash.replace(/^#/, '')).get('lang');
  let saved = null;
  try { saved = localStorage.getItem(LS_LANG); } catch { /* chế độ riêng tư */ }
  for (const cand of [q, langFromPath(location.pathname), saved, ...(navigator.languages || []), navigator.language]) {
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
  syncPath();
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
  fill: () => dict['sample.fill'],                 // chỗ cần điền trong ví dụ: [GIÁ], [PRICE]…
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
    markCurrentLang();
    document.querySelectorAll('[data-home-link]').forEach((a) => a.setAttribute('href', langPath(lang)));
    // Trang pháp lý có bản tiếng Việt (/vi/…) và tiếng Anh cho mọi ngôn ngữ còn lại (web/legal/build.mjs).
    document.querySelectorAll('[data-legal-link]').forEach((a) => a.setAttribute('href', `${lang === 'vi' ? '/vi' : ''}/${a.dataset.legalLink}`));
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
  syncPath();
  window.dispatchEvent(new CustomEvent('langchange', { detail: code }));
}

/** Nút trên thanh trên và dấu chọn trong bảng theo ngôn ngữ đang dùng. */
function markCurrentLang() {
  const name = LANGS.find(([c]) => c === lang)?.[1] ?? lang;
  const nameEl = document.getElementById('lang-name');
  if (nameEl) { nameEl.textContent = name; nameEl.lang = lang; }
  const codeEl = document.getElementById('lang-code');
  if (codeEl) codeEl.textContent = lang.split('-')[0].toUpperCase();
  document.querySelectorAll('#lang-list a').forEach((a) => {
    if (a.dataset.lang === lang) a.setAttribute('aria-current', 'true'); else a.removeAttribute('aria-current');
  });
}

/**
 * Bảng chọn ngôn ngữ: máy tính là khung nổi dưới nút, điện thoại là tấm trượt từ dưới lên (styles.css).
 * Mỗi ngôn ngữ là một link thật (/vi, /en…) để mở được ở tab mới; bấm thường thì đổi ngay, không tải lại.
 */
export function bindLangPicker() {
  const btn = document.getElementById('lang-button');
  const panel = document.getElementById('lang-panel');
  const backdrop = document.getElementById('lang-backdrop');
  const list = document.getElementById('lang-list');
  if (!btn || !panel || !backdrop || !list) return;

  for (const [code, name] of LANGS) {
    const li = document.createElement('li');
    const a = document.createElement('a');
    a.href = langPath(code);
    a.hreflang = code;
    a.dataset.lang = code;
    const label = document.createElement('span');
    label.lang = code;
    label.dir = 'auto';
    label.textContent = name;
    a.appendChild(label);
    li.appendChild(a);
    list.appendChild(li);
  }
  markCurrentLang();

  const sheet = matchMedia('(max-width: 600px)');

  // Khung nổi canh theo mép nút, không tràn khỏi màn hình. Tấm trượt (điện thoại) do CSS đặt chỗ.
  const place = () => {
    panel.style.left = panel.style.top = panel.style.maxHeight = '';
    if (sheet.matches) return;
    const r = btn.getBoundingClientRect();
    const width = panel.offsetWidth;
    const want = document.documentElement.dir === 'rtl' ? r.left : r.right - width;
    panel.style.left = `${Math.max(12, Math.min(want, document.documentElement.clientWidth - width - 12))}px`;
    panel.style.top = `${r.bottom + 10}px`;
    panel.style.maxHeight = `${Math.max(200, window.innerHeight - r.bottom - 22)}px`;
  };

  const close = (refocus) => {
    if (panel.hidden) return;
    panel.hidden = true;
    backdrop.hidden = true;
    btn.setAttribute('aria-expanded', 'false');
    if (refocus) btn.focus({ preventScroll: true });
  };
  const show = () => {
    panel.hidden = false;
    backdrop.hidden = false;
    btn.setAttribute('aria-expanded', 'true');
    place();
    const current = list.querySelector('[aria-current]');
    current?.focus({ preventScroll: true });
    current?.scrollIntoView({ block: 'nearest' });
  };

  btn.addEventListener('click', () => (panel.hidden ? show() : close(true)));
  backdrop.addEventListener('click', () => close(true));
  document.getElementById('lang-close')?.addEventListener('click', () => close(true));
  window.addEventListener('resize', () => { if (!panel.hidden) place(); });
  // Tab ra khỏi bảng thì đóng.
  panel.addEventListener('focusout', (e) => {
    if (e.relatedTarget && !panel.contains(e.relatedTarget) && e.relatedTarget !== btn) close(false);
  });

  list.addEventListener('click', (e) => {
    const a = e.target.closest('a[data-lang]');
    if (!a || e.ctrlKey || e.metaKey || e.shiftKey) return;
    e.preventDefault();
    close(true);
    setLang(a.dataset.lang).catch(() => { /* không tải được bản dịch: giữ ngôn ngữ hiện tại */ });
  });

  // Esc đóng; phím mũi tên đi giữa các ô (lên / xuống nhảy một hàng).
  document.addEventListener('keydown', (e) => {
    if (panel.hidden) return;
    if (e.key === 'Escape') { e.preventDefault(); close(true); return; }
    const all = [...list.querySelectorAll('a')];
    const i = all.indexOf(document.activeElement);
    if (i < 0) return;
    const cols = getComputedStyle(list).gridTemplateColumns.split(' ').length;
    const dir = document.documentElement.dir === 'rtl' ? -1 : 1;
    const step = { ArrowRight: dir, ArrowLeft: -dir, ArrowDown: cols, ArrowUp: -cols }[e.key];
    if (!step) return;
    e.preventDefault();
    all[Math.max(0, Math.min(all.length - 1, i + step))].focus();
  });
}
