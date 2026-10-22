/* ===========================================================
   Araç kartı, araç formu ve servis geçmişi (müşteri ve yönetici ortak kullanır)
   =========================================================== */
import {
  $, $$, api, clearInvalid, comboHtml, dateParts, emptyState, esc, field, gradFor, icon, money, numOrNull, numTr,
  openModal, closeModal, reminderBadge, showFieldErrors, statusBadge, SERVICE_LABEL, toast, uploadImage, val, vehicleReminders, wireCombo,
} from "./core.js";
import { isGuest } from "./auth.js";

/** Araç kartı. opts.admin → sahip adı gösterilir; opts.book → "Randevu al" düğmesi. */
export function vehCard(v, i = 0, opts = {}) {
  const banner = v.imageUrl
    ? `<div class="vcard-banner" style="background-image:url('${esc(v.imageUrl)}')" role="img" aria-label="${esc(v.brand)} ${esc(v.model)}"></div>`
    : `<div class="vcard-banner" style="background:${gradFor(v.plate)}">${icon("car", 44)}</div>`;
  return `<div class="vcard tile" style="animation-delay:${i * 45}ms">
    <div class="vcard-media">${banner}<span class="vcard-brand">${esc(v.brand)}</span><span class="plate-badge">${esc(v.plate)}</span></div>
    <div class="vcard-body"><h4>${esc(v.model)}</h4>
      <div class="spec-row"><div class="spec"><div class="k">Model Yılı</div><div class="v">${v.modelYear || "—"}</div></div><div class="spec"><div class="k">Kilometre</div><div class="v">${numTr(v.mileage)}</div></div></div>
      ${remindersHtml(v)}
      ${opts.admin ? `<div class="ucard-meta">${icon("users", 15)} ${esc(v.customerName || "—")}</div>` : ""}
    </div>
    <div class="vcard-foot">
      ${opts.book ? `<button class="btn btn-light btn-sm" data-act="book" data-id="${v.id}">${icon("calendar", 14)} Randevu Al</button>` : `<span class="muted" style="font-size:12px">#${v.id}</span>`}
      <span class="tile-actions">
        <button class="icon-btn" title="Servis geçmişi" aria-label="Servis geçmişi" data-act="hist" data-id="${v.id}">${icon("receipt", 16)}</button>
        <button class="icon-btn" title="Düzenle" aria-label="Düzenle" data-act="edit" data-id="${v.id}">${icon("edit", 16)}</button>
        <button class="icon-btn danger" title="Sil" aria-label="Sil" data-act="del" data-id="${v.id}">${icon("trash", 16)}</button>
      </span></div></div>`;
}

/** Kart üzerindeki muayene/bakım uyarıları (yoksa boş). */
function remindersHtml(v) {
  const list = vehicleReminders(v);
  return list.length ? `<div class="rem-list">${list.map(reminderBadge).join("")}</div>` : "";
}

/* ---------- Misafir hesabı: dosya yüklenemez, hazır örnek görsellerden seçilir ---------- */
const PRESET_IMAGES = [
  ["Mercedes-Benz C 200", "c01"], ["Mercedes-Benz GLC 300", "c02"], ["BMW 320i", "c03"], ["BMW X5", "c04"], ["Audi A4", "c05"],
  ["Audi Q7", "c06"], ["Volkswagen Golf", "c07"], ["Volkswagen Passat", "c08"], ["Toyota Corolla", "c09"], ["Toyota RAV4", "c10"],
  ["Honda Civic", "c11"], ["Ford Focus", "c12"], ["Ford Mustang", "c13"], ["Renault Clio", "c14"], ["Porsche 911", "c15"],
  ["Tesla Model 3", "c16"], ["Volvo XC60", "c17"], ["Hyundai i20", "c18"], ["Fiat Egea", "c19"], ["Nissan Qashqai", "c20"],
].map(([label, id]) => [label, `/img/cars/${id}.svg`]);

function presetPickerHtml(current) {
  return `<div class="field"><label for="vPreset">Araç görseli</label>
    <select class="input" id="vPreset"><option value="">Görselsiz</option>${PRESET_IMAGES.map(([l, url]) =>
      `<option value="${url}" ${current === url ? "selected" : ""}>${esc(l)}</option>`).join("")}</select>
    <span class="up-hint">Demo (misafir) hesabında fotoğraf yüklenemez; hazır görsellerden seçebilirsiniz.</span>
    <input type="hidden" id="vImageUrl" value="${esc(current || "")}"></div>`;
}

function wirePresetPicker() {
  const sel = $("#vPreset"), hidden = $("#vImageUrl");
  sel.addEventListener("change", () => { hidden.value = sel.value; });
}

/* ---------- Foto yükleyici ---------- */
function wireUploader(initialUrl) {
  const fileInput = $("#vPhoto"), preview = $("#vPreview"), hidden = $("#vImageUrl"), hint = $("#vUpHint"), clearBtn = $("#vPhotoClear");
  const HINT = "PNG / JPG · maks 5 MB";
  const setPreview = (url) => {
    if (url) { preview.style.backgroundImage = `url('${url}')`; preview.innerHTML = ""; }
    else { preview.style.backgroundImage = ""; preview.innerHTML = icon("car", 26); }
  };
  setPreview(initialUrl);
  fileInput.addEventListener("change", async () => {
    const f = fileInput.files[0]; if (!f) return;
    if (f.size > 5 * 1024 * 1024) { toast("Dosya 5 MB'den büyük olamaz.", "error"); fileInput.value = ""; return; }
    hint.textContent = "Yükleniyor…";
    try { const url = await uploadImage(f); hidden.value = url; setPreview(url); hint.textContent = "Yüklendi ✓"; }
    catch (e) { toast(e.message, "error"); hint.textContent = HINT; }
    finally { fileInput.value = ""; }
  });
  clearBtn.addEventListener("click", () => { hidden.value = ""; setPreview(""); hint.textContent = HINT; });
}

/**
 * Araç ekle/düzenle penceresi.
 * opts.admin → sahip (müşteri) seçimi zorunlu ve sunucu taraflı aranır; müşteri hesabında araç kendisine kaydedilir.
 * opts.onSaved → kayıt sonrası yeniden çizim.
 */
export async function vehicleForm(id, { admin = false, onSaved = () => {} } = {}) {
  const guest = isGuest();
  let v = null;
  try { v = id ? await api("GET", "/vehicles/" + id) : null; } catch (e) { toast(e.message, "error"); return; }
  const searchOwners = async (q) => {
    const page = await api("GET", `/customers?size=20&sort=firstName&q=${encodeURIComponent(q || "")}`);
    return page.content.map((c) => ({ id: c.id, label: `${c.firstName} ${c.lastName} · ${c.phone}` }));
  };
  openModal({
    title: id ? "Aracı Düzenle" : "Yeni Araç", icon: "car",
    bodyHtml: `
      ${admin ? field("ci-vCust", "Sahibi (Müşteri)", comboHtml("vCust", v ? { id: v.customerId, label: v.customerName } : null, "Müşteri adı, telefon veya e-posta ile ara…"), { req: true, name: "customerId" }) : ""}
      <div class="grid-2">
        ${field("vPlate", "Plaka", `<input class="input" id="vPlate" placeholder="34 ABC 123" value="${v ? esc(v.plate) : ""}">`, { req: true, name: "plate" })}
        ${field("vBrand", "Marka", `<input class="input" id="vBrand" value="${v ? esc(v.brand) : ""}">`, { req: true, name: "brand" })}
      </div>
      <div class="grid-2">
        ${field("vModel", "Model", `<input class="input" id="vModel" value="${v ? esc(v.model) : ""}">`, { req: true, name: "model" })}
        ${field("vYear", "Model Yılı", `<input class="input" type="number" id="vYear" value="${v && v.modelYear ? v.modelYear : ""}">`, { req: true, name: "modelYear" })}
      </div>
      ${field("vKm", "Kilometre", `<input class="input" type="number" min="0" id="vKm" value="${v && v.mileage != null ? v.mileage : ""}">`, { req: true, name: "mileage" })}
      <fieldset class="fieldset"><legend>Hatırlatmalar <span class="muted">(opsiyonel)</span></legend>
        <div class="grid-2">
          ${field("vInsp", "Sonraki muayene", `<input class="input" type="date" id="vInsp" value="${v && v.inspectionDate ? esc(v.inspectionDate) : ""}">`, { name: "inspectionDate" })}
          ${field("vSvcDate", "Sonraki bakım tarihi", `<input class="input" type="date" id="vSvcDate" value="${v && v.nextServiceDate ? esc(v.nextServiceDate) : ""}">`, { name: "nextServiceDate" })}
        </div>
        ${field("vSvcKm", "Sonraki bakım kilometresi", `<input class="input" type="number" min="0" id="vSvcKm" placeholder="Örn. 60000" value="${v && v.nextServiceMileage != null ? v.nextServiceMileage : ""}">`, { name: "nextServiceMileageAboveCurrent" })}
        <p class="form-hint">Tarihe 30 gün kala ya da bakıma 1.000 km kala araç kartında ve ana sayfada uyarı görürsünüz.</p>
      </fieldset>
      ${guest ? presetPickerHtml(v ? v.imageUrl : "") : `<div class="field"><label>Araç Fotoğrafı</label>
        <div class="uploader">
          <div class="up-preview" id="vPreview"></div>
          <div class="up-actions">
            <label class="btn btn-light btn-sm file-label">${icon("plus", 15)} Fotoğraf Seç<input type="file" id="vPhoto" accept="image/png,image/jpeg,image/webp,image/gif" hidden></label>
            <button type="button" class="btn btn-light btn-sm" id="vPhotoClear">Kaldır</button>
            <span class="up-hint" id="vUpHint">PNG / JPG · maks 5 MB</span>
          </div>
          <input type="hidden" id="vImageUrl" value="${v && v.imageUrl ? esc(v.imageUrl) : ""}">
        </div>
      </div>`}`,
    okText: id ? "Güncelle" : "Oluştur",
    onMount: () => { if (admin) wireCombo("vCust", searchOwners); if (guest) wirePresetPicker(); else wireUploader(v && v.imageUrl ? v.imageUrl : ""); },
    onOk: async () => {
      clearInvalid();
      const payload = { plate: val("vPlate"), brand: val("vBrand"), model: val("vModel"), modelYear: numOrNull(val("vYear")), mileage: numOrNull(val("vKm")), imageUrl: val("vImageUrl") || null,
        inspectionDate: val("vInsp") || null, nextServiceDate: val("vSvcDate") || null, nextServiceMileage: numOrNull(val("vSvcKm")) };
      if (admin) payload.customerId = numOrNull(val("vCust"));
      try {
        id ? await api("PUT", "/vehicles/" + id, payload) : await api("POST", "/vehicles", payload);
        closeModal(); toast(id ? "Araç güncellendi" : "Araç eklendi"); onSaved();
      } catch (e) { if (!showFieldErrors(e)) toast(e.message, "error"); }
    },
  });
}

/** Aracın servis geçmişi (salt okunur liste). */
export async function showVehicleHistory(id) {
  try {
    const [veh, data] = await Promise.all([api("GET", "/vehicles/" + id), api("GET", `/vehicles/${id}/appointments?size=100&sort=appointmentDate,desc`)]);
    const rows = data.content.map((a) => {
      const p = dateParts(a.appointmentDate);
      return `<div class="hist-row">
        <div class="hist-date"><strong>${p.d} ${p.m}</strong><span>${p.t}</span></div>
        <div class="hist-main"><div class="hist-title">${esc(SERVICE_LABEL[a.serviceType] || a.serviceType)} ${statusBadge(a.status)}</div>
          <div class="muted" style="font-size:13px">${esc(a.description || "—")}${a.mechanicName ? " · Usta: " + esc(a.mechanicName) : ""}</div>
          ${a.adminNote ? `<div class="hist-note">${icon("note", 14)} ${esc(a.adminNote)}</div>` : ""}</div>
        <div class="hist-cost">${money(a.estimatedCost)}</div></div>`;
    }).join("");
    openModal({ title: `${veh.plate} — Servis Geçmişi`, icon: "receipt", size: "lg", bodyHtml: data.content.length ? `<div class="hist">${rows}</div>` : emptyState("Bu aracın servis geçmişi yok."), okText: "" });
    // "Kaydet" düğmesi olmayan bilgi penceresi: yalnızca "İptal" -> "Kapat"
    const cancel = $("#mCancel"); if (cancel) cancel.textContent = "Kapat";
  } catch (e) { toast(e.message, "error"); }
}

/** Kart ızgarasındaki [data-act] düğmelerini bağlar. handlers: {edit, del, hist, book} */
export function bindVehicleActions(scope, h) {
  $$("[data-act]", scope).forEach((b) => {
    const fn = h[b.dataset.act];
    if (fn) b.onclick = () => fn(b.dataset.id);
  });
}
