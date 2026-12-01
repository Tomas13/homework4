# homework4
homework for module4

## Tasks
Each task is implemented in its own branch (`task1` … `task14`) and pull request.
Branches are stacked: every task branch builds on the previous one.

| #  | Task | Pull request | What was done |
|----|------|--------------|---------------|
| 1  | Create Spring Boot MVC project | [#1](https://github.com/Tomas13/homework4/pull/1) | Spring Boot 2.7 MVC project with Thymeleaf home page (`GET /`), Maven Wrapper, `.gitignore` |
| 2  | REST endpoint `GET /info` with random stats | [#2](https://github.com/Tomas13/homework4/pull/2) | JSON with app name ("MVC application"), Java version, CPUs, free memory, timestamp and a random number; MockMvc tests |
| 3  | Add Spring Security, authenticated access to all resources (email/password) | [#3](https://github.com/Tomas13/homework4/pull/3) | `SecurityFilterChain`: everything requires login; form login with an `email` field + HTTP Basic; custom login page; BCrypt password encoder |
| 4  | Use a non-embedded DB to store users | [#4](https://github.com/Tomas13/homework4/pull/4) | PostgreSQL in Docker (`docker-compose.yml`), JPA `UserAccount` + `UserDetailsService`, demo users seeded on startup; tests with Testcontainers |
| 5  | Use salt and hashing to store passwords | [#5](https://github.com/Tomas13/homework4/pull/5) | BCrypt (cost 10) with a random per-password salt embedded in the hash; test proving equal passwords get different hashes |
| 6  | `GET /about` with non-authenticated access | [#6](https://github.com/Tomas13/homework4/pull/6) | Public JSON endpoint (`permitAll` for GET only); all other endpoints still secured |
| 7  | One more endpoint `GET /admin` | [#7](https://github.com/Tomas13/homework4/pull/7) | Admin-only JSON list of users from the DB (no password hashes) |
| 8  | `VIEW_INFO` / `VIEW_ADMIN` permissions, 3 users | [#8](https://github.com/Tomas13/homework4/pull/8) | `/info` needs `VIEW_INFO`, `/admin` needs `VIEW_ADMIN`; `user@` (VIEW_INFO), `admin@` (VIEW_ADMIN), `superadmin@` (both); access-matrix tests |
| 9  | New Login/Logout pages | [#9](https://github.com/Tomas13/homework4/pull/9) | Styled login page with error/logout messages, logout confirmation page, CSRF-protected `POST /logout` that invalidates the session |
| 10 | Brute-force protection: block email for 5 min after 3 failed logins | [#10](https://github.com/Tomas13/homework4/pull/10) | `LoginAttemptService` counts failures (form + Basic), locks the email, `/login?locked` message; configurable; clock-based tests |
| 11 | Endpoint showing blocked users | [#11](https://github.com/Tomas13/homework4/pull/11) | `GET /admin/blocked` (`VIEW_ADMIN`): blocked emails with attempts, block end and remaining seconds |
| 12 | New app "Secret providers" (one-time secret links) | [#12](https://github.com/Tomas13/homework4/pull/12) | Separate app in `secret-provider/`: form → unique unguessable link → secret revealed once and deleted |
| 13 | Sender and recipient must be authorized with `STANDARD` permission | [#13](https://github.com/Tomas13/homework4/pull/13) | Spring Security for Secret providers: users in PostgreSQL (`secret_provider` DB), `STANDARD` required for everything, login/logout pages, 403 page |
| 14 | Use Docker containers to implement the solution | [#14](https://github.com/Tomas13/homework4/pull/14) | Dockerfiles for both apps; `docker compose up` runs PostgreSQL + homework4 (8080) + Secret providers (8082) |
