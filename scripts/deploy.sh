#!/usr/bin/env bash
set -euo pipefail
: "${AWS_DEFAULT_REGION:?}"
: "${EKS_CLUSTER_NAME:?}"
: "${ECR_REGISTRY:?}"
: "${ECR_REPOSITORY_PREFIX:?}"
: "${CI_COMMIT_SHA:?}"
: "${KUBE_NAMESPACE:=radr}"
: "${HELM_RELEASE:=radr}"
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
helm lint "$root/deploy/helm/radr" --set-string "image.registry=$ECR_REGISTRY,image.prefix=$ECR_REPOSITORY_PREFIX,image.tag=$CI_COMMIT_SHA"
helm upgrade --install "$HELM_RELEASE" "$root/deploy/helm/radr" \
  --namespace "$KUBE_NAMESPACE" \
  --set-string "image.registry=$ECR_REGISTRY,image.prefix=$ECR_REPOSITORY_PREFIX,image.tag=$CI_COMMIT_SHA" \
  --atomic --wait --timeout 10m --history-max 10
