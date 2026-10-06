# Security Policy / Güvenlik Politikası

## Supported versions

Only the latest release on the `main` branch receives security fixes.

## Reporting a vulnerability

Please **do not open a public issue** for security problems.

Use GitHub's private reporting: **Security → Report a vulnerability** on this repository.
Include what you found, how to reproduce it, and the impact you expect. You will get an acknowledgement, and we will keep you informed
until it is fixed and released. Please allow a reasonable time to fix the issue before disclosing it publicly.

*(Güvenlik açıklarını herkese açık issue olarak bildirmeyin; GitHub'daki **Security → Report a vulnerability** özelliğini kullanın.)*

## What is in scope

- Access across customers (ownership bypass / IDOR) or roles (privilege escalation)
- Authentication and session weaknesses, JWT handling, lockout / rate-limit bypass
- XSS, injection, unsafe file upload or file access
- Race conditions that break booking rules (over-booking)
- Information disclosure (e-mail addresses, phone numbers, internal errors)
- Guest (demo) login abuse: any way to reach admin data or actions, to see another guest's data, or to bypass the guest quotas / rate limits

## Built-in protections (summary)

Stateless JWT with role and account status re-read from the database on every request · per-record ownership in the service layer
(foreign records are `404`) · BCrypt · two-tier login lockout (per e-mail+IP and per account) and per-IP sign-up / per-user upload limits ·
client IP read from the right of `X-Forwarded-For` only behind declared proxies · JSON body cap · strict CSP and security headers ·
magic-number upload validation · database-level booking lock · fail-closed production configuration (`JWT_SECRET` ≥ 32 characters or the
application does not start) · dependency scan clean (OSV). Details, evidence and residual risks:
[docs/SECURITY_AUDIT.md](docs/SECURITY_AUDIT.md).

## Deployment hygiene

The public demo uses the dedicated `demo` profile (guest login = customer-only, quota-limited, auto-deleted; no known credentials, no admin by default) - see the audit's second round. Keep `JWT_SECRET` secret, run behind HTTPS, set `TRUSTED_PROXIES` correctly, never expose the `h2` development profile (it ships known demo
credentials), set `SWAGGER_ENABLED=false` in production, keep dependencies updated (Dependabot is enabled), and back up the database and `uploads/`.
Checklist: [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).
