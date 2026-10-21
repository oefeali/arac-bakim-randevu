/* ===========================================================
   YÖNETİCİ veri sayfaları: Müşteriler · Araçlar · Ustalar · Kullanıcılar
   =========================================================== */
import {
  $, $$, addBtn, api, clearInvalid, closeModal, confirmDialog, emptyState, esc, field, gradFor, icon, initials, openModal, pager, PAGE_SIZE, qs,
  searchBox, showFieldErrors, toast, val, viewHead, wireSearch,
} from "./core.js";
import { session } from "./auth.js";
import { bindVehicleActions, showVehicleHistory, vehCard, vehicleForm } from "./vehicle-ui.js";

/* ===========================================================
   MÜŞTERİLER
   =========================================================== */
const custState = { page: 0, q: "" };
export async function loadCustomers() {
  const c = $("#content");
  try {
    const data = await api("GET", `/customers${qs({ page: custState.page, size: PAGE_SIZE, sort: "id", q: custState.q })}`);
    c.innerHTML = `${viewHead("Müşteriler", "addCust", "Yeni Müşteri")}
      <div class="toolbar">${searchBox("cQ", custState.q, "Ad, telefon veya e-posta ara…")}</div>
      ${data.content.length ? `<div class="grid">${data.content.map(custCard).join("")}</div>` : emptyState(custState.q ? "Aramaya uyan müşteri yok." : "Henüz müşteri yok.", custState.q ? "" : addBtn("emptyCust", "İlk müşteriyi ekle"))}<div id="custPager"></div>`;
    wireSearch("cQ", (q) => { custState.q = q; custState.page = 0; loadCustomers().then(refocus("cQ")); });
    $("#addCust").onclick = () => customerForm();
    const ec = $("#emptyCust"); if (ec) ec.onclick = () => customerForm();
    $$("[data-act]", c).forEach((b) => {
      const id = b.dataset.id;
      if (b.dataset.act === "edit") b.onclick = () => customerForm(id);
      if (b.dataset.act === "veh") b.onclick = () => showCustomerVehicles(id);
      if (b.dataset.act === "del") b.onclick = async () => {
        const ok = await confirmDialog({ title: "Müşteriyi sil", message: "Müşteri, araçları ve servis geçmişi ile birlikte silinir. Aktif randevusu olan müşteri silinemez.", okText: "Evet, sil", danger: true, icon: "trash" });
        if (!ok) return;
        try { await api("DELETE", "/customers/" + id); toast("Müşteri silindi"); loadCustomers(); } catch (e) { toast(e.message, "error"); }
      };
    });
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { custState.page = p; loadCustomers(); });
    if (pg) $("#custPager").appendChild(pg);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}
const refocus = (id) => () => { const el = $("#" + id); if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); } };

function custCard(x, i = 0) {
  return `<div class="ucard tile" style="animation-delay:${i * 45}ms">
    <div class="ucard-top">
      <div class="avatar" style="background:${gradFor(x.firstName + x.lastName)}">${esc(initials(x.firstName, x.lastName))}</div>
      <span class="tile-actions">
        <button class="icon-btn" title="Araçları" aria-label="Araçları" data-act="veh" data-id="${x.id}">${icon("car", 16)}</button>
        <button class="icon-btn" title="Düzenle" aria-label="Düzenle" data-act="edit" data-id="${x.id}">${icon("edit", 16)}</button>
        <button class="icon-btn danger" title="Sil" aria-label="Sil" data-act="del" data-id="${x.id}">${icon("trash", 16)}</button>
      </span>
    </div>
    <h4>${esc(x.firstName)} ${esc(x.lastName)}</h4>
    <div class="ucard-meta">${icon("phone", 15)} ${esc(x.phone)}</div>
    <div class="ucard-meta">${icon("mail", 15)} ${esc(x.email || "—")}</div>
    <div class="ucard-meta">${icon("pin", 15)} ${esc(x.address || "—")}</div>
    <div class="ucard-foot"><span class="chip">${icon("car", 14)} ${x.vehicleCount} araç</span></div>
  </div>`;
}
async function customerForm(id) {
  let x = null;
  try { x = id ? await api("GET", "/customers/" + id) : null; } catch (e) { toast(e.message, "error"); return; }
  openModal({
    title: id ? "Müşteriyi Düzenle" : "Yeni Müşteri", icon: "users",
    bodyHtml: `<div class="grid-2">
        ${field("cFirst", "Ad", `<input class="input" id="cFirst" value="${x ? esc(x.firstName) : ""}">`, { req: true, name: "firstName" })}
        ${field("cLast", "Soyad", `<input class="input" id="cLast" value="${x ? esc(x.lastName) : ""}">`, { req: true, name: "lastName" })}</div>
      ${field("cPhone", "Telefon", `<input class="input" id="cPhone" placeholder="5xxxxxxxxx" value="${x ? esc(x.phone) : ""}">`, { req: true, name: "phone" })}
      ${field("cEmail", "E-posta", `<input class="input" type="email" id="cEmail" value="${x ? esc(x.email || "") : ""}">`, { name: "email" })}
      ${field("cAddr", "Adres", `<textarea class="input" id="cAddr">${x ? esc(x.address || "") : ""}</textarea>`, { name: "address" })}`,
    okText: id ? "Güncelle" : "Oluştur",
    onOk: async () => {
      clearInvalid();
      const payload = { firstName: val("cFirst"), lastName: val("cLast"), phone: val("cPhone").replace(/\D/g, ""), email: val("cEmail") || null, address: val("cAddr") || null };
      try { id ? await api("PUT", "/customers/" + id, payload) : await api("POST", "/customers", payload); closeModal(); toast(id ? "Müşteri güncellendi" : "Müşteri eklendi"); loadCustomers(); }
      catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}
async function showCustomerVehicles(id) {
  try {
    const [cust, data] = await Promise.all([api("GET", "/customers/" + id), api("GET", `/customers/${id}/vehicles?size=100`)]);
    const body = data.content.length ? `<div class="hist">${data.content.map((v) => `
      <div class="hist-row"><div class="hist-date"><strong>${esc(v.plate)}</strong></div>
        <div class="hist-main"><div class="hist-title">${esc(v.brand)} ${esc(v.model)}</div><div class="muted" style="font-size:13px">${v.modelYear || "—"} · ${Number(v.mileage || 0).toLocaleString("tr-TR")} km</div></div></div>`).join("")}</div>` : emptyState("Bu müşterinin aracı yok.");
    openModal({ title: `${cust.firstName} ${cust.lastName} — Araçlar`, icon: "car", bodyHtml: body });
    const cancel = $("#mCancel"); if (cancel) cancel.textContent = "Kapat";
  } catch (e) { toast(e.message, "error"); }
}

/* ===========================================================
   ARAÇLAR
   =========================================================== */
const vehState = { page: 0, q: "" };
export async function loadVehicles() {
  const c = $("#content");
  try {
    const data = await api("GET", `/vehicles${qs({ page: vehState.page, size: PAGE_SIZE, sort: "id", q: vehState.q })}`);
    c.innerHTML = `${viewHead("Araçlar", "addVeh", "Yeni Araç")}
      <div class="toolbar">${searchBox("vQ", vehState.q, "Plaka, marka, model veya sahip ara…")}</div>
      ${data.content.length ? `<div class="grid">${data.content.map((v, i) => vehCard(v, i, { admin: true })).join("")}</div>` : emptyState(vehState.q ? "Aramaya uyan araç yok." : "Henüz araç yok.", vehState.q ? "" : addBtn("emptyVeh", "İlk aracı ekle"))}<div id="vehPager"></div>`;
    const reload = () => loadVehicles();
    wireSearch("vQ", (q) => { vehState.q = q; vehState.page = 0; loadVehicles().then(refocus("vQ")); });
    $("#addVeh").onclick = () => vehicleForm(null, { admin: true, onSaved: reload });
    const ev = $("#emptyVeh"); if (ev) ev.onclick = () => vehicleForm(null, { admin: true, onSaved: reload });
    bindVehicleActions(c, {
      edit: (id) => vehicleForm(id, { admin: true, onSaved: reload }),
      hist: (id) => showVehicleHistory(id),
      del: async (id) => {
        const ok = await confirmDialog({ title: "Aracı sil", message: "Araç ve servis geçmişi silinecek. Aktif randevusu olan araç silinemez.", okText: "Evet, sil", danger: true, icon: "trash" });
        if (!ok) return;
        try { await api("DELETE", "/vehicles/" + id); toast("Araç silindi"); reload(); } catch (e) { toast(e.message, "error"); }
      },
    });
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { vehState.page = p; reload(); });
    if (pg) $("#vehPager").appendChild(pg);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}

/* ===========================================================
   USTALAR
   =========================================================== */
const mechState = { page: 0, only: false };
export async function loadMechanics() {
  const c = $("#content");
  try {
    const path = mechState.only ? "/mechanics/available" : "/mechanics";
    const data = await api("GET", `${path}${qs({ page: mechState.page, size: PAGE_SIZE, sort: "id" })}`);
    c.innerHTML = `${viewHead("Ustalar", "addMech", "Yeni Usta")}
      <div class="toolbar"><div class="pills">
        <button class="pill ${!mechState.only ? "active" : ""}" data-only="0">Tüm ustalar</button>
        <button class="pill ${mechState.only ? "active" : ""}" data-only="1">Sadece müsait</button></div></div>
      ${data.content.length ? `<div class="grid">${data.content.map(mechCard).join("")}</div>` : emptyState("Kayıt bulunamadı.")}
      <div id="mechPager"></div>`;
    $("#addMech").onclick = () => mechanicForm();
    $$(".pill", c).forEach((b) => (b.onclick = () => { mechState.only = b.dataset.only === "1"; mechState.page = 0; loadMechanics(); }));
    $$("[data-act]", c).forEach((b) => {
      const id = b.dataset.id;
      if (b.dataset.act === "edit") b.onclick = () => mechanicForm(id);
      if (b.dataset.act === "del") b.onclick = async () => {
        const ok = await confirmDialog({ title: "Ustayı sil", message: "Ustanın randevulardaki ataması kaldırılır. Devam eden işi olan usta silinemez.", okText: "Evet, sil", danger: true, icon: "trash" });
        if (!ok) return;
        try { await api("DELETE", "/mechanics/" + id); toast("Usta silindi"); loadMechanics(); } catch (e) { toast(e.message, "error"); }
      };
    });
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { mechState.page = p; loadMechanics(); });
    if (pg) $("#mechPager").appendChild(pg);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}
function mechCard(m, i = 0) {
  return `<div class="mcard tile" style="animation-delay:${i * 45}ms">
    <div class="avatar lg" style="background:${gradFor(m.firstName + m.lastName)}">${esc(initials(m.firstName, m.lastName))}</div>
    <h4>${esc(m.firstName)} ${esc(m.lastName)}</h4>
    <span class="tag">${esc(m.specialization || "Genel")}</span>
    <div style="margin-top:12px"><span class="avail ${m.available ? "on" : "off"}">${m.available ? "Müsait" : "Meşgul"}</span></div>
    <div class="actions">
      <button class="icon-btn" title="Düzenle" aria-label="Düzenle" data-act="edit" data-id="${m.id}">${icon("edit", 16)}</button>
      <button class="icon-btn danger" title="Sil" aria-label="Sil" data-act="del" data-id="${m.id}">${icon("trash", 16)}</button>
    </div></div>`;
}
async function mechanicForm(id) {
  let m = null;
  try { m = id ? await api("GET", "/mechanics/" + id) : null; } catch (e) { toast(e.message, "error"); return; }
  openModal({
    title: id ? "Ustayı Düzenle" : "Yeni Usta", icon: "wrench",
    bodyHtml: `<div class="grid-2">
        ${field("mFirst", "Ad", `<input class="input" id="mFirst" value="${m ? esc(m.firstName) : ""}">`, { req: true, name: "firstName" })}
        ${field("mLast", "Soyad", `<input class="input" id="mLast" value="${m ? esc(m.lastName) : ""}">`, { req: true, name: "lastName" })}</div>
      ${field("mSpec", "Uzmanlık Alanı", `<input class="input" id="mSpec" placeholder="Motor, Kaporta, Elektrik..." value="${m ? esc(m.specialization || "") : ""}">`, { name: "specialization" })}
      <div class="field"><label class="checkrow"><input type="checkbox" id="mAvail" ${!m || m.available ? "checked" : ""}> Müsait (yeni randevulara atanabilir)</label></div>`,
    okText: id ? "Güncelle" : "Oluştur",
    onOk: async () => {
      clearInvalid();
      const payload = { firstName: val("mFirst"), lastName: val("mLast"), specialization: val("mSpec") || null, available: $("#mAvail").checked };
      try { id ? await api("PUT", "/mechanics/" + id, payload) : await api("POST", "/mechanics", payload); closeModal(); toast(id ? "Usta güncellendi" : "Usta eklendi"); loadMechanics(); }
      catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}

/* ===========================================================
   KULLANICILAR (hesaplar)
   =========================================================== */
const userState = { page: 0, q: "" };
export async function loadUsers() {
  const c = $("#content");
  try {
    const data = await api("GET", `/admin/users${qs({ page: userState.page, size: 12, sort: "id", q: userState.q })}`);
    c.innerHTML = `${viewHead("Kullanıcılar")}
      <div class="toolbar">${searchBox("uQ", userState.q, "E-posta veya müşteri adı ara…")}</div>
      ${data.content.length ? `<div class="table-wrap"><table class="table">
        <thead><tr><th>E-posta</th><th>Müşteri</th><th>Rol</th><th>Kayıt</th><th>Durum</th><th class="actions-col">İşlem</th></tr></thead>
        <tbody>${data.content.map((u) => {
          const self = u.id === session.user.id;
          return `<tr>
            <td data-label="E-posta"><div class="cell-main">${esc(u.email)}</div></td>
            <td data-label="Müşteri">${u.customerName ? esc(u.customerName) : '<span class="muted">—</span>'}</td>
            <td data-label="Rol"><span class="chip ${u.role === "ADMIN" ? "chip-dark" : ""}">${u.role === "ADMIN" ? "Yönetici" : u.guest ? "Misafir" : "Müşteri"}</span></td>
            <td data-label="Kayıt" class="muted">${u.createdAt ? esc(new Date(u.createdAt).toLocaleDateString("tr-TR")) : "—"}</td>
            <td data-label="Durum"><span class="avail ${u.enabled ? "on" : "off"}">${u.enabled ? "Aktif" : "Devre dışı"}</span></td>
            <td class="actions-col"><span class="row-actions">${self || u.guest ? "" : `<button class="btn btn-light btn-sm" data-act="temp" data-id="${u.id}" data-email="${esc(u.email)}" title="Parolasını unutan kullanıcıya tek seferlik parola verin">${icon("lock", 14)} Geçici parola</button>`}<button class="btn btn-light btn-sm ${u.enabled ? "danger-text" : ""}" data-act="toggle" data-id="${u.id}" data-en="${u.enabled}" ${self ? 'disabled title="Kendi hesabınızı devre dışı bırakamazsınız"' : ""}>${u.enabled ? "Devre dışı bırak" : "Etkinleştir"}</button></span></td></tr>`;
        }).join("")}</tbody></table></div>` : emptyState("Kullanıcı bulunamadı.")}
      <div id="userPager"></div>`;
    wireSearch("uQ", (q) => { userState.q = q; userState.page = 0; loadUsers().then(refocus("uQ")); });
    $$("[data-act=toggle]", c).forEach((b) => (b.onclick = async () => {
      const enable = b.dataset.en !== "true";
      if (!enable) {
        const ok = await confirmDialog({ title: "Hesabı devre dışı bırak", message: "Kullanıcı bir daha giriş yapamaz ve açık oturumları hemen sonlanır.", okText: "Devre dışı bırak", danger: true, icon: "lock" });
        if (!ok) return;
      }
      try { await api("PATCH", `/admin/users/${b.dataset.id}/enabled`, { enabled: enable }); toast(enable ? "Hesap etkinleştirildi" : "Hesap devre dışı bırakıldı"); loadUsers(); }
      catch (e) { toast(e.message, "error"); }
    }));
    $$("[data-act=temp]", c).forEach((b) => (b.onclick = () => issueTemporaryPassword(b.dataset.id, b.dataset.email)));
    const pg = pager(data.pageNumber, data.totalPages, data.totalElements, (p) => { userState.page = p; loadUsers(); });
    if (pg) $("#userPager").appendChild(pg);
  } catch (e) { c.innerHTML = emptyState("Yüklenemedi: " + e.message); }
}

/** Parolasını unutan kullanıcı için tek seferlik parola: yalnızca bu pencerede bir kez görünür (sunucuda özeti saklanır). */
async function issueTemporaryPassword(id, email) {
  const ok = await confirmDialog({
    title: "Geçici parola ver", icon: "lock", okText: "Parola üret",
    message: `<strong>${esc(email)}</strong> hesabının mevcut parolası hemen geçersiz olur. Kullanıcı geçici parolayla giriş yapınca yeni parolasını belirlemek zorundadır. Kimliğini doğruladığınız kişiye verin.`,
  });
  if (!ok) return;
  let res;
  try { res = await api("POST", `/admin/users/${id}/temporary-password`); } catch (e) { toast(e.message, "error"); return; }
  openModal({
    title: "Geçici parola", icon: "lock", size: "sm", okText: "Kopyala",
    bodyHtml: `<p style="margin-top:0">${esc(email)}</p>
      <output class="secret-box" id="tmpPw" aria-label="Geçici parola">${esc(res.temporaryPassword)}</output>
      <p class="form-hint">Bu parola bir daha gösterilmez. Kullanıcıya güvenli bir yoldan iletin (ör. telefonda okuyun).</p>`,
    onOk: async () => {
      try { await navigator.clipboard.writeText(res.temporaryPassword); toast("Parola panoya kopyalandı"); }
      catch (_) { toast("Kopyalanamadı; parolayı elle seçip kopyalayın.", "error"); }
    },
  });
  const cancel = $("#mCancel"); if (cancel) cancel.textContent = "Kapat";
}
