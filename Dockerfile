# ---------------------------------------------------------------------
# Stage 1: build the application with Maven and JDK 17
# ---------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Resolve dependencies first so this layer is cached between source changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Tests run in CI (GitHub Actions); the image build only packages the jar.
RUN mvn -B -q -DskipTests package

# ---------------------------------------------------------------------
# Stage 2: minimal runtime image (JRE only, Alpine based)
# ---------------------------------------------------------------------
FROM eclipse-temurin:17-jre-alpine AS runtime

LABEL org.opencontainers.image.title="store-management-api" \
      org.opencontainers.image.description="Store Management REST API (Spring Boot)"

# Dedicated unprivileged user
RUN addgroup -S spring && adduser -S -G spring -H -s /sbin/nologin spring

WORKDIR /app
COPY --from=build --chown=spring:spring /workspace/target/store-management-api.jar app.jar

USER spring:spring

# Container-aware JVM settings; override with -e JAVA_TOOL_OPTIONS=... if needed
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom" \
    SERVER_PORT=8080

EXPOSE 8080

# Healthy only when the app is up AND the database is reachable
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
