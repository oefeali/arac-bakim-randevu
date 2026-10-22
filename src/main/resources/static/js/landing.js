/* ===========================================================
   TANITIM SAYFASI (girişsiz ilk ekran): ne yapıyoruz, ne kadar sürer, ne kadar tutar, ne zaman açığız.
   Saatler sunucudaki randevu kurallarından gelir (GET /public/site); hizmet/fiyat kataloğu core.js'tedir.
   =========================================================== */
import { esc, icon, SERVICE_LABEL, SERVICES, toast } from "./core.js";
import { loadSiteInfo } from "./auth.js";

const DAYS = [["MONDAY", "Pazartesi"], ["TUESDAY", "Salı"], ["WEDNESDAY", "Çarşamba"], ["THURSDAY", "Perşembe"],
  ["FRIDAY", "Cuma"], ["SATURDAY", "Cumartesi"], ["SUNDAY", "Pazar"]];
const hhmm = (h) => `${String(h).padStart(2, "0")}:00`;

/** Açık günleri ardışık aralıklara toplar: ["SUNDAY"] → "Pazartesi – Cumartesi". */
function openDays(closed) {
  const runs = [];
  DAYS.forEach(([key, name], i) => {
    if (closed.includes(key)) return;
    const last = runs[runs.length - 1];
    if (last && last.end === i - 1) { last.end = i; last.to = name; } else runs.push({ end: i, from: name, to: name });
  });
  return runs.map((r) => (r.from === r.to ? r.from : `${r.from} – ${r.to}`)).join(", ");
}

export async function renderLanding(c, { onAuth, onGuest }) {
  const info = await loadSiteInfo();
  const h = info.hours;
  const closed = (h && h.closedDays) || [];
  const cta = info.guestLogin
    ? `<button class="btn btn-primary" id="lGuest">${icon("user", 16)} Misafir olarak dene</button>
       <button class="btn btn-light" data-auth="register">Hesap oluştur</button>`
    : `<button class="btn btn-primary" data-auth="register">${icon("calendar", 16)} Randevu al</button>
       <button class="btn btn-light" data-auth="login">Giriş yap</button>`;
  const contact = [
    info.address && ["Adres", esc(info.address)],
    info.phone && ["Telefon", `<a class="linklike" href="tel:${esc(info.phone)}">${esc(info.phone)}</a>`],
    info.contactEmail && ["E-posta", `<a class="linklike" href="mailto:${esc(info.contactEmail)}">${esc(info.contactEmail)}</a>`],
  ].filter(Boolean);

  c.innerHTML = `
    <div class="landing">
      <section class="l-hero">
        <div class="l-hero-text">
          <h1>Aracınızın bakımını telefonla uğraşmadan planlayın.</h1>
          <p>Boş saatleri anlık görün, randevunuzu birkaç adımda alın; onaydan teslime kadar her adımı ve ücreti buradan takip edin.</p>
          <div class="hero-cta">${cta}</div>
          ${info.guestLogin ? `<p class="l-note">Kayıt gerekmez: size özel, örnek verili geçici bir müşteri hesabı açılır ve ${esc(String(info.guestTtlHours))} saat sonra silinir.</p>` : ""}
        </div>
        <div class="l-art" role="img" aria-label="Yandan görünen bir otomobil çizimi"></div>
      </section>

      <section class="l-section" aria-labelledby="lSvc">
        <h2 id="lSvc">Hizmetler ve tahmini ücretler</h2>
        <ul class="svc-list">${Object.keys(SERVICES).map((k) => `
          <li class="svc-row"><div class="svc-row-main"><h3>${esc(SERVICE_LABEL[k])}</h3><p>${esc(SERVICES[k].desc)}</p></div>
            <span class="svc-time">${esc(SERVICES[k].time)}</span><span class="svc-price">${esc(SERVICES[k].price)}</span></li>`).join("")}
        </ul>
        <p class="l-fine">Ücretler tahminidir; kesin ücret aracınız incelendikten sonra onayınıza sunulur.</p>
      </section>

      <section class="l-section l-info">
        ${h ? `<div>
          <h2>Çalışma saatleri</h2>
          <dl class="l-dl">
            <dt>${esc(openDays(closed))}</dt><dd>${hhmm(h.open)} – ${hhmm(h.close)}</dd>
            ${h.breakStart < h.breakEnd ? `<dt>Öğle arası</dt><dd>${hhmm(h.breakStart)} – ${hhmm(h.breakEnd)}</dd>` : ""}
            ${closed.length ? `<dt>${esc(DAYS.filter(([d]) => closed.includes(d)).map(([, n]) => n).join(", "))}</dt><dd>Kapalı</dd>` : ""}
          </dl>
          <p class="l-fine">Randevular saatlik dilimlerle, en fazla ${esc(String(h.maxAdvanceDays))} gün ileriye alınır; dolu saatler sistemde kapalı görünür.</p>
        </div>` : ""}
        <div>
          <h2>Nasıl işler?</h2>
          <ol class="l-steps">
            <li>Aracınızı ekleyin, hizmeti ve boş bir saati seçin.</li>
            <li>Servis talebinizi onaylar; ustanızı ve tahmini ücreti randevunuza yazar.</li>
            <li>İşin her adımını, servis notlarını ve geçmişinizi buradan izleyin.</li>
          </ol>
          ${contact.length ? `<dl class="l-dl l-contact">${contact.map(([k, v]) => `<dt>${k}</dt><dd>${v}</dd>`).join("")}</dl>` : ""}
        </div>
      </section>

      <footer class="l-footer"><span>© ${new Date().getFullYear()} ${esc(info.name || "AutoServis")}</span>
        <a class="linklike" href="#gizlilik">Gizlilik ve KVKK</a></footer>
    </div>`;

  c.querySelectorAll("[data-auth]").forEach((b) => (b.onclick = () => onAuth(b.dataset.auth)));
  const g = c.querySelector("#lGuest");
  if (g) g.onclick = async () => {
    g.disabled = true;
    try { await onGuest(); } catch (e) { toast(e.message, "error"); g.disabled = false; }
  };
}
