output "vpc_id" {
  description = "ID of the VPC"
  value       = aws_vpc.my-vpc.id
}

output "private_subnet_ids" {
  description = "IDs of private subnets used by EKS"
  value       = aws_subnet.private-subnet[*].id
  depends_on  = [aws_route_table_association.private-subnet, aws_route_table_association.public-subnet]
}
