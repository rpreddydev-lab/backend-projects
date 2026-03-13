#!/usr/bin/env bash
# =============================================================
# Spring Cloud Masterclass — Developer Runbook
# All commands needed to develop, test, and deploy this project
# =============================================================

set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
IMAGE_NAME="cloud-masterclass"
VERSION="1.0.0"

echo_header() { echo ""; echo "━━━ $1 ━━━"; }

# =============================================================
# 1. LOCAL DEVELOPMENT (no Docker needed)
# =============================================================
echo_header "1. Run locally (H2 + no external services)"
# mvn spring-boot:run

echo_header "Access H2 console"
# open http://localhost:8080/h2-console
# JDBC URL: jdbc:h2:mem:cloudmasterclass  User: sa  Password: (empty)

# =============================================================
# 2. BUILD
# =============================================================
echo_header "2. Build the application"
# mvn clean package -DskipTests          # fast build
# mvn clean verify                       # build + run tests

# =============================================================
# 3. DOCKER COMPOSE (full local stack)
# =============================================================
echo_header "3. Start full stack with Docker Compose"
# docker-compose up -d                   # all services in background
# docker-compose up -d postgres redis kafka localstack   # infra only, run app locally
# docker-compose --profile monitoring up -d              # + Prometheus + Grafana
# docker-compose logs -f app             # follow app logs
# docker-compose down -v                 # stop and remove volumes

echo_header "LocalStack AWS CLI commands"
# export AWS_DEFAULT_REGION=us-east-1
# export AWS_ACCESS_KEY_ID=test
# export AWS_SECRET_ACCESS_KEY=test
# export AWS_ENDPOINT_URL=http://localhost:4566

# List S3 buckets
# aws --endpoint-url=http://localhost:4566 s3 ls

# List SQS queues
# aws --endpoint-url=http://localhost:4566 sqs list-queues

# List SNS topics
# aws --endpoint-url=http://localhost:4566 sns list-topics

# Send a test SQS message
# aws --endpoint-url=http://localhost:4566 sqs send-message \
#   --queue-url http://localhost:4566/000000000000/order-processing-queue \
#   --message-body '{"test": "message"}'

# =============================================================
# 4. DOCKER IMAGE
# =============================================================
echo_header "4. Build Docker image"
# docker build -t ${IMAGE_NAME}:${VERSION} .
# docker images ${IMAGE_NAME}
# docker run -p 8080:8080 -e SPRING_PROFILES_ACTIVE=docker ${IMAGE_NAME}:${VERSION}

echo_header "Multi-platform build (for ECR which may be amd64)"
# docker buildx build --platform linux/amd64,linux/arm64 \
#   -t ${IMAGE_NAME}:${VERSION} \
#   --push .

# =============================================================
# 5. KUBERNETES (local with minikube or kind)
# =============================================================
echo_header "5. Deploy to local Kubernetes"
# kubectl apply -k k8s/overlays/dev
# kubectl get all -n cloud-masterclass-dev
# kubectl logs -n cloud-masterclass-dev -l app=cloud-masterclass -f
# kubectl port-forward -n cloud-masterclass-dev svc/dev-cloud-masterclass 8080:80

echo_header "Kustomize build (preview rendered manifests)"
# kustomize build k8s/overlays/dev
# kustomize build k8s/overlays/prod

# =============================================================
# 6. AWS / EKS
# =============================================================
echo_header "6. Configure kubectl for EKS"
# aws eks update-kubeconfig --name cloud-masterclass-dev-eks --region us-east-1

echo_header "Push image to ECR"
# AWS_ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
# ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.us-east-1.amazonaws.com"
# aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin $ECR_REGISTRY
# docker tag ${IMAGE_NAME}:${VERSION} ${ECR_REGISTRY}/${IMAGE_NAME}:${VERSION}
# docker push ${ECR_REGISTRY}/${IMAGE_NAME}:${VERSION}

# =============================================================
# 7. TERRAFORM
# =============================================================
echo_header "7. Terraform — provision AWS infrastructure"
# cd terraform/environments/dev
# terraform init
# terraform plan -var="db_password=your_password"
# terraform apply -var="db_password=your_password"
# terraform output  # get RDS URL, MSK bootstrap servers, etc.

# =============================================================
# 8. ARGOCD
# =============================================================
echo_header "8. Install and configure ArgoCD"
# kubectl create namespace argocd
# kubectl apply -n argocd -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml
# kubectl wait --for=condition=Available -n argocd deployment/argocd-server --timeout=120s

echo_header "Access ArgoCD UI"
# kubectl port-forward svc/argocd-server -n argocd 8443:443
# open https://localhost:8443
# Initial password: kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}" | base64 -d

echo_header "Apply ArgoCD manifests"
# kubectl apply -f argocd/app-project.yaml
# kubectl apply -f argocd/application-dev.yaml
# kubectl apply -f argocd/application-prod.yaml

echo_header "Sync ArgoCD from CLI"
# argocd app sync cloud-masterclass-dev
# argocd app get cloud-masterclass-dev

# =============================================================
# 9. KAFKA UI
# =============================================================
echo_header "9. Kafka UI (browse topics)"
# open http://localhost:8090

echo_header "Kafka CLI commands (inside Docker)"
# docker exec -it cloud-masterclass-kafka bash
# kafka-topics --list --bootstrap-server localhost:29092
# kafka-console-consumer --bootstrap-server localhost:29092 --topic orders --from-beginning
# kafka-console-producer --bootstrap-server localhost:29092 --topic orders

# =============================================================
# 10. MONITORING
# =============================================================
echo_header "10. Monitoring endpoints"
# Health:   http://localhost:8080/actuator/health
# Metrics:  http://localhost:8080/actuator/prometheus
# Info:     http://localhost:8080/actuator/info
# AWS Info: http://localhost:8080/api/v1/aws/info

echo_header "Grafana (with --profile monitoring)"
# open http://localhost:3000  (admin/admin)

echo_header "Prometheus"
# open http://localhost:9090

echo ""
echo "Done! Refer to README.md for architecture overview."
