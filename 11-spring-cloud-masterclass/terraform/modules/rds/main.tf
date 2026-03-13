# =============================================================
# Terraform RDS Module — AWS RDS PostgreSQL
# =============================================================

variable "project_name"      { type = string }
variable "environment"       { type = string }
variable "vpc_id"            { type = string }
variable "private_subnet_ids"{ type = list(string) }
variable "db_name"           { type = string  default = "cloudmasterclass" }
variable "db_username"       { type = string  default = "clouduser" }
variable "db_password"       { type = string  sensitive = true }
variable "instance_class"    { type = string  default = "db.t3.medium" }
variable "engine_version"    { type = string  default = "15.4" }
variable "allocated_storage" { type = number  default = 20 }
variable "multi_az"          { type = bool    default = false }

locals {
  name = "${var.project_name}-${var.environment}-rds"
  tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# ---------------------------------------------------------------
# Security Group — only allow connections from EKS nodes
# ---------------------------------------------------------------
resource "aws_security_group" "rds" {
  name_prefix = "${local.name}-sg"
  vpc_id      = var.vpc_id

  ingress {
    description = "PostgreSQL from EKS"
    from_port   = 5432
    to_port     = 5432
    protocol    = "tcp"
    cidr_blocks = ["10.0.0.0/8"]  # restrict to VPC CIDR in production
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${local.name}-sg" })
}

# ---------------------------------------------------------------
# Subnet Group — RDS must be in private subnets
# ---------------------------------------------------------------
resource "aws_db_subnet_group" "main" {
  name        = "${local.name}-subnet-group"
  subnet_ids  = var.private_subnet_ids
  description = "RDS subnet group for ${local.name}"
  tags        = local.tags
}

# ---------------------------------------------------------------
# Parameter Group — PostgreSQL-specific settings
# ---------------------------------------------------------------
resource "aws_db_parameter_group" "main" {
  family = "postgres15"
  name   = "${local.name}-params"

  parameter {
    name  = "log_min_duration_statement"
    value = "1000"  # log queries slower than 1 second
  }
  parameter {
    name  = "log_connections"
    value = "1"
  }

  tags = local.tags
}

# ---------------------------------------------------------------
# RDS PostgreSQL Instance
# ---------------------------------------------------------------
resource "aws_db_instance" "main" {
  identifier = local.name

  # Engine
  engine         = "postgres"
  engine_version = var.engine_version
  instance_class = var.instance_class

  # Storage
  allocated_storage     = var.allocated_storage
  max_allocated_storage = var.allocated_storage * 5  # auto-scaling up to 5x
  storage_type          = "gp3"
  storage_encrypted     = true  # encrypt at rest with AWS KMS

  # Database
  db_name  = var.db_name
  username = var.db_username
  password = var.db_password
  port     = 5432

  # Network
  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.rds.id]
  publicly_accessible    = false  # NEVER expose RDS publicly

  # High availability
  multi_az = var.multi_az

  # Backups — 7 day retention
  backup_retention_period = 7
  backup_window           = "03:00-04:00"
  maintenance_window      = "Mon:04:00-Mon:05:00"

  # Performance
  parameter_group_name    = aws_db_parameter_group.main.name
  performance_insights_enabled = true
  monitoring_interval          = 60  # Enhanced Monitoring every 60s

  # Protection
  deletion_protection = var.environment == "prod" ? true : false
  skip_final_snapshot = var.environment == "prod" ? false : true
  final_snapshot_identifier = var.environment == "prod" ? "${local.name}-final-snapshot" : null

  tags = merge(local.tags, { Name = local.name })
}

# ---------------------------------------------------------------
# Outputs
# ---------------------------------------------------------------
output "db_endpoint" { value = aws_db_instance.main.address }
output "db_port"     { value = aws_db_instance.main.port }
output "db_name"     { value = aws_db_instance.main.db_name }
output "jdbc_url"    { value = "jdbc:postgresql://${aws_db_instance.main.address}:${aws_db_instance.main.port}/${aws_db_instance.main.db_name}" }
