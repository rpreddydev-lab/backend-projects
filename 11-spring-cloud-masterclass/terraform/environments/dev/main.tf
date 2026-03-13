# =============================================================
# Terraform Dev Environment — orchestrates all modules
# =============================================================

terraform {
  required_version = ">= 1.6"

  # Remote state — REQUIRED for team collaboration
  # Replace with your actual S3 bucket and DynamoDB table
  backend "s3" {
    bucket         = "cloud-masterclass-terraform-state"
    key            = "dev/terraform.tfstate"
    region         = "us-east-1"
    encrypt        = true
    dynamodb_table = "cloud-masterclass-terraform-locks"
  }

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "cloud-masterclass"
      Environment = "dev"
      ManagedBy   = "terraform"
    }
  }
}

data "aws_caller_identity" "current" {}

variable "aws_region"   { default = "us-east-1" }
variable "db_password"  { sensitive = true }

# ---------------------------------------------------------------
# VPC
# ---------------------------------------------------------------
module "vpc" {
  source = "../../modules/vpc"

  project_name    = "cloud-masterclass"
  environment     = "dev"
  vpc_cidr        = "10.10.0.0/16"
  azs             = ["us-east-1a", "us-east-1b", "us-east-1c"]
  private_subnets = ["10.10.1.0/24", "10.10.2.0/24", "10.10.3.0/24"]
  public_subnets  = ["10.10.101.0/24", "10.10.102.0/24", "10.10.103.0/24"]
}

# ---------------------------------------------------------------
# EKS
# ---------------------------------------------------------------
module "eks" {
  source = "../../modules/eks"

  project_name         = "cloud-masterclass"
  environment          = "dev"
  vpc_id               = module.vpc.vpc_id
  private_subnet_ids   = module.vpc.private_subnet_ids
  kubernetes_version   = "1.29"
  node_instance_types  = ["t3.medium"]
  node_desired_size    = 2
  node_min_size        = 1
  node_max_size        = 3
}

# ---------------------------------------------------------------
# RDS
# ---------------------------------------------------------------
module "rds" {
  source = "../../modules/rds"

  project_name       = "cloud-masterclass"
  environment        = "dev"
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids
  instance_class     = "db.t3.micro"
  multi_az           = false  # save cost in dev
  db_password        = var.db_password
}

# ---------------------------------------------------------------
# S3 + SQS + SNS
# ---------------------------------------------------------------
module "messaging" {
  source = "../../modules/sqs-sns"

  project_name = "cloud-masterclass"
  environment  = "dev"
  account_id   = data.aws_caller_identity.current.account_id
  region       = var.aws_region
}

# ---------------------------------------------------------------
# MSK (Kafka) — use smaller instance in dev
# ---------------------------------------------------------------
module "msk" {
  source = "../../modules/msk"

  project_name            = "cloud-masterclass"
  environment             = "dev"
  vpc_id                  = module.vpc.vpc_id
  private_subnet_ids      = module.vpc.private_subnet_ids
  broker_instance_type    = "kafka.t3.small"
  number_of_broker_nodes  = 3
}

# ---------------------------------------------------------------
# Outputs — pipe into Kubernetes ConfigMap/Secrets
# ---------------------------------------------------------------
output "eks_cluster_name"    { value = module.eks.cluster_name }
output "app_irsa_role_arn"   { value = module.eks.app_irsa_role_arn }
output "rds_jdbc_url"        { value = module.rds.jdbc_url }
output "s3_bucket_name"      { value = module.messaging.s3_bucket_name }
output "sqs_order_queue_url" { value = module.messaging.sqs_order_queue_url }
output "sns_topic_arn"       { value = module.messaging.sns_order_events_topic_arn }
output "msk_bootstrap_sasl_iam" { value = module.msk.bootstrap_brokers_sasl_iam }
