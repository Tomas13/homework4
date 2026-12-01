# Secret providers

Spring Boot MVC application for sharing a secret (password, key, message) through a
**one-time link**. Once the secret is revealed it is deleted from the application.

## Tech stack
- Java 11+
- Spring Boot 2.7 (Spring MVC) + Thymeleaf
- Maven Wrapper included

## Run
```sh
cd secret-provider
./mvnw spring-boot:run
```
Then open http://localhost:8082/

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
```sh
./mvnw test
```
