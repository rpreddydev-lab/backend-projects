# 09 — Spring Boot Docker Masterclass

## What Is This Project?

A Spring Boot application that serves as a **complete Docker learning reference**. Rather than just containerising a simple app, this project demonstrates the full spectrum of Docker concepts side by side: from a naive single-stage `Dockerfile` all the way through multi-stage builds, layered JAR optimisation, Docker Compose multi-environment stacking, Jib/Buildpacks for daemon-free builds, and Kubernetes manifests with health probes. Every file has detailed comments explaining the exact Docker concept it illustrates.

The application itself is a standard REST API backed by PostgreSQL and Redis — it is intentionally simple so the focus stays on the Docker/container infrastructure.

---

## Why Does It Exist?

Most tutorials only show `docker build` and `docker run`. Real production containers require much more:

| Common Problem | Solution Shown Here |
|---|---|
| Final image includes the JDK and Maven (600 MB+) | Multi-stage build: build in JDK, copy output to JRE-only runtime image (~200 MB) |
| Every build re-downloads all Maven dependencies | Layer caching: `COPY pom.xml` → `mvn dependency:go-offline` as a separate layer |
| Container runs as root — security risk | `RUN adduser appuser` + `USER appuser` in Dockerfile |
| Can't tell if the container is really ready | `HEALTHCHECK` in Dockerfile; `depends_on: condition: service_healthy` in Compose |
| Dev machine exposes debug port; production must not | `docker-compose.override.yml` for dev extras; `docker-compose.prod.yml` hardens prod |
| Each env (dev/test/prod) needs different config | Compose file stacking: base + override + prod files merged with `-f` |
| Building Docker images in CI requires Docker daemon | Jib Maven plugin builds OCI images without any Docker daemon |
| No idea how Docker maps to Kubernetes | `k8s/deployment.yml` comments map every Docker concept to a K8s equivalent |
| Secrets hardcoded in `docker-compose.yml` | `.env` file + `env_file:` — committed `.env.example`, real `.env` in `.gitignore` |

---

## How Is It Implemented?

```
 Dockerfile.simple   ← Concept 1: single-stage (large image)
 Dockerfile          ← Concept 2: multi-stage + layered JAR (lean image)
 Dockerfile.dev      ← Concept 3: dev image with bind-mount + debug port

 docker-compose.yml         ← base stack: app, postgres, redis, nginx
 docker-compose.override.yml ← auto-merged: dev debug port, verbose DB logging
 docker-compose.test.yml    ← test profile: H2, no external services
 docker-compose.prod.yml    ← prod hardening: no exposed ports, 2 replicas, TLS

 pom.xml             ← Jib plugin + Spring Boot Buildpacks plugin

 k8s/
   namespace.yml     ← Kubernetes Namespace
   configmap.yml     ← ConfigMap → env vars
   secret.yml        ← Secret → DB credentials
   deployment.yml    ← Deployment with liveness/readiness probes, resource limits
   service.yml       ← Service (ClusterIP + NodePort)

 docker/
   nginx/            ← Reverse proxy config (HTTP + HTTPS)
   postgres/init.sql ← DB init script (bind-mounted into postgres container)
   prometheus/       ← Prometheus config (scrapes /actuator/prometheus)
   grafana/          ← Grafana provisioning (datasource + dashboards)
   redis/            ← Redis config
```

---

## Table of Contents

- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Docker Concepts Covered](#docker-concepts-covered)
  - [1. Single-Stage Build](#1-single-stage-build)
  - [2. Multi-Stage Build](#2-multi-stage-build)
  - [3. Layered JAR — Optimal Caching](#3-layered-jar--optimal-caching)
  - [4. Non-Root User](#4-non-root-user)
  - [5. HEALTHCHECK Instruction](#5-healthcheck-instruction)
  - [6. ARG vs ENV](#6-arg-vs-env)
  - [7. .dockerignore](#7-dockerignore)
  - [8. Development Image with Bind-Mounts](#8-development-image-with-bind-mounts)
  - [9. Docker Compose — Full Stack](#9-docker-compose--full-stack)
  - [10. Named Volumes vs Bind-Mounts](#10-named-volumes-vs-bind-mounts)
  - [11. Custom Bridge Network](#11-custom-bridge-network)
  - [12. depends_on with Health Checks](#12-depends_on-with-health-checks)
  - [13. Compose File Stacking](#13-compose-file-stacking)
  - [14. Resource Limits](#14-resource-limits)
  - [15. Compose Profiles](#15-compose-profiles)
  - [16. Environment Variables and .env Files](#16-environment-variables-and-env-files)
  - [17. Jib — Build Without Docker Daemon](#17-jib---build-without-docker-daemon)
  - [18. Spring Boot Buildpacks](#18-spring-boot-buildpacks)
  - [19. Kubernetes Manifests](#19-kubernetes-manifests)
  - [20. Docker Swarm Stack File](#20-docker-swarm-stack-file)
- [Running the Application](#running-the-application)
- [Running Tests](#running-tests)
- [Docker Commands Cheat Sheet](#docker-commands-cheat-sheet)
- [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Tool | Purpose |
|---|---|
| Spring Boot 3.2.3 | Application framework |
| Docker Engine | Container runtime |
| Docker Compose v2 | Multi-container orchestration |
| eclipse-temurin:21-jdk-alpine | Build stage base image |
| eclipse-temurin:21-jre-alpine | Runtime base image |
| PostgreSQL 16-alpine | Relational database |
| Redis 7-alpine | Cache / session store |
| NGINX | Reverse proxy |
| Prometheus | Metrics scraping |
| Grafana | Metrics dashboards |
| Google Jib Maven Plugin | Daemon-free OCI image builds |
| Spring Boot Maven Plugin | Buildpacks support |
| GitHub Actions | CI/CD pipeline |

---

## Project Structure

```
09-spring-docker-masterclass/
├── Dockerfile                          # ★ Multi-stage production build (main reference)
├── Dockerfile.dev                      # Development image with hot-reload bind-mount + debugger
├── Dockerfile.simple                   # Single-stage build — compare size with Dockerfile
├── .dockerignore                       # Exclude target/, .git, .env from build context
├── .env                                # Local env var overrides (gitignored)
├── docker-compose.yml                  # Base stack (all environments)
├── docker-compose.override.yml         # Dev extras (auto-applied by docker compose up)
├── docker-compose.prod.yml             # Production hardening
├── docker-compose.test.yml             # Test profile (embedded H2, no external services)
├── docker-stack.yml                    # Docker Swarm mode stack file
├── pom.xml                             # Jib + Buildpacks plugins configured
├── docker-commands.sh                  # Reference cheat-sheet of Docker CLI commands
├── docker/
│   ├── nginx/
│   │   ├── nginx.conf                  # Dev nginx config (HTTP)
│   │   └── nginx.prod.conf             # Prod nginx config (HTTPS + TLS)
│   ├── postgres/
│   │   └── init.sql                    # DB init script bind-mounted into container
│   ├── prometheus/
│   │   └── prometheus.yml              # Scrape config for /actuator/prometheus
│   ├── redis/
│   │   └── redis.conf                  # Redis config (bind-mounted)
│   └── grafana/
│       ├── provisioning/datasources/   # Auto-provision Prometheus datasource
│       └── provisioning/dashboards/    # Auto-provision JVM dashboard
├── k8s/
│   ├── namespace.yml                   # docker-masterclass Namespace
│   ├── configmap.yml                   # Non-sensitive config as env vars
│   ├── secret.yml                      # Sensitive config (base64 encoded)
│   ├── deployment.yml                  # Deployment: probes, limits, rolling update
│   └── service.yml                     # ClusterIP + NodePort Service
└── .github/workflows/
    └── docker-build.yml                # CI: build + push on every push to main
```

---

## Docker Concepts Covered

### 1. Single-Stage Build

`Dockerfile.simple` shows the naive approach — everything in one stage:

```dockerfile
FROM eclipse-temurin:21-jdk-alpine

RUN apk add --no-cache maven

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src/ src/
RUN mvn package -DskipTests -q

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "target/masterclass-1.0.0.jar"]
```

**Problem:** The final image includes Maven, the JDK (not just JRE), and all compilation artefacts. Result: ~600 MB image.

---

### 2. Multi-Stage Build

`Dockerfile` uses two stages — only the compiled output moves to the runtime image:

```dockerfile
# ─── STAGE 1: Build ───────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /build

COPY pom.xml .
RUN apk add --no-cache maven && mvn dependency:go-offline -q   # cached layer

COPY src/ src/
RUN mvn package -DskipTests -q && \
    java -Djarmode=layertools -jar target/masterclass-1.0.0.jar extract \
         --destination /build/extracted

# ─── STAGE 2: Runtime ─────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime
# Only JRE — no Maven, no JDK compiler, no source code
COPY --from=builder /build/extracted/dependencies/ ./
COPY --from=builder /build/extracted/spring-boot-loader/ ./
COPY --from=builder /build/extracted/snapshot-dependencies/ ./
COPY --from=builder /build/extracted/application/ ./
```

**Result:** Runtime image is ~200 MB — 67% smaller than single-stage. The `COPY --from=builder` instruction cross-copies from the builder stage which is then discarded.

---

### 3. Layered JAR — Optimal Caching

Spring Boot's `layertools` extracts the JAR into layers ordered by change frequency:

```
/build/extracted/
├── dependencies/          ← third-party JARs (rarely change → cached aggressively)
├── spring-boot-loader/    ← Spring Boot loader (never changes)
├── snapshot-dependencies/ ← SNAPSHOT JARs (change occasionally)
└── application/           ← your classes + resources (change most often)
```

Each layer becomes a separate Docker layer (`COPY`). When only your application code changes:
- Docker reuses the `dependencies` layer from cache ✅
- Docker reuses the `spring-boot-loader` layer from cache ✅
- Docker only rebuilds the `application` layer ✅

Without layered JAR, a single `COPY app.jar .` busts the entire JAR layer on every code change, forcing Docker to re-upload ~50 MB even if you changed one class.

---

### 4. Non-Root User

Running containers as root means a container escape gives an attacker root on the host:

```dockerfile
# Create a dedicated non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app
# Copy files with correct ownership
COPY --from=builder --chown=appuser:appgroup /build/extracted/dependencies/ ./
# ...

# Switch to non-root user before starting the app
USER appuser

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

The K8s `deployment.yml` enforces the same via security context:
```yaml
securityContext:
  runAsNonRoot: true
  runAsUser: 1000
```

---

### 5. HEALTHCHECK Instruction

Docker uses the `HEALTHCHECK` to report container health to orchestrators:

```dockerfile
HEALTHCHECK --interval=30s --timeout=5s --retries=3 --start-period=40s \
    CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1
```

- `--start-period=40s` — grace period; health check failures during startup don't count as failures
- `--retries=3` — after 3 consecutive failures the container is marked `unhealthy`
- Docker Compose `depends_on: condition: service_healthy` waits for this

Spring Boot Actuator provides the `/actuator/health` endpoint used here.

---

### 6. ARG vs ENV

```dockerfile
# ARG: build-time only — NOT available in the running container
ARG APP_VERSION=1.0.0
RUN echo "Building version $APP_VERSION"

# ENV: runtime — available inside the container AND as a build-time variable
ENV SPRING_PROFILES_ACTIVE=docker \
    SERVER_PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
```

| | ARG | ENV |
|---|---|---|
| Available during build | ✅ | ✅ |
| Available in running container | ❌ | ✅ |
| Visible in `docker inspect` | ❌ | ✅ |
| Override at runtime | ❌ | `docker run -e KEY=VAL` |

To transfer an `ARG` into the runtime environment: `ENV APP_VERSION=${APP_VERSION}`.

---

### 7. .dockerignore

The `.dockerignore` file prevents unnecessary files from being sent to the build context (speeds up build + reduces attack surface):

```dockerignore
# Build output — JAR already built in stage 1
target/
!target/masterclass-1.0.0.jar

# IDE and OS files
.idea/
*.iml
.DS_Store

# Git history
.git/
.github/

# Secrets — NEVER include in build context
.env
*.pem
*.key
```

Without `.dockerignore`, the entire `target/` directory (including all compiled classes) is sent to the Docker daemon even though the builder stage compiles from source.

---

### 8. Development Image with Bind-Mounts

`Dockerfile.dev` is designed for hot-reload development. Source code lives on the host and is bind-mounted in:

```bash
docker run --rm -p 8080:8080 -p 5005:5005 \
  -v $(pwd)/src:/workspace/src \           # host source → container
  -v $(pwd)/pom.xml:/workspace/pom.xml \
  -v $HOME/.m2:/root/.m2 \                 # reuse host Maven cache
  -e SPRING_PROFILES_ACTIVE=local \
  docker-masterclass:dev
```

The debug agent is embedded in `JAVA_OPTS`:
```dockerfile
ENV JAVA_OPTS="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005"
```
Connect your IDE to `localhost:5005` for live debugging inside the container.

`docker-compose.override.yml` provides a simpler way to add these dev settings:
```yaml
services:
  app:
    environment:
      JAVA_OPTS: >-
        -XX:+UseContainerSupport
        -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005
    ports:
      - "5005:5005"
```

---

### 9. Docker Compose — Full Stack

`docker-compose.yml` defines a 6-service stack:

```yaml
services:
  postgres:    # image: postgres:16-alpine
  redis:       # image: redis:7-alpine
  app:         # built from Dockerfile
  nginx:       # reverse proxy
  prometheus:  # profile: monitoring
  grafana:     # profile: monitoring

networks:
  app-network:
    driver: bridge  # services communicate by container name

volumes:
  postgres_data:    # persistent DB storage
  redis_data:       # persistent Redis RDB snapshots
  grafana_data:     # persistent dashboards
```

---

### 10. Named Volumes vs Bind-Mounts

| | Named Volume | Bind-Mount |
|---|---|---|
| Definition | `postgres_data:/var/lib/postgresql/data` | `./docker/postgres/init.sql:/docker-entrypoint-initdb.d/init.sql:ro` |
| Managed by | Docker daemon | Host OS |
| Good for | Persistent data (DB files) | Config files, source code in dev |
| Survives `docker compose down` | ✅ | ✅ (host file unaffected) |
| Survives `docker compose down -v` | ❌ deleted | ✅ host file unchanged |

```yaml
volumes:
  - postgres_data:/var/lib/postgresql/data        # named volume — Docker manages location
  - ./docker/postgres/init.sql:/docker-entrypoint-initdb.d/init.sql:ro  # bind-mount (read-only)
```

---

### 11. Custom Bridge Network

All services share a custom bridge network. Docker provides automatic DNS — containers reach each other by **service name**:

```yaml
networks:
  app-network:
    driver: bridge
    ipam:
      config:
        - subnet: 172.28.0.0/16  # optional fixed subnet
```

The Spring Boot app connects to Postgres and Redis using service names, not IP addresses:
```yaml
# application-docker.yml
spring:
  datasource:
    url: jdbc:postgresql://postgres:5432/productsdb   # "postgres" = service name
  redis:
    host: redis                                         # "redis" = service name
```

Without a custom network, containers would be on the default bridge and would need `--link` (deprecated).

---

### 12. depends_on with Health Checks

Ensures the app doesn't start before its dependencies are truly ready (not just started):

```yaml
app:
  depends_on:
    postgres:
      condition: service_healthy    # wait for postgres HEALTHCHECK to pass
    redis:
      condition: service_healthy

postgres:
  healthcheck:
    test: ["CMD-SHELL", "pg_isready -U appuser -d productsdb"]
    interval: 10s
    timeout: 5s
    retries: 5
    start_period: 30s
```

Without `condition: service_healthy`, `depends_on` only waits for the container to *start* — not for PostgreSQL to finish initialising. Without this, the Spring Boot app might fail with `Connection refused` on first connect.

---

### 13. Compose File Stacking

Three compose files serve different environments without duplication:

```bash
# Development (auto-merges override.yml)
docker compose up -d

# Test
docker compose -f docker-compose.yml -f docker-compose.test.yml up -d

# Production
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d
```

`docker-compose.prod.yml` overrides key settings:
```yaml
services:
  app:
    image: docker-masterclass:1.0.0  # use pre-built image; do NOT build in prod
    build: !reset null                # remove the build key entirely
    restart: always
    ports: !reset []                  # do NOT expose app port — only via nginx
  postgres:
    ports: !reset []                  # NEVER expose DB directly in production
```

---

### 14. Resource Limits

Prevents a runaway container from consuming all host resources:

```yaml
app:
  deploy:
    resources:
      limits:
        memory: 512m
        cpus: "1.0"
      reservations:
        memory: 256m    # guaranteed minimum
```

The JVM must know it's inside a container:
```
JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
```

Without `UseContainerSupport`, the JVM reads the host machine's total RAM (e.g. 16 GB) and sets its heap to 4 GB — ignoring the 512m container limit and getting OOM-killed immediately.

---

### 15. Compose Profiles

Optional services (Prometheus + Grafana) use profiles to avoid starting them unless needed:

```yaml
prometheus:
  profiles: ["monitoring"]   # only started with --profile monitoring

grafana:
  profiles: ["monitoring"]
```

```bash
# Start core stack only
docker compose up -d

# Start core + monitoring
docker compose --profile monitoring up -d
```

---

### 16. Environment Variables and .env Files

```yaml
# docker-compose.yml
postgres:
  environment:
    POSTGRES_DB: ${POSTGRES_DB:-productsdb}       # with default fallback
    POSTGRES_USER: ${POSTGRES_USER:-appuser}
    POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:-apppassword}
```

`.env` file (gitignored for real credentials):
```bash
POSTGRES_DB=myproductiondb
POSTGRES_USER=produser
POSTGRES_PASSWORD=s3cr3t!
APP_VERSION=1.2.0
```

`.env.example` (committed to git — shows required vars):
```bash
POSTGRES_DB=productsdb
POSTGRES_USER=appuser
POSTGRES_PASSWORD=changeme
APP_VERSION=1.0.0
```

---

### 17. Jib — Build Without Docker Daemon

Jib builds OCI-compliant images directly from Maven without requiring Docker:

```xml
<!-- pom.xml -->
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.4.0</version>
    <configuration>
        <from>
            <image>eclipse-temurin:21-jre-alpine</image>
        </from>
        <to>
            <image>docker-masterclass:${project.version}</image>
        </to>
        <container>
            <mainClass>com.docker.masterclass.DockerMasterclassApplication</mainClass>
            <jvmFlags>
                <jvmFlag>-XX:+UseContainerSupport</jvmFlag>
                <jvmFlag>-XX:MaxRAMPercentage=75.0</jvmFlag>
            </jvmFlags>
            <ports><port>8080</port></ports>
        </container>
    </configuration>
</plugin>
```

```bash
# Build to local Docker daemon
mvn jib:dockerBuild

# Build and push to registry (no local Docker needed)
mvn jib:build -Djib.to.auth.username=$DOCKER_USER -Djib.to.auth.password=$DOCKER_PASS
```

**Advantages over `docker build`:** No Docker daemon required (works in rootless CI), automatically separates dependencies into layers, reproducible builds.

---

### 18. Spring Boot Buildpacks

Cloud Native Buildpacks (CNB) create OCI images without writing a Dockerfile:

```bash
# Build using Spring Boot Maven plugin (uses Paketo Buildpacks)
mvn spring-boot:build-image -Dspring-boot.build-image.imageName=docker-masterclass:buildpacks
```

```xml
<!-- pom.xml -->
<plugin>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-maven-plugin</artifactId>
    <configuration>
        <image>
            <name>docker-masterclass:${project.version}</name>
            <env>
                <BP_JVM_VERSION>21</BP_JVM_VERSION>
            </env>
        </image>
    </configuration>
</plugin>
```

| Approach | Dockerfile needed | Docker daemon needed | Control |
|---|---|---|---|
| `docker build` | ✅ | ✅ | Full control |
| Jib | ❌ | ❌ | Maven config only |
| Buildpacks | ❌ | ✅ (or Podman) | Convention-based |

---

### 19. Kubernetes Manifests

`k8s/deployment.yml` maps every Docker concept to its K8s equivalent:

```yaml
apiVersion: apps/v1
kind: Deployment
spec:
  replicas: 2
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0       # zero-downtime rolling update

  template:
    spec:
      securityContext:
        runAsNonRoot: true
        runAsUser: 1000        # same as Dockerfile USER appuser

      containers:
        - name: spring-app
          image: docker-masterclass:1.0.0
          envFrom:
            - configMapRef:
                name: app-config    # non-sensitive config
            - secretRef:
                name: app-secrets   # sensitive credentials

          resources:
            requests:
              memory: "256Mi"
              cpu: "250m"
            limits:
              memory: "512Mi"       # same as docker --memory 512m
              cpu: "1000m"

          # K8s equivalent of Docker HEALTHCHECK
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 60
            periodSeconds: 30

          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 10
```

---

### 20. Docker Swarm Stack File

`docker-stack.yml` shows the Swarm equivalent of Compose:

```yaml
# docker stack deploy -c docker-stack.yml masterclass
version: "3.9"
services:
  app:
    image: docker-masterclass:1.0.0
    deploy:
      replicas: 3
      update_config:
        parallelism: 1         # rolling update one at a time
        delay: 10s
      restart_policy:
        condition: on-failure
    networks:
      - overlay-net

networks:
  overlay-net:
    driver: overlay            # spans multiple Swarm nodes
```

---

## Running the Application

### Prerequisites

- Docker 24+
- Docker Compose v2
- Java 21 + Maven 3.9 (for local build)

### Development (full stack with auto-override)

```bash
cd 09-spring-docker-masterclass
docker compose up -d
```

This auto-merges `docker-compose.override.yml` — enables debug port 5005.

### With Monitoring Stack

```bash
docker compose --profile monitoring up -d
# Prometheus: http://localhost:9090
# Grafana:    http://localhost:3000 (admin/admin)
```

### Production

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d
```

### Build Images Only

```bash
# Standard Dockerfile
docker build -t docker-masterclass:1.0.0 .

# Compare sizes
docker build -f Dockerfile        -t app:multi  . && \
docker build -f Dockerfile.simple -t app:single . && \
docker images app

# Jib (no Docker daemon required)
mvn jib:dockerBuild

# Buildpacks
mvn spring-boot:build-image
```

### Endpoints

| URL | Description |
|---|---|
| `http://localhost:8080/actuator/health` | Health check |
| `http://localhost:8080/actuator/prometheus` | Prometheus metrics |
| `http://localhost:8080/api/products` | Sample REST API |
| `http://localhost:9090` | Prometheus UI |
| `http://localhost:3000` | Grafana (admin/admin) |

---

## Running Tests

```bash
# Tests use docker-compose.test.yml (H2, no external services)
docker compose -f docker-compose.test.yml run --rm app mvn test

# Or run locally
mvn test
```

---

## Docker Commands Cheat Sheet

```bash
# ─── Images ──────────────────────────────────────────────────
docker images                                 # list images
docker build -t app:1.0 .                     # build from Dockerfile
docker history app:1.0                        # inspect layers
docker image prune -f                         # remove dangling images

# ─── Containers ──────────────────────────────────────────────
docker run -d -p 8080:8080 --name app app:1.0
docker ps                                     # running containers
docker ps -a                                  # all containers
docker logs -f app                            # stream logs
docker exec -it app sh                        # shell into running container
docker stats                                  # live resource usage
docker inspect app                            # full container metadata
docker stop app && docker rm app

# ─── Compose ─────────────────────────────────────────────────
docker compose up -d                          # start detached
docker compose up -d --build                  # rebuild images first
docker compose logs -f app                    # stream service logs
docker compose exec app sh                    # shell into service
docker compose down                           # stop + remove containers
docker compose down -v                        # also remove volumes
docker compose ps                             # status of all services

# ─── Volumes ─────────────────────────────────────────────────
docker volume ls
docker volume inspect postgres_data
docker volume rm postgres_data

# ─── Network ─────────────────────────────────────────────────
docker network ls
docker network inspect spring-docker-masterclass_app-network

# ─── Registry ────────────────────────────────────────────────
docker tag app:1.0 myregistry.io/app:1.0
docker push myregistry.io/app:1.0
docker pull myregistry.io/app:1.0
```

---

## Key Learning Points

| Concept | Where to look | The insight |
|---|---|---|
| Multi-stage build | `Dockerfile` | Build stage uses JDK; runtime stage uses JRE only — 67% smaller image |
| Layered JAR | `Dockerfile` lines 40–50 | `jarmode=layertools` → 4 Docker layers by change frequency → only `application` layer rebuilt on code change |
| Non-root user | `Dockerfile` line 55 | `adduser appuser` + `USER appuser` — mandatory security practice |
| Container RAM awareness | All compose files | `-XX:+UseContainerSupport` — without this, JVM ignores cgroup memory limit |
| `depends_on` health check | `docker-compose.yml` | `condition: service_healthy` waits for Postgres healthcheck to pass, not just container start |
| Compose file stacking | `docker-compose.prod.yml` | `-f base.yml -f override.yml` — last file wins on conflicting keys |
| `!reset null` | `docker-compose.prod.yml` | Completely removes a key from a merged file |
| Named volume persistence | `docker-compose.yml` | `docker compose down` keeps named volumes; `-v` flag removes them |
| Service name DNS | `docker-compose.yml` | App connects to `postgres:5432`, not `localhost:5432` — Docker DNS resolves service names |
| Jib vs Dockerfile | `pom.xml` | Jib: no Docker daemon, reproducible, automatic layers. Dockerfile: full control. |
| K8s ↔ Docker mapping | `k8s/deployment.yml` | `HEALTHCHECK` → `livenessProbe/readinessProbe`; `--memory` → `resources.limits` |
| `.dockerignore` | `.dockerignore` | Exclude `target/` and `.git/` — reduces build context from ~200 MB to ~5 MB |
