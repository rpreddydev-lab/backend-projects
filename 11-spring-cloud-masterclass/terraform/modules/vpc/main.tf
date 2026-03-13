# =============================================================
# Terraform VPC Module
# Creates: VPC, public/private subnets across 3 AZs, NAT Gateway, IGW
# =============================================================

terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

variable "project_name"   { type = string }
variable "environment"    { type = string }
variable "vpc_cidr"       { type = string  default = "10.0.0.0/16" }
variable "azs"            { type = list(string) }
variable "private_subnets"{ type = list(string) }
variable "public_subnets" { type = list(string) }

locals {
  name = "${var.project_name}-${var.environment}"
  tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# ---------------------------------------------------------------
# VPC
# ---------------------------------------------------------------
resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
  enable_dns_hostnames = true   # required for EKS and RDS
  enable_dns_support   = true

  tags = merge(local.tags, { Name = "${local.name}-vpc" })
}

# ---------------------------------------------------------------
# Internet Gateway — allows public subnets to reach the internet
# ---------------------------------------------------------------
resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
  tags   = merge(local.tags, { Name = "${local.name}-igw" })
}

# ---------------------------------------------------------------
# Public Subnets — NAT gateways, load balancers
# ---------------------------------------------------------------
resource "aws_subnet" "public" {
  count = length(var.public_subnets)

  vpc_id                  = aws_vpc.main.id
  cidr_block              = var.public_subnets[count.index]
  availability_zone       = var.azs[count.index]
  map_public_ip_on_launch = true

  tags = merge(local.tags, {
    Name = "${local.name}-public-${var.azs[count.index]}"
    # Required for AWS ALB Ingress Controller
    "kubernetes.io/role/elb"                                    = "1"
    "kubernetes.io/cluster/${local.name}-eks"                   = "owned"
  })
}

# ---------------------------------------------------------------
# Private Subnets — EKS nodes, RDS, ElastiCache, MSK
# ---------------------------------------------------------------
resource "aws_subnet" "private" {
  count = length(var.private_subnets)

  vpc_id            = aws_vpc.main.id
  cidr_block        = var.private_subnets[count.index]
  availability_zone = var.azs[count.index]

  tags = merge(local.tags, {
    Name = "${local.name}-private-${var.azs[count.index]}"
    # Required for AWS Load Balancer Controller (internal LBs)
    "kubernetes.io/role/internal-elb"                           = "1"
    "kubernetes.io/cluster/${local.name}-eks"                   = "owned"
  })
}

# ---------------------------------------------------------------
# NAT Gateway — allows private subnets to reach the internet (outbound only)
# One per AZ for high availability
# ---------------------------------------------------------------
resource "aws_eip" "nat" {
  count  = length(var.public_subnets)
  domain = "vpc"
  tags   = merge(local.tags, { Name = "${local.name}-nat-eip-${count.index}" })
}

resource "aws_nat_gateway" "main" {
  count         = length(var.public_subnets)
  allocation_id = aws_eip.nat[count.index].id
  subnet_id     = aws_subnet.public[count.index].id

  tags = merge(local.tags, { Name = "${local.name}-nat-${count.index}" })
  depends_on = [aws_internet_gateway.main]
}

# ---------------------------------------------------------------
# Route Tables
# ---------------------------------------------------------------
resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id
  }

  tags = merge(local.tags, { Name = "${local.name}-rt-public" })
}

resource "aws_route_table" "private" {
  count  = length(var.private_subnets)
  vpc_id = aws_vpc.main.id

  route {
    cidr_block     = "0.0.0.0/0"
    nat_gateway_id = aws_nat_gateway.main[count.index].id
  }

  tags = merge(local.tags, { Name = "${local.name}-rt-private-${count.index}" })
}

resource "aws_route_table_association" "public" {
  count          = length(var.public_subnets)
  subnet_id      = aws_subnet.public[count.index].id
  route_table_id = aws_route_table.public.id
}

resource "aws_route_table_association" "private" {
  count          = length(var.private_subnets)
  subnet_id      = aws_subnet.private[count.index].id
  route_table_id = aws_route_table.private[count.index].id
}

# ---------------------------------------------------------------
# Outputs
# ---------------------------------------------------------------
output "vpc_id"             { value = aws_vpc.main.id }
output "private_subnet_ids" { value = aws_subnet.private[*].id }
output "public_subnet_ids"  { value = aws_subnet.public[*].id }
output "vpc_cidr"           { value = aws_vpc.main.cidr_block }
