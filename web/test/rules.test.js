// Kiểm thử firestore.rules bằng Firebase Emulator: npm run test:rules
// Theo danh sách kiểm thử "Soạn trên trình duyệt" trong đặc tả.
import { readFileSync } from 'node:fs';
import { after, before, beforeEach, describe, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, getDocs, collection, query, where, runTransaction, setDoc, Timestamp, updateDoc, serverTimestamp } from 'firebase/firestore';

const SID = 'AbCdEfGhIjKlMnOpQrStUv';      // 22 ký tự như ID 128 bit base64url
const MIN = 60 * 1000;

let env;
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();
const ref = (uid, id = SID) => doc(db(uid), 'webSessions', id);
const exp = (ms = 30 * MIN) => Timestamp.fromMillis(Date.now() + ms);

const base = (over = {}) => ({
  appUid: '', webUid: '', status: 'waiting', title: '', body: '', cards: [], mode: 'TEXT',
  clientInfo: '', updatedAt: Timestamp.now(), expiresAt: exp(), ...over,
});

/** Ghi thẳng dữ liệu, bỏ qua rules. */
async function seed(data, id = SID) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'webSessions', id), data);
  });
}

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-tele',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

describe('Tạo phiên', () => {
  test('web tạo phiên QR với UID của mình', async () => {
    await assertSucceeds(setDoc(ref('web'), base({ webUid: 'web', clientInfo: 'Chrome trên Windows', updatedAt: serverTimestamp(), expiresAt: exp(3 * MIN) })));
  });
  test('mã QR của web không sống quá 3 phút (+1 phút dung sai)', async () => {
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', expiresAt: exp(30 * MIN) })));
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', expiresAt: exp(5 * MIN) })));
  });
  test('web không gia hạn mã QR quá 3 phút', async () => {
    await seed(base({ webUid: 'web', expiresAt: exp(3 * MIN) }));
    await assertSucceeds(updateDoc(ref('web'), { expiresAt: exp(3 * MIN), updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref('web'), { expiresAt: exp(30 * MIN), updatedAt: serverTimestamp() }));
  });
  test('app quét QR sau khi ghép thì phiên được 30 phút', async () => {
    await seed(base({ webUid: 'web', expiresAt: exp(3 * MIN) }));
    await assertSucceeds(updateDoc(ref('app'), { appUid: 'app', status: 'paired', updatedAt: serverTimestamp(), expiresAt: exp(30 * MIN) }));
  });
  test('app tạo phiên gửi link với UID của mình', async () => {
    await assertSucceeds(setDoc(ref('app'), base({ appUid: 'app', updatedAt: serverTimestamp() })));
  });
  test('chưa đăng nhập thì không tạo được', async () => {
    await assertFails(setDoc(ref(null), base({ webUid: 'x' })));
  });
  test('không ghi UID của người khác', async () => {
    await assertFails(setDoc(ref('web'), base({ webUid: 'other' })));
  });
  test('không chiếm cả hai ô UID', async () => {
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', appUid: 'web' })));
  });
  test('không tạo sẵn ở trạng thái paired', async () => {
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', status: 'paired' })));
  });
  test('expiresAt không được quá 35 phút', async () => {
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', expiresAt: exp(2 * 60 * MIN) })));
  });
  test('ID ngắn (dễ đoán) bị từ chối', async () => {
    await assertFails(setDoc(ref('web', 'abc123'), base({ webUid: 'web' })));
  });
  test('không thêm trường lạ', async () => {
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', hacked: true })));
  });
});

describe('Ghép phiên', () => {
  test('app quét QR: ghép được phiên đang chờ', async () => {
    await seed(base({ webUid: 'web' }));
    const appDb = db('app');
    await assertSucceeds(runTransaction(appDb, async (tx) => {
      const r = doc(appDb, 'webSessions', SID);
      const snap = await tx.get(r);
      if (!snap.exists()) throw new Error('missing');
      tx.update(r, { appUid: 'app', status: 'paired', updatedAt: serverTimestamp(), expiresAt: exp() });
    }));
  });
  test('web mở link: ghép được phiên do app tạo', async () => {
    await seed(base({ appUid: 'app' }));
    await assertSucceeds(updateDoc(ref('web'), { webUid: 'web', status: 'paired', clientInfo: 'Edge trên Windows', expiresAt: exp() }));
  });
  test('ghép vào phiên đã có người ghép bị từ chối', async () => {
    await seed(base({ webUid: 'web', appUid: 'app', status: 'paired' }));
    await assertFails(updateDoc(ref('intruder'), { appUid: 'intruder', status: 'paired' }));
    await assertFails(updateDoc(ref('intruder'), { webUid: 'intruder', status: 'paired' }));
  });
  test('ghép vào phiên đã hết hạn bị từ chối', async () => {
    await seed(base({ webUid: 'web', expiresAt: Timestamp.fromMillis(Date.now() - MIN) }));
    await assertFails(updateDoc(ref('app'), { appUid: 'app', status: 'paired', expiresAt: exp() }));
  });
  test('khi ghép không được sửa nội dung', async () => {
    await seed(base({ webUid: 'web' }));
    await assertFails(updateDoc(ref('app'), { appUid: 'app', status: 'paired', body: 'chen ngang' }));
  });
  test('không ghi đè UID đã có', async () => {
    await seed(base({ webUid: 'web' }));
    await assertFails(updateDoc(ref('app'), { webUid: 'app', status: 'paired' }));
  });
});

describe('Đọc', () => {
  test('thành viên đọc được', async () => {
    await seed(base({ webUid: 'web', appUid: 'app', status: 'paired', body: 'bí mật' }));
    await assertSucceeds(getDoc(ref('web')));
    await assertSucceeds(getDoc(ref('app')));
  });
  test('đọc phiên của người khác (đã ghép) bị từ chối', async () => {
    await seed(base({ webUid: 'web', appUid: 'app', status: 'paired', body: 'bí mật' }));
    await assertFails(getDoc(ref('stranger')));
  });
  test('chưa đăng nhập thì không đọc được', async () => {
    await seed(base({ webUid: 'web' }));
    await assertFails(getDoc(ref(null)));
  });
  test('đọc tài liệu không tồn tại được phép (để báo hết hạn)', async () => {
    await assertSucceeds(getDoc(ref('anyone', 'ZZZZZZZZZZZZZZZZZZZZZZ')));
  });
  test('app chỉ liệt kê được phiên của mình', async () => {
    await seed(base({ appUid: 'app' }), 'AAAAAAAAAAAAAAAAAAAAAA');
    const c = collection(db('app'), 'webSessions');
    await assertSucceeds(getDocs(query(c, where('appUid', '==', 'app'), where('expiresAt', '<', Timestamp.now()))));
    await assertFails(getDocs(query(c, where('appUid', '==', 'someone-else'))));
    await assertFails(getDocs(c));
  });
});

describe('Đồng bộ nội dung', () => {
  const paired = (over = {}) => base({ webUid: 'web', appUid: 'app', status: 'paired', ...over });

  test('web gửi nội dung và gia hạn', async () => {
    await seed(paired());
    await assertSucceeds(updateDoc(ref('web'), {
      title: 'Live tối', body: 'Chào cả nhà', cards: ['Mở đầu'], mode: 'CARDS', updatedAt: serverTimestamp(), expiresAt: exp(),
    }));
  });
  test('ghi vào phiên đã hết hạn bị từ chối', async () => {
    await seed(paired({ expiresAt: Timestamp.fromMillis(Date.now() - MIN) }));
    await assertFails(updateDoc(ref('web'), { body: 'muộn rồi', expiresAt: exp() }));
  });
  test('người ngoài không ghi được', async () => {
    await seed(paired());
    await assertFails(updateDoc(ref('stranger'), { body: 'spam' }));
  });
  test('thành viên không đổi được UID', async () => {
    await seed(paired());
    await assertFails(updateDoc(ref('web'), { appUid: 'web' }));
  });
  test('nội dung tối đa 50.000 ký tự', async () => {
    await seed(paired());
    await assertSucceeds(updateDoc(ref('web'), { body: 'a'.repeat(49990), title: 'b'.repeat(10) }));
    await assertFails(updateDoc(ref('web'), { body: 'a'.repeat(50001) }));
  });
  test('không quay lại trạng thái waiting', async () => {
    await seed(paired());
    await assertFails(updateDoc(ref('web'), { status: 'waiting' }));
  });
  test('"Xong": sau done thì nội dung bị khóa', async () => {
    await seed(paired());
    await assertSucceeds(updateDoc(ref('web'), { body: 'bản cuối', status: 'done' }));
    await assertFails(updateDoc(ref('web'), { body: 'sửa lén' }));
  });
  test('app đánh dấu consumed rồi xóa', async () => {
    await seed(paired({ status: 'done', body: 'bản cuối' }));
    await assertSucceeds(updateDoc(ref('app'), { status: 'consumed', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref('web'), { status: 'done' }));   // consumed là cuối cùng
    await assertSucceeds(deleteDoc(ref('app')));
  });
});

describe('Phiên linked (link riêng của một kịch bản)', () => {
  const DAY = 24 * 60 * MIN;
  const linked = (over = {}) => base({
    webUid: 'web', appUid: 'app', status: 'linked', body: 'nội dung', expiresAt: exp(365 * DAY), ...over,
  });

  test('app nhận kịch bản: done → linked, hạn 365 ngày', async () => {
    await seed(base({ webUid: 'web', appUid: 'app', status: 'done', body: 'bản cuối' }));
    await assertSucceeds(updateDoc(ref('app'), { status: 'linked', updatedAt: serverTimestamp(), expiresAt: exp(365 * DAY) }));
  });
  test('paired → linked cũng được', async () => {
    await seed(base({ webUid: 'web', appUid: 'app', status: 'paired' }));
    await assertSucceeds(updateDoc(ref('app'), { status: 'linked', updatedAt: serverTimestamp(), expiresAt: exp(365 * DAY) }));
  });
  test('phiên không linked thì không được hạn dài', async () => {
    await seed(base({ webUid: 'web', appUid: 'app', status: 'paired' }));
    await assertFails(updateDoc(ref('web'), { body: 'x', expiresAt: exp(365 * DAY) }));
  });
  test('linked không quá 400 ngày', async () => {
    await seed(linked());
    await assertFails(updateDoc(ref('app'), { body: 'x', expiresAt: exp(500 * DAY) }));
  });
  test('hai bên sửa tiếp nội dung sau khi linked', async () => {
    await seed(linked());
    await assertSucceeds(updateDoc(ref('web'), { body: 'web sửa', editedBy: 'web', updatedAt: serverTimestamp(), expiresAt: exp(365 * DAY) }));
    await assertSucceeds(updateDoc(ref('app'), { body: 'app sửa', editedBy: 'app', updatedAt: serverTimestamp(), expiresAt: exp(365 * DAY) }));
  });
  test('editedBy chỉ nhận app/web', async () => {
    await seed(linked());
    await assertFails(updateDoc(ref('web'), { editedBy: 'hacker' }));
  });
  test('linked không quay về trạng thái khác', async () => {
    await seed(linked());
    await assertFails(updateDoc(ref('web'), { status: 'done' }));
    await assertFails(updateDoc(ref('app'), { status: 'consumed' }));
  });
  test('người ngoài không đọc, không sửa được', async () => {
    await seed(linked());
    await assertFails(getDoc(ref('stranger')));
    await assertFails(updateDoc(ref('stranger'), { body: 'spam' }));
    await assertFails(updateDoc(ref('stranger'), { webUid: 'stranger' }));
  });
  test('trình duyệt không đổi được UID của mình', async () => {
    await seed(linked());
    await assertFails(updateDoc(ref('web'), { webUid: 'other' }));
  });

  test('app tạo thẳng phiên linked kèm nội dung, chờ trình duyệt', async () => {
    await assertSucceeds(setDoc(ref('app'), base({
      appUid: 'app', status: 'linked', body: 'có sẵn', editedBy: 'app',
      pairUntil: exp(30 * MIN), expiresAt: exp(365 * DAY),
    })));
  });
  test('tạo linked: không chiếm ô trình duyệt, pairUntil ≤ 35 phút', async () => {
    await assertFails(setDoc(ref('app'), base({ appUid: 'app', webUid: 'app', status: 'linked', pairUntil: exp(30 * MIN), expiresAt: exp(365 * DAY) })));
    await assertFails(setDoc(ref('app'), base({ appUid: 'app', status: 'linked', pairUntil: exp(2 * 60 * MIN), expiresAt: exp(365 * DAY) })));
    await assertFails(setDoc(ref('app'), base({ appUid: 'app', status: 'linked', expiresAt: exp(365 * DAY) })));
    await assertFails(setDoc(ref('web'), base({ webUid: 'web', status: 'linked', pairUntil: exp(30 * MIN), expiresAt: exp(365 * DAY) })));
  });

  test('trình duyệt ghép vào ô đang mở, giữ linked', async () => {
    await seed(linked({ webUid: '', pairUntil: exp(30 * MIN) }));
    await assertSucceeds(getDoc(ref('browser')));
    await assertSucceeds(updateDoc(ref('browser'), { webUid: 'browser', clientInfo: 'Chrome trên Windows', updatedAt: serverTimestamp() }));
    // Ghép xong: người thứ ba không vào được nữa.
    await assertFails(getDoc(ref('third')));
    await assertFails(updateDoc(ref('third'), { webUid: 'third' }));
  });
  test('ô ghép hết hạn thì không ghép, không đọc được', async () => {
    await seed(linked({ webUid: '', pairUntil: Timestamp.fromMillis(Date.now() - MIN) }));
    await assertFails(getDoc(ref('browser')));
    await assertFails(updateDoc(ref('browser'), { webUid: 'browser' }));
  });
  test('khi ghép vào linked không sửa được nội dung', async () => {
    await seed(linked({ webUid: '', pairUntil: exp(30 * MIN) }));
    await assertFails(updateDoc(ref('browser'), { webUid: 'browser', body: 'chen ngang' }));
  });

  test('app gắn lại trình duyệt khác: trình duyệt cũ mất quyền', async () => {
    await seed(linked());
    await assertSucceeds(updateDoc(ref('app'), { webUid: '', pairUntil: exp(30 * MIN), updatedAt: serverTimestamp() }));
    // Trình duyệt cũ không còn là thành viên: không sửa được nội dung.
    await assertFails(updateDoc(ref('web'), { body: 'tôi là trình duyệt cũ' }));
    // Trình duyệt mới ghép vào; từ đó trình duyệt cũ không đọc được nữa.
    await assertSucceeds(updateDoc(ref('new'), { webUid: 'new', clientInfo: 'Edge trên Windows', updatedAt: serverTimestamp() }));
    await assertFails(getDoc(ref('web')));
  });
  test('chỉ app mới gắn lại được, và không kèm sửa nội dung', async () => {
    await seed(linked());
    await assertFails(updateDoc(ref('web'), { webUid: '', pairUntil: exp(30 * MIN) }));
    await assertFails(updateDoc(ref('app'), { webUid: '', pairUntil: exp(30 * MIN), body: 'x' }));
    await assertFails(updateDoc(ref('app'), { webUid: '', pairUntil: exp(2 * 60 * MIN) }));
  });
  test('app nghe được các phiên linked của mình', async () => {
    await seed(linked());
    const c = collection(db('app'), 'webSessions');
    await assertSucceeds(getDocs(query(c, where('appUid', '==', 'app'), where('status', '==', 'linked'))));
  });
  test('xóa kịch bản trên điện thoại: app xóa phiên', async () => {
    await seed(linked());
    await assertSucceeds(deleteDoc(ref('app')));
  });
});

describe('Xóa', () => {
  test('thành viên xóa được, kể cả khi đã hết hạn', async () => {
    await seed(base({ appUid: 'app', expiresAt: Timestamp.fromMillis(Date.now() - MIN) }));
    await assertSucceeds(deleteDoc(ref('app')));
  });
  test('người ngoài không xóa được', async () => {
    await seed(base({ webUid: 'web' }));
    await assertFails(deleteDoc(ref('stranger')));
  });
});

describe('Bộ sưu tập khác', () => {
  test('mọi bộ sưu tập khác bị cấm', async () => {
    await assertFails(setDoc(doc(db('u'), 'scripts', 'x'), { a: 1 }));
  });
});
