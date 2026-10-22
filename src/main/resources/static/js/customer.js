/* ===========================================================
   MÜŞTERİ sayfaları: Ana Sayfa · Randevularım · Araçlarım
   (Müşteri yalnızca KENDİ verisini görür; sahiplik sunucuda zorunlu tutulur.)
   =========================================================== */
import {
  $, $$, api, addBtn, confirmDialog, closeModal, dateParts, emptyState, esc, field, go, icon, money, openModal,
  pager, PAGE_SIZE, qs, SERVICE_LABEL, showFieldErrors, statusBadge, STATUS_LABEL, STATUS_ORDER, toast, todayIso, val, viewHead,
  clearInvalid, countUp, downloadFile, ITEM_KIND_LABEL, itemBadge, money2, reminderBadge, spanText, vehicleReminders,
} from "./core.js";
import { session, fullName, loadSiteInfo } from "./auth.js";
import { bookingPreset } from "./booking.js";
import { bindVehicleActions, showVehicleHistory, vehCard, vehicleForm } from "./vehicle-ui.js";

const STEPS = ["BEKLEMEDE", "ONAYLANDI", "DEVAM_EDIYOR", "TAMAMLANDI"];

/** Randevunun ilerleme çubuğu (iptal edilmişse kırmızı uyarı). */
function progressHtml(status) {
  if (status === "IPTAL") return `<div class="progress-cancelled">${icon("xcircle", 15)} Bu randevu iptal edildi</div>`;
  if (status === "GELMEDI") return `<div class="progress-cancelled">${icon("xcircle", 15)} Randevuya gelinmedi</div>`;
  const idx = STEPS.indexOf(status);
  return `<ol class="progress" aria-label="Randevu durumu: ${esc(STATUS_LABEL[status])}">${STEPS.map((s, i) =>
    `<li class="${i < idx ? "done" : i === idx ? "current" : ""}"><span class="dot"></span><span class="lbl">${esc(STATUS_LABEL[s])}</span></li>`).join("")}</ol>`;
}

/** Onaylı randevu saatine bu kadar saatten az kala iptal edilemez (GET /public/site; asıl kural sunucuda). */
let cutoffH = 0;
async function loadCutoff() { cutoffH = (await loadSiteInfo()).cancelCutoffHours || 0; }

/** [iptal edilebilir mi, düğme açıklaması] */
function cancelState(a) {
  if (a.status === "BEKLEMEDE") return [true, "Randevuyu iptal et"];
  if (a.status !== "ONAYLANDI") return [false, "Bu randevu iptal edilemez"];
  const late = new Date(a.appointmentDate).getTime() - Date.now() < cutoffH * 3600e3;
  return late ? [false, `Saatine ${cutoffH} saatten az kaldı; iptal için lütfen servisi arayın`] : [true, "Randevuyu iptal et"];
}

function apptCard(a, i = 0) {
  const p = dateParts(a.appointmentDate);
  const canEdit = a.status === "BEKLEMEDE";
  const [canCancel, cancelTitle] = cancelState(a);
  return `<article class="acard b-${esc(a.status.toLowerCase())}" style="animation-delay:${i * 45}ms">
    <div class="acard-head">
      <div class="acard-date"><div class="date-chip"><div class="d">${p.d}</div><div class="m">${p.m}</div></div>
        <div><div style="font-weight:800;color:var(--navy)">${esc(a.vehiclePlate || "—")}</div><div class="time">${icon("clock", 13)} ${esc(a.endDate ? spanText(a.appointmentDate, a.endDate) : p.t)} · ${esc(p.day)}</div></div></div>
      ${statusBadge(a.status)}
    </div>
    <div class="acard-row">${icon("car", 16)} ${esc(a.vehicleLabel || "—")}</div>
    <div class="acard-row">${icon("wrench", 16)} <span class="tag">${esc(SERVICE_LABEL[a.serviceType] || a.serviceType)}</span></div>
    <div class="acard-row">${icon("users", 16)} ${a.mechanicName ? "Usta: " + esc(a.mechanicName) : '<span class="muted">Usta onay sonrası atanır</span>'}</div>
    ${a.description ? `<div class="acard-row" style="color:var(--muted)">${icon("receipt", 16)} ${esc(a.description)}</div>` : ""}
    ${a.adminNote ? `<div class="note-box">${icon("note", 15)}<div><strong>Servis notu</strong><br>${esc(a.adminNote)}</div></div>` : ""}
    ${a.pendingItemCount ? `<div class="note-box">${icon("alert", 15)}<div><strong>Servis ek iş önerdi</strong><br>${a.pendingItemCount} kalem onayınızı bekliyor. Onaylamadığınız iş yapılmaz ve ücrete eklenmez.
      <br><button class="btn btn-primary btn-sm" style="margin-top:8px" data-act="items" data-id="${a.id}">Ek işi incele</button></div></div>` : ""}
    ${progressHtml(a.status)}
    <div class="acard-foot">
      <span>${a.finalCost != null
        ? `<span class="muted" style="font-size:12px;display:block">Nihai ücret</span><span class="price">${money(a.finalCost)}</span><span class="muted" style="font-size:12px;display:block">tahmini ${money(a.estimatedCost)}</span>`
        : `<span class="muted" style="font-size:12px;display:block">Tahmini ücret</span><span class="price">${money(a.estimatedCost)}</span>`}</span>
      <span class="row-actions">
        ${a.finalCost != null || a.pendingItemCount ? `<button class="btn btn-light btn-sm" data-act="items" data-id="${a.id}" title="Parça ve işçilik kalemleri">${icon("receipt", 14)} Ücret dökümü</button>` : ""}
        ${a.status === "BEKLEMEDE" || a.status === "ONAYLANDI" ? `<button class="btn btn-light btn-sm" data-act="ics" data-id="${a.id}" title="Telefonunuzun veya bilgisayarınızın takvimine ekleyin">${icon("calendar", 14)} Takvime ekle</button>` : ""}
        <button class="btn btn-light btn-sm" data-act="edit" data-id="${a.id}" ${canEdit ? "" : "disabled"} title="${canEdit ? "Tarih/saati değiştir" : "Yalnızca beklemedeki randevu düzenlenebilir"}">${icon("edit", 14)} Düzenle</button>
        <button class="btn btn-light btn-sm danger-text" data-act="cancel" data-id="${a.id}" ${canCancel ? "" : "disabled"} title="${esc(cancelTitle)}">${icon("x", 14)} İptal Et</button>
      </span>
    </div></article>`;
}

/* ===========================================================
   ANA SAYFA
   =========================================================== */
export async function loadCustomerHome() {
  const c = $("#content");
  try {
    const [upcoming, recent, veh] = await Promise.all([
      api("GET", `/appointments${qs({ from: todayIso(), size: 50, sort: "appointmentDate,asc" })}`),
      api("GET", `/appointments${qs({ size: 4, sort: "appointmentDate,desc" })}`),
      api("GET", "/vehicles?size=100&sort=id"),
      loadCutoff(),
    ]);
    const reminders = veh.content.flatMap((v) => vehicleReminders(v).map((r) => ({ v, r }))).sort((x, y) => x.r.days - y.r.days);
    const active = upcoming.content.filter((a) => a.status === "BEKLEMEDE" || a.status === "ONAYLANDI" || a.status === "DEVAM_EDIYOR");
    const next = active[0];
    c.innerHTML = `
      <section class="welcome">
        <h1>Merhaba, ${esc(session.user.firstName || fullName())}</h1>
        <p>Aracınızın bakım randevularını buradan oluşturun ve takip edin.</p>
        <div class="hero-cta">
          <button class="btn btn-primary" id="hBook">${icon("plus", 16)} Randevu Al</button>
          <button class="btn btn-outline" id="hVeh">Araçlarım ${icon("arrow", 15)}</button>
        </div>
      </section>
      <div class="stats stats-3">
        <div class="stat"><div class="stat-ico">${icon("car", 22)}</div><div class="stat-val" data-count="${veh.totalElements}">0</div><div class="stat-lbl">Kayıtlı aracım</div></div>
        <div class="stat"><div class="stat-ico">${icon("calendar", 22)}</div><div class="stat-val" data-count="${active.length}">0</div><div class="stat-lbl">Aktif randevum</div></div>
        <div class="stat"><div class="stat-ico">${icon("checkcircle", 22)}</div><div class="stat-val" data-count="${recent.totalElements}">0</div><div class="stat-lbl">Toplam servis kaydı</div></div>
      </div>
      ${reminders.length ? `<div class="card reminders"><div class="card-head"><h3>${icon("alert", 18)} Yaklaşan bakım ve muayene</h3></div>
        <div class="card-body">${reminders.map(({ v, r }) => `<div class="recent-row"><span><span class="plate-inline">${esc(v.plate)}</span>
          <span class="rem-car">${esc(v.brand)} ${esc(v.model)}</span></span><span class="row-actions">${reminderBadge(r)}
          <button class="btn btn-light btn-sm" data-remind="${v.id}" data-svc="${r.text.startsWith("Muayene") ? "MUAYENE" : "PERIYODIK_BAKIM"}">Randevu al</button></span></div>`).join("")}</div></div>` : ""}
      <div class="panel-grid">
        <div class="card"><div class="card-head"><h3>${icon("clock", 18)} Sıradaki Randevum</h3></div>
          <div class="card-body">${next ? apptCard(next) : emptyState(veh.totalElements ? "Yaklaşan randevunuz yok." : "Önce bir araç ekleyin, ardından randevu alın.", veh.totalElements ? addBtn("hBook2", "Randevu Al") : addBtn("hAddVeh", "Araç Ekle"))}</div></div>
        <div class="card"><div class="card-head"><h3>${icon("receipt", 18)} Son Hareketler</h3><button class="btn btn-light btn-sm" id="hAll">Tümü ${icon("arrow", 14)}</button></div>
          <div class="card-body">${recent.content.length ? recent.content.map(recentRow).join("") : emptyState("Henüz randevu yok.")}</div></div>
      </div>`;
    $$("[data-count]").forEach((el) => countUp(el, +el.dataset.count));
    $("#hBook").onclick = () => go("booking");
    $("#hVeh").onclick = () => go("vehicles");
    $("#hAll").onclick = () => go("appointments");
    const b2 = $("#hBook2"); if (b2) b2.onclick = () => go("booking");
    const av = $("#hAddVeh"); if (av) av.onclick = () => vehicleForm(null, { onSaved: () => go("vehicles") });
    $$("[data-remind]", c).forEach((b) => (b.onclick = () => { bookingPreset.vehicleId = +b.dataset.remind; bookingPreset.serviceType = b.dataset.svc; go("booking"); }));
    bindApptActions(c, () => loadCustomerHome());
  } catch (e) { c.innerHTML = emptyState("Veriler yüklenemedi: " + e.message); }
}
function recentRow(a) {
  const p = dateParts(a.appointmentDate);
  return `<div class="recent-row"><span style="display:flex;align-items:center;gap:14px">
    <span class="date-chip" style="width:46px"><span class="d" style="font-size:22px">${p.d}</span><span class="m">${p.m}</span></span>
    <span><div style="color:var(--ink);font-weight:500">${esc(a.vehiclePlate || "—")}</div><div class="muted" style="font-size:13px">${esc(SERVICE_LABEL[a.serviceType] || a.serviceType)}</div></span>
  </span>${statusBadge(a.status)}</div>`;
}

/* ===========================================================
   RANDEVULARIM
   =========================================================== */
const apptState = { page: 0, status: "" };
export async function loadMyAppointments() {
  const c = $("#content");
  try {
    const [data] = await Promise.all([
      api("GET", `/appointments${qs({ page: apptState.page, size: PAGE_SIZE, sort: "appointmentDate,desc", status: apptState.status })}`),
      loadCutoff(),
    ]);
    const pills = ["", ...STATUS_ORDER].map((s) => `<button class="pill ${s === apptState.status ? "active" : ""}" data-st="${s}" aria-pressed="${s === apptState.status}">${s ? STATUS_LABEL[s] : "Tümü"}</button>`).join("");
    c.innerHTML = `${viewHead("Randevularım", "addAppt", "Yeni Randevu")}
      <div class="toolbar"><div class="pills">${pills}</div></div>
      ${data.content.length ? `<div class="acards">${data.content.map(apptCard).join("")}</div>` : emptyState(apptState.status ? "Bu duruma uygun randevu yok." : "Henüz randevunuz yok.", addBtn("emptyBook", "İlk randevumu al"))}
      <div id="apptPager"></div>`;
    $$(".pill", c).forEach((b) => (b.onclick = () => { apptState.status = b.dataset.st; apptState.page = 0; loadMyAppointments(); }));
    $(".pill.active", c)?.scrollIntoView({ inline: "center", block: "nearest" }); // telefonda kaydırılan satırda seçili filtre görünür kalsın
    $("#addAppt").onclick = () => go("booking");
    const eb = $("#emptyBook"); if (eb) eb.onclick = () => go("booking");
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { apptState.page = p; loadMyAppointments(); });
    if (pg) $("#apptPager").appendChild(pg);
    bindApptActions(c, loadMyAppointments);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}

function bindApptActions(scope, reload) {
  $$("[data-act]", scope).forEach((b) => {
    const id = b.dataset.id;
    if (b.dataset.act === "edit") b.onclick = () => editAppointment(id, reload);
    if (b.dataset.act === "cancel") b.onclick = () => cancelAppointment(id, reload);
    if (b.dataset.act === "items") b.onclick = () => itemsDialog(id, reload);
    if (b.dataset.act === "ics") b.onclick = () => downloadFile(`/appointments/${id}/calendar.ics`, `randevu-${id}.ics`).catch((e) => toast(e.message, "error"));
  });
}

/** Ücret dökümü: kalemler, nihai ücret; onay bekleyen ek iş burada onaylanır/reddedilir (karar bir kez verilir). */
async function itemsDialog(id, reload) {
  openModal({ title: "Ücret dökümü", icon: "receipt", bodyHtml: `<div id="custItems" aria-live="polite"><p class="muted">Yükleniyor…</p></div>`, cancelText: "Kapat" });
  const draw = async () => {
    const box = $("#custItems");
    if (!box) return;
    let d;
    try { d = await api("GET", `/appointments/${id}/items`); } catch (e) { box.innerHTML = `<p class="muted">${esc(e.message)}</p>`; return; }
    if (!document.contains(box)) return;
    box.innerHTML = `${d.items.length ? `<ul class="items">${d.items.map((i) => `<li class="item-row ${i.status === "ONAY_BEKLIYOR" ? "is-pending" : ""}">
        <span class="item-desc">${esc(i.description)} <span class="item-kind">· ${esc(ITEM_KIND_LABEL[i.kind] || i.kind)}</span></span>
        <span class="item-amt">${money2(i.amount)}</span>${itemBadge(i.status)}
        ${i.status === "ONAY_BEKLIYOR" ? `<span class="row-actions item-actions"><button class="btn btn-primary btn-sm" data-dec="yes" data-item="${i.id}">Onayla</button>
          <button class="btn btn-light btn-sm danger-text" data-dec="no" data-item="${i.id}">Reddet</button></span>` : ""}</li>`).join("")}</ul>` : `<p class="muted">Henüz kalem eklenmedi.</p>`}
      <div class="items-total"><span>Nihai ücret (onaylı kalemler)</span><strong>${money2(d.approvedTotal)}</strong></div>
      ${Number(d.pendingTotal) > 0 ? `<div class="items-total sub"><span>Onayınızı bekleyen ek iş</span><span>${money2(d.pendingTotal)}</span></div>` : ""}`;
    $$("[data-dec]", box).forEach((b) => (b.onclick = async () => {
      const yes = b.dataset.dec === "yes";
      try {
        await api("PATCH", `/appointments/${id}/items/${b.dataset.item}/decision`, { approved: yes });
        toast(yes ? "Ek iş onaylandı; nihai ücrete eklendi" : "Ek iş reddedildi; yapılmayacak");
        draw(); reload();
      } catch (e) { toast(e.message, "error"); }
    }));
  };
  draw();
}

async function cancelAppointment(id, reload) {
  const ok = await confirmDialog({ title: "Randevuyu iptal et", message: "Bu randevuyu iptal etmek istediğinize emin misiniz? Bu işlem geri alınamaz.", okText: "Evet, iptal et", danger: true, icon: "xcircle" });
  if (!ok) return;
  try { await api("PATCH", `/appointments/${id}/status`, { status: "IPTAL" }); toast("Randevunuz iptal edildi"); reload(); }
  catch (e) { toast(e.message, "error"); }
}

/** Tarih/saat ve hizmet türünü değiştirme (yalnızca BEKLEMEDE). Saatler sunucudan gelir. */
async function editAppointment(id, reload) {
  let a;
  try { a = await api("GET", "/appointments/" + id); } catch (e) { toast(e.message, "error"); return; }
  const origDate = a.appointmentDate.slice(0, 10), origTime = a.appointmentDate.slice(11, 16);
  const svcOpts = Object.keys(SERVICE_LABEL).map((s) => `<option value="${s}" ${a.serviceType === s ? "selected" : ""}>${esc(SERVICE_LABEL[s])}</option>`).join("");
  openModal({
    title: "Randevuyu Düzenle", icon: "calendar",
    bodyHtml: `
      <p class="muted" style="margin-top:0">${esc(a.vehiclePlate)} · ${esc(a.vehicleLabel || "")}</p>
      <div class="grid-2">
        ${field("eDate", "Tarih", `<input class="input" type="date" id="eDate" min="${todayIso()}" value="${origDate}">`, { req: true, name: "appointmentDate" })}
        ${field("eTime", "Saat", `<select class="select" id="eTime"><option value="">Yükleniyor…</option></select>`, { req: true })}
      </div>
      ${field("eType", "Servis Türü", `<select class="select" id="eType">${svcOpts}</select>`, { req: true, name: "serviceType" })}
      ${field("eDesc", "Açıklama", `<textarea class="input" id="eDesc" maxlength="500">${esc(a.description || "")}</textarea>`, { name: "description" })}`,
    okText: "Güncelle",
    onMount: () => {
      const loadTimes = async () => {
        const date = val("eDate"), sel = $("#eTime");
        if (!date) { sel.innerHTML = '<option value="">Önce tarih seçin</option>'; return; }
        try {
          const d = await api("GET", `/appointments/slots${qs({ date, vehicleId: a.vehicleId, serviceType: val("eType"), appointmentId: id })}`);
          if (!d.open) { sel.innerHTML = '<option value="">Servis bu gün kapalı</option>'; return; }
          sel.innerHTML = d.slots.map((s) => {
            const own = date === origDate && s.time === origTime; // kendi mevcut saati her zaman seçilebilir
            const ok = s.available || own;
            return `<option value="${s.time}" ${ok ? "" : "disabled"} ${own ? "selected" : ""}>${s.time}${ok ? "" : s.reason === "DOLU" ? " (dolu)" : s.reason === "ARAC_MESGUL" ? " (randevunuz var)" : " (uygun değil)"}</option>`;
          }).join("");
        } catch (e) { sel.innerHTML = `<option value="">${esc(e.message)}</option>`; }
      };
      $("#eDate").addEventListener("change", loadTimes);
      $("#eType").addEventListener("change", loadTimes); // süre değişti: uygun saatler değişir
      loadTimes();
    },
    onOk: async () => {
      clearInvalid();
      if (!val("eTime")) { toast("Lütfen bir saat seçin.", "error"); return; }
      try {
        await api("PUT", "/appointments/" + id, { vehicleId: a.vehicleId, appointmentDate: `${val("eDate")}T${val("eTime")}:00`, serviceType: val("eType"), description: val("eDesc") || null });
        closeModal(); toast("Randevunuz güncellendi"); reload();
      } catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}

/* ===========================================================
   ARAÇLARIM
   =========================================================== */
const vehState = { page: 0 };
export async function loadMyVehicles() {
  const c = $("#content");
  try {
    const data = await api("GET", `/vehicles${qs({ page: vehState.page, size: PAGE_SIZE, sort: "id" })}`);
    c.innerHTML = `${viewHead("Araçlarım", "addVeh", "Yeni Araç")}
      ${data.content.length ? `<div class="grid">${data.content.map((v, i) => vehCard(v, i, { book: true })).join("")}</div>` : emptyState("Henüz araç eklemediniz.", addBtn("emptyVeh", "İlk aracımı ekle"))}
      <div id="vehPager"></div>`;
    const reload = () => loadMyVehicles();
    $("#addVeh").onclick = () => vehicleForm(null, { onSaved: reload });
    const ev = $("#emptyVeh"); if (ev) ev.onclick = () => vehicleForm(null, { onSaved: reload });
    bindVehicleActions(c, {
      edit: (id) => vehicleForm(id, { onSaved: reload }),
      hist: (id) => showVehicleHistory(id),
      book: (id) => { bookingPreset.vehicleId = +id; go("booking"); },
      del: async (id) => {
        const ok = await confirmDialog({ title: "Aracı sil", message: "Bu aracı silmek istediğinize emin misiniz? Servis geçmişi olan araç silinemez.", okText: "Evet, sil", danger: true, icon: "trash" });
        if (!ok) return;
        try { await api("DELETE", "/vehicles/" + id); toast("Araç silindi"); reload(); } catch (e) { toast(e.message, "error"); }
      },
    });
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { vehState.page = p; reload(); });
    if (pg) $("#vehPager").appendChild(pg);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}
