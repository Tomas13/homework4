# homework4
homework for module4

Spring Boot MVC project.

## Tech stack
- Java 11+
- Maven 3.6+ (Maven Wrapper included, uses Maven 3.9.9)
- Spring 5 / Spring Boot 2.7
- Thymeleaf

## Database
Users are stored in **PostgreSQL** (tables `users` and `user_roles`, created by `schema.sql`).
Start it locally with Docker:
```sh
docker compose up -d
```
Connection settings default to `jdbc:postgresql://localhost:5432/homework4` with user/password `homework4`
and can be overridden with the `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` environment variables.
The demo users below are inserted on startup if missing.

## Run
```sh
docker compose up -d
./mvnw spring-boot:run
```
Then open http://localhost:8080/

## Endpoints
- `GET /` — HTML home page (Thymeleaf view)
- `GET /info` — JSON with application stats (name, Java version, CPUs, free memory, timestamp, random number)
- `GET /about` — JSON with a short app description; **public, no login required**
- `GET /admin` — JSON list of users (email, roles, enabled; no password hashes); **ADMIN role required**
  (`user@example.com` gets 403 Forbidden)

## Security
All resources require authentication (Spring Security), except `GET /about` and the login page.
Users sign in with **email + password**:
- in the browser via the login form at http://localhost:8080/login
- or via HTTP Basic, e.g.
  ```sh
  curl -u user@example.com:password http://localhost:8080/info
  ```

Passwords are never stored in plain text: they are **salted and hashed with BCrypt** (cost 10).
Each password gets its own random 16-byte salt, embedded in the stored value
(`$2a$10$<22-char salt><31-char hash>`), so identical passwords produce different hashes.

Demo users (stored in PostgreSQL):

| Email               | Password   | Roles       |
|---------------------|------------|-------------|
| `user@example.com`  | `password` | USER        |
| `admin@example.com` | `admin`    | USER, ADMIN |

## Test
Docker must be running: database tests start a throwaway PostgreSQL container via Testcontainers.
```sh
./mvnw test
```
