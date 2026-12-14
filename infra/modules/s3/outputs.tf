output "bucket_name" {
  description = "Name of the Terraform state bucket"
  value       = aws_s3_bucket.my-bucket.id
}

output "bucket_arn" {
  description = "ARN of the Terraform state bucket"
  value       = aws_s3_bucket.my-bucket.arn
}

output "kms_key_arn" {
  description = "KMS key used for state encryption; backend callers need encrypt/decrypt and data-key permissions"
  value       = aws_kms_key.state.arn
}
