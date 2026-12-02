# ═══════════════════════════════════════════════════════════════
# Stage 1 — BUILD
# ═══════════════════════════════════════════════════════════════
FROM --platform=linux/amd64 maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ═══════════════════════════════════════════════════════════════
# Stage 2 — RUNTIME (Debian Jammy — more compatible on Windows)
# ═══════════════════════════════════════════════════════════════
FROM --platform=linux/amd64 eclipse-temurin:17-jre-jammy

# Install curl for health check + create non-root user
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && groupadd -r spring && useradd -r -g spring spring \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
RUN mkdir -p /app/uploads && chown -R spring:spring /app
USER spring:spring

COPY --from=build --chown=spring:spring /app/target/*.jar app.jar

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:${PORT:-8080}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]