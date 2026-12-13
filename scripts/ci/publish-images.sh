#!/usr/bin/env bash
set -euo pipefail
: "${ECR_REGISTRY:?Set account-id.dkr.ecr.region.amazonaws.com}"
: "${ECR_REPOSITORY_PREFIX:?}"
: "${CI_COMMIT_SHA:?}"
: "${AWS_DEFAULT_REGION:?}"
aws ecr get-login-password --region "$AWS_DEFAULT_REGION" |
  docker login --username AWS --password-stdin "$ECR_REGISTRY"
trap 'docker logout "$ECR_REGISTRY" >/dev/null' EXIT
for service in frontend api-gateway job-service fetcher-service notification-service; do
  docker load -i "images/$service.tar"
  image="$ECR_REGISTRY/$ECR_REPOSITORY_PREFIX/$service:$CI_COMMIT_SHA"
  docker tag "radr/$service:$CI_COMMIT_SHA" "$image"
  docker push "$image"
done
