# MOVIE MAGIC — AWS Infrastructure & Deployment Guide

## Included Templates

- [cloudformation-template.yaml](cloudformation-template.yaml) — Provisions all **12 Amazon DynamoDB tables** (with GSIs and TTL), **5 Amazon SNS topics**, **Amazon S3 media bucket**, **CloudWatch LogGroup & 5xx Error Alarm**, and a **least-privilege IAM Role**.
- [iam-policy-least-privilege.json](iam-policy-least-privilege.json) — Least-privilege IAM policy for the Spring Boot workload (scoped to `MovieMagic_*` DynamoDB tables, `moviemagic-*` SNS topics, S3 media prefixes, CloudWatch metrics/logs, and `moviemagic/*` Secrets Manager keys).

## Deployment Steps (AWS Cloud)

1. **Deploy AWS Resources via CloudFormation**:
   ```powershell
   aws cloudformation deploy `
     --template-file infrastructure/cloudformation-template.yaml `
     --stack-name moviemagic-prod `
     --parameter-overrides EnvironmentName=prod TablePrefix=MovieMagic_ `
     --capabilities CAPABILITY_NAMED_IAM
   ```
2. **Store Runtime Secrets in AWS Secrets Manager** (`moviemagic/prod/secrets`):
   - `JWT_SECRET`
   - `RAZORPAY_KEY_ID` (`rzp_test_*`)
   - `RAZORPAY_KEY_SECRET`
   - `RAZORPAY_WEBHOOK_SECRET`
3. **Run Backend on AWS ECS / Elastic Beanstalk**:
   - Attach `BackendWorkloadRole` (`moviemagic-prod-backend-role`) via IAM Instance Profile / ECS Task Role (never embed AWS access keys in frontend or Git).
   - Set `SPRING_PROFILES_ACTIVE=aws`, `AWS_REGION=ap-south-1`, `S3_MEDIA_BUCKET=...`, and SNS topic ARNs from stack outputs.
4. **Deploy Static Frontend to Amazon S3 + CloudFront**:
   - Upload `frontend/` contents to a static S3 bucket behind CloudFront.
   - Set `window.__MOVIE_MAGIC_API_BASE__` (or reverse-proxy `/api/v1/*` via CloudFront behavior to the backend load balancer).
5. **Local DynamoDB Testing (Optional)**:
   ```powershell
   # With DynamoDB Local listening on port 8000:
   $env:AWS_DYNAMODB_ENABLED="true"
   $env:DYNAMODB_ENDPOINT="http://localhost:8000"
   $env:DYNAMODB_AUTO_CREATE="true"
   mvn -f backend/api/pom.xml spring-boot:run
   ```
