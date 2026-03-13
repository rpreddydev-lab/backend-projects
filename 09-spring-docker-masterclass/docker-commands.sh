#!/usr/bin/env bash
# =============================================================
#  docker-commands.sh  –  Cheat sheet / runbook for the project
#
#  Run specific sections:  bash docker-commands.sh <section>
#  Example:                bash docker-commands.sh build
# =============================================================
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IMAGE_NAME="docker-masterclass"
IMAGE_TAG="1.0.0"

print_banner() {
    echo "======================================================"
    echo "  $1"
    echo "======================================================"
}

# ─── SECTION: build ────────────────────────────────────────
section_build() {
    print_banner "1. BUILD DOCKER IMAGES"

    echo ""
    echo "── Multi-stage build (production-ready, small image) ──"
    docker build -t ${IMAGE_NAME}:${IMAGE_TAG} .

    echo ""
    echo "── Single-stage build (larger, for comparison) ──"
    docker build -f Dockerfile.simple -t ${IMAGE_NAME}:single .

    echo ""
    echo "── Compare image sizes ──"
    docker images ${IMAGE_NAME}

    echo ""
    echo "── Inspect image layers (understand caching) ──"
    docker history ${IMAGE_NAME}:${IMAGE_TAG}
}

# ─── SECTION: run ──────────────────────────────────────────
section_run() {
    print_banner "2. RUN CONTAINERS (various patterns)"

    echo ""
    echo "── Basic run (local profile, H2 DB) ──"
    docker run --rm -p 8080:8080 \
        -e SPRING_PROFILES_ACTIVE=local \
        --name demo-app \
        ${IMAGE_NAME}:${IMAGE_TAG}

    echo ""
    echo "── Run with env file ──"
    # docker run --rm -p 8080:8080 --env-file .env ${IMAGE_NAME}:${IMAGE_TAG}

    echo ""
    echo "── Run with bind mount (for config override) ──"
    # docker run --rm -p 8080:8080 \
    #     -v ./config:/app/config:ro \
    #     ${IMAGE_NAME}:${IMAGE_TAG}
}

# ─── SECTION: compose ──────────────────────────────────────
section_compose() {
    print_banner "3. DOCKER COMPOSE OPERATIONS"

    echo ""
    echo "── Start core stack (app + postgres + redis + nginx) ──"
    docker compose up -d

    echo ""
    echo "── Start with monitoring stack ──"
    # docker compose --profile monitoring up -d

    echo ""
    echo "── View running containers ──"
    docker compose ps

    echo ""
    echo "── Stream logs from app ──"
    # docker compose logs -f app

    echo ""
    echo "── Execute a shell in the app container ──"
    # docker compose exec app sh

    echo ""
    echo "── Execute psql in the postgres container ──"
    # docker compose exec postgres psql -U appuser -d productsdb

    echo ""
    echo "── Execute redis-cli in the redis container ──"
    # docker compose exec redis redis-cli

    echo ""
    echo "── Stop all and remove containers (keep volumes) ──"
    # docker compose down

    echo ""
    echo "── Stop all and remove containers AND volumes ──"
    # docker compose down -v
}

# ─── SECTION: network ──────────────────────────────────────
section_network() {
    print_banner "4. DOCKER NETWORKING"

    echo ""
    echo "── List networks ──"
    docker network ls

    echo ""
    echo "── Inspect the app network (see connected containers + IPs) ──"
    docker network inspect masterclass-network 2>/dev/null || \
        echo "Network not found. Run 'docker compose up' first."

    echo ""
    echo "── DNS resolution test: resolve 'postgres' from app container ──"
    # docker compose exec app sh -c "nslookup postgres"
    # docker compose exec app sh -c "ping -c 2 redis"

    echo ""
    echo "── Create an isolated network manually ──"
    # docker network create --driver bridge my-test-network
    # docker run --network my-test-network ...
}

# ─── SECTION: volumes ──────────────────────────────────────
section_volumes() {
    print_banner "5. DOCKER VOLUMES"

    echo ""
    echo "── List all named volumes ──"
    docker volume ls

    echo ""
    echo "── Inspect a volume (find mount point on host) ──"
    docker volume inspect masterclass_postgres_data 2>/dev/null || \
        echo "Volume not found. Run 'docker compose up' first."

    echo ""
    echo "── Backup a volume to a tar file ──"
    # docker run --rm \
    #     -v masterclass_postgres_data:/source:ro \
    #     -v $(pwd):/backup \
    #     alpine tar czf /backup/postgres-backup.tar.gz -C /source .

    echo ""
    echo "── Remove unused volumes ──"
    # docker volume prune
}

# ─── SECTION: jib ──────────────────────────────────────────
section_jib() {
    print_banner "6. JIB BUILD (no Docker daemon)"

    echo ""
    echo "── Build to local Docker daemon ──"
    (cd "${PROJECT_DIR}" && mvn jib:dockerBuild -DskipTests)

    echo ""
    echo "── Build and push to registry (no Docker daemon needed) ──"
    # mvn jib:build -Ddocker.image.name=myregistry/docker-masterclass -DskipTests
}

# ─── SECTION: buildpacks ───────────────────────────────────
section_buildpacks() {
    print_banner "7. BUILDPACKS (spring-boot:build-image)"

    echo ""
    echo "── Build image using Cloud Native Buildpacks ──"
    (cd "${PROJECT_DIR}" && mvn spring-boot:build-image -DskipTests)

    echo ""
    echo "── List the image ──"
    docker images docker-masterclass
}

# ─── SECTION: inspect ──────────────────────────────────────
section_inspect() {
    print_banner "8. INSPECT & DEBUG"

    echo ""
    echo "── View running containers ──"
    docker ps

    echo ""
    echo "── Container resource usage (live) ──"
    # docker stats

    echo ""
    echo "── Inspect a container (full JSON metadata) ──"
    # docker inspect masterclass-app

    echo ""
    echo "── View environment variables inside container ──"
    # docker compose exec app env | sort

    echo ""
    echo "── Tail container logs ──"
    # docker logs -f masterclass-app

    echo ""
    echo "── Container filesystem ──"
    # docker compose exec app sh -c "ls -la /app"

    echo ""
    echo "── Docker system disk usage ──"
    docker system df
}

# ─── SECTION: cleanup ──────────────────────────────────────
section_cleanup() {
    print_banner "9. CLEANUP"

    echo ""
    echo "── Stop and remove the project stack ──"
    docker compose down --remove-orphans

    echo ""
    echo "── Remove project images ──"
    docker rmi ${IMAGE_NAME}:${IMAGE_TAG} 2>/dev/null || true
    docker rmi ${IMAGE_NAME}:single 2>/dev/null || true

    echo ""
    echo "── Full Docker system prune (removes ALL unused resources) ──"
    # docker system prune -af --volumes
    echo "⚠  'docker system prune -af --volumes' commented out for safety."
}

# ─── DISPATCHER ────────────────────────────────────────────
SECTION="${1:-help}"
case "${SECTION}" in
    build)     section_build ;;
    run)       section_run ;;
    compose)   section_compose ;;
    network)   section_network ;;
    volumes)   section_volumes ;;
    jib)       section_jib ;;
    buildpacks) section_buildpacks ;;
    inspect)   section_inspect ;;
    cleanup)   section_cleanup ;;
    *)
        echo "Usage: $0 <section>"
        echo ""
        echo "Available sections:"
        echo "  build       – Build Docker images (multi-stage vs single-stage)"
        echo "  run         – Run containers with different options"
        echo "  compose     – Docker Compose operations"
        echo "  network     – Networking concepts"
        echo "  volumes     – Volume management"
        echo "  jib         – Build images with Jib (no Docker daemon)"
        echo "  buildpacks  – Build images with Cloud Native Buildpacks"
        echo "  inspect     – Inspect and debug running containers"
        echo "  cleanup     – Clean up containers, images, volumes"
        ;;
esac
