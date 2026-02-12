# Staff Schedule Makefile
# Common development and deployment tasks

.PHONY: help setup test build clean deploy-dev deploy-staging deploy-prod validate smoke-test local-dev

# Default target
help:
	@echo "Staff Schedule Development Commands"
	@echo ""
	@echo "Setup and Configuration:"
	@echo "  setup         - Initial project setup"
	@echo "  clean         - Clean all build artifacts"
	@echo ""
	@echo "Local Development:"
	@echo "  local-dev     - Start backend in dev mode"
	@echo "  test          - Run all tests"
	@echo "  test-backend  - Run backend tests only"
	@echo "  build         - Build all components"
	@echo ""
	@echo "Infrastructure:"
	@echo "  validate      - Validate SAM template"
	@echo "  deploy-dev    - Deploy to dev environment"
	@echo "  deploy-staging - Deploy to staging environment"
	@echo "  deploy-prod   - Deploy to production"
	@echo "  smoke-test    - Run smoke tests against deployed API"
	@echo ""
	@echo "Examples:"
	@echo "  make setup"
	@echo "  make local-dev"
	@echo "  make deploy-dev smoke-test API_URL=https://xxx.execute-api.us-east-1.amazonaws.com/dev"

# Initial setup
setup:
	@echo "Setting up Staff Schedule project..."
	cp .env.example .env
	@echo "✅ Environment template copied to .env - edit as needed"
	cd backend && ./mvnw dependency:resolve
	cd frontend && npm ci
	@echo "✅ Dependencies resolved"

# Clean all build artifacts
clean:
	@echo "Cleaning build artifacts..."
	cd backend && ./mvnw clean
	cd frontend && rm -rf dist node_modules
	cd infra && rm -rf .aws-sam
	@echo "✅ Clean complete"

# Local development (backend in dev mode)
local-dev:
	@echo "Starting backend in development mode..."
	cd backend && ./mvnw quarkus:dev

# Run all tests
test: test-backend build-frontend validate
	@echo "✅ All tests passed"

# Run backend tests only (skip Docker-dependent tests)
test-backend:
	@echo "Running backend tests..."
	cd backend && ./mvnw test -DskipTests=false
	@echo "✅ Backend tests complete"

# Build all components
build: build-backend build-frontend
	@echo "✅ All components built"

build-backend:
	@echo "Building backend..."
	cd backend && ./mvnw clean package -DskipTests
	@echo "✅ Backend built"

build-frontend:
	@echo "Building frontend..."
	cd frontend && npm ci && npm run build
	@echo "✅ Frontend built"

# Validate SAM template
validate:
	@echo "Validating infrastructure template..."
	cd infra && ./scripts/validate.sh
	@echo "✅ Infrastructure validation passed"

# Deploy to development environment
deploy-dev: build
	@echo "Deploying to dev environment..."
	cd infra && ./scripts/deploy.sh dev us-east-1
	@echo "✅ Dev deployment complete"

# Deploy to staging environment
deploy-staging: build
	@echo "Deploying to staging environment..."
	cd infra && ./scripts/deploy.sh staging us-east-1
	@echo "✅ Staging deployment complete"

# Deploy to production environment
deploy-prod: build
	@echo "Deploying to production environment..."
	@echo "⚠️  This will deploy to PRODUCTION - confirm to continue"
	@read -p "Continue? (y/N): " confirm && [ "$$confirm" = "y" ]
	cd infra && ./scripts/deploy.sh prod us-east-1
	@echo "✅ Production deployment complete"

# Smoke test against deployed API
smoke-test:
	@echo "Running smoke tests..."
	@if [ -z "$(API_URL)" ]; then \
		echo "Error: API_URL environment variable not set"; \
		echo "Usage: make smoke-test API_URL=https://xxx.execute-api.us-east-1.amazonaws.com/dev"; \
		exit 1; \
	fi
	cd infra && ./scripts/smoke-test.sh "$(API_URL)"
	@echo "✅ Smoke tests passed"

# Full development workflow
dev-test-deploy: test deploy-dev
	@echo "✅ Development workflow complete"
	@echo "Run 'make smoke-test API_URL=<url>' to test deployment"