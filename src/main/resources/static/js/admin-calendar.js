/* ===========================================================
   YÖNETİCİ: Haftalık usta × gün takvimi (salt görünüm; ayrıntı ve işlemler mevcut randevu penceresinde)
   Veri mevcut uç noktalardan: /appointments?from&to (sayfa sayfa), /mechanics, /public/site (çalışma saatleri).
   =========================================================== */
import { $, $$, api, emptyState, esc, icon, isoDate, pad2, qs, SERVICE_LABEL, statusBadge, todayIso } from "./core.js";
import { loadSiteInfo } from "./auth.js";
import { manageDialog } from "./admin.js";

const DAY_SHORT = ["Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"];
const DOW = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
/** shortcut: haftadan önce başlayıp haftaya uzanan işler için geriye bakış; en uzun iş (kaporta, 2 iş günü) bunun çok altında.
    Hizmet süreleri haftalara çıkarsa sunucunun lookbackDays değeri yanıtla verilmeli. */
const LOOKBACK_DAYS = 14;
const MAX_PAGES = 20;

const state = { weekStart: null };

const mondayOf = (d) => { const x = new Date(d); x.setHours(0, 0, 0, 0); x.setDate(x.getDate() - ((x.getDay() + 6) % 7)); return x; };
const addDays = (d, n) => { const x = new Date(d); x.setDate(x.getDate() + n); return x; };
const hh = (h) => `${pad2(h)}:00`;

async function fetchRange(from, to) {
  const out = [];
  for (let page = 0, total = 1; page < total && page < MAX_PAGES; page++) {
    const r = await api("GET", `/appointments${qs({ from, to, page, size: 100, sort: "appointmentDate,asc" })}`);
    out.push(...r.content);
    total = r.totalPages;
  }
  return out;
}

export async function loadWeekCalendar() {
  const c = $("#content");
  if (!state.weekStart) state.weekStart = mondayOf(new Date());
  const ws = state.weekStart;
  try {
    const [site, mech, appts] = await Promise.all([
      loadSiteInfo(),
      api("GET", "/mechanics?size=100&sort=firstName"),
      fetchRange(isoDate(addDays(ws, -LOOKBACK_DAYS)), isoDate(addDays(ws, 6))),
    ]);
    render(c, site.hours || {}, mech.content, appts.filter((a) => a.status !== "IPTAL"));
  } catch (e) { c.innerHTML = emptyState("Takvim yüklenemedi: " + e.message); }
}

/** Bir işin bu haftada göründüğü günler: [{ iso, from, to, first }] (kapalı günler atlanır). */
function dayParts(a, days, hours) {
  const start = a.appointmentDate, end = a.endDate || start;
  const startDay = start.slice(0, 10);
  const endDay = isoDate(new Date(new Date(end).getTime() - 60000)); // bitiş anı o günün dilimine ait değil
  return days.filter((d) => !d.closed && d.iso >= startDay && d.iso <= endDay).map((d) => ({
    iso: d.iso,
    first: d.iso === startDay,
    from: d.iso === startDay ? start.slice(11, 16) : hh(hours.open ?? 9),
    to: d.iso === endDay ? end.slice(11, 16) : hh(hours.close ?? 18),
  }));
}

function jobChip(a, part) {
  const label = `${part.from}–${part.to} ${a.vehiclePlate} ${SERVICE_LABEL[a.serviceType] || a.serviceType}`;
  return `<button class="wk-job" type="button" data-id="${a.id}" aria-label="${esc(label)}, ayrıntı">
    <span class="wk-time">${esc(part.from)}–${esc(part.to)}${part.first ? "" : " · devam"}</span>
    <span class="plate-inline">${esc(a.vehiclePlate)}</span>
    <span class="wk-svc">${esc(SERVICE_LABEL[a.serviceType] || a.serviceType)}</span>
    ${statusBadge(a.status)}</button>`;
}

function render(c, hours, mechanics, appts) {
  const ws = state.weekStart;
  const closedDays = hours.closedDays || [];
  const hasBreak = hours.breakStart != null && hours.breakStart < hours.breakEnd;
  const today = todayIso();
  const days = DAY_SHORT.map((name, i) => {
    const d = addDays(ws, i);
    return { name, iso: isoDate(d), label: d.toLocaleDateString("tr-TR", { day: "numeric", month: "short" }), closed: closedDays.includes(DOW[i]) };
  });

  // satır (usta id, 0 = atanmamış) × gün → parçalar
  const cells = new Map();
  for (const a of appts) {
    for (const part of dayParts(a, days, hours)) {
      const key = `${a.mechanicId || 0}|${part.iso}`;
      if (!cells.has(key)) cells.set(key, []);
      cells.get(key).push({ a, part });
    }
  }
  const rows = [...mechanics.map((m) => ({ id: m.id, name: `${m.firstName} ${m.lastName}`, sub: (m.specialization || "Genel") + (m.available ? "" : " · meşgul") })),
    { id: 0, name: "Atanmamış", sub: "Usta bekleyen işler" }];

  const cell = (row, d) => {
    if (d.closed) return `<td class="is-closed"><span class="wk-closed-txt">Kapalı</span></td>`;
    const list = (cells.get(`${row.id}|${d.iso}`) || []).sort((x, y) => x.part.from.localeCompare(y.part.from));
    const morning = list.filter((x) => !hasBreak || Number(x.part.from.slice(0, 2)) < hours.breakStart);
    const afternoon = list.filter((x) => !morning.includes(x));
    return `<td class="${d.iso === today ? "is-today" : ""}">${morning.map((x) => jobChip(x.a, x.part)).join("")}
      ${hasBreak ? `<div class="wk-break" aria-hidden="true">öğle arası</div>` : ""}${afternoon.map((x) => jobChip(x.a, x.part)).join("")}</td>`;
  };

  const we = addDays(ws, 6);
  const range = `${ws.toLocaleDateString("tr-TR", { day: "numeric", month: "long" })} – ${we.toLocaleDateString("tr-TR", { day: "numeric", month: "long", year: "numeric" })}`;
  const total = new Set(appts.filter((a) => dayParts(a, days, hours).length).map((a) => a.id)).size;
  c.innerHTML = `
    <div class="head-row"><div class="section-head"><h1>Takvim</h1>
      <p class="head-sub">${esc(range)} · ${total} iş · çalışma ${hh(hours.open ?? 9)}–${hh(hours.close ?? 18)}${hasBreak ? `, öğle arası ${hh(hours.breakStart)}–${hh(hours.breakEnd)}` : ""}</p></div>
      <div class="wk-nav" role="group" aria-label="Hafta seçimi">
        <button class="btn btn-light btn-sm" id="wkPrev">${icon("left", 15)} Önceki</button>
        <button class="btn btn-light btn-sm" id="wkToday">Bu hafta</button>
        <button class="btn btn-light btn-sm" id="wkNext">Sonraki ${icon("right", 15)}</button></div></div>
    <div class="wk-wrap" role="region" aria-label="Haftalık usta takvimi" tabindex="0">
      <table class="wk"><thead><tr><th class="wk-corner" scope="col">Usta</th>${days.map((d) => `<th scope="col" class="${d.closed ? "is-closed" : ""} ${d.iso === today ? "is-today" : ""}">
        <span class="wk-dn">${d.name}</span> <span class="wk-dd">${esc(d.label)}</span>${d.closed ? `<span class="wk-dd">Kapalı</span>` : ""}</th>`).join("")}</tr></thead>
      <tbody>${rows.map((row) => `<tr><th scope="row"><span class="wk-mech">${esc(row.name)}</span><span class="wk-spec">${esc(row.sub)}</span></th>${days.map((d) => cell(row, d)).join("")}</tr>`).join("")}</tbody></table></div>
    <p class="form-hint">İptal edilen randevular gösterilmez. Çok günlük işler her gününde görünür (“devam”). Bir işe dokunarak ayrıntısını açın; usta atama ve kalemler oradan yönetilir.</p>`;

  const byId = new Map(appts.map((a) => [String(a.id), a]));
  $$(".wk-job", c).forEach((b) => (b.onclick = () => manageDialog(byId.get(b.dataset.id), loadWeekCalendar)));
  $("#wkPrev").onclick = () => { state.weekStart = addDays(ws, -7); loadWeekCalendar(); };
  $("#wkNext").onclick = () => { state.weekStart = addDays(ws, 7); loadWeekCalendar(); };
  $("#wkToday").onclick = () => { state.weekStart = mondayOf(new Date()); loadWeekCalendar(); };
  // telefonda bugün görünsün (sayfa yerleştikten sonra; ilk açılışta erken ayar sıfırlanıyordu)
  setTimeout(() => {
    const todayCol = $(".wk thead th.is-today", c), wrap = $(".wk-wrap", c), corner = $(".wk-corner", c);
    if (todayCol && wrap && corner && wrap.scrollWidth > wrap.clientWidth) wrap.scrollLeft = todayCol.offsetLeft - corner.offsetWidth;
  }, 0);
}
