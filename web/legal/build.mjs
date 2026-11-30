// Tạo trang Chính sách quyền riêng tư và Điều khoản sử dụng (tiếng Anh: /privacy, /terms; tiếng Việt: /vi/…).
// Sửa nội dung ở đây rồi chạy: node web/legal/build.mjs  (commit cả các tệp .html được tạo trong web/public).
// Nội dung phải khớp với việc app và trang web thật sự làm: đổi cách xử lý dữ liệu thì sửa cả trang này.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/** Email nhận câu hỏi về quyền riêng tư. Bắt buộc điền trước khi phát hành. */
const CONTACT_EMAIL = '';
const UPDATED = { en: 'November 29, 2026', vi: '29/11/2026' };
const APP = 'Floating Teleprompter On Screen';

const out = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../public');
const contact = (lang) => (CONTACT_EMAIL
  ? `<a href="mailto:${CONTACT_EMAIL}">${CONTACT_EMAIL}</a>`
  : `<b>[${lang === 'vi' ? 'email liên hệ' : 'contact email'}]</b>`);

const PAGES = {
  en: {
    privacy: {
      title: 'Privacy Policy',
      intro: `This policy explains how the ${APP} Android app (the “app”) and the website teleppapp.com (the “website”) handle information.`,
      sections: [
        ['In short', `<ul>
<li>No account. We do not ask for your name, email address, phone number or password.</li>
<li>Your scripts are stored on your phone, not on our server.</li>
<li>Text sent between your computer and phone is end-to-end encrypted.</li>
<li>No advertising, and no analytics or tracking tools of our own.</li>
<li>AI features send what you give them to Google. See “AI features”.</li>
</ul>`],
        ['Information stored on your phone', `<p>Scripts, display settings, your answers to the first-run questions and the daily AI usage count are stored in the app's private storage. If Android backup is turned on, Android may copy this data to your own backup account or transfer it to a new device. Deleting a script, clearing app data or uninstalling removes it from the phone; backups are managed in your Android settings.</p>`],
        ['AI features', `<p>When you ask the app to write or improve a script, it sends your text, your instructions, any files or images you attach and your app language to Google's Gemini models through Firebase AI Logic. Google processes this under its own terms and privacy policy. The app currently uses the free tier of the Gemini API, under which Google may use submitted content and results to improve its products, and human reviewers may read it.</p>
<p><b>Do not put personal, confidential or sensitive information into AI features.</b> To protect the service from abuse, Firebase App Check also verifies with Google Play that the request comes from a genuine copy of the app.</p>
<p>See the <a href="https://policies.google.com/privacy" rel="noopener">Google Privacy Policy</a> and <a href="https://ai.google.dev/gemini-api/terms" rel="noopener">Gemini API terms</a>. AI features are optional; the rest of the app works without them.</p>`],
        ['Writing on a computer', `<p>The browser and your phone exchange content through our relay server. Content is encrypted on your devices; the key is in the part of the link after “#”, which is never sent to the server, so we cannot read your script.</p>
<ul>
<li>The relay does not save scripts and does not write link IDs or content to its logs.</li>
<li>While connected it holds connection details, including your IP address, in memory to route messages and limit abuse.</li>
<li>When you replace or revoke a link, the server remembers its ID in memory for up to 30 days so the old link can be refused.</li>
<li>Our web server keeps standard access logs (IP address, time, page requested, browser type) for security and troubleshooting. Logging is turned off for pairing links and the relay connection.</li>
</ul>
<p>Anyone who has a script's private link can view and edit that script while your phone is reachable. Keep the link to yourself and replace it if it is shared by mistake.</p>`],
        ['What the website stores in your browser', `<p>The website does not use cookies. It uses your browser's local storage to keep an unsent draft, your chosen language and a list of links you know have been revoked. Clearing site data removes them. Files you import are read in your browser.</p>
<p>The website loads fonts from Google Fonts and two libraries (QR code drawing, Word file reading) from jsDelivr. Those providers receive your IP address and browser information when your browser downloads these files.</p>`],
        ['Permissions the app uses', `<ul>
<li><b>Display over other apps</b>: to show the floating text window.</li>
<li><b>Notifications and background service</b>: to keep the floating window running and let you control it.</li>
<li><b>Battery optimization exemption</b> (optional): so the phone does not close the window.</li>
<li><b>Camera</b>: only to scan the QR code. Images are processed on the phone and are not uploaded. Scanning may be provided by Google Play services.</li>
<li><b>Voice input</b> (optional): handled by your phone's speech recognition service; the app receives only the resulting text.</li>
<li><b>Internet and network state</b>: for AI features and writing on a computer.</li>
<li><b>Vibration</b>: button feedback.</li>
</ul>`],
        ['Sharing', `<p>We do not sell your information. It is shared only with the providers named above to run the features you use, or when required by law.</p>`],
        ['Children', `<p>The app is not directed at children under 13, and we do not knowingly collect their personal information.</p>`],
        ['Your choices', `<p>You can delete scripts and app data at any time, choose not to use AI or computer writing, and turn off permissions in Android settings. If you email us, we use your message and address only to reply, and delete them on request.</p>`],
        ['Changes and contact', `<p>We may update this policy; the date above shows the latest version. Questions or requests: ${contact('en')}.</p>`],
      ],
    },
    terms: {
      title: 'Terms of Use',
      intro: `These terms apply when you use the ${APP} app and the website teleppapp.com. By using them you agree to these terms. If you do not agree, please do not use them.`,
      sections: [
        ['The service', `<p>The app shows your script in a floating window and can help write it with AI. The website lets you write a script on a computer and send it to your phone. Features may have usage limits, such as a daily number of AI requests.</p>`],
        ['Your content', `<p>Your scripts and files remain yours. You are responsible for them and must have the right to use them. You allow us and our providers to process them only as needed to provide the features you use.</p>`],
        ['Acceptable use', `<p>Do not use the service to:</p>
<ul>
<li>create or spread unlawful, fraudulent, hateful or harmful content, or false advertising;</li>
<li>infringe other people's rights, including copyright and privacy;</li>
<li>access other people's scripts or links without permission;</li>
<li>overload, disrupt, reverse engineer to attack, or bypass the limits of the service.</li>
</ul>
<p>When you use the floating window while livestreaming or recording, you are responsible for following the rules of the platform you use.</p>`],
        ['AI-generated content', `<p>AI results can be wrong, incomplete or similar to other content. Check facts, prices, offers and claims before you say or publish them. You are responsible for how you use the results.</p>`],
        ['Private links', `<p>A script's private link works like a key: anyone who has it can edit the script. You are responsible for keeping it safe and replacing it if needed.</p>`],
        ['Availability and changes', `<p>We may change, suspend or stop any feature. Keep your own copy of important scripts.</p>`],
        ['Disclaimer and liability', `<p>The service is provided “as is”, without warranties of any kind. To the extent the law allows, we are not liable for indirect damages, lost income, lost data or interrupted broadcasts arising from use of the service. Nothing here limits rights you have under consumer protection law.</p>`],
        ['Ending use', `<p>You can stop at any time by uninstalling the app and closing the website. We may restrict access if you break these terms.</p>`],
        ['Law, changes and contact', `<p>These terms are governed by the laws of Vietnam, without removing mandatory protections of the country where you live. We may update them; continued use after an update means you accept it. Contact: ${contact('en')}.</p>`],
      ],
    },
  },
  vi: {
    privacy: {
      title: 'Chính sách quyền riêng tư',
      intro: `Chính sách này cho biết ứng dụng Android ${APP} (“ứng dụng”) và trang web teleppapp.com (“trang web”) xử lý thông tin như thế nào.`,
      sections: [
        ['Tóm tắt', `<ul>
<li>Không cần tài khoản. Chúng tôi không hỏi họ tên, email, số điện thoại hay mật khẩu.</li>
<li>Kịch bản được lưu trên điện thoại của bạn, không lưu trên máy chủ của chúng tôi.</li>
<li>Chữ gửi giữa máy tính và điện thoại được mã hóa đầu cuối.</li>
<li>Không có quảng cáo, không gắn công cụ phân tích hay theo dõi của chúng tôi.</li>
<li>Tính năng AI gửi nội dung bạn đưa vào tới Google. Xem mục “Tính năng AI”.</li>
</ul>`],
        ['Thông tin lưu trên điện thoại', `<p>Kịch bản, cài đặt hiển thị, câu trả lời khảo sát lúc mở lần đầu và số lượt AI đã dùng trong ngày được lưu trong bộ nhớ riêng của ứng dụng. Nếu bạn bật sao lưu Android, hệ điều hành có thể chép dữ liệu này vào tài khoản sao lưu của chính bạn hoặc chuyển sang máy mới. Xóa kịch bản, xóa dữ liệu ứng dụng hoặc gỡ ứng dụng sẽ xóa dữ liệu trên máy; bản sao lưu được quản lý trong cài đặt Android.</p>`],
        ['Tính năng AI', `<p>Khi bạn nhờ ứng dụng viết hoặc sửa kịch bản, ứng dụng gửi chữ bạn nhập, yêu cầu của bạn, tệp và ảnh đính kèm cùng ngôn ngữ ứng dụng tới mô hình Gemini của Google qua Firebase AI Logic. Google xử lý theo điều khoản và chính sách riêng của họ. Ứng dụng hiện dùng gói miễn phí của Gemini API; ở gói này Google có thể dùng nội dung gửi lên và kết quả để cải thiện sản phẩm, và người kiểm duyệt của Google có thể đọc chúng.</p>
<p><b>Không đưa thông tin cá nhân, bí mật hay nhạy cảm vào tính năng AI.</b> Để chống lạm dụng, Firebase App Check cũng xác minh với Google Play rằng yêu cầu đến từ ứng dụng thật.</p>
<p>Xem <a href="https://policies.google.com/privacy" rel="noopener">Chính sách quyền riêng tư của Google</a> và <a href="https://ai.google.dev/gemini-api/terms" rel="noopener">điều khoản Gemini API</a>. Tính năng AI là tùy chọn; phần còn lại của ứng dụng vẫn dùng được nếu bạn không dùng.</p>`],
        ['Soạn trên máy tính', `<p>Trình duyệt và điện thoại trao đổi nội dung qua máy chủ chuyển tiếp của chúng tôi. Nội dung được mã hóa trên thiết bị của bạn; khóa nằm ở phần sau dấu “#” của link và không bao giờ gửi lên máy chủ, nên chúng tôi không đọc được kịch bản.</p>
<ul>
<li>Máy chủ chuyển tiếp không lưu kịch bản, không ghi mã link hay nội dung vào nhật ký.</li>
<li>Khi đang kết nối, máy chủ giữ thông tin kết nối, gồm địa chỉ IP, trong bộ nhớ tạm để chuyển tin và chống lạm dụng.</li>
<li>Khi bạn thay hoặc thu hồi link, máy chủ nhớ mã link đó trong bộ nhớ tạm tối đa 30 ngày để từ chối link cũ.</li>
<li>Máy chủ web giữ nhật ký truy cập thông thường (địa chỉ IP, thời gian, trang được mở, loại trình duyệt) để bảo mật và xử lý sự cố. Nhật ký được tắt với link ghép và kết nối chuyển tiếp.</li>
</ul>
<p>Ai có link riêng của một kịch bản đều xem và sửa được kịch bản đó khi điện thoại của bạn đang kết nối. Hãy giữ kín link và thay link mới nếu lỡ chia sẻ.</p>`],
        ['Trang web lưu gì trong trình duyệt', `<p>Trang web không dùng cookie. Trang dùng bộ nhớ cục bộ của trình duyệt để giữ bản nháp chưa gửi, ngôn ngữ bạn chọn và danh sách link đã thu hồi. Xóa dữ liệu trang web sẽ xóa các mục này. Tệp bạn nhập được đọc ngay trong trình duyệt.</p>
<p>Trang tải phông chữ từ Google Fonts và hai thư viện (vẽ mã QR, đọc tệp Word) từ jsDelivr. Các nhà cung cấp này nhận địa chỉ IP và thông tin trình duyệt khi trình duyệt tải các tệp đó.</p>`],
        ['Quyền ứng dụng sử dụng', `<ul>
<li><b>Hiển thị trên ứng dụng khác</b>: để hiện cửa sổ chữ nổi.</li>
<li><b>Thông báo và dịch vụ chạy nền</b>: để giữ cửa sổ nổi hoạt động và cho bạn điều khiển.</li>
<li><b>Bỏ qua tối ưu pin</b> (tùy chọn): để máy không tự đóng cửa sổ nổi.</li>
<li><b>Camera</b>: chỉ để quét mã QR. Hình được xử lý trên điện thoại, không tải lên. Việc quét có thể do Dịch vụ Google Play đảm nhận.</li>
<li><b>Nhập bằng giọng nói</b> (tùy chọn): do dịch vụ nhận dạng giọng nói của điện thoại xử lý; ứng dụng chỉ nhận chữ kết quả.</li>
<li><b>Internet và trạng thái mạng</b>: cho tính năng AI và soạn trên máy tính.</li>
<li><b>Rung</b>: phản hồi khi bấm nút.</li>
</ul>`],
        ['Chia sẻ thông tin', `<p>Chúng tôi không bán thông tin của bạn. Thông tin chỉ được chuyển tới các nhà cung cấp nêu trên để chạy tính năng bạn dùng, hoặc khi pháp luật yêu cầu.</p>`],
        ['Trẻ em', `<p>Ứng dụng không hướng tới trẻ em dưới 13 tuổi và chúng tôi không chủ ý thu thập thông tin cá nhân của trẻ em.</p>`],
        ['Lựa chọn của bạn', `<p>Bạn có thể xóa kịch bản và dữ liệu ứng dụng bất cứ lúc nào, không dùng AI hay soạn trên máy tính, và tắt quyền trong cài đặt Android. Nếu bạn gửi email cho chúng tôi, chúng tôi chỉ dùng nội dung và địa chỉ đó để trả lời, và xóa khi bạn yêu cầu.</p>`],
        ['Thay đổi và liên hệ', `<p>Chúng tôi có thể cập nhật chính sách này; ngày ở đầu trang là phiên bản mới nhất. Câu hỏi hoặc yêu cầu xin gửi tới: ${contact('vi')}.</p>`],
      ],
    },
    terms: {
      title: 'Điều khoản sử dụng',
      intro: `Điều khoản này áp dụng khi bạn dùng ứng dụng ${APP} và trang web teleppapp.com. Việc sử dụng nghĩa là bạn đồng ý với điều khoản. Nếu không đồng ý, vui lòng không sử dụng.`,
      sections: [
        ['Dịch vụ', `<p>Ứng dụng hiển thị kịch bản trong cửa sổ nổi và có thể hỗ trợ viết bằng AI. Trang web cho phép soạn kịch bản trên máy tính và gửi sang điện thoại. Một số tính năng có giới hạn sử dụng, ví dụ số lượt AI mỗi ngày.</p>`],
        ['Nội dung của bạn', `<p>Kịch bản và tệp vẫn thuộc về bạn. Bạn chịu trách nhiệm về chúng và phải có quyền sử dụng. Bạn cho phép chúng tôi và nhà cung cấp xử lý chúng chỉ trong phạm vi cần để chạy tính năng bạn dùng.</p>`],
        ['Sử dụng hợp lệ', `<p>Không dùng dịch vụ để:</p>
<ul>
<li>tạo hoặc phát tán nội dung trái pháp luật, lừa đảo, thù ghét, gây hại hoặc quảng cáo sai sự thật;</li>
<li>xâm phạm quyền của người khác, gồm bản quyền và quyền riêng tư;</li>
<li>truy cập kịch bản hay link của người khác khi chưa được phép;</li>
<li>làm quá tải, phá hoại, dịch ngược nhằm tấn công, hoặc vượt giới hạn của dịch vụ.</li>
</ul>
<p>Khi dùng cửa sổ nổi lúc livestream hoặc quay video, bạn chịu trách nhiệm tuân thủ quy định của nền tảng bạn dùng.</p>`],
        ['Nội dung do AI tạo', `<p>Kết quả AI có thể sai, thiếu hoặc giống nội dung khác. Hãy kiểm tra thông tin, giá, khuyến mãi và lời quảng cáo trước khi nói hoặc đăng. Bạn chịu trách nhiệm về cách sử dụng kết quả.</p>`],
        ['Link riêng', `<p>Link riêng của kịch bản giống như chìa khóa: ai có link đều sửa được kịch bản. Bạn chịu trách nhiệm giữ kín và thay link khi cần.</p>`],
        ['Tính sẵn sàng và thay đổi', `<p>Chúng tôi có thể thay đổi, tạm ngưng hoặc ngừng bất kỳ tính năng nào. Hãy tự giữ bản sao những kịch bản quan trọng.</p>`],
        ['Miễn trừ và giới hạn trách nhiệm', `<p>Dịch vụ được cung cấp theo hiện trạng, không kèm bảo đảm nào. Trong phạm vi pháp luật cho phép, chúng tôi không chịu trách nhiệm về thiệt hại gián tiếp, mất thu nhập, mất dữ liệu hoặc gián đoạn buổi phát sóng phát sinh từ việc dùng dịch vụ. Không điều nào ở đây hạn chế quyền của bạn theo pháp luật bảo vệ người tiêu dùng.</p>`],
        ['Chấm dứt sử dụng', `<p>Bạn có thể ngừng bất cứ lúc nào bằng cách gỡ ứng dụng và đóng trang web. Chúng tôi có thể hạn chế truy cập nếu bạn vi phạm điều khoản.</p>`],
        ['Luật áp dụng, thay đổi và liên hệ', `<p>Điều khoản này theo pháp luật Việt Nam, không làm mất các bảo vệ bắt buộc của nước nơi bạn sống. Chúng tôi có thể cập nhật điều khoản; tiếp tục sử dụng sau khi cập nhật nghĩa là bạn chấp nhận. Liên hệ: ${contact('vi')}.</p>`],
      ],
    },
  },
};

const UI = {
  en: { home: '/en', prefix: '', updated: 'Last updated', other: ['vi', 'Tiếng Việt'], privacy: 'Privacy Policy', terms: 'Terms of Use', nav: 'Legal pages' },
  vi: { home: '/vi', prefix: '/vi', updated: 'Cập nhật', other: ['en', 'English'], privacy: 'Chính sách quyền riêng tư', terms: 'Điều khoản sử dụng', nav: 'Trang pháp lý' },
};

function page(lang, name) {
  const u = UI[lang];
  const { title, intro, sections } = PAGES[lang][name];
  const [otherLang, otherName] = u.other;
  const link = (n) => `<a href="${u.prefix}/${n}"${n === name ? ' aria-current="page"' : ''}>${u[n]}</a>`;
  return `<!doctype html>
<!-- Tạo bởi web/legal/build.mjs: sửa ở đó, đừng sửa tệp này. -->
<html lang="${lang}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="theme-color" content="#F7F6F3">
  <title>${title} – ${APP}</title>
  <link rel="alternate" hreflang="en" href="/${name}">
  <link rel="alternate" hreflang="vi" href="/vi/${name}">
  <link rel="icon" href="/favicon.ico" sizes="any">
  <link rel="icon" href="/favicon-32.png" type="image/png" sizes="32x32">
  <link rel="apple-touch-icon" href="/apple-touch-icon.png">
  <link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700;800&display=swap" rel="stylesheet">
  <link rel="stylesheet" href="/styles.css">
</head>
<body>
  <header class="topbar">
    <div class="topbar-inner">
      <a class="brand" href="${u.home}">
        <span class="brand-mark" aria-hidden="true"><img src="/logo.png" alt="" width="36" height="36"></span>
        <span class="brand-text">${APP}</span>
      </a>
      <div class="topbar-status">
        <a class="legal-lang" href="${otherLang === 'vi' ? '/vi' : ''}/${name}" hreflang="${otherLang}" lang="${otherLang}">${otherName}</a>
      </div>
    </div>
  </header>
  <main class="legal">
    <nav class="legal-tabs" aria-label="${u.nav}">${link('privacy')}${link('terms')}</nav>
    <article class="legal-doc">
      <h1>${title}</h1>
      <p class="legal-date">${u.updated}: ${UPDATED[lang]}</p>
      <p>${intro}</p>
${sections.map(([h, body]) => `      <h2>${h}</h2>\n      ${body}`).join('\n')}
    </article>
  </main>
</body>
</html>
`;
}

for (const lang of Object.keys(PAGES)) {
  const dir = path.join(out, UI[lang].prefix);
  fs.mkdirSync(dir, { recursive: true });
  for (const name of Object.keys(PAGES[lang])) fs.writeFileSync(path.join(dir, `${name}.html`), page(lang, name));
}
console.log('Đã tạo /privacy, /terms, /vi/privacy, /vi/terms');
if (!CONTACT_EMAIL) console.warn('⚠ Chưa điền CONTACT_EMAIL trong web/legal/build.mjs: trang đang hiện chỗ trống [email liên hệ].');
