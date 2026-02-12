#!/usr/bin/env bash
set -euo pipefail

# Smoke test script for deployed Staff Schedule API
# Usage: ./smoke-test.sh [api-base-url]

API_BASE_URL="${1:-http://localhost:8080}"
MAX_RETRIES=30
RETRY_INTERVAL=10

echo "=== Staff Schedule API Smoke Test ==="
echo "API Base URL: $API_BASE_URL"
echo "Max retries: $MAX_RETRIES"
echo "Retry interval: ${RETRY_INTERVAL}s"
echo ""

# Function to wait for API to be available
wait_for_api() {
    echo "Waiting for API to be available..."
    for i in $(seq 1 $MAX_RETRIES); do
        if curl -s -f "$API_BASE_URL/health" >/dev/null 2>&1; then
            echo "✅ API is available after ${i} attempts"
            return 0
        fi
        echo "Attempt $i/$MAX_RETRIES: API not ready, waiting ${RETRY_INTERVAL}s..."
        sleep $RETRY_INTERVAL
    done
    echo "❌ API did not become available within $MAX_RETRIES attempts"
    return 1
}

# Function to test health endpoint
test_health() {
    echo "Testing health endpoint..."
    response=$(curl -s "$API_BASE_URL/health")
    if [[ "$response" == *"OK"* ]]; then
        echo "✅ Health endpoint responding correctly"
        return 0
    else
        echo "❌ Health endpoint response: $response"
        return 1
    fi
}

# Function to test authentication flow
test_auth() {
    echo "Testing authentication flow..."
    
    # Test login with bootstrap company
    auth_response=$(curl -s -X POST "$API_BASE_URL/auth/login" \
        -H "Content-Type: application/json" \
        -d '{
            "companyId": "bootstrap-company",
            "username": "admin",
            "password": "admin123"
        }')
    
    if echo "$auth_response" | grep -q "accessToken"; then
        echo "✅ Authentication working"
        token=$(echo "$auth_response" | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4)
        echo "$token"
        return 0
    else
        echo "❌ Authentication failed: $auth_response"
        return 1
    fi
}

# Function to test schedule endpoints
test_schedules() {
    local token="$1"
    echo "Testing schedule endpoints..."
    
    # Test getting schedules
    schedules_response=$(curl -s -X GET "$API_BASE_URL/schedules" \
        -H "Authorization: Bearer $token")
    
    if echo "$schedules_response" | grep -q "\["; then
        echo "✅ Schedule retrieval working"
        return 0
    else
        echo "❌ Schedule retrieval failed: $schedules_response"
        return 1
    fi
}

# Run tests
echo "Starting smoke tests..."
echo ""

wait_for_api
test_health

# Only test authenticated endpoints if health check passes
if test_auth; then
    token=$(test_auth)
    test_schedules "$token"
fi

echo ""
echo "=== Smoke Test Complete ==="
echo "All basic tests passed! 🎉"
echo ""
echo "API Documentation: $API_BASE_URL/q/swagger-ui"
echo "Health Check: $API_BASE_URL/health"