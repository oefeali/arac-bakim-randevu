# Contributing / Katkıda bulunma

Thanks for helping! Contributions of all sizes are welcome — bug reports, tests, docs and features. *(Türkçe notlar parantez içindedir.)*

## Getting set up

Requirements: **JDK 17**. No other tool is needed (Maven Wrapper is included).

```bash
git clone <your-fork-url> && cd arac_bakim_randevu
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run   → http://localhost:8080
```

Demo accounts (dev profile only): `admin@autoservis.com` / `Admin123!` and `ahmet.yilmaz@example.com` / `Musteri123!`.

Run what CI runs:

```bash
./mvnw verify                     # all tests + coverage report (target/site/jacoco/index.html)
```

## Ground rules

1. **Authorize on the server, in two layers.** URL/role rules in `SecurityConfig`, **record ownership in the service layer**. Hiding a menu
   item or button is not access control. A foreign record must be a `404`, not a `403`.
   *(Yeni bir `id` alan uç nokta eklerseniz `RoleAccessIntegrationTest` / `SecurityAuditIntegrationTest#idorSweep` listesine ekleyin.)*
2. **Never trust the client:** do not read the role from the token (it comes from the database), do not read `X-Forwarded-For` directly
   (use `ClientIpResolver`), validate uploads by content, not by `Content-Type`.
3. **Escape every dynamic string in the UI** with `esc()`. No inline scripts or event attributes (the CSP forbids them).
4. **Scheduling changes take the booking lock first** (`lockBookings()`), then any appointment row lock — keep this order to avoid deadlocks
   (see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)).
5. **Test what you change.** New behaviour needs tests; a bug fix needs a regression test that fails without the fix. Time-dependent rules use the
   injected `Clock`, never `LocalDateTime.now()`.
6. **No secrets in the repository.** Configuration comes from environment variables; see `.env.example`.
7. **Accessibility and mobile:** keyboard reachable, visible focus, labelled controls, no horizontal overflow at 375 px, tap targets ≥ 44 px.

## Conventions

- Layers: `controller` (HTTP only) → `service` (rules + ownership) → `repository`. Constructor injection only; entities never leave the service layer.
- Code comments follow the existing style (Turkish, ASCII); user-visible messages are Turkish **with** diacritics.
- Commit messages: imperative, present tense, one logical change per commit (`Add rehearsal conflict warning`).

## Pull requests

1. Fork and branch from `main` (`feature/short-name` or `fix/short-name`).
2. Make sure the checklist in the PR template is satisfied and CI is green.
3. Describe the *why*; screenshots help for UI changes.

## Reporting security issues

Please **do not** open a public issue — follow [SECURITY.md](SECURITY.md).

## Code of Conduct

Be kind and constructive. See [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
