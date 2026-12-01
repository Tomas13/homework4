# homework4
homework for module4

Spring Boot MVC project.

## Tech stack
- Java 11+
- Maven 3.6+ (Maven Wrapper included, uses Maven 3.9.9)
- Spring 5 / Spring Boot 2.7
- Thymeleaf

## Run everything in Docker
The whole solution runs in Docker containers, defined in `docker-compose.yml`:

| Container         | Image                                    | URL                    |
|-------------------|------------------------------------------|------------------------|
| `homework4`       | built from `Dockerfile`                  | http://localhost:8080  |
| `secret-provider` | built from `secret-provider/Dockerfile`  | http://localhost:8082  |
| `postgres`        | `postgres:16-alpine` (DBs `homework4`, `secret_provider`) | localhost:5432 |

```sh
docker compose up -d --build     # build images and start all containers
docker compose ps                # status
docker compose logs -f homework4 # logs of one app
docker compose down              # stop and remove containers (data stays in the pgdata volume)
docker compose down -v           # ... and also delete all data
```
After changing code, rebuild and restart one app with `docker compose up -d --build homework4`.

The app images are multi-stage builds: Maven 3.9.9 + JDK 11 compiles the jar, and the final image
contains only a Java 11 JRE and the jar, running as a non-root user. The apps reach the database by
its service name (`DB_URL=jdbc:postgresql://postgres:5432/...`) and start once Postgres is healthy.
Tests are not run during the image build (they need Docker via Testcontainers); run them on the host.

## Database
Users are stored in **PostgreSQL** (tables `users` and `user_permissions`, created by `schema.sql`).
Connection settings default to `jdbc:postgresql://localhost:5432/homework4` with user/password `homework4`
and can be overridden with the `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` environment variables.
The demo users below are inserted on startup if missing (and their permissions reset to the table values).

## Run locally (without the app container)
Start only the database in Docker and run the app from the IDE or Maven
(stop the `homework4` container first, it uses port 8080: `docker compose stop homework4`):
```sh
docker compose up -d postgres
./mvnw spring-boot:run
```
Then open http://localhost:8080/

## Endpoints
| Endpoint     | Returns                                                       | Access                          |
|--------------|---------------------------------------------------------------|---------------------------------|
| `GET /about` | JSON with a short app description                             | public, no login                |
| `GET /`      | HTML home page (Thymeleaf view)                               | any logged-in user              |
| `GET /info`  | JSON app stats (Java version, CPUs, memory, random number...) | `VIEW_INFO` permission          |
| `GET /admin` | JSON list of users (email, permissions, enabled; no hashes)   | `VIEW_ADMIN` permission         |
| `GET /admin/blocked` | JSON list of emails blocked by brute-force protection | `VIEW_ADMIN` permission         |

A logged-in user without the required permission gets **403 Forbidden**.

## Security
All resources require authentication (Spring Security), except `GET /about` and the login page.
Users sign in with **email + password**:
- in the browser via the custom login page at http://localhost:8080/login
  (wrong credentials → `/login?error`; after logout → `/login?logout`)
- or via HTTP Basic, e.g.
  ```sh
  curl -u user@example.com:password http://localhost:8080/info
  ```

Logging out: the **Log out** button on the home page opens the logout confirmation page
(`GET /logout`). Confirming sends `POST /logout` (CSRF-protected), which invalidates the session,
deletes the `JSESSIONID` cookie and redirects to `/login?logout`. A plain `GET /logout` never logs you out.

### Brute-force protection
After **3 failed logins** for an email (form login or HTTP Basic), that email is **blocked for 5 minutes**:
- while blocked, even the correct password is rejected (form → `/login?locked` with an explanation, HTTP Basic → 401);
  attempts during the block don't extend it
- a successful login resets the counter; failures older than 5 minutes are forgotten
- the email is matched case-insensitively, and unknown emails are blocked the same way (no account enumeration)
- configurable via `security.login.max-attempts` and `security.login.block-duration` in `application.properties`
- state is kept in memory, so it's per app instance and resets on restart

Passwords are never stored in plain text: they are **salted and hashed with BCrypt** (cost 10).
Each password gets its own random 16-byte salt, embedded in the stored value
(`$2a$10$<22-char salt><31-char hash>`), so identical passwords produce different hashes.

Demo users (stored in PostgreSQL):

| Email                    | Password     | Permissions              | `/info` | `/admin` |
|--------------------------|--------------|--------------------------|---------|----------|
| `user@example.com`       | `password`   | VIEW_INFO                | 200     | 403      |
| `admin@example.com`      | `admin`      | VIEW_ADMIN               | 403     | 200      |
| `superadmin@example.com` | `superadmin` | VIEW_INFO, VIEW_ADMIN    | 200     | 200      |

Grant a permission directly in the database, e.g.:
```sql
INSERT INTO user_permissions (user_id, permission)
SELECT id, 'VIEW_INFO' FROM users WHERE email = 'alice@example.com';
```

## Test
Docker must be running: database tests start a throwaway PostgreSQL container via Testcontainers.
```sh
./mvnw test
```
