# Security policy

## Reporting a vulnerability
Please do not open a public issue. Use GitHub's "Report a vulnerability" (Security tab) or email the maintainer.
Include steps to reproduce. You will get a reply within a few days.

## Secrets
Never commit `.env`, API keys or `JWT_SECRET`. `.env` is git-ignored; copy `.env.example` instead.
If a key is ever pushed by mistake, revoke it at once and create a new one; deleting the commit is not enough.

## Known trade-offs (deliberate, and how to change them)
| Topic | Current behaviour | Why | If you need stricter |
|---|---|---|---|
| Account lockout | 5 wrong passwords lock that account for 15 minutes | Stops password guessing | Someone who knows an email can lock it out. Add CAPTCHA or lock per (account + IP) instead |
| Sign-up message | "An account with this email already exists" | Without email verification there is no other way to tell the user | Add email verification and answer sign-up with the same message either way |
| Rate limiting | In memory, per server, keyed by client IP | Simple, no extra service | Use Redis so limits are shared across servers |
| Background jobs | In memory | Simple | Use a queue (Redis, RabbitMQ) so jobs survive restarts |
| Database schema | Created by Hibernate (`ddl-auto=update`) | Zero setup | Use Flyway migrations and `ddl-auto=validate` |
