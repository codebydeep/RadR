module "vpc" {
  source = "./modules/vpc"

  name         = var.name
  vpc_cidr     = var.vpc_cidr
  cluster_name = "${var.name}-eks"
}

module "ecr" {
  source = "./modules/ecr"

  repositories = toset([
    "${var.name}/frontend",
    "${var.name}/api-gateway",
    "${var.name}/job-service",
    "${var.name}/fetcher-service",
    "${var.name}/notification-service",
  ])
}

module "iam" {
  source = "./modules/iam"

  name            = var.name
  repository_arns = values(module.ecr.repository_arns)
}

module "eks" {
  source = "./modules/eks"

  name                = "${var.name}-eks"
  cluster_version     = var.cluster_version
  subnet_ids          = module.vpc.private_subnet_ids
  cluster_role_arn    = module.iam.cluster_role_arn
  node_role_arn       = module.iam.node_role_arn
  admin_role_arn      = var.cluster_admin_role_arn
  public_access_cidrs = var.cluster_public_access_cidrs
  node_instance_types = var.node_instance_types
  desired_size        = var.node_desired_size
  min_size            = var.node_min_size
  max_size            = var.node_max_size
  depends_on          = [module.iam]
}
