# RadR AWS infrastructure

One root stack and five local modules; no environments directory.

Layout and coding conventions follow [TF-Infra-module](https://github.com/codebydeep/TF-Infra-module): root module calls, separate provider/version/variable/output files, and small modules with expanded blocks. All Terraform files live directly under `infra/`, `infra/backend/`, or `infra/modules/`.

- `modules/vpc`: VPC, two public and two private subnets across two AZs, internet gateway, one NAT gateway and routing.
- `modules/ecr`: private repositories for frontend, api-gateway, job-service, fetcher-service and notification-service. Immutable tags, push scanning, encryption and cleanup of untagged images after seven days.
- `modules/iam`: EKS control plane and worker roles, plus a repository-scoped image push policy. Attach the output policy ARN to your existing developer or CI role; no IAM users or access keys are created.
- `modules/eks`: cluster, managed node group, administrator access entry, restricted public API and private API access, and control plane logs retained for 30 days.
- `modules/s3`: protected state bucket with versioning, encryption and TLS enforcement.
- `backend`: separate bootstrap root calling the S3 module for the state bucket with versioning, encryption, blocked public access, TLS enforcement and deletion protection. It intentionally starts with local state.

Requires Terraform >= 1.10, AWS CLI, Docker and kubectl. Authenticate using your AWS profile or role before running Terraform. The provisioning identity must have permissions to create these AWS resources and pass the EKS roles.

## 1. Bootstrap the state bucket

Run from `infra` in PowerShell:

```powershell
$env:TF_CLI_CONFIG_FILE = (Resolve-Path ./terraform.rc).Path
Copy-Item ./backend/terraform.tfvars.example ./backend/terraform.tfvars
# Edit backend/terraform.tfvars: use a globally unique bucket name and your AWS region.
terraform -chdir=backend init
terraform -chdir=backend plan -out=bootstrap.tfplan
terraform -chdir=backend apply bootstrap.tfplan
```

Keep `backend/terraform.tfstate` securely backed up; it owns the state bucket and is deliberately separate from the cluster state. Do not commit state or credentials. The bucket has `prevent_destroy` enabled and cannot be removed by an ordinary destroy.

## 2. Configure and create the stack

```powershell
Copy-Item ./backend.hcl.example ./backend.hcl
Copy-Item ./terraform.tfvars.example ./terraform.tfvars
# Edit both files before proceeding.
terraform init -backend-config=backend.hcl
terraform fmt -check -recursive
terraform validate
terraform plan -out=infra.tfplan
terraform apply infra.tfplan
```

In `backend.hcl`, use the bootstrap bucket and region. In `terraform.tfvars`, set `name` and `owner`, and choose a Kubernetes version currently in EKS standard support, an existing administrator IAM role or user ARN, and your actual public IP CIDR (`/32` for one address). The example CIDR and version are placeholders. Use x86_64 instance types with the configured AL2023 x86_64 node image. Node sizes must satisfy `1 <= min <= desired <= max`.

The S3 backend uses native lockfiles (`use_lockfile = true`), so no DynamoDB table is required. The Terraform identity needs `s3:ListBucket` on the bucket, `s3:GetObject`/`s3:PutObject` on `radr/terraform.tfstate`, and `s3:GetObject`/`s3:PutObject`/`s3:DeleteObject` on `radr/terraform.tfstate.tflock`. The bootstrap identity also needs bucket administration permissions. Commit the generated `.terraform.lock.hcl` files for repeatable provider installation.

References: [HashiCorp S3 backend](https://developer.hashicorp.com/terraform/language/backend/s3) and [EKS cluster resource](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/eks_cluster).

## 3. Push application images

From `infra`, after attaching `ecr_push_policy_arn` to your pushing identity:

```powershell
$region = "ap-south-1" # Match terraform.tfvars.
$repos = terraform output -json ecr_repository_urls | ConvertFrom-Json
$repository = $repos.'radr/frontend' # Adjust if you changed name.
$registry = ($repository -split '/')[0]
aws ecr get-login-password --region $region | docker login --username AWS --password-stdin $registry
$tag = "v1" # Use a new release or commit tag for every push; tags are immutable.
docker build -t "${repository}:${tag}" ../frontend
docker push "${repository}:${tag}"
```

Other build commands from the same directory (tag each image with its corresponding repository URL):

```powershell
docker build -f ../backend/api-gateway/Dockerfile ../backend/api-gateway
docker build -f ../backend/job-service/Dockerfile ..
docker build -f ../backend/fetcher-service/Dockerfile ..
docker build -f ../backend/notification-service/Dockerfile ..
```

## 4. Connect to EKS

```powershell
terraform output -raw configure_kubectl
# Run the printed command using credentials for cluster_admin_role_arn,
# or add --role-arn <that-role-arn> when your identity may assume it.
kubectl get nodes
```

Terraform provisions infrastructure only. The [GitLab deployment pipeline](../deploy/README.md) deploys application workloads using the Helm chart and Bash scripts. Application secrets, databases, TLS ingress and persistent storage require separate setup. EKS nodes have pull access; workloads do not automatically receive AWS API credentials. The basic cluster uses EKS bootstrap networking components; managed add-on lifecycle and workload IAM can be added when needed.

## Costs and teardown

EKS, EC2 nodes, NAT gateway, public IPv4, logs, storage and data transfer incur charges. One NAT gateway reduces fixed costs but creates a single-AZ dependency and may incur cross-AZ data charges. For production availability, consider one NAT gateway per AZ.

Remove Kubernetes-created load balancers and volumes before `terraform destroy`. ECR repositories must be emptied deliberately before deletion because `force_delete` is false. The backend bucket is managed separately and remains protected. Review the plan before applying or destroying; no AWS resources are created by formatting or validation.
