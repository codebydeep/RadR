#!/bin/sh
set -eu
if [ -z "${SERVICE:-}" ]; then
  echo "SERVICE is required" >&2
  exit 1
fi

if [ -z "${CI_COMMIT_SHA:-}" ]; then
  echo "CI_COMMIT_SHA is required" >&2
  exit 1
fi

case "$SERVICE" in
  frontend)
    context=frontend
    dockerfile=frontend/Dockerfile
    ;;
  api-gateway)
    context=backend/api-gateway
    dockerfile=backend/api-gateway/Dockerfile
    ;;
  job-service|fetcher-service|notification-service)
    context=.
    dockerfile="backend/$SERVICE/Dockerfile"
    ;;
  *)
    echo "Unknown service: $SERVICE" >&2
    exit 1
    ;;
esac
mkdir -p images
echo "Building $SERVICE"
docker build --pull -f "$dockerfile" -t "radr/$SERVICE:$CI_COMMIT_SHA" "$context"
docker save -o "images/$SERVICE.tar" "radr/$SERVICE:$CI_COMMIT_SHA"
