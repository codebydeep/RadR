#!/usr/bin/env bash
set -euo pipefail
if [ -z "${AWS_DEFAULT_REGION:-}" ]; then
  echo "AWS_DEFAULT_REGION is required" >&2
  exit 1
fi

if [ -z "${EKS_CLUSTER_NAME:-}" ]; then
  echo "EKS_CLUSTER_NAME is required" >&2
  exit 1
fi

if [ -z "${ECR_REGISTRY:-}" ]; then
  echo "ECR_REGISTRY is required" >&2
  exit 1
fi

if [ -z "${ECR_REPOSITORY_PREFIX:-}" ]; then
  echo "ECR_REPOSITORY_PREFIX is required" >&2
  exit 1
fi

if [ -z "${CI_COMMIT_SHA:-}" ]; then
  echo "CI_COMMIT_SHA is required" >&2
  exit 1
fi

KUBE_NAMESPACE="${KUBE_NAMESPACE:-radr}"
HELM_RELEASE="${HELM_RELEASE:-radr}"
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export KUBECONFIG
KUBECONFIG="$(mktemp)"
trap 'rm -f "$KUBECONFIG"' EXIT
aws eks update-kubeconfig --region "$AWS_DEFAULT_REGION" --name "$EKS_CLUSTER_NAME" --kubeconfig "$KUBECONFIG"
# The namespace and runtime Secret are provisioned once by an administrator.
kubectl -n "$KUBE_NAMESPACE" get secret radr-runtime >/dev/null
for key in DB_URL DB_USERNAME DB_PASSWORD NOTIFICATION_DB_URL NOTIFICATION_DB_USERNAME NOTIFICATION_DB_PASSWORD SERVICE_API_KEY SMTP_HOST; do
  if [[ -z "$(kubectl -n "$KUBE_NAMESPACE" get secret radr-runtime -o "jsonpath={.data.$key}")" ]]; then
    echo "radr-runtime is missing required key: $key" >&2
    exit 1
  fi
done
echo "Checking the Helm chart"
helm lint "$root/deploy/helm/radr" \
  --set-string "image.registry=$ECR_REGISTRY" \
  --set-string "image.prefix=$ECR_REPOSITORY_PREFIX" \
  --set-string "image.tag=$CI_COMMIT_SHA"

echo "Deploying commit $CI_COMMIT_SHA to $EKS_CLUSTER_NAME"
helm upgrade --install "$HELM_RELEASE" "$root/deploy/helm/radr" \
  --namespace "$KUBE_NAMESPACE" \
  --set-string "image.registry=$ECR_REGISTRY" \
  --set-string "image.prefix=$ECR_REPOSITORY_PREFIX" \
  --set-string "image.tag=$CI_COMMIT_SHA" \
  --atomic \
  --wait \
  --timeout 10m \
  --history-max 10
