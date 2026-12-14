variable "name" {
  description = "Project or resource name"
  type        = string
}

variable "cluster_version" {
  description = "Cluster version"
  type        = string
}

variable "subnet_ids" {
  description = "Private subnet IDs for the EKS cluster and nodes"
  type        = list(string)
}

variable "cluster_role_arn" {
  description = "ARN of the EKS control plane IAM role"
  type        = string
}

variable "node_role_arn" {
  description = "ARN of the EKS worker node IAM role"
  type        = string
}

variable "admin_role_arn" {
  description = "Existing IAM role or user ARN granted cluster administrator access"
  type        = string
}

variable "public_access_cidrs" {
  description = "Trusted IPv4 CIDRs allowed to access the public Kubernetes API"
  type        = list(string)
  validation {
    condition     = length(var.public_access_cidrs) > 0 && alltrue([for c in var.public_access_cidrs : can(cidrnetmask(c)) && try(tonumber(split("/", c)[1]) > 0, false)])
    error_message = "Supply trusted IPv4 CIDRs with a prefix greater than zero; unrestricted access is not allowed."
  }
}

variable "node_instance_types" {
  description = "EC2 instance types for the EKS worker nodes"
  type        = list(string)
}

variable "desired_size" {
  description = "Desired number of worker nodes"
  type        = number
}

variable "min_size" {
  description = "Minimum number of worker nodes"
  type        = number
}

variable "max_size" {
  description = "Maximum number of worker nodes"
  type        = number
}
