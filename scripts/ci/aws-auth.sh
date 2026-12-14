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
trap 'rm -f "$AWS_WEB_IDENTITY_TOKEN_FILE"' EXIT
printf '%s' "$GITLAB_OIDC_TOKEN" > "$AWS_WEB_IDENTITY_TOKEN_FILE"
export AWS_ROLE_SESSION_NAME="gitlab-${CI_PROJECT_ID}-${CI_JOB_ID}"
unset AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY AWS_SESSION_TOKEN
if aws sts get-caller-identity --query Arn --output text; then
  :
else
  auth_status=$?
  cat >&2 <<'EOF'
AWS OIDC authentication failed before infrastructure provisioning.
For InvalidIdentityToken, verify the IAM OIDC provider URL matches the GitLab
token issuer and its audience list includes sts.amazonaws.com. Check token
expiry and the issuer's public discovery/JWKS endpoints if those settings match.
Also verify the role trusts that provider and this project's default-branch sub.
See deploy/README.md: Troubleshooting AWS OIDC authentication.
Do not print or copy GITLAB_OIDC_TOKEN into logs or CI/CD variables.
EOF
  exit "$auth_status"
fi
