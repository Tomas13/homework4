# Secret providers

Spring Boot MVC application for sharing a secret (password, key, message) through a
**one-time link**. Once the secret is revealed it is deleted from the application.

## Tech stack
- Java 11+
- Spring Boot 2.7 (Spring MVC) + Thymeleaf
- Spring Security, users in PostgreSQL (Spring Data JPA)
- Maven Wrapper included

## Run in Docker
The app runs as the `secret-provider` container (image built from `Dockerfile` in this folder),
together with PostgreSQL, from the repository root:
```sh
docker compose up -d --build                  # all containers
docker compose up -d --build secret-provider  # just this app (+ postgres)
```
Then open http://localhost:8082/ and sign in. The database `secret_provider` is created by
`docker/initdb/01-create-secret-provider-db.sql` on a fresh Postgres volume.

## Run locally (without the app container)
```sh
docker compose stop secret-provider   # frees port 8082
docker compose up -d postgres         # from the repository root
cd secret-provider
./mvnw spring-boot:run
```

If your Postgres volume already existed before this app was added, create the database once:
```sh
docker compose exec postgres createdb -U homework4 secret_provider
```
Connection settings can be overridden with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.

## Users and permissions
**Both the sender and the recipient must be signed in and have the `STANDARD` permission.**

| Email               | Password | Permissions | Can send / receive secrets |
|---------------------|----------|-------------|----------------------------|
| `alice@example.com` | `alice`  | STANDARD    | yes                        |
| `bob@example.com`   | `bob`    | STANDARD    | yes                        |
| `guest@example.com` | `guest`  | —           | no (403 "Access denied")   |

- Not signed in → redirected to the login page (`/login`); a recipient who opens a link is sent
  back to that link after signing in
- Signed in without `STANDARD` → 403 page; such users can still log out
- Passwords are BCrypt-hashed (salted); users live in the `users` and `user_permissions` tables
- Logout: "Log out" link → confirmation page (`GET /logout`) → `POST /logout` (CSRF-protected)

Grant `STANDARD` to a user:
```sql
INSERT INTO user_permissions (user_id, permission)
SELECT id, 'STANDARD' FROM users WHERE email = 'guest@example.com';
```

## How it works
1. `GET /` shows a form. Enter the secret and submit.
2. `POST /secrets` stores it under a random id and shows a unique link like
   `http://localhost:8082/s/Xk3...` (43 URL-safe characters = 256 random bits, impossible to guess).
3. The recipient opens the link: `GET /s/{id}` shows a **"Reveal secret"** button but not the secret.
   This way, link previews in chat apps (Slack, Telegram, ...) can't use up the one-time link.
4. Clicking the button (`POST /s/{id}`) shows the secret **and deletes it in the same atomic step**.
   Opening the link again shows "This secret has already been viewed, has expired, or never existed."

## Safety
- One-time: the secret is removed atomically on read, so even simultaneous requests can't both see it
- Unread secrets expire after 7 days (`secret.ttl`) and are purged every minute
- Maximum length 10,000 characters (`secret.max-length`)
- Secrets are only kept **in memory**: nothing is written to disk, and a restart deletes all secrets
- Responses have `Cache-Control: no-store`, `Referrer-Policy: no-referrer` and `X-Robots-Tag: noindex`
- The secret is HTML-escaped when displayed

Use HTTPS in production, otherwise the secret and the link travel in plain text.

## Test
Docker must be running: database tests start a throwaway PostgreSQL container (Testcontainers).
```sh
./mvnw test
```
