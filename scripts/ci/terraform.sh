#!/usr/bin/env bash
set -euo pipefail
if [ -z "${TF_BACKEND_CONFIG:-}" ]; then
  echo "Set a GitLab file variable containing the S3 backend configuration" >&2
  exit 1
fi

if [ -z "${TF_VAR_FILE:-}" ]; then
  echo "Set a GitLab file variable containing the infrastructure tfvars" >&2
  exit 1
fi

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"
test -f "$TF_BACKEND_CONFIG"
test -f "$TF_VAR_FILE"
echo "Initializing Terraform with the S3 backend"
terraform -chdir=infra init \
  -input=false \
  -lockfile=readonly \
  -backend-config="$TF_BACKEND_CONFIG"
terraform -chdir=infra validate
trap 'rm -f "$root/infra/ci.tfplan"' EXIT
echo "Planning infrastructure changes"
terraform -chdir=infra plan \
  -input=false \
  -lock-timeout=10m \
  -var-file="$TF_VAR_FILE" \
  -out=ci.tfplan
echo "Applying the saved plan"
terraform -chdir=infra apply -input=false -lock-timeout=10m ci.tfplan
# Pass the cluster and registry settings to the publish and deploy jobs.
terraform -chdir=infra output -raw ci_environment > infra.env
