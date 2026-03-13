# =============================================================
#  Dockerfile  –  Multi-stage build (production-ready)
#
#  Docker concepts covered:
#    1. Multi-stage builds      → keep final image lean
#    2. Layer caching           → dependencies cached separately from code
#    3. Non-root user           → security best practice
#    4. HEALTHCHECK instruction → used by Docker and orchestrators
#    5. ARG / ENV               → build-time vs runtime variables
#    6. LABEL (OCI annotations) → image metadata
#    7. Layered JAR extraction  → optimal Docker layer caching
# =============================================================

# ─────────────────────────────────────────────
# STAGE 1: Build (Maven + JDK)
#   Only this stage needs Maven and the JDK.
#   The final image gets only the JRE output.
# ─────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

# Build-time argument – override with: docker build --build-arg APP_VERSION=2.0.0
ARG APP_VERSION=1.0.0

WORKDIR /build

# Copy pom.xml first – Docker caches this layer independently.
# If pom.xml hasn't changed, the dependency download layer below is NOT re-run.
# Note: this project uses system Maven (installed via apk), not the Maven wrapper,
# so no .mvn/ directory is needed here.
COPY pom.xml .

# Download dependencies (cached layer – only re-runs when pom.xml changes)
RUN apk add --no-cache maven && \
    mvn dependency:go-offline -q

# Copy source code (this layer busts cache only when source changes)
COPY src/ src/

# Package the application; skip tests here – run them in CI separately
RUN mvn package -DskipTests -q && \
    # Extract layered JAR for optimal Docker layer caching
    mkdir -p /build/extracted && \
    java -Djarmode=layertools -jar target/masterclass-1.0.0.jar extract \
         --destination /build/extracted

# ─────────────────────────────────────────────
# STAGE 2: Runtime (JRE only – minimal image)
#   ~200 MB vs ~600 MB with full JDK
# ─────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

# OCI image labels (docker inspect <image>)
LABEL org.opencontainers.image.title="Spring Boot Docker Masterclass"
LABEL org.opencontainers.image.description="Covers all Docker concepts with Spring Boot"
LABEL org.opencontainers.image.version="1.0.0"
LABEL org.opencontainers.image.vendor="Docker Masterclass"
LABEL maintainer="docker-masterclass@example.com"

# Runtime argument – becomes ENV var inside the container
ARG APP_VERSION=1.0.0
ENV APP_VERSION=${APP_VERSION}

# Runtime environment variable defaults (overridden in docker-compose / k8s)
ENV SPRING_PROFILES_ACTIVE=docker \
    SERVER_PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

# ─── Non-root user (security best practice) ─────────────────
# Do NOT run as root inside the container
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

# ─── Copy layered JAR layers in order of change frequency ───
# Each COPY is a separate Docker layer:
#  1. dependencies      – rarely change → cached aggressively
#  2. spring-boot-loader – rarely changes
#  3. snapshot-dependencies – change occasionally
#  4. application       – changes most often
COPY --from=builder --chown=appuser:appgroup /build/extracted/dependencies/          ./
COPY --from=builder --chown=appuser:appgroup /build/extracted/spring-boot-loader/    ./
COPY --from=builder --chown=appuser:appgroup /build/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=appuser:appgroup /build/extracted/application/           ./

# Switch to non-root user
USER appuser

# Expose the application port (documentation only – actual mapping is in docker-compose)
EXPOSE 8080

# ─── HEALTHCHECK instruction ─────────────────────────────────
# Docker will mark the container unhealthy if this fails.
# Orchestrators (Swarm, k8s) use this for traffic routing.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health/liveness || exit 1

# ─── Entrypoint ───────────────────────────────────────────────
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
