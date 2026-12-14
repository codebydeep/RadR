# GitLab to EKS deployment

The pipeline tests the app and validates Terraform/Helm, runs SonarQube,
Snyk and OWASP gates, applies Terraform using Bash, builds five images,
pushes SHA tags to ECR, scans those exact images with Trivy, then runs
`scripts/deploy.sh` to deploy with Helm. HIGH/CRITICAL Trivy findings block
deployment. Merge requests build and scan image archives without AWS credentials.
Only a protected default branch provisions infrastructure or deploys.

## One-time setup

1. Follow [infra bootstrap instructions](../infra/README.md) to create the S3
   state bucket. Do not bootstrap this bucket inside the application pipeline.
2. Configure an AWS IAM role trusted by GitLab OIDC, audience `sts.amazonaws.com`,
   restricted to this project's protected default branch. Set its ARN in the
   protected GitLab variable `AWS_ROLE_ARN`. Grant infrastructure provisioning,
   state bucket/lockfile access, ECR push/pull and `eks:DescribeCluster` permissions.
   No static AWS keys are needed.
3. Add protected GitLab **file** variables `TF_BACKEND_CONFIG` (contents of
   `infra/backend.hcl.example`, filled in) and `TF_VAR_FILE` (contents of
   `infra/terraform.tfvars.example`, filled in). The Terraform job automatically
   applies its saved plan on default-branch runs. Review infrastructure changes
   through merge requests before merging. Plans and state are never artifacts.
4. Set `cluster_admin_role_arn` in the tfvars file to the CI role (or configure
   a separate EKS access entry for it). Include the runner's fixed outbound CIDR
   in `cluster_public_access_cidrs`, or run the runner within the VPC. This role
   must have Kubernetes authorization as well as AWS IAM permissions.
5. Configure SonarQube Cloud variables `SONAR_PROJECT_KEY`, `SONAR_ORGANIZATION`, masked `SONAR_TOKEN`,
   masked `SNYK_TOKEN`, and masked `NVD_API_KEY`. Leave `SONAR_HOST_URL` unset
   for the current Cloud scanner. For US-hosted Cloud projects, also set
   `SONAR_REGION=us`; EU projects use the default region. MR scans require their own
   appropriately scoped tokens; protected variables are unavailable to ordinary
   MR pipelines. Do not expose tokens to untrusted fork pipelines.
6. Use a Docker executor runner with privileged Docker-in-Docker and the shared
   `/certs/client` volume for TLS. Keep production credentials on trusted runners.

## First deployment prerequisites

After the infrastructure job creates the cluster, an administrator must create
the namespace and runtime secret before the deploy job runs:

```bash
aws eks update-kubeconfig --region ap-south-1 --name radr-eks
kubectl create namespace radr
kubectl -n radr create secret generic radr-runtime --from-env-file=/secure/path/runtime.env
```

Provide these keys in the private env file: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
`NOTIFICATION_DB_URL`, `NOTIFICATION_DB_USERNAME`, `NOTIFICATION_DB_PASSWORD`,
`SERVICE_API_KEY`, and `SMTP_HOST`. Also set the SMTP authentication/TLS settings
required by your mail provider. Use JDBC MySQL URLs and databases reachable from
the EKS private subnets; this stack does not create application databases or SMTP.
Never commit the env file. Retry the deploy job after completing this setup.

The chart runs one replica per service with Recreate updates because Core uses
in-memory sessions and a single reminder scheduler. Updates can interrupt service.
Helm waits for readiness and rolls back failed releases. The frontend is private
by default; verify it with `kubectl -n radr port-forward svc/frontend 3000:80`.
Configure a TLS ingress and secure cookies before public exposure. The chart is
the only release allowed to own these service names within its namespace.

Deployment settings (region, cluster and ECR location) come from Terraform outputs
through the non-secret `infra.env` artifact, so they match the provisioned stack.
Namespace and Helm release default to `radr` and can be set with `KUBE_NAMESPACE`
and `HELM_RELEASE`. ECR tags are immutable: rerunning a successful publish for the
same commit will fail; reuse the completed publish job and retry scan/deploy jobs.
