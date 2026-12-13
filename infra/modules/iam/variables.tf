variable "name" {
  description = "Project or resource name"
  type        = string
}

variable "repository_arns" {
  description = "ECR repository ARNs"
  type        = list(string)
}
