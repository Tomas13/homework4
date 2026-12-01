# homework4
homework for module4

Spring Boot MVC project.

## Tech stack
- Java 11+
- Maven 3.6+ (Maven Wrapper included, uses Maven 3.9.9)
- Spring 5 / Spring Boot 2.7
- Thymeleaf

## Database
Users are stored in **PostgreSQL** (tables `users` and `user_permissions`, created by `schema.sql`).
Start it locally with Docker:
```sh
docker compose up -d
```
Connection settings default to `jdbc:postgresql://localhost:5432/homework4` with user/password `homework4`
and can be overridden with the `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` environment variables.
The demo users below are inserted on startup if missing (and their permissions reset to the table values).

## Run
```sh
docker compose up -d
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
