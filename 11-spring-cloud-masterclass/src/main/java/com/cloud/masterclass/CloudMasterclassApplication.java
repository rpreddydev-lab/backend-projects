package com.cloud.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Cloud Masterclass Application
 *
 * <p>This application demonstrates production-grade patterns for:
 * <ul>
 *   <li>AWS S3 — object storage (upload, download, presigned URLs)</li>
 *   <li>AWS SQS — decoupled async messaging with dead-letter queues</li>
 *   <li>AWS SNS — fan-out pub/sub notifications</li>
 *   <li>AWS MSK — managed Kafka for event streaming</li>
 *   <li>AWS RDS — PostgreSQL via Spring Data JPA</li>
 *   <li>AWS ElastiCache — Redis caching layer</li>
 *   <li>Kubernetes — Kustomize overlays + Helm chart</li>
 *   <li>GitOps — ArgoCD + GitLab CI/CD pipeline</li>
 *   <li>Terraform — full IaC for EKS, RDS, MSK, ElastiCache, S3, SQS, SNS</li>
 * </ul>
 *
 * <p><strong>Profiles:</strong>
 * <ul>
 *   <li>{@code default} — H2 + embedded Kafka (no external services needed)</li>
 *   <li>{@code docker} — PostgreSQL + Redis + Kafka via docker-compose</li>
 *   <li>{@code aws} — full AWS services (RDS, ElastiCache, MSK, S3, SQS, SNS)</li>
 * </ul>
 */
@SpringBootApplication
@EnableCaching          // Activates Spring Cache with Redis (ElastiCache on AWS)
@EnableScheduling       // Enables @Scheduled for polling SQS and background jobs
public class CloudMasterclassApplication {

    public static void main(String[] args) {
        SpringApplication.run(CloudMasterclassApplication.class, args);
    }
}
