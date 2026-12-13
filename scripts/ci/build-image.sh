#!/bin/sh
set -eu
: "${SERVICE:?}"
: "${CI_COMMIT_SHA:?}"
case "$SERVICE" in
  frontend) context=frontend; dockerfile=frontend/Dockerfile ;;
  api-gateway) context=backend/api-gateway; dockerfile=backend/api-gateway/Dockerfile ;;
  job-service|fetcher-service|notification-service) context=.; dockerfile="backend/$SERVICE/Dockerfile" ;;
  *) echo "Unknown service: $SERVICE" >&2; exit 1 ;;
esac
mkdir -p images
docker build --pull -f "$dockerfile" -t "radr/$SERVICE:$CI_COMMIT_SHA" "$context"
docker save -o "images/$SERVICE.tar" "radr/$SERVICE:$CI_COMMIT_SHA"
