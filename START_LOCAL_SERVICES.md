# Local Development Services - Startup Guide

This guide provides the exact steps to start all IAM services for local development and testing.

## Prerequisites

- Java 21+ installed
- Node.js 18+ installed  
- Maven installed
- Azure CLI logged in

## Service Architecture

```
┌─────────────────┐
│  Browser :3000  │  React UI
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  BFF :3001      │  Node.js/Express proxy (auto-authenticates with Service Principal)
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  IAM :8080      │  Spring Boot Java backend
└─────────────────┘
```

## Quick Start (Recommended Order)

### Terminal 1: Start IAM Backend

```bash
cd /Users/alokpandey/IAM
pkill -f "spring-boot:run"  # Kill any existing instance
mvn spring-boot:run -Dspring-boot.run.profiles=local > /private/tmp/iam-server.log 2>&1 &

# Wait ~30 seconds for startup, then verify:
sleep 30
curl -s http://localhost:8080/api/health | jq '.'
# Should return: {"service":"IAM Service","version":"0.0.1-SNAPSHOT","status":"UP",...}
```

### Terminal 2: Start BFF (Backend for Frontend)

```bash
cd /Users/alokpandey/alokpandey/iam-admin-ui
pkill -f "node.*server.js"  # Kill any existing instance

# IMPORTANT: Do NOT use nohup - it causes the BFF to crash on the new laptop
# Run directly in the terminal:
node server.js

# You should see:
# BFF server running on http://localhost:3001
# Frontend should connect to: http://localhost:3001/api/iam/*
# IAM service: http://localhost:8080/api
# Tenant: c50e00b9-41aa-4c56-8f61-9b0061617fe3

# Verify in another terminal:
curl -s http://localhost:3001/health | jq '.'
# Should return: {"status":"UP","timestamp":"..."}
```

**⚠️ CRITICAL NOTE:** On the new laptop, the BFF must be run directly (not with `nohup &`). 
Using `nohup` causes it to silently exit after handling requests.

### Terminal 3: Start React UI

```bash
cd /Users/alokpandey/alokpandey/iam-admin-ui
pkill -f "react-scripts start"  # Kill any existing instance

# Start the React development server
npm start

# The UI will automatically open at http://localhost:3000
# Or manually open: http://localhost:3000
```

## Verification Steps

After starting all services, verify they're all running:

```bash
# Check all listening ports
lsof -nP -iTCP -sTCP:LISTEN | grep -E "3000|3001|8080"

# Expected output:
# java      XXXXX ... *:8080 (LISTEN)
# node      XXXXX ... *:3001 (LISTEN)
# node      XXXXX ... *:3000 (LISTEN)

# Test each service
echo "=== Testing IAM Backend ==="
curl -s http://localhost:8080/api/health | jq '{service, status}'

echo "=== Testing BFF ==="
curl -s http://localhost:3001/health | jq '.'
curl -s http://localhost:3001/api/config | jq '{tenantId}'

echo "=== Testing UI ==="
curl -s http://localhost:3000 | grep -o "<title>.*</title>"
```

## Configuration

### BFF Configuration (Hardcoded in server.js)

- **Service Principal Client ID**: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` (PRIME-GROUP)
- **Azure Tenant ID**: `f31dc09f-b3a3-4fe5-92bd-f91499994fc4` (External tenant)
- **IAM Tenant ID**: `c50e00b9-41aa-4c56-8f61-9b0061617fe3` (PRIME-GROUP org)
- **IAM Backend**: `http://localhost:8080/api`

### IAM Backend Configuration

- **Profile**: `local`
- **Config file**: `src/main/resources/application-local.yml`
- **Database**: Configured in application-local.yml

## Troubleshooting

### "Connection refused" errors in UI

**Symptom**: Browser console shows errors like `http://localhost:3001/api/iam/groups net::ERR_CONNECTION_REFUSED`

**Solution**: 
1. Check if BFF is running: `lsof -nP -iTCP:3001 -sTCP:LISTEN`
2. If not running, restart BFF in Terminal 2 (see above)
3. **Do NOT use `nohup node server.js &`** - it crashes silently on the new laptop

### BFF keeps crashing

**Solution**: Run BFF directly in a terminal window, not with `nohup` or background `&`.

### IAM Backend 404 errors

**Solution**: Restart the IAM backend - controller mappings may not have loaded:
```bash
pkill -f "spring-boot:run"
mvn spring-boot:run -Dspring-boot.run.profiles=local > /private/tmp/iam-server.log 2>&1 &
sleep 30
curl http://localhost:8080/api/health
```

### Port already in use

```bash
# Find what's using the port
lsof -nP -iTCP:8080 -sTCP:LISTEN  # or 3000, 3001

# Kill the process
pkill -f "spring-boot:run"   # For port 8080
pkill -f "react-scripts"      # For port 3000  
pkill -f "node.*server.js"    # For port 3001
```

## Logs

- **IAM Backend**: `/private/tmp/iam-server.log`
- **BFF**: Shown in Terminal 2 (or `/private/tmp/bff.log` if backgrounded)
- **UI**: Shown in Terminal 3

## Testing Group Functionality

Once all services are running:

1. Open browser to `http://localhost:3000`
2. The UI will automatically authenticate via the BFF using the PRIME-GROUP service principal
3. Navigate to Groups tab
4. You should see ~12 groups listed
5. Test creating, updating, deleting groups and managing members

## Service Principal Permissions

The BFF uses client ID `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` which has:
- `group.read`, `group.write`, `group.admin` roles in IAM
- Accesses IAM on behalf of the application (not a user)

## Quick Restart Script

Create a file `restart-all.sh`:

```bash
#!/bin/bash
echo "Stopping all services..."
pkill -f "spring-boot:run"
pkill -f "react-scripts"
pkill -f "node.*server.js"
sleep 3

echo "Starting IAM Backend..."
cd /Users/alokpandey/IAM && mvn spring-boot:run -Dspring-boot.run.profiles=local > /private/tmp/iam-server.log 2>&1 &
sleep 30

echo "Starting BFF in background (may need manual restart)..."
cd /Users/alokpandey/alokpandey/iam-admin-ui && node server.js > /private/tmp/bff.log 2>&1 &
sleep 3

echo "Starting React UI..."
cd /Users/alokpandey/alokpandey/iam-admin-ui && npm start &

echo "Done! Check http://localhost:3000"
```

**Note**: The BFF in this script may still crash - prefer manual Terminal 2 approach.

