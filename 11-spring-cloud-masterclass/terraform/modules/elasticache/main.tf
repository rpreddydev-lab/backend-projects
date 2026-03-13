# =============================================================================
# Terraform module: ElastiCache Redis (replication group)
# Provides: Redis primary + read replicas, encryption, auto-failover
# =============================================================================

terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

# ────────────────────────────────────────────────────────────────
# Input variables
# ────────────────────────────────────────────────────────────────

variable "project_name"        { type = string }
variable "environment"         { type = string }
variable "vpc_id"              { type = string }
variable "private_subnet_ids"  { type = list(string) }
variable "node_type"           { type = string  default = "cache.t3.micro" }
variable "num_cache_clusters"  { type = number  default = 2 } # 1 primary + 1 replica
variable "engine_version"      { type = string  default = "7.1" }
variable "port"                { type = number  default = 6379 }
variable "allowed_cidr_blocks" { type = list(string) default = [] }

# ────────────────────────────────────────────────────────────────
# Security Group — allow Redis from within VPC / app pods
# ────────────────────────────────────────────────────────────────

resource "aws_security_group" "redis" {
  name        = "${var.project_name}-${var.environment}-redis-sg"
  description = "Allow Redis inbound from VPC"
  vpc_id      = var.vpc_id

  ingress {
    description = "Redis from VPC"
    from_port   = var.port
    to_port     = var.port
    protocol    = "tcp"
    cidr_blocks = length(var.allowed_cidr_blocks) > 0 ? var.allowed_cidr_blocks : [data.aws_vpc.this.cidr_block]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name        = "${var.project_name}-${var.environment}-redis-sg"
    Environment = var.environment
    Project     = var.project_name
  }
}

data "aws_vpc" "this" {
  id = var.vpc_id
}

# ────────────────────────────────────────────────────────────────
# Subnet Group — use private subnets only
# ────────────────────────────────────────────────────────────────

resource "aws_elasticache_subnet_group" "this" {
  name        = "${var.project_name}-${var.environment}-redis-subnet-grp"
  description = "Private subnets for ElastiCache Redis"
  subnet_ids  = var.private_subnet_ids

  tags = {
    Environment = var.environment
    Project     = var.project_name
  }
}

# ────────────────────────────────────────────────────────────────
# Parameter Group — Redis 7.x with sensible defaults
# ────────────────────────────────────────────────────────────────

resource "aws_elasticache_parameter_group" "this" {
  name        = "${var.project_name}-${var.environment}-redis7"
  family      = "redis7"
  description = "Redis 7.x parameters for ${var.project_name}"

  # Require AOF persistence (appendonly) for durability
  parameter {
    name  = "appendonly"
    value = "yes"
  }

  # Set max memory eviction policy — allkeys-lru is best for a pure cache
  parameter {
    name  = "maxmemory-policy"
    value = "allkeys-lru"
  }

  # Disable slow log for noisy dev environments; keep for prod debugging
  parameter {
    name  = "slowlog-log-slower-than"
    value = "10000" # microseconds
  }

  tags = {
    Environment = var.environment
    Project     = var.project_name
  }
}

# ────────────────────────────────────────────────────────────────
# Replication Group (the actual Redis cluster)
# - Multi-AZ with auto-failover enabled
# - TLS in-transit + at-rest encryption
# - Automatic minor version upgrades
# ────────────────────────────────────────────────────────────────

resource "aws_elasticache_replication_group" "this" {
  replication_group_id = "${var.project_name}-${var.environment}-redis"
  description          = "Redis cluster for ${var.project_name} ${var.environment}"

  # Engine
  engine               = "redis"
  engine_version       = var.engine_version
  node_type            = var.node_type
  port                 = var.port
  parameter_group_name = aws_elasticache_parameter_group.this.name

  # Topology: num_cache_clusters = 1 primary + N-1 replicas
  # Set to 1 for dev (single node, no HA)
  num_cache_clusters = var.num_cache_clusters

  # High availability — only valid when num_cache_clusters > 1
  automatic_failover_enabled = var.num_cache_clusters > 1 ? true : false
  multi_az_enabled           = var.num_cache_clusters > 1 ? true : false

  # Network
  subnet_group_name  = aws_elasticache_subnet_group.this.name
  security_group_ids = [aws_security_group.redis.id]

  # Encryption
  at_rest_encryption_enabled = true   # KMS-managed AES-256
  transit_encryption_enabled = true   # TLS on all connections

  # Maintenance
  apply_immediately          = var.environment != "prod"
  auto_minor_version_upgrade = true
  maintenance_window         = "sun:03:00-sun:04:00"
  snapshot_retention_limit   = var.environment == "prod" ? 7 : 1
  snapshot_window            = "01:00-02:00"

  # Final snapshot on deletion for prod
  final_snapshot_identifier = var.environment == "prod" ? "${var.project_name}-${var.environment}-redis-final" : null

  tags = {
    Name        = "${var.project_name}-${var.environment}-redis"
    Environment = var.environment
    Project     = var.project_name
  }
}

# ────────────────────────────────────────────────────────────────
# Outputs
# ────────────────────────────────────────────────────────────────

# Use primary_endpoint_address for write operations
output "primary_endpoint" {
  description = "Redis primary endpoint address (write)"
  value       = aws_elasticache_replication_group.this.primary_endpoint_address
}

# Use reader_endpoint_address for read-heavy workloads
output "reader_endpoint" {
  description = "Redis reader endpoint address (reads)"
  value       = aws_elasticache_replication_group.this.reader_endpoint_address
}

output "port" {
  description = "Redis port"
  value       = var.port
}

output "replication_group_id" {
  description = "ElastiCache replication group ID"
  value       = aws_elasticache_replication_group.this.id
}
