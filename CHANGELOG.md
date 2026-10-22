# Changelog

All notable changes are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/). *(Türkçe özet her sürümün başındadır.)*

## [Unreleased]

### Fixed
- **Booking calendar:** the empty leading cells of the month grid (`.cal-day.empty`) also matched the generic empty-state rule `.empty`
  (80 px padding), so the first week row was ~160 px tall. The padding is reset for calendar cells.

### Docs
- README screenshots retaken with the current UI; new ones for the landing page, guest Servis Paneli, weekly calendar, price breakdown /
  extra-work approval and the maintenance reminder card.

## [1.5.0] — 2026-10-21

**TR:** "Atölyenin gerçek zamanı" paketi: hizmete göre süre (bakım 2 saat, kaporta 2 iş günü) ve tüm dilimlerde kapasite / usta / araç
denetimi, uzmanlığa göre usta önerisi, yöneticiye haftalık usta × gün takvimi, iş kalemleri ve müşterinin ek iş onayı (nihai ücret). Ayrıca demo
profilinde soğuk başlangıçta uygulamayı düşürebilen açılış hatası düzeltildi. Plan: [docs/plans/2026-10-21-paket-d.md](docs/plans/2026-10-21-paket-d.md).

### Fixed
- **Startup race (demo profile):** Tomcat accepted requests before the `ApplicationRunner`s finished. A guest login that arrived while the sample
  data was loading took customer id 1, `seed.sql` then failed on its fixed ids and the runner error stopped the application (Render cold start).
  `StartupGateFilter` answers `/api/**` with `503` + `Retry-After: 5` until the readiness state is `ACCEPTING_TRAFFIC`; static files and
  `/actuator/health` stay open. The browser client waits and retries, and a failed session restore only drops the token on `401`/`403`.

### Added
- **Service durations:** maintenance 120 min, diagnosis / tyres / inspection 60 min, bodywork 960 min (2 working days). A job takes consecutive
  working slots, skipping the lunch break and closed days and continuing at the next opening. Capacity (available mechanics), vehicle overlap and
  mechanic overlap are checked on **every** slot (`WorkshopSchedule`), still under the booking lock. Responses carry the computed `endDate`; the
  `.ics` end follows it.
- `GET /appointments/slots?serviceType=&appointmentId=`: availability for the whole duration of the chosen service, `endsAt` per slot; the
  booking being edited does not block itself (ownership-checked, `404` otherwise).
- **Mechanic suggestion:** `ServiceType.specialties` (e.g. tyres → "Lastik", bodywork → "Kaporta"/"Boya"); matching mechanics are listed first
  with a warning on a mismatch, and demo auto-approval prefers a free matching mechanic. Not enforced.
- **Weekly calendar** (admin menu "Takvim"): mechanics (plus "Atanmamış") × days, job cards with time range, plate, service and status badge,
  closed days and lunch break marked, multi-day jobs on each day; clicking opens the booking dialog. Uses the existing list endpoint.
- **Line items and customer approval:** `GET /appointments/{id}/items`, `POST /appointments/{id}/items` and
  `DELETE /appointments/{id}/items/{itemId}` (admin), `PATCH /appointments/{id}/items/{itemId}/decision` (owner customer, once). Responses include
  `finalCost` (sum of approved items, `null` without items) and `pendingItemCount`. A finished booking's items never change (`409`); a booking can't be
  completed while extra work awaits an answer (`409`). Demo auto-approval adds a labour line and a pending extra so visitors see the flow.
- 25 tests (225 total, ~94 % line coverage): duration model edges (lunch, closing, closed day, two days), overlap rules, slot picker, cancel frees
  slots, concurrent multi-slot bookings, specialist preference, line-item security and money rules, startup gate.

### Changed
- `PERIYODIK_BAKIM` now reserves 2 hours instead of 1 and `KAPORTA` 2 working days. The integration-test helper books the one-slot `MUAYENE` so the
  older tests keep testing what they were written for.
- Service catalogue texts: maintenance "2 saat", bodywork "2 iş günü" (shown = reserved).

### Upgrade notes
- Only a new table (`appointment_items`) is created by `ddl-auto=update`; no column or enum value is added to existing tables. Verified on an
  existing H2 file database. Existing bookings are evaluated with the new durations (see [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)).
- Known limit: the dashboard's "completed this month" total still sums estimated prices, not final prices.

## [1.4.0] — 2026-10-21

**TR:** "Randevudan sonra da bilgilendir" paketi: muayene/bakım hatırlatıcısı, takvime ekle (`.ics`), e-posta bildirimleri (onay, 24 saat
kala hatırlatma, "aracınız hazır"; SMTP yoksa yalnızca log) ve parola kurtarma (yönetici geçici parolası + e-postayla tek kullanımlık
bağlantı). Analizdeki **K5** bulgusu kapandı. Plan: [docs/plans/2026-10-21-paket-c.md](docs/plans/2026-10-21-paket-c.md).

### Added
- **Inspection / service reminders:** vehicles get optional `inspectionDate`, `nextServiceDate` and `nextServiceMileage` (must exceed the current
  km). Vehicle cards show "due in N days" / "overdue" badges; the customer home page lists them with a booking shortcut that preselects the
  vehicle and service; `GET /admin/stats` returns `vehicleReminders` (30 days ahead or overdue, max 8) and `vehicleRemindersTotal`.
  Guest sample cars carry example dates.
- **Add to calendar:** `GET /api/v1/appointments/{id}/calendar.ics` for pending (`TENTATIVE`) and approved (`CONFIRMED`) bookings, RFC 5545,
  `TZID=Europe/Istanbul` with `VTIMEZONE`, duration per service type, 2-hour alarm, escaped text and 75-octet folding. Same ownership rule (`404`);
  other statuses `409`.
- **E-mail notifications** (`spring-boot-starter-mail`): approved, reminder 24 hours before (every 15 minutes, once per booking via
  `reminder_sent_at`), completed. Sent after commit on a separate thread; SMTP failures are logged, never break the request. With `MAIL_HOST`
  empty nothing is sent and the message is logged; `.invalid` (guest) addresses are never mailed.
- **Password recovery:** `POST /api/v1/admin/users/{id}/temporary-password` (shown once, BCrypt-stored, forces a change at first sign-in — other
  API calls answer `403` until then); `POST /api/v1/auth/password/forgot` (always `202`, 10/h per IP, 3/h per e-mail) and
  `POST /api/v1/auth/password/reset` (32-byte token, SHA-256 stored, 30 minutes, single use). UI: "Parolamı unuttum", reset screen,
  forced-change screen, "Geçici parola" in the users table.
- 28 tests (200 total, ~94 % line coverage).

### Changed
- Changing the password clears a pending reset link and the temporary-password flag.
- `management.health.mail.enabled=false`: an unreachable SMTP server does not fail `/actuator/health`.
- `ServiceType` carries a Turkish label and a calendar duration.

### Upgrade notes
- New nullable columns (`vehicles.inspection_date`, `next_service_date`, `next_service_mileage`, `service_appointments.reminder_sent_at`,
  `users.reset_token_hash`, `reset_token_expires_at`) and `users.must_change_password` (default `false`) are added by `ddl-auto=update`; no
  enum is touched. Verified on an existing H2 file database. New settings: `MAIL_*`, `APP_BASE_URL` — see [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## [1.3.0] — 2026-10-21

**TR:** "Canlı demo kendini anlatsın" paketi: girişsiz tanıtım sayfası (hizmet, süre, tahmini ücret, çalışma saatleri), demoda misafir
talebinin otomatik onayı, misafire salt okunur Servis Paneli, sade sayfa başlıkları, telefon için daha kısa üst çubuk.

### Added
- **Landing page** for visitors who are not signed in: services with duration and estimated price, opening hours read from the booking
  rules (`GET /api/v1/public/site` → `hours`), optional address/phone (`SITE_ADDRESS`, `SITE_PHONE`), one-click guest login.
- **Demo auto-approval:** guest requests are approved after `GUEST_AUTO_APPROVE_SECONDS` (45) with a free mechanic, an estimated price
  and a note that says it is a demo approval. Only guest accounts are touched; guests remain customer-only.
- **Servis Paneli** for guests: the admin dashboard computed from their own appointments, read-only.
- The booking wizard shows duration and estimated price per service and on the summary.

### Changed
- Kicker labels above headings removed; page titles match the menu.
- Phones: account menu on the first row, the menu scrolls on one line, the header is not sticky (header 210 → 112 px for guests).
- Accessibility: link colour and amber/green badge text darkened to at least 4.5:1.

## [1.2.0] — 2026-10-21

**TR:** "Doğru ve dürüst" paketi — [gereksinim analizinin](docs/GEREKSINIM_ANALIZI.md) ilk adımı. Tarihi geçmiş randevular artık sonsuza kadar
"aktif" kalmıyor: onaylanmamış talepler günü geçince otomatik iptal olur, geçmişe onay verilmez, gelmeyen müşteri **"Gelmedi"** ile kapatılır,
onaylı randevu son 2 saatte müşteri tarafından iptal edilemez. Yol haritası: [docs/ROADMAP.md](docs/ROADMAP.md).

### Added
- **`GELMEDI` (no-show)** status: admin-only, `ONAYLANDI → GELMEDI` once the appointment time has passed; final and not deletable. Badge, filter and
  chart row in the UI.
- **Automatic expiry** of requests nobody approved: every 15 minutes, `BEKLEMEDE` appointments from earlier days become `IPTAL` with a note the customer
  sees (an existing note is kept). `app.booking.expire-stale-enabled`.
- **Cancel cutoff:** a customer can't cancel an approved appointment less than 2 hours before it (`app.booking.cancel-cutoff-hours`, 0–72); the value is
  exposed in `GET /api/v1/public/site` and the cancel button explains why it is disabled. Pending requests and admins are not limited.
- Admin dashboard card **"Sonuç Bekleyenler"**: approved jobs from earlier days that still need *start*, *no-show* or *cancel*.
- `docs/GEREKSINIM_ANALIZI.md` (user-centred requirements analysis) and a package-based roadmap (v1.2–v1.5).
- 13 tests (171 total, ~94 % line coverage).

### Changed
- A request whose day has passed can no longer be approved (`409`); the same day is still allowed.
- Phone fields accept `+90 (532) 111-22-33` (non-digits are stripped before sending; the server rule is unchanged).
- **Typeface:** the stylesheet named Inter but never loaded it, so most visitors saw Arial with faked light/medium weights. The UI now
  ships **Archivo** (OFL, variable 100–900, Turkish glyphs) from `/fonts/` — still no external requests; numbers in stats, tables and
  schedules use tabular figures; headings balance their line breaks. Dashboard rows stack their status and actions when their card is narrow.

### Fixed
- The admin panel counted months-old requests as "pending approval", and a customer saw a past request as *Beklemede* next to
  "0 active appointments".

### Upgrade notes
- Existing databases are migrated on start-up: Hibernate had frozen the allowed `status` values in the column (H2 CHECK constraint or ENUM, MySQL
  `enum`), which rejected `GELMEDI`; the stale list is removed once. See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## [1.1.0] — 2026-10-06

**TR:** Herkese açık canlı demo sürümü: parolasız **misafir girişi** (yalnızca müşteri yetkisi, yönetici yok), `demo` profili, Render dağıtımı,
ikinci tur güvenlik sertleştirmesi ve özgün SVG görseller. Ayrıntı: [docs/SECURITY_AUDIT.md](docs/SECURITY_AUDIT.md) (ikinci tur), [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

### Added
- **Guest login ("Misafir olarak dene")** — `POST /api/v1/auth/guest`. Every visitor gets a fresh, isolated, **customer-only** account (never admin) with two
  sample vehicles and some service history; 2-hour token; the account and all its data are deleted after 6 hours. Off by default (`404`), on in the
  `demo` profile. Guests cannot upload files, change the password or delete the account (`403`) and are limited to 4 vehicles and 4 active
  appointments; limits per IP (5 sessions / hour) and overall (150 accounts) keep the demo usable. The UI shows a demo banner, a "Misafir" role chip and
  preset vehicle pictures instead of an uploader.
- **`demo` profile** for public hosting: in-memory database, **no known credentials and no admin** (opt-in via `APP_ADMIN_*`), `JWT_SECRET` mandatory,
  H2 console off.
- **Render blueprint** (`render.yaml`, free plan) and a Dockerfile that honours `PORT` and `JAVA_OPTS`; CI now smoke-tests the Docker image with the
  `demo` profile too (guest is a customer, admin API is `403`, HSTS present).
- `scripts/generate_car_art.py` — original SVG vehicle illustrations (20 cars + hero image).
- 19 tests (158 total, ~95 % line coverage): guest isolation / quotas / closed actions / expiry, IP and global caps, the `demo` profile, login flooding,
  legacy image migration, HSTS.

### Security
- **Per-IP login ceiling** (30 attempts / minute, successful or not): scanning with random e-mails could previously burn CPU on BCrypt without ever
  triggering the account lockout.
- **HSTS is always sent** (browsers ignore it over plain HTTP); previously it was never emitted behind a TLS-terminating proxy. The `Server` header is blank.
- Graceful shutdown; JVM sized for 512 MB.

### Changed
- **All photographs were removed** (their source and licence could not be documented) and replaced by original SVG illustrations. Existing databases are
  migrated on start (`/img/cars/cNN.jpg` → `cNN.svg`); user uploads are untouched.
- `GET /public/site` also reports `guestLogin` and `guestTtlHours`; `UserResponse` has a `guest` flag; `users.guest` is added with a `false` default.
- Screenshots were retaken with the new artwork.

## [1.0.0] — 2026-10-03

**TR:** İlk herkese açık sürüm. Başlangıçtaki ders prototipi (kimlik doğrulama yok, yönetici ve müşteri aynı arayüzü görüyordu, 19 birim test)
baştan rol tabanlı, test edilmiş ve dağıtıma hazır bir ürüne dönüştürüldü. Başlangıç denetimi: [docs/ANALIZ_VE_YOL_HARITASI.md](docs/ANALIZ_VE_YOL_HARITASI.md);
güvenlik denetimi: [docs/SECURITY_AUDIT.md](docs/SECURITY_AUDIT.md).

### Security
- **Added authentication and roles.** Before, every `/api/v1/**` endpoint was open to anonymous users (customer phones and e-mails
  listable, anyone could delete data) and managers and customers saw the same screens. Now: stateless JWT (HS256), `ADMIN` / `CUSTOMER`,
  BCrypt, role **and account status read from the database on every request** (disabling an account kills its tokens at once; a forged
  `role` claim is ignored).
- **Per-record ownership.** A customer can only see and change their own vehicles and appointments; someone else's record is a `404`
  (existence is not leaked). Verified by a 14-request IDOR sweep.
- **Fixed a booking race condition.** Capacity and vehicle-conflict checks were check-then-insert; 8 concurrent requests for the last slot
  all succeeded and one vehicle was booked 6 times. Scheduling changes now serialise on a single database lock row (`booking_lock`,
  `SELECT … FOR UPDATE`), also valid across multiple servers.
- **Fixed a login-lockout bypass.** The lockout was keyed by e-mail + IP, so rotating the IP (for example a forged `X-Forwarded-For`) allowed
  unlimited guesses. Added a per-account ceiling independent of IP; the client IP is now resolved from the **right** of `X-Forwarded-For`,
  and only when `TRUSTED_PROXIES` is set (default: never read). Removed `server.forward-headers-strategy`.
- Rate limits for sign-ups (per IP) and uploads (per user); JSON bodies capped at 64 KB (`413`); wrong `Content-Type` is `415`, not `500`.
- **Dependencies:** Spring Boot 3.2.5 (end of support) → **3.5.16**; pinned patched Tomcat 10.1.60 (3 critical advisories), Jackson 2.21.7,
  Log4j 2.25.5 and commons-lang3 3.21.0. A scan of all 96 runtime packages against OSV reports no known advisory.
- Strict **Content-Security-Policy** (`script-src 'self'`), `Permissions-Policy`, `Cross-Origin-Resource-Policy`/`-Opener-Policy`,
  `X-Frame-Options: DENY`, `nosniff`. The H2 console is off; actuator exposes `/health` only.
- Uploads are validated by **magic number** (the client `Content-Type` is not trusted); vehicle `imageUrl` accepts only `/uploads/…` and `/img/…`;
  uploaded photos are deleted from disk when an account or customer is deleted.
- No production secret in code: `JWT_SECRET` shorter than 32 characters stops the application from starting; the MySQL profile has no default
  credentials; the first admin comes from environment variables.
- Error responses never leak internals; passwords are never echoed back in validation errors.

### Added
- **Customer portal:** home, "my appointments" (progress bar, mechanic, service note, edit while pending, cancel), "my vehicles" with photo upload and
  service history, profile and password change, **privacy / KVKK page and self-service account deletion** (password re-check; blocked while an
  appointment is active).
- **Booking wizard** (vehicle → service → date/time → confirm) with slot availability computed **by the server**.
- **Admin panel:** dashboard with server-side statistics (today, pending, next 7 days, monthly completed total, status distribution,
  **mechanic workload**), today's schedule, **appointment management table** (filters, search, inline approve → start → complete → cancel,
  approve with mechanic + price + customer note in one step), appointments on behalf of a customer, customers / vehicles / mechanics with
  server-side search, and user management (enable / disable).
- **Booking policy** (configurable): opening hours, slot length, lunch break, closed days, maximum advance days; capacity = number of available
  mechanics; one mechanic cannot hold two jobs at the same time; a job cannot start without a mechanic.
- Timestamps and an admin note on appointments; plate normalisation (`34mb200` ≡ `34 MB 200`).
- Demo data generated **relative to today** (no stale fixed dates) with demo accounts, dev profile only.
- Postman collection with login scripts, Swagger bearer authorisation, favicon and logo.
- 139 automated tests (~94 % line coverage, JaCoCo): unit, full-stack integration with real JWT flow, attacker-style security tests,
  concurrency tests. GitHub Actions CI, Dockerfile, Docker Compose, Dependabot, issue / PR templates, English and Turkish documentation.

### Changed
- Appointment `PUT` is allowed only while *Beklemede*; deleting an appointment is admin-only and limited to *Beklemede* / *İptal*.
- Deleting a customer or vehicle with an active appointment is refused (it used to cascade silently).
- `DELETE` of a mechanic with a job in progress is refused; otherwise assignments are cleared and the history is kept.
- Pagination is capped at 100 per page; list screens use server-side search instead of loading everything.
- The front end was rewritten as ES modules with accessible modals (focus trap, Esc), keyboard-reachable controls and ≥ 44 px touch targets.
- Tests use an in-memory database and never touch the development database.

### Fixed
- **Calendar picked the wrong day** in UTC+3 (`toISOString()` shifted the date); dates are now formatted locally.
- A cancelled appointment kept blocking its time slot (the Javadoc said otherwise).
- The mobile layout overflowed horizontally on the profile page (475 px), the customer home (392 px) and the booking date step (1,222 px) at
  a 375 px viewport.
- N+1 queries on customer / vehicle / appointment lists.
- Seed appointments carried fixed 2026 dates, so editing them failed once they were in the past.
- README described a different data set and database URL than the code.
