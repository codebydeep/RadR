output "cluster_role_arn" {
  description = "ARN of the EKS control plane IAM role"
  value       = aws_iam_role.eks_cluster_role.arn
}

output "node_role_arn" {
  description = "ARN of the EKS worker node IAM role"
  value       = aws_iam_role.eks_node_role.arn
}

output "ecr_push_policy_arn" {
  description = "ARN of the IAM policy for pushing application images"
  value       = aws_iam_policy.ecr_push.arn
}
