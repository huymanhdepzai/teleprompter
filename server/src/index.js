// Điểm chạy server chuyển tiếp. Cấu hình qua biến môi trường (xem README.md).
import { createRelay } from './relay.js';

const env = process.env;
const list = (v) => (v ? v.split(',').map((s) => s.trim()).filter(Boolean) : undefined);
const num = (v) => (v !== undefined && v !== '' ? Number(v) : undefined);

const options = Object.fromEntries(Object.entries({
  port: num(env.PORT),
  host: env.HOST,
  allowedOrigins: list(env.ALLOWED_ORIGINS),
  allowLocalOrigins: env.ALLOW_LOCAL_ORIGINS === '1',
  trustProxy: env.TRUST_PROXY !== '0',
  staticDir: env.STATIC_DIR || undefined,
}).filter(([, v]) => v !== undefined));

const relay = createRelay(options);
const addr = await relay.listen(options.port, options.host);
console.log(`teleppapp-relay: đang nghe ${addr.address}:${addr.port}`);

const stop = async (sig) => {
  console.log(`teleppapp-relay: nhận ${sig}, đang dừng`);
  await relay.close();
  process.exit(0);
};
process.on('SIGTERM', () => stop('SIGTERM'));
process.on('SIGINT', () => stop('SIGINT'));
