# ============================================
# Notification service Dockerfile — Spring Boot (Multi-stage)
# ============================================

# Stage 1: Build
FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn package -DskipTests -B

# Stage 2: Runtime
# Debian-based (not -alpine): the alpine JRE has no arm64 build, so it fails on Apple Silicon
FROM eclipse-temurin:25-jre
WORKDIR /app

# wget for the healthcheck; non-root user
RUN for attempt in 1 2 3; do \
      apt-get update && break; \
      if [ "$attempt" -eq 3 ]; then exit 1; fi; \
      echo "apt-get update failed (attempt $attempt/3); retrying..." >&2; \
      sleep 2; \
    done \
 && apt-get install -y --no-install-recommends wget && rm -rf /var/lib/apt/lists/* \
 && groupadd --system appgroup && useradd --system --gid appgroup appuser

COPY --from=builder /app/target/*.jar app.jar

# Health check
HEALTHCHECK --interval=30s --timeout=10s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8081/actuator/health || exit 1

USER appuser

EXPOSE 8081

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
