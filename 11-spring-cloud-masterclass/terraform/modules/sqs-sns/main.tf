# =============================================================
# Terraform S3 + SQS + SNS Module
# =============================================================

variable "project_name" { type = string }
variable "environment"  { type = string }
variable "account_id"   { type = string }
variable "region"       { type = string  default = "us-east-1" }

locals {
  name = "${var.project_name}-${var.environment}"
  tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# =============================================================
# S3 Bucket — order invoices and documents
# =============================================================
resource "aws_s3_bucket" "orders" {
  bucket        = "${local.name}-orders"
  force_destroy = var.environment != "prod"
  tags          = merge(local.tags, { Name = "${local.name}-orders" })
}

# Block all public access — objects only accessible via presigned URLs
resource "aws_s3_bucket_public_access_block" "orders" {
  bucket = aws_s3_bucket.orders.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# Enable versioning for recovery
resource "aws_s3_bucket_versioning" "orders" {
  bucket = aws_s3_bucket.orders.id
  versioning_configuration { status = "Enabled" }
}

# Server-side encryption with AWS KMS
resource "aws_s3_bucket_server_side_encryption_configuration" "orders" {
  bucket = aws_s3_bucket.orders.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"  # use aws:kms for stricter control
    }
  }
}

# Lifecycle: move old objects to cheaper storage
resource "aws_s3_bucket_lifecycle_configuration" "orders" {
  bucket = aws_s3_bucket.orders.id
  rule {
    id     = "archive-old-invoices"
    status = "Enabled"
    transition {
      days          = 90
      storage_class = "STANDARD_IA"  # infrequent access after 90 days
    }
    transition {
      days          = 365
      storage_class = "GLACIER"  # archive after 1 year
    }
  }
}

# =============================================================
# SQS — Order Processing Queue + DLQ
# =============================================================
resource "aws_sqs_queue" "order_dlq" {
  name                      = "${local.name}-order-dlq"
  message_retention_seconds = 2592000  # 30 days
  tags                      = merge(local.tags, { Name = "${local.name}-order-dlq" })
}

resource "aws_sqs_queue" "orders" {
  name                       = "${local.name}-order-processing-queue"
  visibility_timeout_seconds = 30
  message_retention_seconds  = 604800   # 7 days
  delay_seconds              = 0
  max_message_size           = 262144   # 256KB
  receive_wait_time_seconds  = 20       # long polling

  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.order_dlq.arn
    maxReceiveCount     = 3  # after 3 failures, move to DLQ
  })

  tags = merge(local.tags, { Name = "${local.name}-order-processing-queue" })
}

resource "aws_sqs_queue" "notifications" {
  name                       = "${local.name}-notification-queue"
  visibility_timeout_seconds = 30
  message_retention_seconds  = 86400  # 1 day
  receive_wait_time_seconds  = 20

  tags = merge(local.tags, { Name = "${local.name}-notification-queue" })
}

# =============================================================
# SNS — Order Events + Operational Alerts
# =============================================================
resource "aws_sns_topic" "order_events" {
  name         = "${local.name}-order-events"
  display_name = "Cloud Masterclass Order Events"
  tags         = merge(local.tags, { Name = "${local.name}-order-events" })
}

resource "aws_sns_topic" "alerts" {
  name         = "${local.name}-operational-alerts"
  display_name = "Cloud Masterclass Operational Alerts"
  tags         = merge(local.tags, { Name = "${local.name}-operational-alerts" })
}

# SNS → SQS subscription (fan-out)
resource "aws_sns_topic_subscription" "order_events_to_sqs" {
  topic_arn = aws_sns_topic.order_events.arn
  protocol  = "sqs"
  endpoint  = aws_sqs_queue.orders.arn

  filter_policy = jsonencode({
    eventType = ["ORDER_CREATED", "ORDER_STATUS_CHANGED"]
  })
}

# SQS policy to allow SNS to send messages
resource "aws_sqs_queue_policy" "orders_sns_policy" {
  queue_url = aws_sqs_queue.orders.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "sns.amazonaws.com" }
      Action    = "sqs:SendMessage"
      Resource  = aws_sqs_queue.orders.arn
      Condition = {
        ArnEquals = { "aws:SourceArn" = aws_sns_topic.order_events.arn }
      }
    }]
  })
}

# =============================================================
# Outputs
# =============================================================
output "s3_bucket_name"               { value = aws_s3_bucket.orders.id }
output "s3_bucket_arn"                { value = aws_s3_bucket.orders.arn }
output "sqs_order_queue_url"          { value = aws_sqs_queue.orders.url }
output "sqs_order_queue_arn"          { value = aws_sqs_queue.orders.arn }
output "sqs_notification_queue_url"   { value = aws_sqs_queue.notifications.url }
output "sqs_order_dlq_url"            { value = aws_sqs_queue.order_dlq.url }
output "sns_order_events_topic_arn"   { value = aws_sns_topic.order_events.arn }
output "sns_alerts_topic_arn"         { value = aws_sns_topic.alerts.arn }
