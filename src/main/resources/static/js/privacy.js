/* ===========================================================
   GİZLİLİK / KVKK AYDINLATMA metni (giriş yapılmadan da görülebilir)
   İşletme adı ve iletişim e-postası sunucudan gelir (GET /api/v1/public/site → SITE_NAME, SITE_CONTACT_EMAIL).
   =========================================================== */
import { $, api, esc, icon } from "./core.js";

export async function renderPrivacy(target, { onBack } = {}) {
  let site = { name: "AutoServis", contactEmail: "" };
  try { site = await api("GET", "/public/site", undefined, { auth: false }); } catch (_) { /* varsayılan metin */ }
  const contact = site.contactEmail
    ? `<a href="mailto:${esc(site.contactEmail)}">${esc(site.contactEmail)}</a>`
    : "servis yönetimiyle (iletişim bilgisi işletme tarafından yapılandırılır)";
  target.innerHTML = `
    <article class="legal">
      ${onBack ? `<button class="btn btn-light btn-sm" id="privBack">${icon("left", 14)} Girişe dön</button>` : ""}
      <span class="micro" style="display:block;margin-top:18px">Gizlilik</span>
      <h1>Gizlilik ve KVKK Aydınlatma Metni</h1>
      <p class="muted">6698 sayılı Kişisel Verilerin Korunması Kanunu (KVKK) kapsamında bilgilendirme.</p>

      <h2>Veri sorumlusu</h2>
      <p><strong>${esc(site.name)}</strong> — iletişim: ${contact}.</p>

      <h2>Hangi verileri işliyoruz?</h2>
      <ul>
        <li><strong>Hesap:</strong> e-posta adresi ve parola (parola yalnızca geri döndürülemez <em>BCrypt özeti</em> olarak saklanır; kendisi hiçbir zaman saklanmaz veya kaydedilmez).</li>
        <li><strong>Profil:</strong> ad, soyad, telefon ve (verdiyseniz) adres.</li>
        <li><strong>Araç ve servis:</strong> plaka, marka/model/yıl, kilometre, isteğe bağlı yüklediğiniz araç fotoğrafı; randevu tarihi, hizmet türü, açıklamalar, usta ataması, tahmini ücret ve servis notları.</li>
      </ul>

      <h2>Ne amaçla ve hangi hukuki sebeple?</h2>
      <p>Servis randevusu oluşturmak, iş sürecini yürütmek ve sizinle iletişim kurmak için; bir sözleşmenin kurulması/ifası için gerekli olması (KVKK m.5/2-c) ve meşru menfaat (m.5/2-f) kapsamında. Verileriniz pazarlama veya profilleme için kullanılmaz ve <strong>üçüncü taraflarla paylaşılmaz</strong>.</p>

      <h2>Çerezler ve izleme</h2>
      <p>Uygulama <strong>çerez kullanmaz</strong>, reklam veya analiz aracı içermez, üçüncü taraf sitelere istek yapmaz. Oturumunuz, tarayıcınızın yerel depolamasında tutulan imzalı bir oturum jetonuyla sürdürülür; çıkış yaptığınızda silinir.</p>

      <h2>Saklama ve silme</h2>
      <p>Verileriniz hesabınız açık olduğu sürece saklanır. <strong>Hesabınızı dilediğiniz zaman Profil sayfasından kalıcı olarak silebilirsiniz;</strong> bu işlem profilinizi, araçlarınızı, servis geçmişinizi ve yüklediğiniz fotoğrafları da siler ve geri alınamaz (aktif randevunuz varken silinemez).</p>

      <h2>Haklarınız (KVKK m.11)</h2>
      <p>Verilerinizin işlenip işlenmediğini öğrenme, bilgi talep etme, düzeltilmesini veya silinmesini isteme, itiraz etme ve zarar hâlinde tazminat talep etme haklarına sahipsiniz. Düzeltme ve silme işlemlerini Profil sayfasından kendiniz yapabilir; diğer talepleriniz için ${contact} üzerinden bize ulaşabilirsiniz.</p>

      <h2>Güvenlik</h2>
      <p>Bağlantılar HTTPS ile korunmalıdır; parolalar özetlenir; her müşteri yalnızca kendi kayıtlarına erişebilir; yüklenen dosyalar doğrulanır; giriş denemeleri sınırlanır.</p>

      <p class="legal-note">Bu metin genel bir bilgilendirme şablonudur. Uygulamayı gerçek verilerle yayına almadan önce işletmenizin durumuna göre hukuki danışmanlıkla gözden geçirin.</p>
    </article>`;
  const back = $("#privBack");
  if (back) back.onclick = onBack;
}
