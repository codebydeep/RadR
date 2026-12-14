output "bucket_name" {
  description = "Name of the Terraform state bucket"
  value       = module.s3.bucket_name
}

output "bucket_arn" {
  description = "ARN of the Terraform state bucket"
  value       = module.s3.bucket_arn
}

output "kms_key_arn" {
  description = "KMS key ARN for the encrypted state bucket"
  value       = module.s3.kms_key_arn
}
