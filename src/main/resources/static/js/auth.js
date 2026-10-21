/* ===========================================================
   Oturum, giriş/kayıt ekranları ve profil sayfası
   =========================================================== */
import { $, api, clearInvalid, closeModal, esc, field, getToken, icon, openModal, setToken, showFieldErrors, toast, val } from "./core.js";

/** Oturumdaki kullanıcı (UserResponse) — null ise giriş yapılmamıştır. */
export const session = { user: null };
export const isAdmin = () => !!session.user && session.user.role === "ADMIN";
/** Herkese açık demodaki geçici misafir hesabı mı? (arayüz bazı alanları gizler; asıl yaptırım sunucudadır) */
export const isGuest = () => !!session.user && !!session.user.guest;
let siteInfo = null;
/** İşletme/demo bilgisi (GET /public/site); bir kez çekilir, hata olursa misafir girişi gösterilmez. */
export async function loadSiteInfo() {
  if (siteInfo) return siteInfo;
  try { siteInfo = await api("GET", "/public/site", undefined, { auth: false }); } catch (_) { siteInfo = { guestLogin: false }; }
  return siteInfo;
}
export const fullName = () => {
  const u = session.user;
  if (!u) return "";
  return isAdmin() ? "Yönetici" : `${u.firstName || ""} ${u.lastName || ""}`.trim() || u.email;
};

/** Kayıtlı jeton varsa sunucudan kullanıcıyı doğrular; geçersizse jetonu siler. */
export async function restoreSession() {
  if (!getToken()) return false;
  try { session.user = await api("GET", "/auth/me"); return true; }
  catch (e) { if (e.status === 401 || e.status === 403) setToken(null); session.user = null; return false; } // sunucu açılırken/ağ yokken jeton silinmez
}

export function logout() { setToken(null); session.user = null; }

async function applyAuthResponse(res) { setToken(res.token); session.user = res.user; }

/** Herkese açık demo: parolasız, geçici bir müşteri (misafir) oturumu açar. Sunucuda kapalıysa hata fırlatır. */
export async function startGuest() {
  await applyAuthResponse(await api("POST", "/auth/guest", undefined, { auth: false }));
  toast("Demo hesabınız hazır. İyi gezintiler!");
}

/* ===========================================================
   GİRİŞ / KAYIT EKRANI
   =========================================================== */
const authArt = () => `
      <div class="auth-art" style="background-image:linear-gradient(180deg,rgba(10,10,10,.25),rgba(10,10,10,.78)),url('/img/hero.svg')">
        <div class="auth-art-inner">
          <h2>Aracınız için kusursuz servis deneyimi.</h2>
          <ul class="auth-points">
            <li>${icon("calendar", 18)} Birkaç adımda online randevu</li>
            <li>${icon("wrench", 18)} Uzman ustalar, şeffaf süreç</li>
            <li>${icon("shield", 18)} Servis geçmişiniz güvende</li>
          </ul>
        </div>
      </div>`;

/** Giriş ekranı düzeninde tek kartlık sayfa (parola sıfırlama, zorunlu parola değiştirme). */
function authSingle(container, title, inner) {
  container.innerHTML = `<section class="auth">${authArt()}<div class="auth-panel"><div class="auth-card">
    <h1 class="auth-title">${esc(title)}</h1>${inner}</div></div></section>`;
}

export function renderAuthScreen(container, { mode = "login", notice = "", onDone }) {
  const isLogin = mode === "login";
  container.innerHTML = `
    <section class="auth">
      ${authArt()}
      <div class="auth-panel">
        <div class="auth-card">
          <div class="auth-tabs" role="tablist">
            <button role="tab" aria-selected="${isLogin}" class="auth-tab ${isLogin ? "active" : ""}" data-mode="login">Giriş Yap</button>
            <button role="tab" aria-selected="${!isLogin}" class="auth-tab ${!isLogin ? "active" : ""}" data-mode="register">Kayıt Ol</button>
          </div>
          ${notice ? `<div class="notice" role="status">${icon("alert", 16)} <span>${esc(notice)}</span></div>` : ""}
          <div class="notice error" id="authErr" role="alert" hidden></div>
          <form id="authForm" novalidate>${isLogin ? loginFields() : registerFields()}
            <button class="btn btn-primary btn-block" id="authSubmit" type="submit">${isLogin ? "Giriş Yap" : "Hesap Oluştur"}</button>
          </form>
          <div id="guestBox"></div>
          <p class="auth-legal"><a class="linklike" href="#">Tanıtım sayfası</a> · <a class="linklike" href="#gizlilik">Gizlilik ve KVKK</a></p>
          <p class="auth-switch">${isLogin
            ? 'Hesabınız yok mu? <button class="linklike" data-mode="register">Kayıt olun</button>'
            : 'Zaten hesabınız var mı? <button class="linklike" data-mode="login">Giriş yapın</button>'}</p>
        </div>
      </div>
    </section>`;

  container.querySelectorAll("[data-mode]").forEach((b) => (b.onclick = (e) => { e.preventDefault(); renderAuthScreen(container, { mode: b.dataset.mode, onDone }); }));
  const form = $("#authForm");
  const err = $("#authErr");
  const showErr = (m) => { err.textContent = m; err.hidden = false; };
  const first = form.querySelector("input"); if (first) first.focus();
  const fb = document.getElementById("forgotBtn");
  if (fb) fb.onclick = () => forgotDialog(val("aEmail"));

  // Herkese açık demo: parolasız "Misafir olarak dene" (yalnızca sunucuda açıksa görünür)
  loadSiteInfo().then((info) => {
    const box = document.getElementById("guestBox");
    if (!info.guestLogin || !box) return;
    box.innerHTML = `
      <div class="auth-or"><span>veya</span></div>
      <button class="btn btn-light btn-block" id="guestBtn" type="button">${icon("user", 16)} Misafir olarak dene</button>
      <p class="auth-guest-note">Kayıt gerekmez. Size özel, geçici bir <strong>müşteri</strong> hesabı ve örnek veriler hazırlanır
        (yaklaşık ${esc(String(info.guestTtlHours))} saat sonra silinir). Yönetici yetkisi verilmez.</p>`;
    document.getElementById("guestBtn").onclick = async (e) => {
      const gb = e.currentTarget; clearInvalid(); err.hidden = true; gb.disabled = true;
      try {
        await startGuest();
        onDone();
      } catch (ex) { showErr(ex.message); gb.disabled = false; }
    };
  });

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    clearInvalid(); err.hidden = true;
    const btn = $("#authSubmit"); btn.disabled = true;
    try {
      if (isLogin) {
        await applyAuthResponse(await api("POST", "/auth/login", { email: val("aEmail"), password: document.getElementById("aPass").value }, { auth: false }));
      } else {
        await applyAuthResponse(await api("POST", "/auth/register", {
          firstName: val("rFirst"), lastName: val("rLast"), phone: val("rPhone").replace(/\D/g, ""), email: val("rEmail"),
          password: document.getElementById("rPass").value, address: val("rAddr") || null,
        }, { auth: false }));
        toast("Hesabınız oluşturuldu. Hoş geldiniz!");
      }
      onDone();
    } catch (ex) {
      if (!showFieldErrors(ex)) showErr(ex.message);
      btn.disabled = false;
    }
  });
}

const loginFields = () => `
  ${field("aEmail", "E-posta", '<input class="input" id="aEmail" name="email" type="email" autocomplete="username" required>', { name: "email" })}
  ${field("aPass", "Parola", '<input class="input" id="aPass" name="password" type="password" autocomplete="current-password" required>', { name: "password" })}
  <p class="forgot-row"><button type="button" class="linklike" id="forgotBtn">Parolamı unuttum</button></p>`;

/** "Parolamı unuttum": yanıt hesap olsun olmasın aynıdır (sunucu kimin kayıtlı olduğunu söylemez). */
function forgotDialog(email) {
  openModal({
    title: "Parolamı unuttum", icon: "lock", size: "sm", okText: "Bağlantı gönder",
    bodyHtml: `<div id="fgBody"><p style="margin-top:0">Hesabınızın e-posta adresini girin; parolanızı yenilemeniz için bir bağlantı gönderelim (30 dakika geçerli).</p>
      ${field("fgEmail", "E-posta", `<input class="input" id="fgEmail" type="email" autocomplete="email" value="${esc(email)}">`, { req: true, name: "email" })}
      <p class="form-hint">E-posta gelmezse servisi arayın: yönetici size geçici bir parola verebilir.</p></div>`,
    onOk: async () => {
      clearInvalid();
      try {
        const res = await api("POST", "/auth/password/forgot", { email: val("fgEmail") }, { auth: false });
        $("#fgBody").innerHTML = `<div class="notice" role="status">${icon("mail", 16)} <span>${esc(res.message)}</span></div>`;
        const ok = $("#mOk"); if (ok) ok.remove();
        const c = $("#mCancel"); if (c) { c.textContent = "Kapat"; c.focus(); }
      } catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}

const newPasswordField = (id) => field(id, "Yeni parola", `<input class="input" id="${id}" type="password" autocomplete="new-password" placeholder="En az 8 karakter, harf ve rakam">`, { req: true, name: "newPassword" });

/** E-postadaki bağlantı (#parola-sifirla/<jeton>): yeni parola belirleme. */
export function renderResetScreen(container, { token, onDone }) {
  authSingle(container, "Yeni parola belirleyin", `
    <div class="notice error" id="rsErr" role="alert" hidden></div>
    <form id="rsForm" novalidate>${newPasswordField("rsPass")}
      <button class="btn btn-primary btn-block" type="submit" id="rsBtn">Parolayı kaydet</button></form>
    <p class="auth-legal"><a class="linklike" href="#giris">Girişe dön</a></p>`);
  $("#rsPass").focus();
  $("#rsForm").addEventListener("submit", async (e) => {
    e.preventDefault(); clearInvalid();
    const btn = $("#rsBtn"), err = $("#rsErr"); btn.disabled = true; err.hidden = true;
    try {
      await api("POST", "/auth/password/reset", { token, newPassword: $("#rsPass").value }, { auth: false });
      onDone();
    } catch (ex) {
      if (!showFieldErrors(ex)) { err.textContent = ex.message; err.hidden = false; }
      btn.disabled = false;
    }
  });
}

/** Yöneticinin verdiği geçici parolayla girildi: yeni parola belirlenmeden uygulama açılmaz (sunucu da diğer istekleri reddeder). */
export function renderForcedPasswordChange(container, { onDone, onLogout }) {
  authSingle(container, "Parolanızı değiştirin", `
    <p class="form-hint" style="margin:0 0 18px">Hesabınıza servisin verdiği geçici parolayla giriş yaptınız. Devam etmek için kendinize yeni bir parola belirleyin.</p>
    <form id="fcForm" novalidate>
      ${field("fcOld", "Geçici parola", '<input class="input" id="fcOld" type="password" autocomplete="current-password">', { req: true, name: "currentPassword" })}
      ${newPasswordField("fcNew")}
      <button class="btn btn-primary btn-block" type="submit" id="fcBtn">Parolayı kaydet</button></form>
    <p class="auth-legal"><button class="linklike" type="button" id="fcOut">Çıkış yap</button></p>`);
  $("#fcOld").focus();
  $("#fcOut").onclick = onLogout;
  $("#fcForm").addEventListener("submit", async (e) => {
    e.preventDefault(); clearInvalid();
    const btn = $("#fcBtn"); btn.disabled = true;
    try {
      await api("POST", "/auth/password", { currentPassword: $("#fcOld").value, newPassword: $("#fcNew").value });
      session.user = await api("GET", "/auth/me");
      toast("Parolanız güncellendi");
      onDone();
    } catch (ex) { if (!showFieldErrors(ex)) toast(ex.message, "error"); btn.disabled = false; }
  });
}

const registerFields = () => `
  <div class="grid-2">
    ${field("rFirst", "Ad", '<input class="input" id="rFirst" autocomplete="given-name">', { req: true, name: "firstName" })}
    ${field("rLast", "Soyad", '<input class="input" id="rLast" autocomplete="family-name">', { req: true, name: "lastName" })}
  </div>
  ${field("rPhone", "Telefon", '<input class="input" id="rPhone" inputmode="numeric" placeholder="5xxxxxxxxx" autocomplete="tel">', { req: true, name: "phone" })}
  ${field("rEmail", "E-posta", '<input class="input" id="rEmail" type="email" autocomplete="email">', { req: true, name: "email" })}
  ${field("rPass", "Parola", '<input class="input" id="rPass" type="password" autocomplete="new-password" placeholder="En az 8 karakter, harf ve rakam">', { req: true, name: "password" })}
  ${field("rAddr", "Adres (opsiyonel)", '<input class="input" id="rAddr" autocomplete="street-address">', { name: "address" })}`;

/* ===========================================================
   PROFİL (müşteri: bilgi + parola; yönetici: parola)
   =========================================================== */
export async function loadProfile() {
  const c = $("#content");
  const u = session.user;
  const admin = isAdmin();
  const guest = isGuest();
  c.innerHTML = `
    <div class="head-row"><div class="section-head"><h1>Profil</h1></div></div>
    <div class="profile-grid">
      <div class="card">
        <div class="card-head"><h3>${icon("user", 18)} Kişisel Bilgiler</h3>${admin ? '<span class="chip">Yönetici</span>' : guest ? '<span class="chip">Misafir</span>' : ""}</div>
        <div class="card-body">
          ${field("pEmail", "E-posta (giriş adı)", `<input class="input" id="pEmail" value="${esc(u.email)}" disabled>`)}
          ${admin ? `<p class="muted" style="margin:0">Yönetici hesabının müşteri profili yoktur.</p>` : `
          <div class="grid-2">
            ${field("pFirst", "Ad", `<input class="input" id="pFirst" value="${esc(u.firstName)}">`, { req: true, name: "firstName" })}
            ${field("pLast", "Soyad", `<input class="input" id="pLast" value="${esc(u.lastName)}">`, { req: true, name: "lastName" })}
          </div>
          ${field("pPhone", "Telefon", `<input class="input" id="pPhone" value="${esc(u.phone)}">`, { req: true, name: "phone" })}
          ${field("pAddr", "Adres", `<textarea class="input" id="pAddr">${esc(u.address || "")}</textarea>`, { name: "address" })}
          <button class="btn btn-primary" id="pSave">Kaydet</button>`}
        </div>
      </div>
      ${guest ? `
      <div class="card">
        <div class="card-head"><h3>${icon("shield", 18)} Demo (misafir) hesabı</h3></div>
        <div class="card-body">
          <p style="margin-top:0">Bu hesap yalnızca denemek içindir: parolası yoktur ve verileriniz birkaç saat sonra <strong>otomatik silinir</strong>.
            Parola değiştirme, hesap silme ve dosya yükleme misafir hesabında kapalıdır.</p>
          <button class="btn btn-primary" id="guestSignup">Kendi hesabımı oluştur</button>
        </div>
      </div>` : `
      <div class="card">
        <div class="card-head"><h3>${icon("lock", 18)} Parola Değiştir</h3></div>
        <div class="card-body">
          ${field("wOld", "Mevcut Parola", '<input class="input" id="wOld" type="password" autocomplete="current-password">', { req: true, name: "currentPassword" })}
          ${field("wNew", "Yeni Parola", '<input class="input" id="wNew" type="password" autocomplete="new-password" placeholder="En az 8 karakter, harf ve rakam">', { req: true, name: "newPassword" })}
          <button class="btn btn-primary" id="wSave">Parolayı Güncelle</button>
        </div>
      </div>`}
    </div>
    ${admin || guest ? "" : `
    <div class="card danger-zone">
      <div class="card-head"><h3>${icon("alert", 18)} Hesabı Sil</h3></div>
      <div class="card-body">
        <p style="margin-top:0">Hesabınızı silerseniz profiliniz, araçlarınız, servis geçmişiniz ve yüklediğiniz fotoğraflar <strong>kalıcı olarak silinir</strong>. Bu işlem geri alınamaz. Aktif randevunuz varken hesap silinemez.</p>
        <button class="btn btn-danger" id="delAcct">Hesabımı kalıcı olarak sil</button>
        <p class="muted" style="margin-bottom:0;font-size:13px"><a href="#gizlilik">Gizlilik ve KVKK bilgilendirmesi</a></p>
      </div>
    </div>`}`;

  const save = $("#pSave");
  if (save) save.onclick = async () => {
    clearInvalid();
    try {
      session.user = await api("PUT", "/auth/me", { firstName: val("pFirst"), lastName: val("pLast"), phone: val("pPhone").replace(/\D/g, ""), address: val("pAddr") || null });
      toast("Profiliniz güncellendi");
      document.dispatchEvent(new CustomEvent("session-changed"));
    } catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
  };
  const del = $("#delAcct");
  if (del) del.onclick = () => openModal({
    title: "Hesabı kalıcı olarak sil", icon: "alert", size: "sm", okText: "Evet, hesabımı sil", okClass: "btn-danger",
    bodyHtml: `<p style="margin-top:0">Bu işlem <strong>geri alınamaz</strong>. Devam etmek için parolanızı girin.</p>
      ${field("dPass", "Parola", '<input class="input" id="dPass" type="password" autocomplete="current-password">', { req: true, name: "password" })}`,
    onOk: async () => {
      clearInvalid();
      try {
        await api("DELETE", "/auth/me", { password: document.getElementById("dPass").value });
        closeModal(); logout();
        document.dispatchEvent(new CustomEvent("account-deleted"));
      } catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
  const gs = $("#guestSignup");
  if (gs) gs.onclick = () => document.dispatchEvent(new CustomEvent("guest-signup"));
  const wSave = $("#wSave");
  if (wSave) wSave.onclick = async () => {
    clearInvalid();
    try {
      await api("POST", "/auth/password", { currentPassword: document.getElementById("wOld").value, newPassword: document.getElementById("wNew").value });
      document.getElementById("wOld").value = ""; document.getElementById("wNew").value = "";
      toast("Parolanız güncellendi");
    } catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
  };
}
