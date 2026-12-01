# Secret providers (Spring Boot MVC + Spring Security), port 8082
# Build:  docker build -t secret-provider secret-provider/
# Usually started via docker compose from the repository root.

# ---- build stage: compile and package the jar (same Maven version as the wrapper) ----
FROM maven:3.9.9-eclipse-temurin-11 AS build
WORKDIR /workspace

# Resolve dependencies first so they are cached until pom.xml changes
COPY pom.xml ./
RUN mvn -q -B dependency:go-offline

COPY src src
# Tests need Docker (Testcontainers) and run on the host with ./mvnw test
RUN mvn -q -B package -DskipTests && cp target/*.jar app.jar

# ---- runtime stage: JRE only, non-root user ----
FROM eclipse-temurin:11-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar
USER app
EXPOSE 8082
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
