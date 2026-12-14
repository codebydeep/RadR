#!/bin/sh
# Source this file so the AWS SDK credential settings remain in the job shell.
set -eu
if [ -z "${AWS_ROLE_ARN:-}" ]; then
  echo "Set the protected GitLab AWS_ROLE_ARN variable" >&2
  exit 1
fi

if [ -z "${GITLAB_OIDC_TOKEN:-}" ]; then
  echo "GitLab OIDC token is required" >&2
  exit 1
fi

umask 077
export AWS_WEB_IDENTITY_TOKEN_FILE="$(mktemp)"
printf '%s' "$GITLAB_OIDC_TOKEN" > "$AWS_WEB_IDENTITY_TOKEN_FILE"
export AWS_ROLE_SESSION_NAME="gitlab-${CI_PROJECT_ID}-${CI_JOB_ID}"
unset AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY AWS_SESSION_TOKEN
aws sts get-caller-identity --query Arn --output text
trap 'rm -f "$AWS_WEB_IDENTITY_TOKEN_FILE"' EXIT
