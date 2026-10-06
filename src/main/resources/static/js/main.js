/* ===========================================================
   AutoServis — giriş noktası: oturum, role göre menü ve yönlendirme
   Rol bazlı ekranlar: ADMIN (yönetim paneli) ve CUSTOMER (müşteri portalı).
   NOT: Menü gizlemek güvenlik DEĞİL, kullanım kolaylığıdır; asıl yetkilendirme sunucudadır (403/404).
   =========================================================== */
import { $, api, esc, go, icon, initials, qs, setUnauthorizedHandler, skeleton } from "./core.js";
import { fullName, isAdmin, isGuest, loadProfile, logout, renderAuthScreen, restoreSession, session } from "./auth.js";
import { renderPrivacy } from "./privacy.js";
import { loadBooking } from "./booking.js";
import { loadCustomerHome, loadMyAppointments, loadMyVehicles } from "./customer.js";
import { loadAdminAppointments, loadAdminDashboard } from "./admin.js";
import { loadCustomers, loadMechanics, loadUsers, loadVehicles } from "./admin-data.js";

/** Görünüm tablosu: hangi rol hangi sayfayı, hangi başlıkla görür. */
const VIEWS = {
  dashboard: { ADMIN: ["Panel", loadAdminDashboard], CUSTOMER: ["Ana Sayfa", loadCustomerHome] },
  appointments: { ADMIN: ["Randevular", loadAdminAppointments], CUSTOMER: ["Randevularım", loadMyAppointments] },
  vehicles: { ADMIN: ["Araçlar", loadVehicles], CUSTOMER: ["Araçlarım", loadMyVehicles] },
  customers: { ADMIN: ["Müşteriler", loadCustomers] },
  mechanics: { ADMIN: ["Ustalar", loadMechanics] },
  users: { ADMIN: ["Kullanıcılar", loadUsers] },
  booking: { CUSTOMER: ["Randevu Al", loadBooking] },
  profile: { ADMIN: ["Profil", loadProfile], CUSTOMER: ["Profil", loadProfile] },
  gizlilik: { ADMIN: ["Gizlilik / KVKK", () => renderPrivacy($("#content"))], CUSTOMER: ["Gizlilik / KVKK", () => renderPrivacy($("#content"))] },
};
const NAV = { ADMIN: ["dashboard", "appointments", "customers", "vehicles", "mechanics", "users"], CUSTOMER: ["dashboard", "appointments", "vehicles"] };

let current = "dashboard";
let pendingCount = 0;

const role = () => (session.user ? session.user.role : null);
const viewFor = (name) => (VIEWS[name] && VIEWS[name][role()]) || null;

/* ---------- Demo şeridi (yalnızca misafir hesabında) ---------- */
function renderDemoBanner() {
  const el = document.getElementById("demoBanner");
  if (!el) return;
  if (!isGuest()) { el.hidden = true; el.innerHTML = ""; return; }
  el.hidden = false;
  el.innerHTML = `<div class="demo-banner-in">${icon("alert", 16)}
    <span><strong>Demo modu:</strong> misafir hesabındasınız; verileriniz birkaç saat sonra otomatik silinir.</span>
    <button class="linklike" id="demoSignup" type="button">Kendi hesabımı oluştur</button></div>`;
  document.getElementById("demoSignup").onclick = () => signupFromGuest();
}
function signupFromGuest() { logout(); history.replaceState(null, "", "#"); showAuth("register"); }

/* ---------- Üst menü ---------- */
function renderNav() {
  const nav = $("#nav");
  renderDemoBanner();
  if (!session.user) { nav.innerHTML = ""; return; }
  const items = NAV[role()].map((k) => {
    const badge = k === "appointments" && isAdmin() && pendingCount > 0 ? `<span class="nav-badge" title="Onay bekleyen">${pendingCount}</span>` : "";
    return `<button class="nav-item ${k === current ? "active" : ""}" data-view="${k}" ${k === current ? 'aria-current="page"' : ""}>${esc(VIEWS[k][role()][0])}${badge}</button>`;
  }).join("");
  const cta = isAdmin() ? "" : `<button class="nav-item cta ${current === "booking" ? "active" : ""}" data-view="booking">${icon("plus", 16)} Randevu Al</button>`;
  nav.innerHTML = items + cta + userMenu();
}
function userMenu() {
  const u = session.user;
  const name = fullName();
  return `<div class="user-menu">
    <button class="user-btn" id="userBtn" aria-haspopup="true" aria-expanded="false" aria-label="Hesap menüsü">
      <span class="avatar sm">${esc(isAdmin() ? "Y" : initials(u.firstName, u.lastName) || "?")}</span>
      <span class="user-name">${esc(name)}</span><span class="role-chip ${isAdmin() ? "admin" : ""}">${isAdmin() ? "Yönetici" : isGuest() ? "Misafir" : "Müşteri"}</span>${icon("chevron", 14)}
    </button>
    <div class="user-pop" id="userPop" hidden role="menu">
      <div class="user-pop-head"><strong>${esc(name)}</strong><span class="muted">${esc(u.email)}</span></div>
      <button role="menuitem" data-view="profile">${icon("user", 16)} Profilim</button>
      <button role="menuitem" data-view="gizlilik">${icon("shield", 16)} Gizlilik / KVKK</button>
      <button role="menuitem" id="logoutBtn">${icon("logout", 16)} Çıkış Yap</button>
    </div></div>`;
}
function setUserMenuOpen(open) {
  const btn = $("#userBtn"), pop = $("#userPop");
  if (!btn || !pop) return;
  pop.hidden = !open; btn.setAttribute("aria-expanded", String(open));
}
function bindUserMenu() {
  const btn = $("#userBtn");
  if (!btn) return;
  btn.onclick = (e) => { e.stopPropagation(); setUserMenuOpen($("#userPop").hidden); };
  $("#logoutBtn").onclick = () => { logout(); showAuth("login", "Çıkış yaptınız."); };
}
// Menü dışına tıklama / Esc ile kapatma: belgeye YALNIZCA bir kez bağlanır (menü her yeniden çizildiğinde tekrar eklenmez)
document.addEventListener("click", (e) => { if (!e.target.closest(".user-menu")) setUserMenuOpen(false); });
document.addEventListener("keydown", (e) => { if (e.key === "Escape") setUserMenuOpen(false); });

/* ---------- Yönlendirme ---------- */
async function refreshPending() {
  if (!isAdmin()) { pendingCount = 0; return; }
  try { pendingCount = (await api("GET", `/appointments${qs({ status: "BEKLEMEDE", size: 1 })}`)).totalElements; } catch (_) { /* rozet opsiyonel */ }
}
async function show(view) {
  if (!session.user) return;
  if (!viewFor(view)) view = "dashboard"; // bu rolde olmayan sayfa → ana sayfa
  current = view;
  if (location.hash !== "#" + view) history.replaceState(null, "", "#" + view);
  const [title, load] = viewFor(view);
  document.title = `${title} — AutoServis`;
  renderNav(); bindUserMenu();
  window.scrollTo({ top: 0, behavior: "auto" });
  $("#content").innerHTML = skeleton();
  await load();
  $("#content").focus({ preventScroll: true });
  // rozeti sayfa yüklendikten sonra tazele (onay/iptal sonrası doğru sayı)
  const before = pendingCount; await refreshPending();
  if (before !== pendingCount) { renderNav(); bindUserMenu(); }
}

/** Giriş yapılmamışken gizlilik/KVKK metni (normal sayfa düzeniyle). */
function showPublicPrivacy() {
  document.body.classList.remove("is-auth");
  document.title = "Gizlilik / KVKK — AutoServis";
  renderNav();
  renderPrivacy($("#content"), { onBack: () => { history.replaceState(null, "", "#"); showAuth("login"); } });
}

function showAuth(mode = "login", notice = "") {
  document.body.classList.add("is-auth");
  document.title = "Giriş — AutoServis";
  renderNav();
  renderAuthScreen($("#content"), {
    mode, notice,
    onDone: () => { document.body.classList.remove("is-auth"); start(); },
  });
}

async function start() {
  document.body.classList.remove("is-auth");
  await refreshPending();
  const wanted = location.hash.replace("#", "");
  show(wanted && viewFor(wanted) ? wanted : "dashboard");
}

/* ---------- Olaylar ---------- */
document.getElementById("nav").addEventListener("click", (e) => { const b = e.target.closest("[data-view]"); if (b) go(b.dataset.view); });
document.getElementById("brand").addEventListener("click", () => { if (session.user) go("dashboard"); });
document.getElementById("brand").addEventListener("keydown", (e) => { if ((e.key === "Enter" || e.key === " ") && session.user) { e.preventDefault(); go("dashboard"); } });
window.addEventListener("hashchange", () => {
  const h = location.hash.replace("#", "");
  if (session.user) show(h || "dashboard");
  else if (h === "gizlilik") showPublicPrivacy();
  else if (!document.body.classList.contains("is-auth")) showAuth("login");
});
document.addEventListener("account-deleted", () => { history.replaceState(null, "", "#"); showAuth("login", "Hesabınız ve tüm verileriniz silindi."); });
document.addEventListener("session-changed", () => { renderNav(); bindUserMenu(); });
document.addEventListener("guest-signup", signupFromGuest);
// Bir kayıt değişince (onay/iptal/silme...) onay bekleyen rozetini tazele
let badgeTimer;
document.addEventListener("data-changed", () => {
  clearTimeout(badgeTimer);
  badgeTimer = setTimeout(async () => { const before = pendingCount; await refreshPending(); if (before !== pendingCount) { renderNav(); bindUserMenu(); } }, 250);
});
// Jeton süresi doldu / hesap devre dışı → oturumu temizle, girişe yönlendir
setUnauthorizedHandler(() => { if (session.user) { logout(); showAuth("login", "Oturumunuz sona erdi. Lütfen tekrar giriş yapın."); } });

(async function boot() {
  if (await restoreSession()) start();
  else if (location.hash === "#gizlilik") showPublicPrivacy();
  else showAuth("login");
})();
