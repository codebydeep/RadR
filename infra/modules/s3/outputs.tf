output "bucket_name" {
  description = "Name of the Terraform state bucket"
  value       = aws_s3_bucket.my-bucket.id
}

output "bucket_arn" {
  description = "ARN of the Terraform state bucket"
  value       = aws_s3_bucket.my-bucket.arn
}
