// Ghép bản dịch trang web: web/i18n/src/<mã>.json → web/public/locales/<mã>.json.
// - "@{khóa}" lấy đúng chữ từ strings.xml của app Android cùng ngôn ngữ (tên nút trong app khớp với web).
// - Kiểm tra mọi ngôn ngữ có đủ khóa như vi.json, cùng biến {…} và cùng thẻ HTML.
// Chạy: node web/i18n/build.mjs   (sửa bản dịch thì chạy lại rồi commit cả web/public/locales).
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, '../..');
const SRC = path.join(here, 'src');
const OUT = path.join(repo, 'web/public/locales');
const RES = path.join(repo, 'app/src/main/res');

/** Mã ngôn ngữ trên web → thư mục tài nguyên của app. */
export const ANDROID_DIR = {
  vi: 'values-vi', en: 'values', ar: 'values-ar', bn: 'values-bn', de: 'values-de', es: 'values-es',
  fr: 'values-fr', hi: 'values-hi', id: 'values-in', it: 'values-it', ja: 'values-ja', ko: 'values-ko',
  ms: 'values-ms', nl: 'values-nl', pl: 'values-pl', 'pt-BR': 'values-pt-rBR', ru: 'values-ru',
  th: 'values-th', tr: 'values-tr', uk: 'values-uk', ur: 'values-ur', 'zh-TW': 'values-zh-rTW',
};

function readAndroidStrings(dir) {
  const xml = fs.readFileSync(path.join(RES, dir, 'strings.xml'), 'utf8');
  const map = {};
  for (const m of xml.matchAll(/<string name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) {
    map[m[1]] = m[2]
      .replace(/\\'/g, "'").replace(/\\"/g, '"').replace(/\\n/g, ' ')
      .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&amp;/g, '&');
  }
  return map;
}

const vars = (s) => [...s.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).sort().join(',');
const tags = (s) => [...s.matchAll(/<\/?([a-z]+)/g)].map((m) => m[0]).sort().join(',');

const base = JSON.parse(fs.readFileSync(path.join(SRC, 'vi.json'), 'utf8'));
const baseKeys = Object.keys(base).sort();
const errors = [];
fs.mkdirSync(OUT, { recursive: true });

for (const [code, dir] of Object.entries(ANDROID_DIR)) {
  const file = path.join(SRC, `${code}.json`);
  if (!fs.existsSync(file)) { errors.push(`${code}: thiếu tệp ${path.relative(repo, file)}`); continue; }
  const src = JSON.parse(fs.readFileSync(file, 'utf8'));
  const app = readAndroidStrings(dir);
  const missing = baseKeys.filter((k) => !(k in src));
  const extra = Object.keys(src).filter((k) => !(k in base));
  if (missing.length) errors.push(`${code}: thiếu khóa ${missing.join(', ')}`);
  if (extra.length) errors.push(`${code}: khóa lạ ${extra.join(', ')}`);
  const out = {};
  for (const k of baseKeys) {
    if (!(k in src)) continue;
    let v = src[k];
    v = v.replace(/@\{(\w+)\}/g, (_, key) => {
      if (!(key in app)) { errors.push(`${code}: ${k} dùng @{${key}} nhưng app không có chuỗi này`); return key; }
      return app[key];
    });
    if (vars(v) !== vars(base[k].replace(/@\{\w+\}/g, ''))) errors.push(`${code}: ${k} sai biến {…}: "${v}"`);
    if (tags(v) !== tags(base[k])) errors.push(`${code}: ${k} sai thẻ HTML: "${v}"`);
    out[k] = v;
  }
  fs.writeFileSync(path.join(OUT, `${code}.json`), JSON.stringify(out) + '\n');
}

if (errors.length) {
  console.error(errors.join('\n'));
  process.exit(1);
}
console.log(`Đã ghép ${Object.keys(ANDROID_DIR).length} ngôn ngữ, mỗi ngôn ngữ ${baseKeys.length} chuỗi → web/public/locales/`);
