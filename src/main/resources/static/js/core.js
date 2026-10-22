/* ===========================================================
   AutoServis — çekirdek: sabitler, ikonlar, API istemcisi, modal, toast, form yardımcıları
   (Tüm sayfa modülleri buradan içe aktarır. Dinamik metin HER ZAMAN esc() ile kaçışlanır.)
   =========================================================== */
export const API = "/api/v1";
export const PAGE_SIZE = 9;

export const SERVICE_LABEL = { PERIYODIK_BAKIM: "Periyodik Bakım", ARIZA: "Arıza", LASTIK: "Lastik", KAPORTA: "Kaporta", MUAYENE: "Muayene" };
/** Hizmet kataloğu: tanıtım sayfası ve randevu sihirbazı aynı bilgiyi gösterir (demo onay ücretleri bu aralıklardadır).
    shortcut: fiyatlar ön yüzde sabit; servis kendi fiyatlarını yönetecekse sunucuya (app.site) taşınmalı. */
export const SERVICES = {
  PERIYODIK_BAKIM: { icon: "wrench", desc: "Yağ, filtre ve genel kontrol; üretici bakım aralıklarına uygun.", time: "2 saat", price: "2.500–4.500 ₺" },
  ARIZA: { icon: "alert", desc: "Arıza tespiti; onarım ücreti tespitten sonra onayınıza sunulur.", time: "1 saat (tespit)", price: "Tespit 750 ₺" },
  LASTIK: { icon: "disc", desc: "Lastik değişimi (lastik bedeli dahil), balans ve rot ayarı.", time: "1 saat", price: "1.000–9.000 ₺" },
  KAPORTA: { icon: "droplet", desc: "Çizik onarımı, boya rötuş ve gövde işlemleri.", time: "2 iş günü", price: "3.000 ₺'den" },
  MUAYENE: { icon: "clipboard", desc: "Araç muayenesi öncesi eksiksiz kontrol.", time: "1 saat", price: "1.000–1.500 ₺" },
};
/** Hizmete uygun usta uzmanlıkları: sunucudaki ServiceType.specialties ile aynı (yalnızca öneri; atama serbest). */
export const SPECIALTIES = { PERIYODIK_BAKIM: ["motor", "mekanik"], ARIZA: ["motor", "elektrik", "mekanik"], LASTIK: ["lastik"], KAPORTA: ["kaporta", "boya"], MUAYENE: ["mekanik", "motor"] };
export const matchesSpecialty = (type, spec) => !!spec && (SPECIALTIES[type] || []).some((k) => String(spec).toLocaleLowerCase("tr").includes(k));
export const ITEM_KIND_LABEL = { PARCA: "Parça", ISCILIK: "İşçilik" };
export const ITEM_STATUS = { ONAYLANDI: ["Onaylı", "st-tamamlandi"], ONAY_BEKLIYOR: ["Onayınız bekleniyor", "st-beklemede"], REDDEDILDI: ["Reddedildi", "st-iptal"] };
export const itemBadge = (st, adminView = false) => { const [l, c] = ITEM_STATUS[st] || [st, ""]; return `<span class="badge ${c}">${esc(adminView && st === "ONAY_BEKLIYOR" ? "Müşteri onayı bekliyor" : l)}</span>`; };
/** Kalem tutarı: kuruşlu gösterim (toplamlar dahil). */
export const money2 = (v) => (v == null ? "—" : new Intl.NumberFormat("tr-TR", { style: "currency", currency: "TRY", minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(v));
/** Saat aralığı metni: "09:00–11:00" ya da çok günlük işte "Sal 09:00 → Çar 18:00". */
const hhmm = (iso) => iso.slice(11, 16);
const shortDay = (iso) => new Date(iso).toLocaleDateString("tr-TR", { weekday: "short", day: "numeric", month: "short" });
export function spanText(startIso, endIso) {
  if (!endIso) return hhmm(startIso);
  if (startIso.slice(0, 10) === endIso.slice(0, 10)) return `${hhmm(startIso)}–${hhmm(endIso)}`;
  return `${shortDay(startIso)} ${hhmm(startIso)} → ${shortDay(endIso)} ${hhmm(endIso)}`;
}
/** Bitiş: aynı gündeyse yalnızca saat, değilse gün + saat. */
export const endText = (startIso, endIso) => (startIso.slice(0, 10) === endIso.slice(0, 10) ? hhmm(endIso) : `${shortDay(endIso)} ${hhmm(endIso)}`);
export const STATUS_LABEL = { BEKLEMEDE: "Beklemede", ONAYLANDI: "Onaylandı", DEVAM_EDIYOR: "Devam Ediyor", TAMAMLANDI: "Tamamlandı", IPTAL: "İptal", GELMEDI: "Gelmedi" };
export const STATUS_ORDER = ["BEKLEMEDE", "ONAYLANDI", "DEVAM_EDIYOR", "TAMAMLANDI", "IPTAL", "GELMEDI"];
/** Sunucudaki durum makinesinin aynası (yalnızca buton göstermek için; asıl kural sunucudadır). */
export const STATUS_FLOW = { BEKLEMEDE: ["ONAYLANDI", "IPTAL"], ONAYLANDI: ["DEVAM_EDIYOR", "GELMEDI", "IPTAL"], DEVAM_EDIYOR: ["TAMAMLANDI", "IPTAL"], TAMAMLANDI: [], IPTAL: [], GELMEDI: [] };
/** Randevu saati geldi/geçti mi? (tarayıcı saatiyle; asıl kural sunucuda) */
export const isPast = (iso) => new Date(iso).getTime() <= Date.now();
/** "Yaklaşıyor" eşiği: sunucudaki AdminServiceImpl.REMINDER_DAYS ile aynı. */
export const REMINDER_DAYS = 30;
export const REMINDER_KM = 1000;
const dayDiff = (iso) => { const [y, m, d] = iso.split("-").map(Number); const t = new Date(); return Math.round((new Date(y, m - 1, d) - new Date(t.getFullYear(), t.getMonth(), t.getDate())) / 864e5); };
/** Aracın yaklaşan/geciken muayene ve bakım uyarıları: [{ text, overdue, days }], en acil önce. */
export function vehicleReminders(v) {
  const out = [];
  const byDate = (iso, what) => {
    if (!iso) return;
    const n = dayDiff(iso);
    if (n < 0) out.push({ text: `${what} ${-n} gün gecikti`, overdue: true, days: n });
    else if (n <= REMINDER_DAYS) out.push({ text: n === 0 ? `${what} bugün` : `${what} ${n} gün içinde`, overdue: false, days: n });
  };
  byDate(v.inspectionDate, "Muayene");
  byDate(v.nextServiceDate, "Bakım");
  if (v.nextServiceMileage != null && v.mileage != null) {
    const left = v.nextServiceMileage - v.mileage;
    if (left <= 0) out.push({ text: "Bakım kilometresi geçti", overdue: true, days: -1 });
    else if (left <= REMINDER_KM) out.push({ text: `Bakıma ${left.toLocaleString("tr-TR")} km kaldı`, overdue: false, days: 0 });
  }
  return out.sort((x, y) => x.days - y.days);
}
export const reminderBadge = (r) => `<span class="badge ${r.overdue ? "st-iptal" : "st-beklemede"}">${esc(r.text)}</span>`;
export const MONTHS = ["Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"];

/* ---------- SVG ikonlar (Feather tarzı) ---------- */
const ICONS = {
  dashboard: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/>',
  calendar: '<rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>',
  users: '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
  user: '<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
  car: '<path d="M5 13l1.6-4.8A2 2 0 0 1 8.5 7h7a2 2 0 0 1 1.9 1.2L19 13"/><path d="M3 13h18v5h-2.2a1.8 1.8 0 0 1-3.6 0H8.8a1.8 1.8 0 0 1-3.6 0H3z"/><circle cx="7" cy="17.5" r="1.3"/><circle cx="17" cy="17.5" r="1.3"/>',
  wrench: '<path d="M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18.1V21h2.9l6.4-6.3a4 4 0 0 0 5.4-5.4l-2.3 2.3-2.6-.7-.7-2.6 2.3-2z"/>',
  plus: '<line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/>',
  edit: '<path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.12 2.12 0 0 1 3 3L12 15l-4 1 1-4z"/>',
  trash: '<polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>',
  refresh: '<polyline points="23 4 23 10 17 10"/><path d="M20.5 15a9 9 0 1 1-2.1-9.4L23 10"/>',
  clock: '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>',
  eye: '<path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/>',
  phone: '<path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.8.3 1.6.6 2.3a2 2 0 0 1-.4 2.1L8.1 9.9a16 16 0 0 0 6 6l1.7-1.3a2 2 0 0 1 2.1-.4c.7.3 1.5.5 2.3.6a2 2 0 0 1 1.7 2z"/>',
  mail: '<rect x="2" y="4" width="20" height="16" rx="2"/><path d="m22 6-10 7L2 6"/>',
  pin: '<path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>',
  receipt: '<path d="M4 2v20l2-1.5L8 22l2-1.5L12 22l2-1.5L16 22l2-1.5L20 22V2l-2 1.5L16 2l-2 1.5L12 2l-2 1.5L8 2 6 3.5z"/><line x1="8" y1="8" x2="16" y2="8"/><line x1="8" y1="12" x2="16" y2="12"/>',
  left: '<polyline points="15 18 9 12 15 6"/>',
  right: '<polyline points="9 18 15 12 9 6"/>',
  chevron: '<polyline points="6 9 12 15 18 9"/>',
  alert: '<path d="M10.3 3.6 1.8 18a2 2 0 0 0 1.7 3h16.8a2 2 0 0 0 1.7-3L13.7 3.6a2 2 0 0 0-3.4 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/>',
  disc: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="3"/>',
  droplet: '<path d="M12 2.7s6 5.7 6 10.3a6 6 0 0 1-12 0C6 8.4 12 2.7 12 2.7z"/>',
  clipboard: '<rect x="8" y="3" width="8" height="4" rx="1"/><path d="M9 5H6a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-3"/>',
  arrow: '<line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/>',
  check: '<polyline points="20 6 9 17 4 12"/>',
  x: '<line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>',
  inbox: '<polyline points="22 12 16 12 14 15 10 15 8 12 2 12"/><path d="M5.5 5h13l3.5 7v6a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-6z"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/>',
  lock: '<rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/>',
  shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
  search: '<circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>',
  play: '<polygon points="5 3 19 12 5 21 5 3"/>',
  checkcircle: '<path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/>',
  xcircle: '<circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/>',
  trend: '<polyline points="23 6 13.5 15.5 8.5 10.5 1 18"/><polyline points="17 6 23 6 23 12"/>',
  note: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>',
};
export const icon = (n, s = 18) => `<svg class="ic" aria-hidden="true" width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${ICONS[n] || ""}</svg>`;

/* ---------- Küçük yardımcılar ---------- */
export const $ = (s, el = document) => el.querySelector(s);
export const $$ = (s, el = document) => Array.from(el.querySelectorAll(s));
export const esc = (s) => (s == null ? "" : String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c])));
export const money = (v) => (v == null ? "—" : new Intl.NumberFormat("tr-TR", { style: "currency", currency: "TRY", maximumFractionDigits: 0 }).format(v));
export const numTr = (v) => (v == null ? "—" : Number(v).toLocaleString("tr-TR"));
export const initials = (a, b) => ((a ? a[0] : "") + (b ? b[0] : "")).toUpperCase();
const AV_GRADS = ["linear-gradient(135deg,#f0d06a,#cb8638)", "linear-gradient(135deg,#d9933f,#b2531e)", "linear-gradient(135deg,#c0461f,#8f2f15)", "linear-gradient(135deg,#9a3320,#5e160d)", "linear-gradient(135deg,#e08a3c,#9a3320)", "linear-gradient(135deg,#caa24a,#a85a22)", "linear-gradient(135deg,#b5391b,#6e1e12)"];
export const gradFor = (str) => { let h = 0; for (const c of String(str || "x")) h = (h * 31 + c.charCodeAt(0)) >>> 0; return AV_GRADS[h % AV_GRADS.length]; };
export const statusBadge = (st) => `<span class="badge st-${esc(String(st).toLowerCase())}">${esc(STATUS_LABEL[st] || st)}</span>`;
export const pad2 = (n) => String(n).padStart(2, "0");
/** Yerel tarihi "yyyy-MM-dd" yapar. (toISOString() UTC'ye çevirdiği için UTC+3'te gün kayardı — bilinçli olarak KULLANILMAZ.) */
export const isoDate = (d) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
export const dateParts = (s) => { const d = new Date(s); return { d: d.getDate(), m: MONTHS[d.getMonth()], t: d.toLocaleTimeString("tr-TR", { hour: "2-digit", minute: "2-digit" }), full: d.toLocaleDateString("tr-TR"), day: d.toLocaleDateString("tr-TR", { weekday: "long" }) }; };
export const fmtDateTime = (s) => { const d = new Date(s); return d.toLocaleDateString("tr-TR", { day: "2-digit", month: "long", year: "numeric" }) + " · " + d.toLocaleTimeString("tr-TR", { hour: "2-digit", minute: "2-digit" }); };
export const debounce = (fn, ms = 300) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };
/** Yerel saatte "yyyy-MM-dd" karşılaştırması için bugün. */
export const todayIso = () => isoDate(new Date());

/* ---------- Oturum belleği (jeton) ---------- */
const TOKEN_KEY = "autoservis.token";
export const getToken = () => { try { return localStorage.getItem(TOKEN_KEY); } catch (_) { return null; } };
export const setToken = (t) => { try { t ? localStorage.setItem(TOKEN_KEY, t) : localStorage.removeItem(TOKEN_KEY); } catch (_) { /* özel pencere vb. */ } };

let onUnauthorized = () => {};
export const setUnauthorizedHandler = (fn) => { onUnauthorized = fn; };

/* ---------- Basit yönlendirme yardımcısı (görünümler main.js'de tanımlı) ---------- */
export function go(view) {
  if (location.hash === "#" + view) window.dispatchEvent(new HashChangeEvent("hashchange"));
  else location.hash = view;
}

/* ---------- API ---------- */
/**
 * @param {string} method HTTP metodu
 * @param {string} path   /api/v1 sonrası yol
 * @param {*} body        JSON gövde (opsiyonel)
 * @param {{auth?: boolean}} opts auth:false → Authorization başlığı eklenmez (giriş/kayıt)
 */
export async function api(method, path, body, opts = {}) {
  const headers = {};
  const token = getToken();
  if (token && opts.auth !== false) headers["Authorization"] = "Bearer " + token;
  const init = { method, headers };
  if (body !== undefined) { headers["Content-Type"] = "application/json"; init.body = JSON.stringify(body); }
  let res;
  for (let attempt = 0; ; attempt++) {
    try { res = await fetch(API + path, init); }
    catch (_) { const e = new Error("Sunucuya ulaşılamadı. Bağlantınızı kontrol edin."); e.status = 0; throw e; }
    if (res.status !== 503 || attempt >= 3) break;
    // sunucu açılıyor (StartupGateFilter): istek işlenmedi, Retry-After kadar bekleyip güvenle yeniden denenir
    await new Promise((r) => setTimeout(r, Math.min(Number(res.headers.get("Retry-After")) || 2, 5) * 1000));
  }
  let data = null;
  if (res.status !== 204) { try { data = await res.json(); } catch (_) { /* gövde yok */ } }
  if (!res.ok) {
    if (res.status === 401 && opts.auth !== false && token) onUnauthorized();
    const e = new Error((data && data.message) || ("İşlem başarısız (HTTP " + res.status + ")"));
    e.status = res.status; e.body = data; throw e;
  }
  // Başarılı yazma işlemi: menü rozetleri vb. kendini tazeleyebilsin
  if (method !== "GET") document.dispatchEvent(new CustomEvent("data-changed"));
  return data;
}

/** Sorgu dizesi üretir; boş/null değerler atlanır. */
export function qs(params) {
  const p = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => { if (v !== "" && v != null) p.set(k, v); });
  const s = p.toString();
  return s ? "?" + s : "";
}

export async function uploadImage(file) {
  const fd = new FormData(); fd.append("file", file);
  const token = getToken();
  const res = await fetch(API + "/uploads", { method: "POST", body: fd, headers: token ? { Authorization: "Bearer " + token } : {} });
  const data = await res.json().catch(() => ({}));
  if (res.status === 401) onUnauthorized();
  if (!res.ok) throw new Error(data.message || "Yükleme başarısız");
  return data.url;
}

/** Kimlik doğrulamalı dosya indirme (ör. .ics): bağlantı Authorization başlığı taşıyamadığı için fetch + blob. */
export async function downloadFile(path, filename) {
  const token = getToken();
  const res = await fetch(API + path, { headers: token ? { Authorization: "Bearer " + token } : {} });
  if (!res.ok) {
    if (res.status === 401) onUnauthorized();
    const data = await res.json().catch(() => ({}));
    throw new Error(data.message || "İndirme başarısız");
  }
  const url = URL.createObjectURL(await res.blob());
  const a = document.createElement("a");
  a.href = url; a.download = filename; document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

/* ---------- Toast ---------- */
export function toast(msg, type = "success") {
  const el = document.createElement("div");
  el.className = "toast " + type;
  el.setAttribute("role", type === "error" ? "alert" : "status");
  el.innerHTML = `<span class="t-ic">${icon(type === "error" ? "x" : "check", 18)}</span><span class="t-msg">${esc(msg)}</span>`;
  $("#toastRoot").appendChild(el);
  setTimeout(() => { el.style.transition = "opacity .3s, transform .3s"; el.style.opacity = "0"; el.style.transform = "translateX(20px)"; setTimeout(() => el.remove(), 300); }, type === "error" ? 5000 : 3200);
}

/* ---------- Modal (erişilebilir: rol, Esc, odak tuzağı, odak geri yükleme) ---------- */
let lastFocus = null;
let modalKeyHandler = null;
export function closeModal() {
  $("#modalRoot").innerHTML = "";
  if (modalKeyHandler) { document.removeEventListener("keydown", modalKeyHandler); modalKeyHandler = null; }
  if (lastFocus && document.contains(lastFocus)) { try { lastFocus.focus(); } catch (_) { /* yoksay */ } }
  lastFocus = null;
}
export function openModal({ title, icon: ic, bodyHtml, okText = "Kaydet", okClass = "btn-primary", cancelText = "İptal", onOk, size = "", onMount }) {
  if (!$("#modalRoot").firstChild) lastFocus = document.activeElement;
  else closeModal();
  $("#modalRoot").innerHTML = `
    <div class="modal-overlay" id="ov">
      <div class="modal ${size}" role="dialog" aria-modal="true" aria-labelledby="mTitle" tabindex="-1">
        <div class="modal-head"><h3 id="mTitle">${ic ? icon(ic, 20) : ""}${esc(title)}</h3><button class="modal-close" id="mClose" aria-label="Kapat">${icon("x", 18)}</button></div>
        <div class="modal-body">${bodyHtml}</div>
        <div class="modal-foot">
          <button class="btn btn-light" id="mCancel">${esc(cancelText)}</button>
          ${onOk ? `<button class="btn ${okClass}" id="mOk">${esc(okText)}</button>` : ""}
        </div>
      </div>
    </div>`;
  const dialog = $("#ov .modal");
  $("#mClose").onclick = closeModal; $("#mCancel").onclick = closeModal;
  $("#ov").addEventListener("mousedown", (e) => { if (e.target.id === "ov") closeModal(); });
  if (onOk) {
    const okBtn = $("#mOk");
    const run = async () => {
      if (okBtn.disabled) return;
      okBtn.disabled = true;
      try { await onOk(); } finally { if (document.contains(okBtn)) okBtn.disabled = false; }
    };
    okBtn.onclick = run;
    dialog.addEventListener("keydown", (e) => { if (e.key === "Enter" && e.target.tagName === "INPUT" && e.target.type !== "file" && !e.target.classList.contains("combo-input")) { e.preventDefault(); run(); } });
  }
  modalKeyHandler = (e) => {
    if (e.key === "Escape") { closeModal(); return; }
    if (e.key !== "Tab") return;
    const f = $$("button:not([disabled]), input:not([type=hidden]):not([disabled]), select:not([disabled]), textarea:not([disabled]), [href], [tabindex]:not([tabindex='-1'])", dialog).filter((el) => el.offsetParent !== null);
    if (!f.length) return;
    const first = f[0], last = f[f.length - 1];
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
  };
  document.addEventListener("keydown", modalKeyHandler);
  if (onMount) onMount();
  const firstInput = dialog.querySelector("input:not([type=hidden]):not([type=file]), select, textarea");
  (firstInput || dialog).focus();
}

/** Onay penceresi; kullanıcı onaylarsa true döner. */
export function confirmDialog({ title, message, okText = "Onayla", danger = false, icon: ic = "alert" }) {
  return new Promise((resolve) => {
    let done = false;
    const finish = (v) => { if (!done) { done = true; resolve(v); } };
    openModal({
      title, icon: ic, size: "sm", okText, okClass: danger ? "btn-danger" : "btn-primary",
      bodyHtml: `<p style="margin:0">${message}</p>`,
      onOk: async () => { finish(true); closeModal(); },
    });
    // İptal / Esc / dış tıklama → false (kapanış sonrası çözülür)
    const watcher = setInterval(() => { if (!$("#ov")) { clearInterval(watcher); finish(false); } }, 80);
  });
}

/* ---------- Form yardımcıları ---------- */
/** label + alan + hata alanı. `data-field` sunucudaki validationErrors.field ile eşleşir. */
export function field(id, label, inner, { req = false, name = id } = {}) {
  return `<div class="field" data-field="${esc(name)}"><label for="${esc(id)}">${esc(label)}${req ? ' <span class="req" aria-hidden="true">*</span>' : ""}</label>${inner}<div class="field-err" role="alert"></div></div>`;
}
export function showFieldErrors(err) {
  if (err.body && Array.isArray(err.body.validationErrors)) {
    err.body.validationErrors.forEach((ve) => {
      const f = document.querySelector(`[data-field="${ve.field}"]`);
      if (f) { f.classList.add("invalid"); const e = f.querySelector(".field-err"); if (e) e.textContent = ve.message; }
    });
    const firstBad = document.querySelector(".field.invalid .input, .field.invalid .select");
    if (firstBad) firstBad.focus();
    return true;
  }
  return false;
}
export const val = (id) => { const el = document.getElementById(id); return el ? el.value.trim() : ""; };
export const numOrNull = (v) => (v === "" || v == null ? null : Number(v));
export const clearInvalid = () => $$(".field").forEach((f) => f.classList.remove("invalid"));

/* ---------- Aramalı seçim (combobox) ---------- */
/**
 * items: [{id,label}] dizisi YA DA async (query) => [{id,label}] (sunucu tarafı arama).
 * Gizli input değeri seçili id'dir.
 */
export function comboHtml(id, selected, placeholder, { label = "" } = {}) {
  return `<div class="combo">
    <input class="input combo-input" id="ci-${id}" role="combobox" aria-autocomplete="list" aria-expanded="false" aria-controls="cm-${id}" autocomplete="off" placeholder="${esc(placeholder)}" value="${selected ? esc(selected.label) : esc(label)}">
    <span class="combo-caret">${icon("chevron", 16)}</span>
    <input type="hidden" id="${id}" value="${selected ? esc(String(selected.id)) : ""}">
    <div class="combo-menu" id="cm-${id}" role="listbox" hidden></div>
  </div>`;
}
export function wireCombo(id, source, opts = {}) {
  const allowEmpty = opts.allowEmpty || false;
  const emptyLabel = opts.emptyLabel || "—";
  const onChange = opts.onChange || (() => {});
  const input = document.getElementById("ci-" + id);
  const hidden = document.getElementById(id);
  const menu = document.getElementById("cm-" + id);
  const tr = (s) => String(s).toLocaleLowerCase("tr");
  let current = []; let seq = 0;
  const setOpen = (o) => { menu.hidden = !o; input.setAttribute("aria-expanded", String(o)); };
  const getItems = async (q) => {
    if (typeof source === "function") return source(q);
    const f = tr(q || "");
    return source.filter((o) => tr(o.label).includes(f));
  };
  const render = async (q) => {
    const my = ++seq;
    let list;
    try { list = await getItems(q); } catch (_) { list = []; }
    if (my !== seq) return; // eski yanıt
    current = allowEmpty ? [{ id: "", label: emptyLabel, _empty: true }, ...list] : list;
    menu.innerHTML = current.length
      ? current.map((o) => `<div class="combo-opt ${o._empty ? "is-empty" : ""}" role="option" data-id="${esc(String(o.id))}">${esc(o.label)}</div>`).join("")
      : `<div class="combo-none">Sonuç bulunamadı</div>`;
    $$(".combo-opt", menu).forEach((el) => { el.onmousedown = (e) => { e.preventDefault(); choose(el.dataset.id); }; });
  };
  const choose = (v) => {
    hidden.value = v;
    const o = current.find((x) => String(x.id) === String(v));
    input.value = o && !o._empty ? o.label : "";
    setOpen(false);
    onChange(v, o && !o._empty ? o : null);
  };
  const debounced = debounce((q) => render(q), typeof source === "function" ? 250 : 0);
  input.addEventListener("focus", () => { render(""); setOpen(true); });
  input.addEventListener("input", () => { hidden.value = ""; debounced(input.value); setOpen(true); });
  input.addEventListener("keydown", (e) => { if (e.key === "Escape") { setOpen(false); e.stopPropagation(); } });
  input.addEventListener("blur", () => setTimeout(() => {
    setOpen(false);
    if (!hidden.value) {
      const f = tr(input.value);
      const exact = current.find((o) => !o._empty && tr(o.label) === f);
      if (exact) choose(String(exact.id));
      else { input.value = ""; }
    }
  }, 160));
}

/* ---------- Sayfa bileşenleri ---------- */
export function viewHead(title, btnId, btnLabel) {
  return `<div class="head-row"><div class="section-head"><h1>${esc(title)}</h1></div>${btnId ? `<button class="btn btn-primary" id="${btnId}">${icon("plus", 16)} ${esc(btnLabel)}</button>` : ""}</div>`;
}
export const skeleton = (tall) => `<div class="skeleton-grid" aria-busy="true" aria-label="Yükleniyor">${Array.from({ length: 6 }).map(() => `<div class="sk ${tall ? "tall" : ""}"></div>`).join("")}</div>`;
export const emptyState = (txt, btn) => `<div class="empty">${icon("inbox", 46)}<p>${esc(txt)}</p>${btn || ""}</div>`;
export const addBtn = (id, label) => `<button class="btn btn-primary" id="${id}">${icon("plus", 17)} ${esc(label)}</button>`;
export function pager(page, totalPages, total, onPage) {
  if (!total) return null;
  const w = document.createElement("div"); w.className = "pager";
  w.innerHTML = `<span class="info">Toplam ${total} kayıt · Sayfa ${page + 1}/${Math.max(totalPages, 1)}</span>
    <span class="pages"><button class="btn btn-light btn-sm" id="pP" ${page <= 0 ? "disabled" : ""}>${icon("left", 15)} Önceki</button>
    <button class="btn btn-light btn-sm" id="pN" ${page >= totalPages - 1 ? "disabled" : ""}>Sonraki ${icon("right", 15)}</button></span>`;
  w.querySelector("#pP").onclick = () => onPage(page - 1);
  w.querySelector("#pN").onclick = () => onPage(page + 1);
  return w;
}
/** Arama kutusu (debounce'lu). onSearch(q) çağrılır. */
export function searchBox(id, value, placeholder) {
  return `<label class="searchbox" for="${id}">${icon("search", 16)}<input id="${id}" type="search" class="searchbox-in" placeholder="${esc(placeholder)}" value="${esc(value)}" autocomplete="off"></label>`;
}
export function wireSearch(id, onSearch) {
  const el = document.getElementById(id);
  const run = debounce(() => onSearch(el.value.trim()), 350);
  el.addEventListener("input", run);
  el.addEventListener("keydown", (e) => { if (e.key === "Enter") { e.preventDefault(); onSearch(el.value.trim()); } });
}

/* ---------- Animasyon yardımcıları ---------- */
const REDUCE_MOTION = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
export function countUp(el, target, dur = 800) {
  if (REDUCE_MOTION) { el.textContent = (+target).toLocaleString("tr-TR"); return; }
  const start = performance.now();
  const step = (t) => { const p = Math.min((t - start) / dur, 1); el.textContent = Math.round((1 - Math.pow(1 - p, 3)) * target).toLocaleString("tr-TR"); if (p < 1) requestAnimationFrame(step); };
  requestAnimationFrame(step);
}
