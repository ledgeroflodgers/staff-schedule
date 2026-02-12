# inssructions 

API Endpoint: https://e5xuq3xot7.execute-api.us-east-1.amazonaws.com/dev
S3 Bucket: staff-schedule-dev-staffschedulebucket-it4wfthl3jxr

# Test the health endpoint
curl https://e5xuq3xot7.execute-api.us-east-1.amazonaws.com/dev/health

# Run smoke tests
make smoke-test API_URL=https://e5xuq3xot7.execute-api.us-east-1.amazonaws.com/dev

# Initial setup
make setup

# Deploy to development (no confirmation needed)
make deploy-dev

# Deploy to staging (with confirmation)
make deploy-staging

# Deploy to production (with extra confirmation)
make deploy-prod


Manual Deployment Steps
Build all components:
make build

Deploy to specific environment:

# Development
cd infra && sam deploy --config-file samconfig.toml --config-env dev --region us-east-1

# Staging
cd infra && sam deploy --config-file samconfig.toml --config-env staging --region us-east-1

# Production
cd infra && sam deploy --config-file samconfig.toml --config-env prod --region us-east-1

Post-Deployment
After deployment, configure and test:
# Set API URL from deployment output
export API_URL="https://your-api.execute-api.us-east-1.amazonaws.com/dev"

# Run smoke tests
make smoke-test API_URL=$API_URL
