/* ===========================================================
   YÖNETİCİ: Panel ve Randevu Yönetimi
   (Sunucu, yönetici olmayan her isteği 403 ile reddeder; bu sayfalar yalnızca ADMIN menüsünde görünür.)
   =========================================================== */
import {
  $, $$, api, clearInvalid, closeModal, comboHtml, confirmDialog, countUp, dateParts, emptyState, esc, field, go, icon, isoDate, isPast,
  endText, ITEM_KIND_LABEL, itemBadge, matchesSpecialty, money, money2, numOrNull, openModal, pager, qs, searchBox, SERVICE_LABEL, showFieldErrors,
  spanText, statusBadge, STATUS_FLOW, STATUS_LABEL, STATUS_ORDER, todayIso, toast, val, viewHead, wireCombo, wireSearch,
} from "./core.js";

const PAGE = 12;

/* ---------- ortak: usta seçimi ---------- */
let mechanicsCache = [];
async function loadMechanics() {
  const page = await api("GET", "/mechanics?size=100&sort=firstName");
  mechanicsCache = page.content;
  return mechanicsCache;
}
/**
 * <select> seçenekleri: müsait olmayan usta yalnızca zaten atanmışsa seçilebilir. Hizmet verilirse uzmanlığı uyan
 * ustalar önce ve "önerilen" etiketiyle gelir (öneri; atama serbest, sunucu uzmanlık zorlamaz).
 */
function mechanicOptions(currentId, emptyLabel = "— Atama yok —", serviceType = null) {
  const fit = (m) => !!serviceType && matchesSpecialty(serviceType, m.specialization);
  const list = [...mechanicsCache].sort((x, y) => Number(fit(y)) - Number(fit(x))); // kararlı sıralama: ad sırası korunur
  const opts = list.map((m) => {
    const current = m.id === currentId;
    const ok = m.available || current;
    return `<option value="${m.id}" ${current ? "selected" : ""} ${ok ? "" : "disabled"}>${esc(m.firstName)} ${esc(m.lastName)} · ${esc(m.specialization || "Genel")}${fit(m) ? " · önerilen" : ""}${m.available ? "" : " (meşgul)"}</option>`;
  });
  return `<option value="">${esc(emptyLabel)}</option>${opts.join("")}`;
}
const mechHint = (id) => `<p class="form-hint" id="${id}Hint" aria-live="polite"></p>`;
/** Seçilen ustanın uzmanlığı hizmete uymuyorsa uyarı (engellemez). */
function wireMechHint(selectId, serviceType) {
  const sel = document.getElementById(selectId), hint = document.getElementById(selectId + "Hint");
  if (!sel || !hint) return;
  const upd = () => {
    const m = mechanicsCache.find((x) => String(x.id) === sel.value);
    const off = m && serviceType && !matchesSpecialty(serviceType, m.specialization);
    hint.className = off ? "form-hint warn-text" : "form-hint";
    hint.textContent = off ? `${m.firstName} ${m.lastName} (${m.specialization || "Genel"}) bu hizmet için önerilmez; uygun ustalar listenin başında.` : "";
  };
  sel.addEventListener("change", upd); upd();
}

/* ---------- ortak: durum değiştirme diyalogları ---------- */
async function patchStatus(id, body, doneMsg, onDone) {
  try { await api("PATCH", `/appointments/${id}/status`, body); toast(doneMsg); onDone(); }
  catch (e) { toast(e.message, "error"); }
}

/** Onayla: usta + ücret + müşteri notu tek adımda. */
export async function approveDialog(a, onDone) {
  await loadMechanics().catch(() => {});
  openModal({
    title: "Randevuyu Onayla", icon: "checkcircle",
    bodyHtml: `
      <p class="muted" style="margin-top:0">${esc(a.customerName)} · ${esc(a.vehiclePlate)} · ${esc(SERVICE_LABEL[a.serviceType])} · ${esc(dateParts(a.appointmentDate).full)} ${esc(dateParts(a.appointmentDate).t)}</p>
      ${field("apMech", "Usta", `<select class="select" id="apMech">${mechanicOptions(a.mechanicId, undefined, a.serviceType)}</select>${mechHint("apMech")}`, { name: "mechanicId" })}
      ${field("apCost", "Tahmini Ücret (₺)", `<input class="input" id="apCost" type="number" min="0" step="0.01" value="${a.estimatedCost != null ? a.estimatedCost : ""}">`, { name: "estimatedCost" })}
      ${field("apNote", "Müşteriye Not (opsiyonel)", `<textarea class="input" id="apNote" maxlength="500" placeholder="Örn. Parça sipariş edildi, 2 gün sürebilir.">${esc(a.adminNote || "")}</textarea>`, { name: "adminNote" })}`,
    okText: "Onayla",
    onMount: () => wireMechHint("apMech", a.serviceType),
    onOk: async () => {
      clearInvalid();
      const body = { status: "ONAYLANDI" };
      if (val("apMech")) body.mechanicId = +val("apMech");
      if (val("apCost") !== "") body.estimatedCost = Number(val("apCost"));
      if (val("apNote")) body.adminNote = val("apNote");
      try { await api("PATCH", `/appointments/${a.id}/status`, body); closeModal(); toast("Randevu onaylandı"); onDone(); }
      catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}

/** Tamamla: ücret + not. Kalem varsa nihai ücret onaylı kalemlerin toplamıdır (sunucu hesaplar). */
async function completeDialog(a, onDone) {
  const items = a.finalCost != null || a.pendingItemCount
    ? `<div class="note-box plain">${icon("receipt", 15)}<div><strong>Nihai ücret (onaylı kalemler): ${money2(a.finalCost || 0)}</strong>${a.pendingItemCount ? `<br><span class="warn-text">${a.pendingItemCount} ek iş müşteri onayı bekliyor; yanıtlanmadan iş tamamlanamaz.</span>` : ""}</div></div>` : "";
  openModal({
    title: "İşi Tamamla", icon: "checkcircle", size: "sm",
    bodyHtml: `${items}${field("cpCost", items ? "Tahmini Ücret (₺)" : "Nihai Ücret (₺)", `<input class="input" id="cpCost" type="number" min="0" step="0.01" value="${a.estimatedCost != null ? a.estimatedCost : ""}">`, { name: "estimatedCost" })}
      ${field("cpNote", "Müşteriye Not (opsiyonel)", `<textarea class="input" id="cpNote" maxlength="500">${esc(a.adminNote || "")}</textarea>`, { name: "adminNote" })}`,
    okText: "Tamamla",
    onOk: async () => {
      const body = { status: "TAMAMLANDI" };
      if (val("cpCost") !== "") body.estimatedCost = Number(val("cpCost"));
      if (val("cpNote")) body.adminNote = val("cpNote");
      try { await api("PATCH", `/appointments/${a.id}/status`, body); closeModal(); toast("İş tamamlandı"); onDone(); }
      catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}

async function cancelDialog(a, onDone) {
  const ok = await confirmDialog({ title: "Randevuyu iptal et", message: `<strong>${esc(a.customerName)}</strong> · ${esc(a.vehiclePlate)} randevusu iptal edilecek. Bu işlem geri alınamaz.`, okText: "Evet, iptal et", danger: true, icon: "xcircle" });
  if (ok) patchStatus(a.id, { status: "IPTAL" }, "Randevu iptal edildi", onDone);
}

async function noShowDialog(a, onDone) {
  const ok = await confirmDialog({ title: "Müşteri gelmedi", message: `<strong>${esc(a.customerName)}</strong> · ${esc(a.vehiclePlate)} randevusu “Gelmedi” olarak kapatılacak. Bu işlem geri alınamaz.`, okText: "Evet, gelmedi", danger: true, icon: "xcircle" });
  if (ok) patchStatus(a.id, { status: "GELMEDI" }, "Randevu “Gelmedi” olarak kapatıldı", onDone);
}

/** Saati geçmiş onaylı randevu "Gelmedi" ile kapatılabilir (sunucu saatten önce 409 döner). */
const noShowBtn = (a) => a.status === "ONAYLANDI" && isPast(a.appointmentDate)
  ? `<button class="btn btn-light btn-sm" data-act="adv" data-to="GELMEDI" data-id="${a.id}" title="Müşteri randevuya gelmedi">Gelmedi</button>` : "";

/** Satır içi hızlı eylem: durum ilerlet. */
async function advance(a, target, onDone) {
  if (target === "ONAYLANDI") return approveDialog(a, onDone);
  if (target === "TAMAMLANDI") return completeDialog(a, onDone);
  if (target === "IPTAL") return cancelDialog(a, onDone);
  if (target === "GELMEDI") return noShowDialog(a, onDone);
  if (target === "DEVAM_EDIYOR" && !a.mechanicId) {
    toast("İşe başlamadan önce bir usta atayın.", "error");
    return manageDialog(a, onDone);
  }
  return patchStatus(a.id, { status: target }, "İş başlatıldı", onDone);
}

/** Detay + yönetici alanları (usta, ücret, not). Sonuçlanmış randevu salt okunurdur. */
export async function manageDialog(a, onDone) {
  await loadMechanics().catch(() => {});
  const p = dateParts(a.appointmentDate);
  const terminal = !(STATUS_FLOW[a.status] || []).length;
  const info = `<div class="detail-grid">
      <div><span class="k">Müşteri</span><span class="v">${esc(a.customerName)}<br><a href="tel:${esc(a.customerPhone)}" class="muted">${esc(a.customerPhone || "")}</a></span></div>
      <div><span class="k">Araç</span><span class="v">${esc(a.vehiclePlate)}<br><span class="muted">${esc(a.vehicleLabel || "")}</span></span></div>
      <div><span class="k">Tarih</span><span class="v">${esc(a.endDate && a.endDate.slice(0, 10) !== a.appointmentDate.slice(0, 10)
        ? spanText(a.appointmentDate, a.endDate) : `${p.full} · ${a.endDate ? spanText(a.appointmentDate, a.endDate) : p.t}`)}</span></div>
      <div><span class="k">Hizmet</span><span class="v">${esc(SERVICE_LABEL[a.serviceType] || a.serviceType)}</span></div>
      <div><span class="k">Durum</span><span class="v">${statusBadge(a.status)}</span></div>
      <div><span class="k">Oluşturulma</span><span class="v">${a.createdAt ? esc(new Date(a.createdAt).toLocaleString("tr-TR")) : "—"}</span></div>
    </div>
    ${a.description ? `<div class="note-box plain">${icon("receipt", 15)}<div><strong>Müşteri açıklaması</strong><br>${esc(a.description)}</div></div>` : ""}`;
  const form = terminal
    ? `<div class="detail-grid" style="margin-top:14px"><div><span class="k">Usta</span><span class="v">${esc(a.mechanicName || "—")}</span></div><div><span class="k">Tahmini ücret</span><span class="v">${money(a.estimatedCost)}</span></div></div>
       ${a.adminNote ? `<div class="note-box">${icon("note", 15)}<div><strong>Müşteriye not</strong><br>${esc(a.adminNote)}</div></div>` : ""}`
    : `<hr class="sep">
       ${field("mgMech", "Usta", `<select class="select" id="mgMech">${mechanicOptions(a.mechanicId, undefined, a.serviceType)}</select>${mechHint("mgMech")}`, { name: "mechanicId" })}
       ${field("mgCost", "Tahmini Ücret (₺)", `<input class="input" id="mgCost" type="number" min="0" step="0.01" value="${a.estimatedCost != null ? a.estimatedCost : ""}">`, { name: "estimatedCost" })}
       ${field("mgNote", "Müşteriye Görünen Not", `<textarea class="input" id="mgNote" maxlength="500">${esc(a.adminNote || "")}</textarea>`, { name: "adminNote" })}`;
  const items = `<hr class="sep"><h4 class="items-title">İş kalemleri</h4><div id="itemsBox" aria-live="polite"><p class="muted">Yükleniyor…</p></div>`;
  openModal({
    title: `Randevu #${a.id}`, icon: "clipboard", size: "lg",
    bodyHtml: info + form + items, okText: "Kaydet",
    onMount: () => { wireMechHint("mgMech", a.serviceType); loadItems(a, terminal, onDone); },
    onOk: terminal ? undefined : async () => {
      clearInvalid();
      const body = { mechanicId: numOrNull(val("mgMech")), estimatedCost: numOrNull(val("mgCost")), adminNote: val("mgNote") || null };
      try { await api("PATCH", `/appointments/${a.id}/manage`, body); closeModal(); toast("Randevu güncellendi"); onDone(); }
      catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
  if (terminal) { const c = $("#mCancel"); if (c) c.textContent = "Kapat"; }
}

/* ---------- İş kalemleri (yönetici): liste, toplam, ekle/sil ---------- */
async function loadItems(a, terminal, onDone) {
  const box = $("#itemsBox");
  if (!box) return;
  let data;
  try { data = await api("GET", `/appointments/${a.id}/items`); } catch (e) { box.innerHTML = `<p class="muted">${esc(e.message)}</p>`; return; }
  if (!document.contains(box)) return;
  const rows = data.items.map((i) => `<li class="item-row">
      <span class="item-desc">${esc(i.description)} <span class="item-kind">· ${esc(ITEM_KIND_LABEL[i.kind] || i.kind)}</span></span>
      <span class="item-amt">${money2(i.amount)}</span>${itemBadge(i.status, true)}
      ${terminal ? "" : `<button class="icon-btn danger" type="button" data-item-del="${i.id}" aria-label="Kalemi sil: ${esc(i.description)}" title="Kalemi sil">${icon("trash", 15)}</button>`}</li>`).join("");
  box.innerHTML = `${data.items.length ? `<ul class="items">${rows}</ul>
      <div class="items-total"><span>Nihai ücret (onaylı kalemler)</span><strong>${money2(data.approvedTotal)}</strong></div>
      ${Number(data.pendingTotal) > 0 ? `<div class="items-total sub"><span>Müşteri onayı bekleyen ek iş</span><span>${money2(data.pendingTotal)}</span></div>` : ""}`
      : `<p class="muted" style="margin:0">Henüz kalem yok. Parça ve işçiliği ekleyin; müşteri kalemleri ve nihai ücreti kendi ekranında görür.</p>`}
    ${terminal ? "" : `<div class="item-form">
      ${field("itKind", "Tür", `<select class="select" id="itKind"><option value="ISCILIK">İşçilik</option><option value="PARCA">Parça</option></select>`, { name: "kind" })}
      ${field("itDesc", "Açıklama", `<input class="input" id="itDesc" maxlength="200" placeholder="Örn. Ön fren balatası">`, { name: "description" })}
      ${field("itAmt", "Tutar (₺)", `<input class="input" id="itAmt" type="number" min="0.01" step="0.01" inputmode="decimal">`, { name: "amount" })}
      <label class="checkrow item-extra"><input type="checkbox" id="itExtra"> Ek iş: müşteri onayı gereksin</label>
      <button class="btn btn-light" type="button" id="itAdd">${icon("plus", 15)} Kalem ekle</button></div>`}`;
  const changed = () => { loadItems(a, terminal, onDone); onDone(); };
  $$("[data-item-del]", box).forEach((b) => (b.onclick = async () => {
    try { await api("DELETE", `/appointments/${a.id}/items/${b.dataset.itemDel}`); toast("Kalem silindi"); changed(); }
    catch (e) { toast(e.message, "error"); }
  }));
  const add = $("#itAdd");
  if (!add) return;
  const submit = async () => {
    clearInvalid();
    const body = { kind: val("itKind"), description: val("itDesc"), amount: numOrNull(val("itAmt")), requiresApproval: $("#itExtra").checked };
    try { await api("POST", `/appointments/${a.id}/items`, body); toast(body.requiresApproval ? "Ek iş müşterinin onayına sunuldu" : "Kalem eklendi"); changed(); }
    catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
  };
  add.onclick = submit;
  // Enter kalemi ekler (pencerenin "Kaydet"ini tetiklemez)
  ["itDesc", "itAmt"].forEach((id) => $("#" + id).addEventListener("keydown", (e) => { if (e.key === "Enter") { e.preventDefault(); e.stopPropagation(); submit(); } }));
}

/* ===========================================================
   PANEL
   =========================================================== */
export async function loadAdminDashboard() {
  const c = $("#content");
  try {
    const yesterday = new Date(); yesterday.setDate(yesterday.getDate() - 1);
    const [s, pending, overdue] = await Promise.all([
      api("GET", "/admin/stats"),
      api("GET", `/appointments${qs({ status: "BEKLEMEDE", size: 5, sort: "appointmentDate,asc" })}`),
      // günü geçmiş ama sonuçlandırılmamış onaylı işler: başlat / gelmedi / iptal kararı bekler
      api("GET", `/appointments${qs({ status: "ONAYLANDI", to: isoDate(yesterday), size: 5, sort: "appointmentDate,asc" })}`),
    ]);
    renderDashboard(c, s, pending, overdue, false);
    $("#dNew").onclick = () => createAppointmentDialog(loadAdminDashboard);
    $("#dAllPending").onclick = () => { listState.status = "BEKLEMEDE"; listState.preset = "all"; listState.page = 0; go("appointments"); };
    $$("[data-go]").forEach((b) => (b.onclick = () => { listState.page = 0; listState.status = b.dataset.go === "pending" ? "BEKLEMEDE" : ""; listState.preset = b.dataset.go === "today" ? "today" : b.dataset.go === "week" ? "week" : b.dataset.go === "pending" ? "all" : "upcoming"; go("appointments"); }));
    const ao = $("#dAllOverdue");
    if (ao) ao.onclick = () => { listState.status = "ONAYLANDI"; listState.preset = "past"; listState.page = 0; go("appointments"); };
    bindRowActions(c, [...s.todaySchedule, ...pending.content, ...overdue.content], loadAdminDashboard);
  } catch (e) { c.innerHTML = emptyState("Veriler yüklenemedi: " + e.message); }
}

/**
 * Misafir (demo) için "Servis Paneli": yönetim panelinin aynısı, yalnızca kendi randevularıyla ve salt okunur.
 * Veri müşterinin kendi uç noktalarından gelir (sunucu başkasının kaydını zaten vermez); hiçbir eylem yoktur.
 */
export async function loadServicePreview() {
  const c = $("#content");
  try {
    const [all, veh] = await Promise.all([
      api("GET", `/appointments${qs({ size: 100, sort: "appointmentDate,asc" })}`),
      api("GET", "/vehicles?size=1"),
    ]);
    const { s, pending, overdue } = previewData(all.content, veh.totalElements);
    renderDashboard(c, s, pending, overdue, true);
    $$("[data-goto]", c).forEach((b) => (b.onclick = () => go(b.dataset.goto)));
  } catch (e) { c.innerHTML = emptyState("Veriler yüklenemedi: " + e.message); }
}

/** Panel verisini müşterinin kendi randevularından hesaplar (tanımlar /admin/stats ile aynı). */
function previewData(list, vehicles) {
  const today = todayIso();
  const week = new Date(); week.setDate(week.getDate() + 7);
  const weekEnd = isoDate(week);
  const day = (a) => a.appointmentDate.slice(0, 10);
  const live = (a) => a.status !== "IPTAL";
  const pending = list.filter((a) => a.status === "BEKLEMEDE");
  const overdue = list.filter((a) => a.status === "ONAYLANDI" && day(a) < today);
  const load = new Map();
  list.filter((a) => a.mechanicName && day(a) >= today && ["BEKLEMEDE", "ONAYLANDI", "DEVAM_EDIYOR"].includes(a.status))
    .forEach((a) => load.set(a.mechanicName, (load.get(a.mechanicName) || 0) + 1));
  return {
    s: {
      today: list.filter((a) => day(a) === today && live(a)).length,
      pendingApproval: pending.length,
      next7Days: list.filter((a) => day(a) >= today && day(a) < weekEnd && live(a)).length,
      monthCompletedRevenue: list.filter((a) => a.status === "TAMAMLANDI" && day(a).slice(0, 7) === today.slice(0, 7))
        .reduce((t, a) => t + (a.estimatedCost || 0), 0),
      appointmentsByStatus: Object.fromEntries(STATUS_ORDER.map((k) => [k, list.filter((a) => a.status === k).length])),
      todaySchedule: list.filter((a) => day(a) === today && live(a)),
      mechanicLoad: [...load].map(([name, n]) => ({ name, available: true, activeAppointments: n })),
      vehicles,
    },
    pending: { content: pending.slice(0, 5), totalElements: pending.length },
    overdue: { content: overdue.slice(0, 5), totalElements: overdue.length },
  };
}

/** Panel çizimi. `preview`: misafirin salt okunur önizlemesi (eylem, yönetici bağlantısı ve kadro sayıları yok). */
function renderDashboard(c, s, pending, overdue, preview) {
  const maxC = Math.max(1, ...Object.values(s.appointmentsByStatus));
  const maxLoad = Math.max(1, ...s.mechanicLoad.map((m) => m.activeAppointments));
  const todayTxt = new Date().toLocaleDateString("tr-TR", { weekday: "long", day: "numeric", month: "long" });
  const row = (a) => scheduleRow(a, preview);
  const stat = (go, ico, value, label, attention) => {
    const inner = `<div class="stat-ico">${icon(ico, 22)}</div><div class="stat-val" data-count="${value}">0</div><div class="stat-lbl">${label}</div>`;
    return preview ? `<div class="stat">${inner}</div>` : `<button class="stat stat-link ${attention ? "attention" : ""}" data-go="${go}">${inner}</button>`;
  };
  const more = (id) => preview
    ? `<button class="btn btn-light btn-sm" data-goto="appointments">Randevularım ${icon("arrow", 14)}</button>`
    : `<button class="btn btn-light btn-sm" id="${id}">Tümü ${icon("arrow", 14)}</button>`;
  c.innerHTML = `
    <div class="head-row"><div class="section-head"><h1>${preview ? "Servis Paneli" : "Yönetim Paneli"}</h1>
        <p class="head-sub">${preview
          ? "Servis ekibinin gördüğü panel, sizin randevularınızla. Onay, usta ataması ve tamamlama servisin işidir; bu demoda talebiniz yaklaşık bir dakika içinde otomatik onaylanır."
          : esc(todayTxt)}</p></div>
      ${preview ? `<button class="btn btn-primary" data-goto="booking">${icon("plus", 16)} Randevu Al</button>` : `<button class="btn btn-primary" id="dNew">${icon("plus", 16)} Yeni Randevu</button>`}</div>
    <div class="stats">
      ${stat("today", "calendar", s.today, "Bugünkü randevu")}
      ${stat("pending", "alert", s.pendingApproval, "Onay bekleyen", s.pendingApproval)}
      ${stat("week", "clock", s.next7Days, "Önümüzdeki 7 gün")}
      <div class="stat"><div class="stat-ico">${icon("trend", 22)}</div><div class="stat-val stat-money">${money(s.monthCompletedRevenue)}</div><div class="stat-lbl">Bu ay tamamlanan iş tutarı</div></div>
    </div>
    <div class="panel-grid">
      <div class="stack">
        ${overdue.totalElements ? `<div class="card"><div class="card-head"><h3>${icon("alert", 18)} Sonuç Bekleyenler <span class="muted" style="font-size:13px">(${overdue.totalElements})</span></h3>${more("dAllOverdue")}</div>
          <div class="card-body"><p class="muted" style="margin:0 0 8px;font-size:13px">${preview ? "Günü geçti ama sonuçlanmadı: servis işi başlatır ya da “Gelmedi” olarak kapatır." : "Günü geçti ama sonuçlanmadı: işi başlatın ya da “Gelmedi” / iptal olarak kapatın."}</p>${overdue.content.map(row).join("")}</div></div>` : ""}
        <div class="card"><div class="card-head"><h3>${icon("calendar", 18)} Bugünün Programı</h3><span class="muted" style="font-size:13px">${s.todaySchedule.length} iş</span></div>
          <div class="card-body">${s.todaySchedule.length ? s.todaySchedule.map(row).join("") : emptyState("Bugün için planlanmış randevu yok.")}</div></div>
        <div class="card"><div class="card-head"><h3>${icon("alert", 18)} Onay Bekleyenler</h3>${more("dAllPending")}</div>
          <div class="card-body">${pending.content.length ? pending.content.map(row).join("") : emptyState("Onay bekleyen randevu yok.")}</div></div>
      </div>
      <div class="stack">
        <div class="card"><div class="card-head"><h3>Durum Dağılımı</h3></div>
          <div class="card-body"><div class="chart">${STATUS_ORDER.map((k) => `
            <div class="bar-row"><span class="lbl">${esc(STATUS_LABEL[k])}</span><div class="bar-track"><div class="bar-fill" data-w="${(s.appointmentsByStatus[k] / maxC) * 100}"></div></div><span class="cnt">${s.appointmentsByStatus[k]}</span></div>`).join("")}</div></div></div>
        <div class="card"><div class="card-head"><h3>${icon("wrench", 18)} Usta İş Yükü</h3>${preview ? "" : `<span class="muted" style="font-size:13px">${s.availableMechanics}/${s.mechanics} müsait</span>`}</div>
          <div class="card-body">${s.mechanicLoad.length ? `<div class="chart">${s.mechanicLoad.map((m) => `
            <div class="bar-row wide"><span class="lbl">${esc(m.name)}${m.available ? "" : ' <span class="muted">(meşgul)</span>'}</span><div class="bar-track"><div class="bar-fill" data-w="${(m.activeAppointments / maxLoad) * 100}"></div></div><span class="cnt">${m.activeAppointments}</span></div>`).join("")}</div>` : emptyState(preview ? "Yaklaşan işinize henüz usta atanmadı." : "Henüz usta yok.")}</div></div>
        ${!preview && s.vehicleReminders && s.vehicleReminders.length ? reminderCard(s) : ""}
        <div class="mini-stats">${preview ? "" : `<span class="chip">${icon("users", 14)} ${s.customers} müşteri</span>`}<span class="chip">${icon("car", 14)} ${s.vehicles} araç</span></div>
      </div>
    </div>`;
  $$("[data-count]").forEach((el) => countUp(el, +el.dataset.count));
  requestAnimationFrame(() => $$(".bar-fill").forEach((b) => (b.style.width = b.dataset.w + "%")));
}

/** Yaklaşan / geciken muayene ve bakım: yönetici müşteriyi arayıp randevu önerebilir. */
function reminderCard(s) {
  const today = todayIso();
  const rows = s.vehicleReminders.map((r) => {
    const late = r.dueDate < today;
    const p = dateParts(r.dueDate + "T00:00:00");
    return `<div class="recent-row"><span><span class="plate-inline">${esc(r.plate)}</span> <span class="rem-car">${esc(r.customerName)}</span>
      ${r.customerPhone ? `<br><a href="tel:${esc(r.customerPhone)}">${esc(r.customerPhone)}</a>` : ""}</span>
      <span class="badge ${late ? "st-iptal" : "st-beklemede"}">${r.kind === "MUAYENE" ? "Muayene" : "Bakım"} · ${p.d} ${p.m}${late ? " (gecikti)" : ""}</span></div>`;
  }).join("");
  return `<div class="card"><div class="card-head"><h3>${icon("clipboard", 18)} Yaklaşan muayene / bakım</h3><span class="rem-count">${s.vehicleRemindersTotal} araç</span></div>
    <div class="card-body">${rows}${s.vehicleRemindersTotal > s.vehicleReminders.length ? `<p class="form-hint">İlk ${s.vehicleReminders.length} araç gösteriliyor (en yakın tarih önce).</p>` : ""}</div></div>`;
}

/** Panel satırı: saat, müşteri/araç, hızlı eylemler (önizlemede eylem yok). */
function scheduleRow(a, preview = false) {
  const p = dateParts(a.appointmentDate);
  const next = (STATUS_FLOW[a.status] || []).filter((t) => t !== "IPTAL")[0];
  const label = { ONAYLANDI: "Onayla", DEVAM_EDIYOR: "Başlat", TAMAMLANDI: "Tamamla" }[next];
  return `<div class="sched-row">
    <div class="sched-time"><strong>${p.t}</strong><span>${p.d} ${p.m}</span></div>
    <div class="sched-main"><div class="sched-title">${esc(a.customerName)} · <span class="plate-inline">${esc(a.vehiclePlate)}</span></div>
      <div class="muted" style="font-size:13px">${esc(SERVICE_LABEL[a.serviceType])} · ${a.mechanicName ? esc(a.mechanicName) : '<span class="warn-text">Usta atanmadı</span>'}</div></div>
    ${statusBadge(a.status)}
    ${preview ? "" : `<span class="row-actions">${next ? `<button class="btn btn-primary btn-sm" data-act="adv" data-to="${next}" data-id="${a.id}">${label}</button>` : ""}${noShowBtn(a)}
      <button class="icon-btn" title="Detay" aria-label="Detay" data-act="manage" data-id="${a.id}">${icon("eye", 16)}</button></span>`}</div>`;
}

/* ===========================================================
   RANDEVU YÖNETİMİ (tablo)
   =========================================================== */
const listState = { page: 0, status: "", preset: "upcoming", mechanicId: "", q: "" };
const PRESETS = [["upcoming", "Yaklaşan"], ["today", "Bugün"], ["tomorrow", "Yarın"], ["week", "Bu hafta"], ["past", "Geçmiş"], ["all", "Tümü"]];

function presetRange(p) {
  const d = new Date(); d.setHours(0, 0, 0, 0);
  const add = (n) => { const x = new Date(d); x.setDate(x.getDate() + n); return isoDate(x); };
  switch (p) {
    case "today": return { from: add(0), to: add(0), sort: "appointmentDate,asc" };
    case "tomorrow": return { from: add(1), to: add(1), sort: "appointmentDate,asc" };
    case "week": return { from: add(0), to: add(6), sort: "appointmentDate,asc" };
    case "past": return { to: add(-1), sort: "appointmentDate,desc" };
    case "all": return { sort: "appointmentDate,desc" };
    default: return { from: add(0), sort: "appointmentDate,asc" }; // upcoming
  }
}

export async function loadAdminAppointments() {
  const c = $("#content");
  try {
    await loadMechanics().catch(() => {});
    const range = presetRange(listState.preset);
    const data = await api("GET", `/appointments${qs({ page: listState.page, size: PAGE, status: listState.status, mechanicId: listState.mechanicId, q: listState.q, ...range })}`);
    const statusPills = ["", ...STATUS_ORDER].map((s) => `<button class="pill ${s === listState.status ? "active" : ""}" data-st="${s}" aria-pressed="${s === listState.status}">${s ? esc(STATUS_LABEL[s]) : "Tüm durumlar"}</button>`).join("");
    const presetPills = PRESETS.map(([k, l]) => `<button class="pill pill-soft ${k === listState.preset ? "active" : ""}" data-pr="${k}" aria-pressed="${k === listState.preset}">${l}</button>`).join("");
    const mechSel = `<select class="select select-sm" id="fMech" aria-label="Usta filtresi"><option value="">Tüm ustalar</option>${mechanicsCache.map((m) => `<option value="${m.id}" ${String(m.id) === String(listState.mechanicId) ? "selected" : ""}>${esc(m.firstName)} ${esc(m.lastName)}</option>`).join("")}</select>`;
    c.innerHTML = `${viewHead("Randevular", "aNew", "Yeni Randevu")}
      <div class="filters">
        <div class="pills">${statusPills}</div>
        <div class="filters-row"><div class="pills">${presetPills}</div>${mechSel}${searchBox("fQ", listState.q, "Plaka, müşteri, telefon ara…")}</div>
      </div>
      ${data.content.length ? `<div class="table-wrap"><table class="table">
        <thead><tr><th>Tarih / Saat</th><th>Müşteri</th><th>Araç</th><th>Hizmet</th><th>Usta</th><th>Durum</th><th class="num">Ücret</th><th class="actions-col">İşlemler</th></tr></thead>
        <tbody>${data.content.map(tableRow).join("")}</tbody></table></div>` : emptyState("Bu kriterlere uygun randevu yok.")}
      <div id="apptPager"></div>`;
    $$("[data-st]", c).forEach((b) => (b.onclick = () => { listState.status = b.dataset.st; listState.page = 0; loadAdminAppointments(); }));
    $$("[data-pr]", c).forEach((b) => (b.onclick = () => { listState.preset = b.dataset.pr; listState.page = 0; loadAdminAppointments(); }));
    $$(".pill.active", c).forEach((p) => p.scrollIntoView({ inline: "center", block: "nearest" })); // telefonda seçili filtreler görünür kalsın
    $("#fMech").onchange = (e) => { listState.mechanicId = e.target.value; listState.page = 0; loadAdminAppointments(); };
    wireSearch("fQ", (q) => { listState.q = q; listState.page = 0; loadAdminAppointments().then(() => { const el = $("#fQ"); if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); } }); });
    $("#aNew").onclick = () => createAppointmentDialog(loadAdminAppointments);
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { listState.page = p; loadAdminAppointments(); });
    if (pg) $("#apptPager").appendChild(pg);
    bindRowActions(c, data.content, loadAdminAppointments);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}

function tableRow(a) {
  const p = dateParts(a.appointmentDate);
  const flow = STATUS_FLOW[a.status] || [];
  const primary = flow.filter((t) => t !== "IPTAL")[0];
  const pLabel = { ONAYLANDI: "Onayla", DEVAM_EDIYOR: "Başlat", TAMAMLANDI: "Tamamla" }[primary];
  const canDelete = a.status === "BEKLEMEDE" || a.status === "IPTAL";
  const needsMech = !a.mechanicId && (a.status === "ONAYLANDI" || a.status === "DEVAM_EDIYOR");
  return `<tr class="row-${esc(a.status.toLowerCase())}">
    <td data-label="Tarih"><div class="cell-date"><strong>${p.d} ${p.m}</strong><span>${p.t} · ${esc(p.day)}</span></div></td>
    <td data-label="Müşteri"><div class="cell-main">${esc(a.customerName)}</div><a class="muted cell-sub" href="tel:${esc(a.customerPhone)}">${esc(a.customerPhone || "")}</a></td>
    <td data-label="Araç"><span class="plate-inline">${esc(a.vehiclePlate)}</span><div class="muted cell-sub">${esc(a.vehicleLabel || "")}</div></td>
    <td data-label="Hizmet"><span class="tag">${esc(SERVICE_LABEL[a.serviceType] || a.serviceType)}</span>${a.description ? `<div class="muted cell-sub clamp" title="${esc(a.description)}">${esc(a.description)}</div>` : ""}</td>
    <td data-label="Usta">${a.mechanicName ? esc(a.mechanicName) : `<span class="${needsMech ? "warn-text" : "muted"}">${needsMech ? "Atanmadı!" : "—"}</span>`}</td>
    <td data-label="Durum">${statusBadge(a.status)}</td>
    <td class="num" data-label="Ücret">${a.finalCost != null ? `${money(a.finalCost)}<span class="cell-sub muted">nihai · tahmini ${money(a.estimatedCost)}</span>` : money(a.estimatedCost)}${a.pendingItemCount ? `<span class="cell-sub warn-text">${a.pendingItemCount} ek iş onay bekliyor</span>` : ""}</td>
    <td class="actions-col"><span class="row-actions">
      ${primary ? `<button class="btn btn-primary btn-sm" data-act="adv" data-to="${primary}" data-id="${a.id}">${pLabel}</button>` : ""}${noShowBtn(a)}
      ${flow.includes("IPTAL") ? `<button class="btn btn-light btn-sm danger-text" data-act="adv" data-to="IPTAL" data-id="${a.id}" title="İptal et">${icon("x", 14)}</button>` : ""}
      <button class="icon-btn" title="Detay / usta ata" aria-label="Detay" data-act="manage" data-id="${a.id}">${icon("eye", 16)}</button>
      ${canDelete ? `<button class="icon-btn danger" title="Sil" aria-label="Sil" data-act="del" data-id="${a.id}">${icon("trash", 16)}</button>` : ""}
    </span></td></tr>`;
}

/** [data-act] düğmelerini ilgili randevu nesnesine bağlar. */
function bindRowActions(scope, items, reload) {
  const byId = new Map(items.map((a) => [String(a.id), a]));
  $$("[data-act]", scope).forEach((b) => {
    const a = byId.get(b.dataset.id);
    if (!a) return;
    if (b.dataset.act === "adv") b.onclick = () => advance(a, b.dataset.to, reload);
    if (b.dataset.act === "manage") b.onclick = () => manageDialog(a, reload);
    if (b.dataset.act === "del") b.onclick = async () => {
      const ok = await confirmDialog({ title: "Randevuyu sil", message: `<strong>${esc(a.customerName)}</strong> · ${esc(a.vehiclePlate)} randevusu kalıcı olarak silinecek.`, okText: "Evet, sil", danger: true, icon: "trash" });
      if (!ok) return;
      try { await api("DELETE", "/appointments/" + a.id); toast("Randevu silindi"); reload(); } catch (e) { toast(e.message, "error"); }
    };
  });
}

/* ===========================================================
   YÖNETİCİ: müşteri adına randevu oluştur (telefonla/ofiste gelen)
   =========================================================== */
async function createAppointmentDialog(onDone) {
  await loadMechanics().catch(() => {});
  const searchVehicles = async (q) => {
    const page = await api("GET", `/vehicles?size=20&sort=plate&q=${encodeURIComponent(q || "")}`);
    return page.content.map((v) => ({ id: v.id, label: `${v.plate} — ${v.brand} ${v.model} · ${v.customerName}` }));
  };
  const svcOpts = Object.keys(SERVICE_LABEL).map((s) => `<option value="${s}">${esc(SERVICE_LABEL[s])}</option>`).join("");
  openModal({
    title: "Yeni Randevu (müşteri adına)", icon: "calendar", size: "lg",
    bodyHtml: `
      ${field("ci-nVeh", "Araç", comboHtml("nVeh", null, "Plaka, marka veya müşteri adı ile ara…"), { req: true, name: "vehicleId" })}
      <div class="grid-2">
        ${field("nDate", "Tarih", `<input class="input" type="date" id="nDate" min="${todayIso()}">`, { req: true, name: "appointmentDate" })}
        ${field("nTime", "Saat", `<select class="select" id="nTime"><option value="">Önce araç ve tarih seçin</option></select>`, { req: true })}
      </div>
      <div class="grid-2">
        ${field("nType", "Servis Türü", `<select class="select" id="nType">${svcOpts}</select>`, { req: true, name: "serviceType" })}
        ${field("nMech", "Usta (opsiyonel)", `<select class="select" id="nMech">${mechanicOptions(null, undefined, "PERIYODIK_BAKIM")}</select>${mechHint("nMech")}`, { name: "mechanicId" })}
      </div>
      ${field("nCost", "Tahmini Ücret (₺)", `<input class="input" type="number" min="0" step="0.01" id="nCost">`, { name: "estimatedCost" })}
      ${field("nDesc", "Açıklama", `<textarea class="input" id="nDesc" maxlength="500"></textarea>`, { name: "description" })}`,
    okText: "Oluştur",
    onMount: () => {
      const loadTimes = async () => {
        const date = val("nDate"), vid = val("nVeh"), sel = $("#nTime");
        if (!date || !vid) { sel.innerHTML = '<option value="">Önce araç ve tarih seçin</option>'; return; }
        try {
          const d = await api("GET", `/appointments/slots${qs({ date, vehicleId: vid, serviceType: val("nType") })}`);
          if (!d.open) { sel.innerHTML = '<option value="">Servis bu gün kapalı</option>'; return; }
          sel.innerHTML = '<option value="">Saat seçin…</option>' + d.slots.map((s) => `<option value="${s.time}" ${s.available ? "" : "disabled"}>${s.time}${s.available ? ` → ${esc(endText(`${date}T${s.time}`, s.endsAt))}` : s.reason === "DOLU" ? " (dolu)" : s.reason === "ARAC_MESGUL" ? " (araçta randevu var)" : " (uygun değil)"}</option>`).join("");
        } catch (e) { sel.innerHTML = `<option value="">${esc(e.message)}</option>`; }
      };
      wireCombo("nVeh", searchVehicles, { onChange: loadTimes });
      $("#nDate").addEventListener("change", loadTimes);
      const onType = () => {
        const keep = val("nMech");
        $("#nMech").innerHTML = mechanicOptions(null, undefined, val("nType"));
        $("#nMech").value = keep;
        wireMechHint("nMech", val("nType"));
        loadTimes(); // süre değişti: dolu saatler değişir
      };
      $("#nType").addEventListener("change", onType);
      wireMechHint("nMech", val("nType"));
    },
    onOk: async () => {
      clearInvalid();
      if (!val("nTime")) { toast("Lütfen bir saat seçin.", "error"); return; }
      const body = { vehicleId: numOrNull(val("nVeh")), appointmentDate: `${val("nDate")}T${val("nTime")}:00`, serviceType: val("nType"), mechanicId: numOrNull(val("nMech")), estimatedCost: numOrNull(val("nCost")), description: val("nDesc") || null };
      try { await api("POST", "/appointments", body); closeModal(); toast("Randevu oluşturuldu"); onDone(); }
      catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}
