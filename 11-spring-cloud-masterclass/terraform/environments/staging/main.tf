# =============================================================================
# Terraform environment: STAGING
# Mid-tier sizing — suitable for integration / QA testing
# =============================================================================

terraform {
  required_version = ">= 1.6.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }

  backend "s3" {
    bucket         = "cloud-masterclass-tfstate"
    key            = "staging/terraform.tfstate"
    region         = "us-east-1"
    encrypt        = true
    dynamodb_table = "cloud-masterclass-tfstate-lock"
  }
}

provider "aws" {
  region = "us-east-1"
  default_tags {
    tags = {
      Project     = "cloud-masterclass"
      Environment = "staging"
      ManagedBy   = "terraform"
    }
  }
}

# ────────────────────────────────────────────────────────────────
# Variables
# ────────────────────────────────────────────────────────────────

variable "db_password" {
  description = "RDS master password — pass via TF_VAR_db_password env var"
  type        = string
  sensitive   = true
}

locals {
  project     = "cloud-masterclass"
  environment = "staging"
}

# ────────────────────────────────────────────────────────────────
# VPC
# ────────────────────────────────────────────────────────────────

module "vpc" {
  source = "../../modules/vpc"

  project_name         = local.project
  environment          = local.environment
  vpc_cidr             = "10.1.0.0/16"         # staging: 10.1.x.x
  availability_zones   = ["us-east-1a", "us-east-1b"]
  public_subnet_cidrs  = ["10.1.0.0/24", "10.1.1.0/24"]
  private_subnet_cidrs = ["10.1.10.0/24", "10.1.11.0/24"]
}

# ────────────────────────────────────────────────────────────────
# EKS
# ────────────────────────────────────────────────────────────────

module "eks" {
  source = "../../modules/eks"

  project_name       = local.project
  environment        = local.environment
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids
  cluster_version    = "1.29"

  # t3.small — lighter than dev t3.medium but enough for staging
  instance_types     = ["t3.small"]
  desired_size       = 2
  min_size           = 1
  max_size           = 4
  disk_size          = 30
}

# ────────────────────────────────────────────────────────────────
# RDS (PostgreSQL)
# ────────────────────────────────────────────────────────────────

module "rds" {
  source = "../../modules/rds"

  project_name       = local.project
  environment        = local.environment
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids

  db_name            = "cloudmasterclass"
  db_username        = "appuser"
  db_password        = var.db_password

  instance_class     = "db.t3.small"  # one tier up from dev
  allocated_storage  = 30
  multi_az           = false          # single AZ for staging costs
  deletion_protection = false
}

# ────────────────────────────────────────────────────────────────
# ElastiCache Redis
# ────────────────────────────────────────────────────────────────

module "elasticache" {
  source = "../../modules/elasticache"

  project_name       = local.project
  environment        = local.environment
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids
  node_type          = "cache.t3.micro"
  num_cache_clusters = 1   # single node for staging
}

# ────────────────────────────────────────────────────────────────
# S3, SQS, SNS
# ────────────────────────────────────────────────────────────────

module "sqs_sns" {
  source = "../../modules/sqs-sns"

  project_name = local.project
  environment  = local.environment
}

# ────────────────────────────────────────────────────────────────
# MSK (Kafka)
# ────────────────────────────────────────────────────────────────

module "msk" {
  source = "../../modules/msk"

  project_name       = local.project
  environment        = local.environment
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids

  kafka_version        = "3.5.1"
  broker_instance_type = "kafka.t3.small"  # lightweight for staging
  broker_count         = 2                  # 2 brokers (even number OK for staging)
  broker_volume_size   = 50
}

# ────────────────────────────────────────────────────────────────
# Outputs (needed for k8s ConfigMaps / Secrets)
# ────────────────────────────────────────────────────────────────

output "rds_endpoint" {
  description = "RDS database endpoint"
  value       = module.rds.endpoint
}

output "redis_primary_endpoint" {
  description = "ElastiCache primary endpoint"
  value       = module.elasticache.primary_endpoint
}

output "msk_bootstrap_brokers_sasl" {
  description = "MSK SASL/IAM bootstrap broker list"
  value       = module.msk.bootstrap_brokers_sasl_iam
}

output "s3_bucket_name" {
  description = "S3 bucket for order documents"
  value       = module.sqs_sns.s3_bucket_name
}

output "order_queue_url" {
  description = "SQS order processing queue URL"
  value       = module.sqs_sns.order_queue_url
}

output "notification_queue_url" {
  description = "SQS notification queue URL"
  value       = module.sqs_sns.notification_queue_url
}

output "order_events_topic_arn" {
  description = "SNS order events topic ARN"
  value       = module.sqs_sns.order_events_topic_arn
}

output "eks_cluster_name" {
  description = "EKS cluster name"
  value       = module.eks.cluster_name
}

output "app_irsa_role_arn" {
  description = "IRSA role ARN — annotate the k8s ServiceAccount with this"
  value       = module.eks.app_irsa_role_arn
}
