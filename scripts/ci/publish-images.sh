#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../../infra.env"
if [ -z "${ECR_REGISTRY:-}" ]; then
  echo "Set account-id.dkr.ecr.region.amazonaws.com" >&2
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

if [ -z "${AWS_DEFAULT_REGION:-}" ]; then
  echo "AWS_DEFAULT_REGION is required" >&2
  exit 1
fi

aws ecr get-login-password --region "$AWS_DEFAULT_REGION" |
  docker login --username AWS --password-stdin "$ECR_REGISTRY"
trap 'docker logout "$ECR_REGISTRY" >/dev/null' EXIT
for service in frontend api-gateway job-service fetcher-service notification-service; do
  docker load -i "images/$service.tar"
  image="$ECR_REGISTRY/$ECR_REPOSITORY_PREFIX/$service:$CI_COMMIT_SHA"
  docker tag "radr/$service:$CI_COMMIT_SHA" "$image"
  docker push "$image"
done
