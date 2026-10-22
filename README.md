<div align="center">

<img src="docs/img/logo.svg" alt="AutoServis logo" width="88">

# AutoServis

**A role-based car-service booking system.** Customers book and track service appointments online;
the shop's admin approves requests, assigns mechanics and runs the day from a management panel.

[![CI](https://github.com/manisaedi999-blip/arac-bakim-randevu/actions/workflows/ci.yml/badge.svg)](https://github.com/manisaedi999-blip/arac-bakim-randevu/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6db33f)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6db33f)
![Tests](https://img.shields.io/badge/tests-225%20passing-brightgreen)
![Coverage](https://img.shields.io/badge/coverage-94%25-brightgreen)
![License MIT](https://img.shields.io/badge/license-MIT-blue)

🇹🇷 [Türkçe README](README.tr.md)

### 🚗 [**Live demo → autoservis-randevu.onrender.com**](https://autoservis-randevu.onrender.com)

Press **‘Misafir olarak dene’** (*try as guest*) — no sign-up, no password; you get your own temporary customer account.
<sub>Free hosting: after a quiet period the first load can take about a minute while the server wakes up.</sub>

<img src="docs/screenshots/02-yonetici-panel.png" alt="Admin dashboard" width="860">

</div>

---

## The problem

Car-service shops often keep customers, vehicles and appointments in a notebook or a spreadsheet. The result: double bookings, no idea who is
working on what, and no service history. **AutoServis** digitises this and gives the two kinds of users two different experiences:

| | **Customer** | **Admin (the shop)** |
|---|---|---|
| Goal | Plan their car's maintenance without calling | Run the workshop in an orderly way |
| Sees | **Only their own** vehicles and appointments | All customers, vehicles, mechanics and appointments |
| Does | Register, add vehicles, book **while seeing which slots are free**, edit, cancel, follow status and service notes, delete their own account | **Approve / start / complete** jobs, **assign mechanics**, set price and a customer-visible note, follow the daily schedule and mechanic workload, manage users |

## Live demo

The project ships a **public demo mode** so a visitor can try it without registering:

1. Open the site and press **“Misafir olarak dene”** (*Try as guest*).
2. You get **your own temporary account** with two sample vehicles and some service history — nobody else can see your data.
3. Book, edit and cancel appointments like a real customer. In the demo the server plays the workshop: a new request is **approved
   automatically within about a minute** (mechanic, estimated price and a note marked as a demo approval).
4. Open **Servis Paneli** to see the admin dashboard computed from your own appointments (read-only). The account is deleted
   automatically after a few hours.

Visitors who are not signed in first see a landing page with the services, durations, estimated prices and opening hours.

Guests are **customers only — there is no admin access** (every admin endpoint answers `403`). File upload, password change and account
deletion are closed for guests, and per-guest quotas (vehicles, active appointments) plus per-IP limits keep the demo usable for everyone.

Run it yourself or deploy your own copy (Render blueprint included): [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Screenshots

| Landing page (signed out) | Sign in (with guest button) |
|---|---|
| ![Landing page](docs/screenshots/17-tanitim.png) | ![Sign in](docs/screenshots/01-giris.png) |

| Admin appointment table | Weekly mechanic calendar (Takvim) |
|---|---|
| ![Appointment management](docs/screenshots/03-yonetici-randevu-yonetimi.png) | ![Weekly calendar](docs/screenshots/19-takvim.png) |

| Customer home with maintenance reminders | My appointments |
|---|---|
| ![Customer home](docs/screenshots/05-musteri-ana-sayfa.png) | ![My appointments](docs/screenshots/06-musteri-randevularim.png) |

| Price breakdown and extra-work approval | Booking wizard — slots sized to the service |
|---|---|
| ![Price breakdown](docs/screenshots/20-ucret-dokumu.png) | ![Booking](docs/screenshots/07-musteri-randevu-al.png) |

| My vehicles | Guest — Servis Paneli (read-only admin view) |
|---|---|
| ![My vehicles](docs/screenshots/08-musteri-araclarim.png) | ![Service panel](docs/screenshots/18-servis-paneli.png) |

| Guest account — customer home | Guest account — vehicles |
|---|---|
| ![Guest home](docs/screenshots/15-misafir-ana-sayfa.png) | ![Guest vehicles](docs/screenshots/16-misafir-araclarim.png) |

<details><summary>Phone layout (375 px), reminders, users, privacy / account deletion, Swagger</summary>

| Sign in | Customer home | Admin table → cards |
|---|---|---|
| <img src="docs/screenshots/14-mobil-giris.jpg" width="240"> | <img src="docs/screenshots/12-mobil-musteri-panel.jpg" width="240"> | <img src="docs/screenshots/13-mobil-randevu-yonetimi.jpg" width="240"> |

| Maintenance & inspection reminders | Users (enable / temporary password) |
|---|---|
| ![Reminders](docs/screenshots/21-hatirlatma.png) | ![Users](docs/screenshots/04-yonetici-kullanicilar.png) |

| Profile & delete account | Privacy / KVKK page | Swagger UI |
|---|---|---|
| ![Profile](docs/screenshots/10-profil-hesap-sil.png) | ![Privacy](docs/screenshots/11-gizlilik-kvkk.png) | ![Swagger](docs/screenshots/09-swagger.png) |

</details>

## Features

**Customer portal**
- Register / sign in, profile, password change, **privacy (KVKK) page and self-service account deletion** (photos included)
- Manage their own vehicles (photo upload) and see each vehicle's service history
- **Step-by-step booking wizard** — vehicle → service → date & time → confirm. Slot availability comes **from the server** for the chosen
  service's full duration (with the estimated end time); full / past slots can't be picked
- **Transparent price:** the shop's parts and labour lines with the **final price** (sum of approved lines) next to the estimate; extra work the
  shop proposes waits for the customer's **approve / reject** — nothing unapproved is done or charged
- Edit an appointment while it is *pending*, cancel it, and follow a progress bar, the assigned mechanic and the shop's service note
- **Inspection / service reminders:** optional next-inspection date, next-service date and km per vehicle; "due in 12 days" / "overdue"
  badges on the vehicle card and a home-page card with a one-tap booking shortcut (30 days or 1,000 km ahead)
- **Add to calendar (`.ics`)** for pending and approved bookings — local time in `Europe/Istanbul`, a 2-hour alarm on the phone
- **E-mail notifications:** booking approved, reminder 24 hours before, "your car is ready". Without SMTP (`MAIL_HOST` empty) nothing is
  sent, the message is only logged; demo guests are never mailed
- **Forgot password:** single-use, 30-minute link by e-mail (same answer whether the account exists or not, rate-limited)

**Admin panel**
- Dashboard: today / pending / next 7 days / completed total this month, status distribution, **mechanic workload** (all computed on the server),
  and **jobs awaiting an outcome** — approved bookings from earlier days to start or close as a no-show
- **Management table:** filter by status / period / mechanic, search by plate, customer or phone; inline *Approve → Start → Complete → Cancel*;
  approve with mechanic + price + customer note in one step
- **Weekly calendar:** mechanics × days for any week, job cards (time range, plate, service, status), closed days and lunch break marked,
  multi-day jobs on every day they cover; a click opens the booking. Scrolls horizontally on phones
- **Line items:** add parts / labour to a booking, optionally as *extra work* that needs the customer's approval; final price = approved lines
- **Mechanic suggestion:** mechanics whose specialization fits the service are listed first; a mismatch shows a warning (not a hard rule)
- Book on behalf of a customer (phone calls), manage customers, vehicles and mechanics (server-side search, pagination), enable / disable accounts
- **Temporary password** for a customer who forgot theirs: shown once, stored hashed, the user must change it at first sign-in
- Dashboard list of vehicles whose **inspection or service is due** within 30 days or overdue, with phone numbers to call

**Public demo mode** (off by default, on in the `demo` profile)
- One-click **guest login**: a fresh, isolated, *customer-only* account with sample data per visitor — never admin
- Hardened for the open internet: per-IP and global caps, per-guest quotas, uploads / password / account deletion closed, random unguessable
  password, automatic clean-up of expired guests, no known credentials anywhere in the profile

**Booking rules** (enforced on the server, configurable)
- Opening hours 09:00–18:00, hourly slots, 12:00–13:00 lunch break, **Sundays closed**, at most 60 days ahead
- **Each service has a duration:** maintenance 2 h, diagnosis / tyres / inspection 1 h, bodywork **2 working days**. A job takes consecutive
  working slots, skipping the lunch break and closed days and continuing at the next opening (a 17:00 maintenance also holds 09:00 next day)
- Capacity, vehicle and mechanic checks cover **every slot of the job**: jobs per slot ≤ **available mechanics**; a vehicle or a mechanic can't
  be in two overlapping jobs; **a cancelled booking frees all its slots**; **no mechanic, no start**
- Line items of a finished booking never change; a booking can't be completed while extra work awaits the customer's answer
- State machine `BEKLEMEDE → ONAYLANDI → DEVAM_EDIYOR → TAMAMLANDI` (cancel from any active state); final states never change
- **Nothing stays "active" forever:** a request nobody approved is cancelled automatically once its day is over, a past day can't be
  approved, and an approved booking the customer missed is closed as **`GELMEDI` (no-show)**
- A customer can't cancel an **approved** booking less than **2 hours** before it (`app.booking.cancel-cutoff-hours`); a pending one any time
- A customer or vehicle with an active appointment can't be deleted; **concurrent requests can't over-book** (database lock)

## Architecture

```mermaid
flowchart LR
    B["Browser<br/>ES-module SPA"] -- "Bearer JWT" --> F["Filter chain<br/>CSP · size limit · JWT"]
    F --> C["Controller<br/>DTO + @Valid"]
    C --> S["Service<br/>rules + ownership"]
    S --> R["Repository<br/>Spring Data JPA"]
    R --> DB[("H2 / MySQL")]
    S -.-> L["booking_lock<br/>SELECT … FOR UPDATE"]
```

Authorisation has **two layers**: URL/role rules in the filter chain, and **per-record ownership in the service layer** (a customer asking for
someone else's record gets `404`, so its existence isn't leaked). Roles and account status are re-read from the database on **every** request —
the role claim inside a token is never trusted. More: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

```mermaid
stateDiagram-v2
    [*] --> BEKLEMEDE
    BEKLEMEDE --> ONAYLANDI : admin approves (+mechanic, +price)
    ONAYLANDI --> DEVAM_EDIYOR : starts (mechanic required)
    DEVAM_EDIYOR --> TAMAMLANDI
    BEKLEMEDE --> IPTAL : customer / admin · automatically once the day is over
    ONAYLANDI --> IPTAL : customer (≥ 2 h before) / admin
    ONAYLANDI --> GELMEDI : admin, after the slot (no-show)
    DEVAM_EDIYOR --> IPTAL : admin only
    TAMAMLANDI --> [*]
    IPTAL --> [*]
    GELMEDI --> [*]
```

## Tech stack

Java 17 · Spring Boot 3.5 (Web, Data JPA, Validation, Actuator) · **Spring Security + OAuth2 Resource Server (Nimbus JWT, HS256)** · Hibernate ·
H2 (development) / MySQL 8 (production) · springdoc-openapi · Lombok · JUnit 5, Mockito, MockMvc · JaCoCo · Maven Wrapper · Docker · GitHub Actions.
**Front end:** plain JavaScript (ES modules) and CSS — no build step, no CDN.

## Quick start

**Requirement:** JDK 17.

```bash
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
# -> http://localhost:8080
```

On Windows you can also build once (`mvnw.cmd clean package`) and double-click **`baslat.bat`**; on Linux/macOS use `./baslat.sh`.

### Demo accounts *(development `h2` profile only)*

| Role | E-mail | Password |
|---|---|---|
| Admin | `admin@autoservis.com` | `Admin123!` |
| Customer | `ahmet.yilmaz@example.com` | `Musteri123!` |
| Customer | `ayse.kaya@example.com`, `mehmet.demir@example.com` | `Musteri123!` |

> ⚠️ These are **well-known demo values**, for local development only — the app logs a warning when started with this profile. Never expose
> the `h2` profile to the internet. Demo data (8 customers, 20 vehicles, 19 appointments) is generated **relative to today**.

### Public demo profile (what Render runs)

```bash
# Windows PowerShell:  $env:JWT_SECRET = "any-random-string-of-32-or-more-characters"
JWT_SECRET=... SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

In-memory database, guest login on, **no admin and no known passwords** (set `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` if you want an admin).

### Docker (MySQL)

```bash
cp .env.example .env              # fill in JWT_SECRET, DB_*, APP_ADMIN_*
docker compose up --build
```

See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for configuration, reverse-proxy settings (`TRUSTED_PROXIES`), backups, upgrades and a hardening checklist.

## Roles and permissions

| Action | Customer | Guest *(demo)* | Admin |
|---|:---:|:---:|:---:|
| See their own vehicles and appointments | ✅ | ✅ *(own temporary data)* | — |
| See all customers / vehicles / appointments | ❌ | ❌ | ✅ |
| Create an appointment | ✅ *(own vehicle)* | ✅ *(max 4 active)* | ✅ *(on behalf of anyone)* |
| Edit an appointment (*pending*) | ✅ *(own)* | ✅ | ✅ |
| Cancel an appointment | ✅ *(pending; approved ≥ 2 h before)* | ✅ | ✅ |
| Approve · start · complete · no-show | ❌ | ❌ | ✅ |
| Assign mechanic · price · customer note | ❌ | ❌ | ✅ |
| Add / delete line items | ❌ `403` | ❌ `403` | ✅ *(not on finished bookings)* |
| Approve / reject extra work | ✅ *(own, once)* | ✅ | ❌ `403` |
| Delete an appointment | ❌ | ❌ | ✅ *(pending / cancelled)* |
| Vehicles: add / edit / delete | ✅ *(own; can't delete if it has history)* | ✅ *(max 4; preset pictures)* | ✅ *(can't delete with active appointments)* |
| Upload photos · change password · delete account | ✅ | ❌ `403` | — |
| Download an appointment as `.ics` | ✅ *(own; pending / approved)* | ✅ | ✅ |
| Forgot-password e-mail link | ✅ | ❌ *(no link is created)* | ✅ |
| Issue a temporary password | ❌ `403` | ❌ `403` | ✅ *(not for guests or themselves)* |
| Customers, mechanics, users, statistics | ❌ `403` | ❌ `403` | ✅ |

## API

Interactive docs at **`/swagger-ui.html`** (first `POST /api/v1/auth/login`, then *Authorize*). Postman collection:
[`postman_collection.json`](postman_collection.json) (the login requests store the token automatically).

| Area | Endpoints | Access |
|---|---|---|
| Auth | `POST /auth/register` · `POST /auth/login` · `POST /auth/guest` *(demo only, else `404`)* · `POST /auth/password/forgot` *(always `202`)* · `POST /auth/password/reset` | public |
| Me | `GET·PUT·DELETE /auth/me` · `POST /auth/password` | signed in |
| Appointments | `GET·POST /appointments` · `GET·PUT /appointments/{id}` · `PATCH /{id}/status` · `GET /slots?date=&vehicleId=&serviceType=&appointmentId=` · `GET /{id}/calendar.ics` · `GET /{id}/items` · `PATCH /{id}/items/{itemId}/decision` *(customer)* | customer (own) / admin |
| Appointments (admin) | `PATCH /appointments/{id}/manage` · `DELETE /appointments/{id}` · `POST /{id}/items` · `DELETE /{id}/items/{itemId}` | admin |
| Vehicles | `GET·POST /vehicles?q=` · `GET·PUT·DELETE /vehicles/{id}` · `GET /vehicles/{id}/appointments` | customer (own) / admin |
| Upload | `POST /uploads` | signed in |
| Customers · Mechanics | `/customers/**` · `/mechanics/**` (`?q=`, pagination) | admin |
| Admin | `GET /admin/stats` · `GET /admin/users` · `PATCH /admin/users/{id}/enabled` · `POST /admin/users/{id}/temporary-password` | admin |
| Public | `GET /public/site` · `GET /actuator/health` | everyone |

Errors share one shape: `{ timestamp, status, error, message, path, validationErrors? }` — `400` validation · `401` not signed in · `403` forbidden ·
`404` not found · `409` business rule / conflict · `413` body too large · `415` wrong content type · `429` too many attempts · `503` the server is still starting (`Retry-After`).

## Security

Self-audited with attacker-style tests written first (9 of 23 failed against the original code — those are the findings):
[**docs/SECURITY_AUDIT.md**](docs/SECURITY_AUDIT.md). Highlights:

- **Fixed a booking race condition** — 8 concurrent requests for the last slot used to *all* succeed; now exactly one does (database lock)
- **Fixed a login-lockout bypass** — rotating the client IP defeated the limit; added a per-account ceiling and safe client-IP resolution
- Stateless JWT; role **and** account status read from the database each request (disabling an account kills its tokens at once; forged role claims are ignored)
- BCrypt, password policy, two-tier lockout, per-IP sign-up and per-user upload limits, 64 KB JSON cap
- **Dependencies:** Spring Boot 3.2.5 (end of support) → 3.5.16 and patched Tomcat / Jackson / Log4j / commons-lang3; a scan of all 96 runtime packages
  against OSV reports no known advisory
- Strict CSP, `X-Frame-Options`, `nosniff`, `Permissions-Policy`, CORP/COOP; no inline scripts; every dynamic string escaped
  (verified in a real browser with attack strings in every free-text field)
- Uploads validated by magic number; `imageUrl` restricted to the app's own paths; photos deleted with the account
- No secrets in code: a `JWT_SECRET` under 32 characters stops the app from starting; no default database credentials
- **Second round — preparing for the open internet** (details in the audit): a dedicated `demo` profile with **no known credentials and no admin**;
  a per-IP login ceiling so scanning with random e-mails can't burn the CPU on BCrypt; `Strict-Transport-Security` even behind a TLS-terminating
  proxy; no `Server` banner; guest accounts that are customer-only, quota-limited, unguessable and auto-deleted; all photos replaced by original
  SVG art so the repository carries no third-party images

Residual risks (no e-mail verification, in-memory rate limits for a single node, token in `localStorage`, …) are listed honestly in the audit.

## Tests

```bash
./mvnw verify        # 225 tests + coverage report (target/site/jacoco/index.html)
```

**~94 % line coverage.** Unit tests (booking rules with a fixed `Clock`, state machine, policy, plate normalisation, login/rate limits, upload signatures);
full-stack integration tests through MockMvc with the **real JWT flow** (roles, **customer-to-customer isolation**, lifecycle, capacity and mechanic
conflicts, delete guards, search scope, statistics, KVKK deletion); **attacker-style security tests** (forged tokens, IDOR sweep, mass assignment,
lockout bypass, oversized bodies, path traversal); **demo-mode tests** (guest is never admin, guests can't see each other, quotas, closed actions,
expiry clean-up, IP / global caps, the `demo` profile has no known accounts); and **concurrency tests** (parallel bookings, including multi-slot jobs). Tests use an
in-memory database and never touch your data.

## Documentation

[Architecture](docs/ARCHITECTURE.md) · [Deployment](docs/DEPLOYMENT.md) · [Security audit](docs/SECURITY_AUDIT.md) · [Roadmap](docs/ROADMAP.md) ·
[Baseline analysis & fixes](docs/ANALIZ_VE_YOL_HARITASI.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Security policy](SECURITY.md) ·
[Third-party notices](THIRD_PARTY_NOTICES.md)

## License

[MIT](LICENSE) © 2026 Mani Mohammadpour Saedi, Efe Ali Ocaklı
