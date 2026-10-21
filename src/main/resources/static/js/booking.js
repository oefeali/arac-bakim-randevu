/* ===========================================================
   RANDEVU AL sihirbazı (müşteri): Araç → Servis → Tarih/Saat → Onay
   Saat dilimleri ve doluluk SUNUCUDAN gelir (/appointments/slots); istemci yalnızca gösterir.
   =========================================================== */
import { $, $$, api, addBtn, emptyState, endText, esc, go, icon, isoDate, qs, SERVICE_LABEL, SERVICES, toast, val } from "./core.js";
import { vehicleForm } from "./vehicle-ui.js";

/** Başka sayfalardan ("Araçlarım → Randevu Al", hatırlatma kartı) araç ve hizmet ön seçimi için. */
export const bookingPreset = { vehicleId: null, serviceType: null };

const REASON_TEXT = { GECMIS: "Geçmiş saat", DOLU: "Bu saat dolu", ARAC_MESGUL: "Aracınızın bu saatte randevusu var", UZAK: "Çok ileri tarih" };
const BOOK_STEPS = ["Araç", "Servis", "Tarih & Saat", "Onay"];

const st = { step: 0, vehicles: [], vehicleId: null, serviceType: null, date: null, time: null, description: "", calMonth: null, slots: null };

export async function loadBooking() {
  Object.assign(st, { step: 0, serviceType: null, date: null, time: null, description: "", calMonth: null, slots: null });
  try {
    const page = await api("GET", "/vehicles?size=100&sort=id");
    st.vehicles = page.content;
  } catch (e) { $("#content").innerHTML = emptyState("Araç listesi yüklenemedi: " + e.message); return; }
  if (!st.vehicles.length) {
    $("#content").innerHTML = `<div class="wizard">${emptyState("Randevu almak için önce bir araç eklemelisiniz.", addBtn("bkAddVeh", "Aracımı Ekle"))}</div>`;
    $("#bkAddVeh").onclick = () => vehicleForm(null, { onSaved: loadBooking });
    return;
  }
  const preset = bookingPreset.vehicleId; bookingPreset.vehicleId = null;
  if (SERVICE_LABEL[bookingPreset.serviceType]) st.serviceType = bookingPreset.serviceType;
  bookingPreset.serviceType = null;
  st.vehicleId = st.vehicles.find((v) => v.id === +preset) ? +preset : (st.vehicles.length === 1 ? st.vehicles[0].id : null);
  if (st.vehicleId && preset) st.step = 1; // araç zaten seçildiyse ilk adımı atla
  render();
}

function stepperHtml() {
  return `<ol class="stepper" aria-label="Randevu adımları">${BOOK_STEPS.map((s, i) => {
    const state = i < st.step ? "done" : i === st.step ? "active" : "";
    return `<li class="step ${state}" ${i === st.step ? 'aria-current="step"' : ""}><div class="step-dot">${i < st.step ? icon("check", 16) : i + 1}</div><div class="step-label">${s}</div></li>`;
  }).join("")}</ol>`;
}
function render() {
  $("#content").innerHTML = `
    <div class="wizard">
      <div class="section-head" style="text-align:center;margin-bottom:32px"><h1 style="font-size:38px">Yeni Servis Randevusu</h1></div>
      ${stepperHtml()}
      <div id="wizBody"></div>
    </div>`;
  [stepVehicle, stepService, stepDateTime, stepConfirm][st.step]();
  window.scrollTo({ top: 0, behavior: "auto" });
}
const gotoStep = (n) => { st.step = Math.max(0, Math.min(3, n)); render(); };
const foot = (canNext, label) => `<div class="wizard-foot">
  <button class="btn btn-light" id="wBack" ${st.step === 0 ? "disabled" : ""}>${icon("left", 14)} Geri</button>
  <button class="btn btn-primary" id="wNext" ${canNext ? "" : "disabled"}>${esc(label || "Devam")} ${icon("arrow", 14)}</button></div>`;

/* --- 1. Araç --- */
function stepVehicle() {
  const many = st.vehicles.length > 6;
  $("#wizBody").innerHTML = `<div class="wizard-step">
    <h2>Hangi araç için?</h2><p class="sub">Kayıtlı araçlarınızdan birini seçin.</p>
    ${many ? `<div class="field"><label class="searchbox" for="bkFilter">${icon("search", 16)}<input class="searchbox-in" id="bkFilter" placeholder="Plaka veya model ara…" autocomplete="off"></label></div>` : ""}
    <div class="pick-grid" id="bkPickGrid"></div>
    <p class="muted" style="margin-top:18px">Listede yok mu? <button class="linklike" id="bkAddVeh">Yeni araç ekleyin</button></p>
    ${foot(!!st.vehicleId)}</div>`;
  const tr = (s) => String(s || "").toLocaleLowerCase("tr");
  const paint = (f = "") => {
    const list = st.vehicles.filter((x) => !f || tr(`${x.plate} ${x.brand} ${x.model}`).includes(tr(f)));
    $("#bkPickGrid").innerHTML = list.length ? list.map((x) => `
      <button class="pick ${st.vehicleId === x.id ? "sel" : ""}" data-id="${x.id}" aria-pressed="${st.vehicleId === x.id}">
        <div class="pick-thumb" ${x.imageUrl ? `style="background-image:url('${esc(x.imageUrl)}')"` : ""}>${x.imageUrl ? "" : icon("car", 22)}</div>
        <div class="pick-info"><div class="p1">${esc(x.brand)} ${esc(x.model)}</div><div class="p2">${esc(x.plate)}</div></div></button>`).join("")
      : `<div class="muted" style="grid-column:1/-1;padding:14px 4px">Aramaya uyan araç yok.</div>`;
    $$("#bkPickGrid .pick").forEach((b) => (b.onclick = () => { st.vehicleId = +b.dataset.id; st.slots = null; st.time = null; stepVehicle(); }));
  };
  paint();
  const f = $("#bkFilter"); if (f) f.addEventListener("input", () => paint(f.value));
  $("#bkAddVeh").onclick = () => vehicleForm(null, { onSaved: async () => { const p = await api("GET", "/vehicles?size=100&sort=id"); st.vehicles = p.content; stepVehicle(); } });
  $("#wNext").onclick = () => gotoStep(1);
  $("#wBack").onclick = () => gotoStep(-1);
}

/* --- 2. Servis --- */
function stepService() {
  $("#wizBody").innerHTML = `<div class="wizard-step">
    <h2>Hangi hizmet?</h2><p class="sub">Aracınız için sunduğumuz servis türlerinden birini seçin.</p>
    <div class="svc-grid">${Object.keys(SERVICE_LABEL).map((s) => `
      <button class="svc-card ${st.serviceType === s ? "sel" : ""}" data-svc="${s}" aria-pressed="${st.serviceType === s}">
        <div class="svc-ico">${icon(SERVICES[s].icon, 26)}</div><h4>${SERVICE_LABEL[s]}</h4><p>${SERVICES[s].desc}</p>
        <div class="svc-meta">${esc(SERVICES[s].time)} · ${esc(SERVICES[s].price)}</div></button>`).join("")}</div>
    ${foot(!!st.serviceType)}</div>`;
  $$(".svc-card").forEach((b) => (b.onclick = () => { st.serviceType = b.dataset.svc; stepService(); }));
  $("#wNext").onclick = () => gotoStep(2);
  $("#wBack").onclick = () => gotoStep(0);
}

/* --- 3. Tarih & Saat --- */
function stepDateTime() {
  if (!st.calMonth) { const t = new Date(); st.calMonth = new Date(t.getFullYear(), t.getMonth(), 1); }
  $("#wizBody").innerHTML = `<div class="wizard-step">
    <h2>Tarih ve saat seçin</h2><p class="sub">${esc(SERVICE_LABEL[st.serviceType] || "Hizmet")} için atölyede ${esc(SERVICES[st.serviceType] ? SERVICES[st.serviceType].time : "1 saat")} ayrılır; öğle arası ve kapanıştan sonrası bir sonraki iş gününe devreder. Bu süreye yer olmayan saatler devre dışıdır.</p>
    <div class="grid-2" style="gap:24px">
      <div class="cal" id="cal"></div>
      <div><div class="micro" style="margin-bottom:14px" id="slotsTitle">Saat</div><div class="slots" id="slots" aria-live="polite"></div>
        <p class="form-hint" id="slotEnd" aria-live="polite"></p></div>
    </div>${foot(!!(st.date && st.time))}</div>`;
  drawCalendar(); loadSlots();
  $("#wNext").onclick = () => gotoStep(3);
  $("#wBack").onclick = () => gotoStep(1);
}
function drawCalendar() {
  const m = st.calMonth, today = new Date(); today.setHours(0, 0, 0, 0);
  const label = m.toLocaleDateString("tr-TR", { month: "long", year: "numeric" });
  const last = new Date(m.getFullYear(), m.getMonth() + 1, 0);
  const dow = (new Date(m.getFullYear(), m.getMonth(), 1).getDay() + 6) % 7; // Pzt=0
  const cells = [];
  for (let i = 0; i < dow; i++) cells.push({ empty: true });
  for (let d = 1; d <= last.getDate(); d++) {
    const dt = new Date(m.getFullYear(), m.getMonth(), d);
    // isoDate: YEREL tarih (toISOString() UTC+3'te seçilen günü bir öncekine kaydırırdı)
    cells.push({ d, disabled: dt < today || dt.getDay() === 0, iso: isoDate(dt) });
  }
  $("#cal").innerHTML = `
    <div class="cal-head"><button class="icon-btn" id="cPrev" aria-label="Önceki ay">${icon("left", 14)}</button>
      <div class="m" aria-live="polite">${esc(label.charAt(0).toUpperCase() + label.slice(1))}</div>
      <button class="icon-btn" id="cNext" aria-label="Sonraki ay">${icon("right", 14)}</button></div>
    <div class="cal-grid">${["Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"].map((d) => `<div class="cal-dow">${d}</div>`).join("")}
      ${cells.map((c) => c.empty ? `<div class="cal-day empty"></div>` : `<button class="cal-day ${st.date === c.iso ? "sel" : ""}" data-iso="${c.iso}" ${c.disabled ? "disabled" : ""} aria-label="${c.d} ${esc(label)}">${c.d}</button>`).join("")}</div>`;
  $("#cPrev").onclick = () => { st.calMonth = new Date(m.getFullYear(), m.getMonth() - 1, 1); drawCalendar(); };
  $("#cNext").onclick = () => { st.calMonth = new Date(m.getFullYear(), m.getMonth() + 1, 1); drawCalendar(); };
  $$(".cal-day[data-iso]").forEach((b) => (b.onclick = () => { st.date = b.dataset.iso; st.time = null; st.slots = null; drawCalendar(); loadSlots(); const n = $("#wNext"); if (n) n.disabled = true; }));
}
async function loadSlots() {
  const box = $("#slots");
  if (!st.date) { box.innerHTML = `<div class="muted" style="grid-column:1/-1;padding:16px 0">Önce tarih seçin.</div>`; return; }
  box.innerHTML = `<div class="muted" style="grid-column:1/-1;padding:16px 0">Yükleniyor…</div>`;
  const wanted = st.date;
  try {
    const data = await api("GET", `/appointments/slots${qs({ date: wanted, vehicleId: st.vehicleId, serviceType: st.serviceType })}`);
    if (wanted !== st.date) return; // kullanıcı bu arada başka güne geçti
    st.slots = data;
    drawSlots();
  } catch (e) { box.innerHTML = `<div class="muted" style="grid-column:1/-1">${esc(e.message)}</div>`; }
}
function drawSlots() {
  const box = $("#slots"), data = st.slots;
  if (!data.open) { box.innerHTML = `<div class="muted" style="grid-column:1/-1;padding:16px 0">Servisimiz bu gün kapalıdır. Lütfen başka bir gün seçin.</div>`; return; }
  box.innerHTML = data.slots.map((s) => `
    <button class="slot ${st.time === s.time ? "sel" : ""}" data-t="${s.time}" ${s.available ? "" : "disabled"} aria-pressed="${st.time === s.time}"
      ${s.available ? "" : `title="${esc(REASON_TEXT[s.reason] || "Uygun değil")}"`}>${s.time}${s.available ? "" : `<small>${s.reason === "DOLU" ? "Dolu" : s.reason === "ARAC_MESGUL" ? "Randevunuz var" : ""}</small>`}</button>`).join("");
  $$(".slot", box).forEach((b) => (b.onclick = () => { st.time = b.dataset.t; drawSlots(); const n = $("#wNext"); if (n) n.disabled = false; }));
  const sel = data.slots.find((s) => s.time === st.time);
  st.endsAt = sel ? sel.endsAt : null;
  const end = $("#slotEnd");
  if (end) end.textContent = sel && sel.endsAt ? `Tahmini bitiş: ${endText(`${st.date}T${st.time}`, sel.endsAt)}` : "";
}

/* --- 4. Onay --- */
function stepConfirm() {
  const v = st.vehicles.find((x) => x.id === st.vehicleId);
  const dateTxt = new Date(st.date + "T12:00:00").toLocaleDateString("tr-TR", { day: "2-digit", month: "long", year: "numeric", weekday: "long" });
  $("#wizBody").innerHTML = `<div class="wizard-step">
    <h2>Randevuyu onaylayın</h2><p class="sub">Bilgileri kontrol edip randevunuzu oluşturun. Servis talebinizi onayladığında durumu ve ücreti Randevularım sayfasında görürsünüz.</p>
    <div class="summary">
      <div class="sum-row"><span class="k">Araç</span><span class="v">${v ? `${esc(v.brand)} ${esc(v.model)} · ${esc(v.plate)}` : "—"}</span></div>
      <div class="sum-row"><span class="k">Servis Türü</span><span class="v">${esc(SERVICE_LABEL[st.serviceType] || "—")}</span></div>
      <div class="sum-row"><span class="k">Tarih</span><span class="v">${esc(dateTxt)}</span></div>
      <div class="sum-row"><span class="k">Saat</span><span class="v">${esc(st.time)}${st.endsAt ? ` <span class="muted" style="font-weight:400">· tahmini bitiş ${esc(endText(`${st.date}T${st.time}`, st.endsAt))}</span>` : ""}</span></div>
      <div class="sum-row"><span class="k">Tahmini ücret</span><span class="v">${esc(SERVICES[st.serviceType] ? SERVICES[st.serviceType].price : "—")}<br><span class="muted" style="font-size:13px;font-weight:400">kesin ücret onayda bildirilir</span></span></div>
    </div>
    <div class="field" style="margin-top:28px"><label for="bkDesc">Açıklama (opsiyonel)</label>
      <textarea class="input" id="bkDesc" maxlength="500" placeholder="Sorununuzu veya beklentinizi kısaca yazın…">${esc(st.description)}</textarea></div>
    <div class="wizard-foot"><button class="btn btn-light" id="wBack">${icon("left", 14)} Geri</button>
      <button class="btn btn-primary" id="wConfirm">${icon("check", 14)} Randevuyu Oluştur</button></div></div>`;
  $("#wBack").onclick = () => { st.description = val("bkDesc"); gotoStep(2); };
  $("#wConfirm").onclick = submit;
}
async function submit() {
  st.description = val("bkDesc");
  const btn = $("#wConfirm"); btn.disabled = true;
  try {
    await api("POST", "/appointments", { vehicleId: st.vehicleId, appointmentDate: `${st.date}T${st.time}:00`, serviceType: st.serviceType, description: st.description || null });
    toast("Randevunuz oluşturuldu. Onay bekleniyor.");
    go("appointments");
  } catch (e) {
    toast(e.message, "error");
    if (e.status === 409) { st.time = null; st.slots = null; gotoStep(2); } // saat bu arada doldu → yeniden seçtir
    else btn.disabled = false;
  }
}
