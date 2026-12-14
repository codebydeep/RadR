output "ecr_repository_urls" {
  description = "ECR repository URLs keyed by repository name"
  value       = module.ecr.repository_urls
}

output "ecr_push_policy_arn" {
  description = "ARN of the IAM policy for pushing application images"
  value       = module.iam.ecr_push_policy_arn
}

output "vpc_id" {
  description = "ID of the VPC"
  value       = module.vpc.vpc_id
}

output "private_subnet_ids" {
  description = "IDs of private subnets used by EKS"
  value       = module.vpc.private_subnet_ids
}

output "cluster_name" {
  description = "Name of the EKS cluster"
  value       = module.eks.cluster_name
}

output "cluster_endpoint" {
  description = "Endpoint of the Kubernetes API server"
  value       = module.eks.cluster_endpoint
}

output "configure_kubectl" {
  description = "AWS CLI command to configure kubectl"
  value       = "aws eks update-kubeconfig --region ${var.aws_region} --name ${module.eks.cluster_name}"
}
output "ci_environment" {
  description = "Non-secret Bash exports consumed by the deployment pipeline"
  value = join("\n", [
    "export AWS_DEFAULT_REGION='${var.aws_region}'",
    "export EKS_CLUSTER_NAME='${module.eks.cluster_name}'",
    "export ECR_REGISTRY='${split("/", values(module.ecr.repository_urls)[0])[0]}'",
    "export ECR_REPOSITORY_PREFIX='${var.name}'",
    "",
  ])
}
