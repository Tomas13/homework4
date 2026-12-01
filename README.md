# homework4
homework for module4

Spring Boot MVC project.

## Tech stack
- Java 11+
- Maven 3.6+ (Maven Wrapper included, uses Maven 3.9.9)
- Spring 5 / Spring Boot 2.7
- Thymeleaf

## Run
```sh
./mvnw spring-boot:run
```
Then open http://localhost:8080/

## Endpoints
- `GET /` — HTML home page (Thymeleaf view)
- `GET /info` — JSON with application stats (name, Java version, CPUs, free memory, timestamp, random number)

## Test
```sh
./mvnw test
```
