# Staff Schedule - Multi-tenant Staff Scheduling Web App

A mobile-friendly multi-tenant staff scheduling web application built with AWS serverless architecture. Each company can authenticate, admins can manage users, users can view all schedules, and users can edit only their own hours with week-lock enforcement.

## Architecture

- **Frontend**: Mobile-first web application (static files)
- **Backend**: Quarkus Java Lambda with REST APIs
- **Persistence**: S3 with versioning and data migration
- **Infrastructure**: AWS API Gateway + Lambda + S3
- **Deployment**: AWS SAM with environment-specific configurations

## Repository Layout

```
├── frontend/                 # Mobile-first web application
│   ├── src/                 # Source files
│   ├── dist/                # Built output
│   └── package.json         # Frontend dependencies
├── backend/                  # Quarkus Java Lambda
│   ├── src/                 # Java source code
│   ├── target/              # Built JAR
│   └── pom.xml              # Maven configuration
├── infra/                    # Infrastructure as code
│   ├── template.yaml        # SAM template
│   ├── samconfig.toml       # Environment configurations
│   └── scripts/             # Deployment and utility scripts
└── .env.example              # Environment variables template
```

## Prerequisites

### Required Tools
- **Node.js** 20+ (for frontend)
- **Java 17** (for backend)
- **Maven 3.9+** (for backend build)
- **AWS CLI v2** (for deployment)
- **AWS SAM CLI** (for infrastructure deployment)

### AWS Setup
```bash
# Configure AWS credentials
aws configure
# OR use AWS profiles
aws configure --profile staff-schedule

# Verify credentials
aws sts get-caller-identity
```

## Quick Start

### 1. Clone and Setup
```bash
git clone <repository-url>
cd staff-schedule

# Copy environment template
cp .env.example .env
# Edit .env with your configuration
```

### 2. Local Development
```bash
# Backend (in separate terminal)
cd backend
./mvnw quarkus:dev

# Frontend (in separate terminal)
cd frontend
npm ci
npm run dev
```

### 3. Build and Test
```bash
# Backend tests and build
cd backend
./mvnw test
./mvnw package

# Frontend build
cd frontend
npm run build

# Infrastructure validation
cd infra
./scripts/validate.sh
```

### 4. Deploy to AWS
```bash
# Deploy to dev environment
cd infra
./scripts/deploy.sh dev us-east-1

# Run smoke tests
./scripts/smoke-test.sh <API_URL_FROM_DEPLOYMENT>
```

## Environment Configuration

### Local Development
Copy `.env.example` to `.env` and configure:

```bash
# AWS Configuration
AWS_PROFILE=staff-schedule
AWS_REGION=us-east-1

# Local Development
QUARKUS_PROFILE=local
STAFFSCHEDULE_PERSISTENCE_PROVIDER=memory
STAFFSCHEDULE_API_BASE_URL=http://localhost:8080

# Frontend
VITE_API_BASE_URL=http://localhost:8080
```

### AWS Environments
The application supports three environments:

#### **Dev Environment**
- Stack: `staff-schedule-dev`
- API Stage: `dev`
- Auto-confirmed deployments
- Ideal for development and testing

#### **Staging Environment**
- Stack: `staff-schedule-staging`
- API Stage: `staging`
- Change set confirmation required
- Pre-production validation

#### **Production Environment**
- Stack: `staff-schedule-prod`
- API Stage: `prod`
- Manual confirmation required
- Full production deployment

## Deployment Procedures

### Automated Deployment
```bash
# Deploy to specific environment
./scripts/deploy.sh [dev|staging|prod] [region] [additional-options]

# Examples:
./scripts/deploy.sh dev us-east-1
./scripts/deploy.sh staging us-east-1 --no-fail-on-empty-changeset
./scripts/deploy.sh prod us-east-1
```

### Manual Deployment Steps
```bash
# 1. Build backend
cd backend
./mvnw clean package -DskipTests

# 2. Build frontend
cd ../frontend
npm ci && npm run build

# 3. Deploy infrastructure
cd ../infra
sam build --config-env [dev|staging|prod]
sam deploy --config-env [dev|staging|prod]

# 4. Get outputs
sam list stack-outputs --stack-name staff-schedule-[env]
```

### Environment Variables in AWS
The SAM template automatically configures these environment variables:

```yaml
Environment:
  Variables:
    S3_BUCKET_NAME: !Ref StaffScheduleBucket
    QUARKUS_PROFILE: aws
```

Backend application.properties maps these:
```properties
%aws.staffschedule.persistence.provider=s3
%aws.staffschedule.persistence.s3.bucket=${S3_BUCKET_NAME}
%aws.staffschedule.persistence.s3.region=${AWS_DEFAULT_REGION:us-east-1}
```

## Testing and Verification

### Local Testing
```bash
# Backend tests (skip Docker-dependent tests)
cd backend
./mvnw test -DskipTests=false

# Frontend build verification
cd frontend
npm run build

# Infrastructure validation
cd infra
./scripts/validate.sh
```

### Deployment Testing
```bash
# Smoke test deployed API
./scripts/smoke-test.sh <API_BASE_URL>

# Manual API testing
curl <API_BASE_URL>/health
curl -X POST <API_BASE_URL>/auth/login \
  -H "Content-Type: application/json" \
  -d '{"companyId":"bootstrap-company","username":"admin","password":"admin123"}'
```

### Test Data
The application automatically bootstraps test data:
- **Company**: `bootstrap-company`
- **Admin User**: `admin` / `admin123`
- **Regular User**: `user` / `user123`

## Frontend Configuration

### Local Development
Frontend automatically connects to `http://localhost:8080` for API calls.

### Deployed Frontend
Configure the API base URL:
```bash
# Method 1: Environment variable (recommended)
export VITE_API_BASE_URL=<API_BASE_URL>

# Method 2: Window global (before script loads)
window.__STAFF_SCHEDULE_API_BASE__ = <API_BASE_URL>;
```

## API Documentation

Once deployed, access:
- **Swagger UI**: `<API_BASE_URL>/q/swagger-ui`
- **OpenAPI Spec**: `<API_BASE_URL>/q/openapi`
- **Health Check**: `<API_BASE_URL>/health`

## Monitoring and Troubleshooting

### AWS Monitoring
- **CloudWatch Logs**: Lambda function logs
- **CloudWatch Metrics**: API Gateway and Lambda metrics
- **X-Ray Tracing**: Request tracing (enabled in template)

### Common Issues

#### 1. Deployment Fails - IAM Permissions
```bash
# Ensure AWS credentials have sufficient permissions
aws sts get-caller-identity
# Check for required permissions: Lambda, API Gateway, S3, CloudFormation
```

#### 2. API Returns 500 Errors
```bash
# Check CloudWatch logs
aws logs describe-log-groups --log-group-name-prefix /aws/lambda/staff-schedule
aws logs tail /aws/lambda/staff-schedule-[env] --follow
```

#### 3. S3 Access Issues
```bash
# Verify S3 bucket policy and Lambda permissions
sam list stack-outputs --stack-name staff-schedule-[env]
# Check that Lambda has S3CrudPolicy for the bucket
```

#### 4. Frontend Cannot Connect to API
```bash
# Verify CORS configuration in template.yaml
# Check API Gateway deployment stage
# Test API directly with curl
```

### Health Check Endpoints
- **Backend Health**: `GET /health`
- **Frontend Health**: Check browser console for API errors

## Rollback Procedures

### Infrastructure Rollback
```bash
# 1. Identify previous successful deployment
aws cloudformation describe-stack-events --stack-name staff-schedule-[env]

# 2. Rollback to previous template version
git checkout <previous-commit-hash>
cd infra
sam deploy --config-env [env]

# 3. Restore S3 data if needed (versioning enabled)
aws s3 list-object-versions --bucket <bucket-name>
aws s3 get-object --bucket <bucket-name> --key <key> --version-id <version-id>
```

### Application Rollback
```bash
# 1. Revert code
git checkout <previous-commit-hash>

# 2. Rebuild and redeploy
cd backend && ./mvnw clean package -DskipTests
cd ../frontend && npm run build
cd ../infra && ./scripts/deploy.sh [env]
```

## Security Considerations

- **Authentication**: Company-scoped credentials with JWT tokens
- **Authorization**: Role-based access control (admin vs user)
- **Tenant Isolation**: Data access scoped by company ID
- **CORS**: Configured for specific origins in production
- **S3 Security**: Versioning enabled, no public access

## Performance and Scaling

- **Lambda**: 512MB memory, 15s timeout (configurable)
- **API Gateway**: Default quotas, can request increases
- **S3**: Unlimited storage with versioning
- **CloudFront**: Can be added for frontend CDN

## Support and Maintenance

### Regular Maintenance
- Monitor CloudWatch logs and metrics
- Update dependencies (Node.js, Java, Maven)
- Review IAM policies and permissions
- Test disaster recovery procedures

### Getting Help
- Check CloudWatch logs for errors
- Review API Gateway access logs
- Verify S3 bucket contents and permissions
- Test with smoke test script

## Development Workflow

### Feature Development
```bash
# 1. Create feature branch
git checkout -b feature/new-feature

# 2. Develop and test locally
# Backend: ./mvnw quarkus:dev
# Frontend: npm run dev

# 3. Run tests
./mvnw test
npm run build

# 4. Deploy to dev for integration testing
./scripts/deploy.sh dev us-east-1
./scripts/smoke-test.sh <DEV_API_URL>

# 5. Deploy to staging for UAT
./scripts/deploy.sh staging us-east-1

# 6. Production deployment
./scripts/deploy.sh prod us-east-1
```

### Hotfix Procedure
```bash
# 1. Create hotfix branch from production
git checkout -b hotfix/critical-fix production

# 2. Apply fix and test
# 3. Deploy to staging for validation
./scripts/deploy.sh staging us-east-1

# 4. Deploy to production
./scripts/deploy.sh prod us-east-1

# 5. Merge back to main
git checkout main
git merge hotfix/critical-fix
```

---

**Last Updated**: 2026-02-11
**Version**: 1.0.0