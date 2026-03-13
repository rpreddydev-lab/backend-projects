# =============================================================
# Terraform MSK Module — AWS Managed Streaming for Apache Kafka
# =============================================================

variable "project_name"      { type = string }
variable "environment"       { type = string }
variable "vpc_id"            { type = string }
variable "private_subnet_ids"{ type = list(string) }
variable "kafka_version"     { type = string  default = "3.5.1" }
variable "broker_instance_type" {
  type    = string
  default = "kafka.t3.small"
}
variable "number_of_broker_nodes" { type = number  default = 3 }
variable "volume_size"        { type = number  default = 100 }

locals {
  name = "${var.project_name}-${var.environment}-msk"
  tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# ---------------------------------------------------------------
# Security Group
# ---------------------------------------------------------------
resource "aws_security_group" "msk" {
  name_prefix = "${local.name}-sg"
  vpc_id      = var.vpc_id

  ingress {
    description = "Kafka plaintext from VPC"
    from_port   = 9092
    to_port     = 9092
    protocol    = "tcp"
    cidr_blocks = ["10.0.0.0/8"]
  }

  ingress {
    description = "Kafka TLS from VPC"
    from_port   = 9094
    to_port     = 9094
    protocol    = "tcp"
    cidr_blocks = ["10.0.0.0/8"]
  }

  ingress {
    description = "Kafka IAM auth (SASL_SSL) from VPC"
    from_port   = 9098
    to_port     = 9098
    protocol    = "tcp"
    cidr_blocks = ["10.0.0.0/8"]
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
# MSK Cluster Configuration
# ---------------------------------------------------------------
resource "aws_msk_configuration" "main" {
  name           = "${local.name}-config"
  kafka_versions = [var.kafka_version]

  server_properties = <<-PROPS
    # Retention: 7 days
    log.retention.hours=168

    # Replication: 3 (multi-AZ)
    default.replication.factor=3
    min.insync.replicas=2

    # Compression
    compression.type=lz4

    # Auto-create topics (disable in production, pre-create via Terraform)
    auto.create.topics.enable=false

    # Log segments
    log.segment.bytes=1073741824
    log.roll.hours=24
  PROPS
}

# ---------------------------------------------------------------
# MSK Cluster
# ---------------------------------------------------------------
resource "aws_msk_cluster" "main" {
  cluster_name           = local.name
  kafka_version          = var.kafka_version
  number_of_broker_nodes = var.number_of_broker_nodes
  configuration_info {
    arn      = aws_msk_configuration.main.arn
    revision = aws_msk_configuration.main.latest_revision
  }

  broker_node_group_info {
    instance_type   = var.broker_instance_type
    client_subnets  = var.private_subnet_ids
    security_groups = [aws_security_group.msk.id]

    storage_info {
      ebs_storage_info {
        volume_size = var.volume_size
        provisioned_throughput {
          enabled           = false
          volume_throughput = 250
        }
      }
    }
  }

  # Encryption
  encryption_info {
    encryption_in_transit {
      client_broker = "TLS"           # force TLS between clients and brokers
      in_cluster    = true            # encrypt inter-broker traffic
    }
  }

  # Authentication — IAM (recommended for EKS with IRSA)
  client_authentication {
    sasl {
      iam = true  # enables SASL/SCRAM with IAM for MSK
    }
  }

  # CloudWatch metrics
  broker_logs {
    cloudwatch_logs {
      enabled   = true
      log_group = "/aws/msk/${local.name}"
    }
  }

  open_monitoring {
    prometheus {
      jmx_exporter  { enabled_in_broker = true }
      node_exporter { enabled_in_broker = true }
    }
  }

  tags = merge(local.tags, { Name = local.name })
}

# ---------------------------------------------------------------
# Pre-create Kafka topics
# ---------------------------------------------------------------
resource "aws_msk_topic" "orders" {
  cluster_arn             = aws_msk_cluster.main.arn
  topic_name              = "orders"
  partitions              = 3
  replication_factor      = 3
  config_entries = {
    "retention.ms"      = "604800000"
    "min.insync.replicas" = "2"
    "compression.type"  = "lz4"
  }
}

resource "aws_msk_topic" "orders_dlt" {
  cluster_arn        = aws_msk_cluster.main.arn
  topic_name         = "orders.DLT"
  partitions         = 3
  replication_factor = 3
  config_entries = {
    "retention.ms" = "2592000000"  # 30 days for DLT
  }
}

# ---------------------------------------------------------------
# Outputs
# ---------------------------------------------------------------
output "bootstrap_brokers_tls" { value = aws_msk_cluster.main.bootstrap_brokers_tls }
output "bootstrap_brokers_sasl_iam" { value = aws_msk_cluster.main.bootstrap_brokers_sasl_iam }
output "zookeeper_connect_string" { value = aws_msk_cluster.main.zookeeper_connect_string }
output "cluster_arn"            { value = aws_msk_cluster.main.arn }
