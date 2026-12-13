output "repository_urls" {
  description = "ECR repository URLs keyed by repository name"
  value       = { for k, r in aws_ecr_repository.app_repository : k => r.repository_url }
}

output "repository_arns" {
  description = "ECR repository ARNs"
  value       = { for k, r in aws_ecr_repository.app_repository : k => r.arn }
}
