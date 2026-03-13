# =============================================================
# Multi-stage Dockerfile — Production-grade Spring Boot
# Stage 1: Extract layered JAR
# Stage 2: Minimal runtime image
# =============================================================

# ---------------------------------------------------------------
# Stage 1: Builder — extract layered JAR for optimal Docker caching
# ---------------------------------------------------------------
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /workspace/app

# Copy the fat JAR built by Maven
COPY target/*.jar app.jar

# Extract layered JAR into separate directories.
# Layers (least to most frequently changing):
#   dependencies/         — 3rd party JARs (changes rarely)
#   spring-boot-loader/   — Spring Boot launcher (changes rarely)
#   snapshot-dependencies/ — snapshot JARs (changes occasionally)
#   application/          — your code (changes on every build)
RUN java -Djarmode=layertools -jar app.jar extract

# ---------------------------------------------------------------
# Stage 2: Runtime — minimal image with only what's needed to run
# ---------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine AS runtime

LABEL maintainer="cloud-masterclass"
LABEL org.opencontainers.image.title="Spring Cloud Masterclass"
LABEL org.opencontainers.image.description="Production Spring Boot with AWS, K8s, GitOps"

# Security: run as non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

# Copy layers in order of change frequency (least-changed first).
# Docker caches each COPY as a separate layer — if only your code changes,
# only the last COPY layer is invalidated.
COPY --from=builder /workspace/app/dependencies/ ./
COPY --from=builder /workspace/app/spring-boot-loader/ ./
COPY --from=builder /workspace/app/snapshot-dependencies/ ./
COPY --from=builder /workspace/app/application/ ./

# Switch to non-root user
USER appuser

# Expose the Spring Boot port
EXPOSE 8080

# Health check — Kubernetes liveness probe can use this
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

# JVM tuning for containers:
# -XX:+UseContainerSupport   — respect cgroup CPU/memory limits
# -XX:MaxRAMPercentage=75.0  — use 75% of container memory for heap
# -XX:+ExitOnOutOfMemoryError — crash fast, let Kubernetes restart
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
