#!/usr/bin/env bash
set -euo pipefail

# Local development setup and run script
# Usage: ./scripts/local-dev.sh [backend|frontend|both]

COMPONENT="${1:-both}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

print_status() {
    echo -e "${BLUE}=== $1 ===${NC}"
}

print_success() {
    echo -e "${GREEN}✅ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}⚠️  $1${NC}"
}

print_error() {
    echo -e "${RED}❌ $1${NC}"
}

# Check prerequisites
check_prerequisites() {
    print_status "Checking Prerequisites"
    
    # Check Node.js
    if ! command -v node &> /dev/null; then
        print_error "Node.js not found. Please install Node.js 20+"
        exit 1
    fi
    
    # Check Java
    if ! command -v java &> /dev/null; then
        print_error "Java not found. Please install Java 17+"
        exit 1
    fi
    
    # Check Maven
    if ! command -v mvn &> /dev/null; then
        print_error "Maven not found. Please install Maven 3.9+"
        exit 1
    fi
    
    print_success "Prerequisites satisfied"
}

# Setup environment
setup_environment() {
    print_status "Setting Up Environment"
    
    # Check if .env exists
    if [[ ! -f "$PROJECT_ROOT/.env" ]]; then
        print_warning ".env file not found, copying from template"
        cp "$PROJECT_ROOT/.env.example" "$PROJECT_ROOT/.env"
        print_warning "Please edit $PROJECT_ROOT/.env with your configuration"
    fi
    
    # Source environment variables
    if [[ -f "$PROJECT_ROOT/.env" ]]; then
        source "$PROJECT_ROOT/.env"
        print_success "Environment variables loaded"
    else
        print_warning "No environment file found, using defaults"
    fi
}

# Setup backend
setup_backend() {
    print_status "Setting Up Backend"
    
    cd "$PROJECT_ROOT/backend"
    
    # Check if Maven wrapper exists
    if [[ ! -f "./mvnw" ]]; then
        print_warning "Maven wrapper not found, using system Maven"
        MVN_CMD="mvn"
    else
        MVN_CMD="./mvnw"
    fi
    
    # Install dependencies
    $MVN_CMD dependency:resolve -q
    print_success "Backend dependencies resolved"
}

# Setup frontend
setup_frontend() {
    print_status "Setting Up Frontend"
    
    cd "$PROJECT_ROOT/frontend"
    
    # Install dependencies
    if [[ ! -d "node_modules" ]]; then
        npm ci
        print_success "Frontend dependencies installed"
    else
        print_success "Frontend dependencies already installed"
    fi
}

# Start backend
start_backend() {
    print_status "Starting Backend Development Server"
    
    cd "$PROJECT_ROOT/backend"
    
    # Set environment variables for local development
    export QUARKUS_PROFILE=${QUARKUS_PROFILE:-local}
    export STAFFSCHEDULE_PERSISTENCE_PROVIDER=${STAFFSCHEDULE_PERSISTENCE_PROVIDER:-memory}
    
    print_warning "Backend starting at http://localhost:8080"
    print_warning "Health endpoint: http://localhost:8080/health"
    print_warning "Press Ctrl+C to stop"
    
    ./mvnw quarkus:dev
}

# Start frontend
start_frontend() {
    print_status "Starting Frontend Development"
    
    cd "$PROJECT_ROOT/frontend"
    
    # Set API base URL
    export VITE_API_BASE_URL=${STAFFSCHEDULE_API_BASE_URL:-http://localhost:8080}
    
    print_warning "Frontend API URL: $VITE_API_BASE_URL"
    print_warning "Run 'npm run build' to create production build"
    
    # The frontend is static, so we'll just show the build command
    npm run build
    print_success "Frontend built in dist/ directory"
    print_warning "Serve dist/ directory with your preferred web server"
    print_warning "Example: python3 -m http.server 3000 --directory dist"
}

# Start both components
start_both() {
    print_status "Starting Full Local Development Environment"
    
    # Start backend in background
    print_warning "Starting backend in background..."
    cd "$PROJECT_ROOT/backend"
    export QUARKUS_PROFILE=${QUARKUS_PROFILE:-local}
    export STAFFSCHEDULE_PERSISTENCE_PROVIDER=${STAFFSCHEDULE_PERSISTENCE_PROVIDER:-memory}
    
    # Start backend in background and capture PID
    ./mvnw quarkus:dev > /tmp/staff-schedule-backend.log 2>&1 &
    BACKEND_PID=$!
    
    # Wait for backend to be ready
    print_warning "Waiting for backend to start..."
    sleep 10
    
    # Check if backend is healthy
    if curl -s -f http://localhost:8080/health > /dev/null 2>&1; then
        print_success "Backend is healthy"
    else
        print_error "Backend failed to start"
        kill $BACKEND_PID 2>/dev/null || true
        exit 1
    fi
    
    # Build frontend
    print_warning "Building frontend..."
    cd "$PROJECT_ROOT/frontend"
    export VITE_API_BASE_URL=${STAFFSCHEDULE_API_BASE_URL:-http://localhost:8080}
    npm run build
    
    print_success "Both components ready!"
    print_warning "Backend running at http://localhost:8080 (PID: $BACKEND_PID)"
    print_warning "Frontend built in dist/ directory"
    print_warning ""
    print_warning "To serve frontend:"
    print_warning "  cd frontend && python3 -m http.server 3000 --directory dist"
    print_warning ""
    print_warning "To stop backend:"
    print_warning "  kill $BACKEND_PID"
    print_warning ""
    print_warning "Backend logs: tail -f /tmp/staff-schedule-backend.log"
    
    # Keep the script running to allow cleanup
    trap 'print_warning "Stopping backend (PID: $BACKEND_PID)..."; kill $BACKEND_PID 2>/dev/null || true; print_success "Cleanup complete"' EXIT
    
    # Show live logs
    print_status "Showing Backend Logs (Ctrl+C to stop)"
    tail -f /tmp/staff-schedule-backend.log &
    LOG_PID=$!
    
    # Wait for interrupt
    wait $BACKEND_PID
}

# Main execution
main() {
    case "$COMPONENT" in
        backend)
            check_prerequisites
            setup_environment
            setup_backend
            start_backend
            ;;
        frontend)
            check_prerequisites
            setup_environment
            setup_frontend
            start_frontend
            ;;
        both)
            check_prerequisites
            setup_environment
            setup_backend
            setup_frontend
            start_both
            ;;
        *)
            print_error "Invalid component: $COMPONENT"
            print_error "Usage: $0 [backend|frontend|both]"
            exit 1
            ;;
    esac
}

# Run main function with all arguments
main "$@"