#!/usr/bin/env bash
set -euo pipefail

# Enhanced deployment script with environment support
# Usage: ./deploy.sh [environment] [region] [additional-options]
# Environments: dev, staging, prod

ENVIRONMENT="${1:-dev}"
REGION="${2:-us-east-1}"
ADDITIONAL_OPTIONS="${3:-}"

# Validate environment
case "$ENVIRONMENT" in
  dev|staging|prod)
    echo "Deploying to $ENVIRONMENT environment"
    ;;
  *)
    echo "Error: Invalid environment '$ENVIRONMENT'. Use: dev, staging, or prod"
    exit 1
    ;;
esac

# Validate AWS credentials
if ! aws sts get-caller-identity &>/dev/null; then
    echo "Error: AWS credentials not configured or invalid"
    echo "Run: aws configure"
    exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INFRA_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
PROJECT_ROOT="$(cd "${INFRA_DIR}/.." && pwd)"

echo "=== Staff Schedule Deployment ==="
echo "Environment: $ENVIRONMENT"
echo "Region: $REGION"
echo "Project Root: $PROJECT_ROOT"
echo ""

# Build backend
echo "Building backend..."
cd "$PROJECT_ROOT/backend"
if [[ "$ENVIRONMENT" == "prod" ]]; then
    echo "Production deployment - running all tests including Docker integration..."
    ./mvnw -Pinclude-docker-tests clean package
else
    echo "Non-production deployment - skipping Docker-dependent integration tests..."
    ./mvnw clean package
fi

# Build frontend  
echo "Building frontend..."
cd "$PROJECT_ROOT/frontend"
npm ci
npm run build

# Deploy infrastructure
echo "Deploying infrastructure..."
cd "$INFRA_DIR"
sam build --config-file samconfig.toml --config-env "$ENVIRONMENT"

# Deploy with or without confirmation based on environment
if [[ "$ENVIRONMENT" == "prod" ]]; then
    echo "Production deployment detected - requiring confirmation"
    sam deploy \
        --stack-name "staff-schedule-$ENVIRONMENT" \
        --region "$REGION" \
        --resolve-s3 \
        --capabilities CAPABILITY_IAM \
        --parameter-overrides "StageName=$ENVIRONMENT" \
        $ADDITIONAL_OPTIONS
else
    sam deploy \
        --stack-name "staff-schedule-$ENVIRONMENT" \
        --region "$REGION" \
        --resolve-s3 \
        --capabilities CAPABILITY_IAM \
        --no-confirm-changeset \
        --parameter-overrides "StageName=$ENVIRONMENT" \
        $ADDITIONAL_OPTIONS
fi

# Get deployment outputs
echo ""
echo "=== Deployment Complete ==="
API_URL=$(sam list stack-outputs --stack-name "staff-schedule-$ENVIRONMENT" --region "$REGION" --query "[?OutputKey=='ApiBaseUrl'].OutputValue" --output text)
BUCKET_NAME=$(sam list stack-outputs --stack-name "staff-schedule-$ENVIRONMENT" --region "$REGION" --query "[?OutputKey=='StaffScheduleBucketName'].OutputValue" --output text)

echo "API Base URL: $API_URL"
echo "S3 Bucket: $BUCKET_NAME"
echo ""
echo "=== Next Steps ==="
echo "1. Configure frontend: export VITE_API_BASE_URL=\"$API_URL\""
echo "2. Run smoke test: ./scripts/smoke-test.sh \"$API_URL\""
echo "3. Access API health: $API_URL/health"