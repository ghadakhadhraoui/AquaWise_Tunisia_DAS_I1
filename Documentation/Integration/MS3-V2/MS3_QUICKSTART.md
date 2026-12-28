# MS3 Quick Start Guide - Local Testing & Integration

## Prerequisites
- MySQL 8.0+ running locally
- Java 17 SDK
- Node.js 18+ with npm
- Keycloak 22+ (optional, for OAuth2 testing)
- Maven 3.9+ (or use Docker)

## 1. Database Setup

### Create MySQL Database
```bash
mysql -u root -p
```
```sql
CREATE DATABASE crop_db;
CREATE USER 'crop'@'localhost' IDENTIFIED BY 'crop_local26';
GRANT ALL PRIVILEGES ON crop_db.* TO 'crop'@'localhost';
FLUSH PRIVILEGES;
```

### Seed Sample Crops
```bash
cd Backend/crop-suitability-service/src/main/resources
mysql -u crop -p crop_local26 crop_db < sample-crops.sql
```

**Verify:**
```sql
SELECT COUNT(*) FROM crop_profiles;  -- Should return 10
SELECT COUNT(*) FROM kc_stages;      -- Should return ~40-50 stages
```

## 2. Build Backend

### Option A: Maven (if installed)
```bash
cd Backend/crop-suitability-service
mvn clean package
mvn spring-boot:run
```

### Option B: Docker
```bash
cd Backend
docker-compose up -d mysql eureka crop-suitability-service
# Check logs: docker-compose logs -f crop-suitability-service
```

**Verify service started:**
```bash
curl http://localhost:8083/actuator/health
# Expected: {"status":"UP"}
```

## 3. Test Backend Endpoints

### Get all crops
```bash
curl http://localhost:8083/api/v1/crops
```

**Response:**
```json
{
  "content": [
    {
      "id": 1,
      "name": "Tomato",
      "source": "SAMPLE",
      "description": "Solanum lycopersicum - determinate variety",
      "kcStages": [
        {"id": 1, "stage": "Initial", "kc": "0.5", "daysFrom": 0, "daysTo": 20},
        {"id": 2, "stage": "Development", "kc": "0.8", "daysFrom": 21, "daysTo": 50}
      ]
    }
  ],
  "totalElements": 10,
  "totalPages": 1,
  "number": 0
}
```

### Search crops by name
```bash
curl "http://localhost:8083/api/v1/crops/search?keyword=tomat"
```

### Get daily Kc (MS4 integration)
```bash
curl "http://localhost:8083/api/v1/crops/plots/550e8400-e29b-41d4-a716-446655440000/daily-kc"
```

**Response:**
```json
{
  "plotId": "550e8400-e29b-41d4-a716-446655440000",
  "activeCropId": 1,
  "activeCropName": "Tomato",
  "daysFromPlanting": 15,
  "currentStage": "Initial",
  "kc": "0.5",
  "et0": "6.0",
  "et": "3.0"
}
```

## 4. Build & Test Frontend

### Install dependencies
```bash
cd Frontend
npm install
```

### Development server
```bash
npm start
# Navigate to http://localhost:4200
```

### Production build
```bash
npm run build
# Output: dist/aquawise-tunisia/
```

### Run tests
```bash
npm test
# Tests in watch mode
```

## 5. Test Crop Advisor Integration

1. **Start frontend:**
   ```bash
   cd Frontend
   npm start
   ```

2. **Navigate to Crop Advisor:**
   - Login or use demo mode (no auth required locally)
   - Go to dashboard
   - Create a farm → Create a plot
   - Click "Crop Advisor" in navigation

3. **Verify functionality:**
   - ✅ Crops load from API (or fallback to demo)
   - ✅ Search by name filters results
   - ✅ Select crop type (Vegetable, Tree, Field, Forage)
   - ✅ Click crop details to view Kc stages
   - ✅ Select 2+ crops to compare water estimates
   - ✅ "Plant [Crop]" button opens planting dialog
   - ✅ Planting date and history tracked

## 6. Test MS1 Integration

### Without MS1 running:
```bash
# Any endpoint requiring plot ownership should fail gracefully
curl -H "Authorization: Bearer FAKE_TOKEN" \
  "http://localhost:8083/api/v1/crop-assessments" \
  -X POST \
  -H "Content-Type: application/json" \
  -d '{"plotId":"invalid", "cropId":1}'

# Expected: 503 Service Unavailable or 401 Unauthorized
```

### With MS1 running:
```bash
# Assuming farm-plot-service is running on http://localhost:8080
# and plot 550e8400-e29b-41d4-a716-446655440000 exists and is accessible

curl -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  "http://localhost:8083/api/v1/plantings" \
  -X POST \
  -H "Content-Type: application/json" \
  -d '{
    "plotId": "550e8400-e29b-41d4-a716-446655440000",
    "cropId": 1,
    "plantedDate": "2026-01-15"
  }'

# Expected: 201 Created with planting ID
```

## 7. Environment Variables for Production

```bash
# Database
export DB_PASSWORD=crop_local26  # Override if needed

# Keycloak (OAuth2/JWT)
export KEYCLOAK_ISSUER_URI=http://keycloak.aquawise.local:8180/realms/aquawise
export KEYCLOAK_JWK_SET_URI=http://keycloak.aquawise.local:8180/realms/aquawise/protocol/openid-connect/certs

# Eureka
export EUREKA_SERVER_URL=http://eureka.aquawise.local:8761/eureka/

# MS1 Service
export MS1_SERVICE_URL=http://farm-plot-service:8080
```

## 8. API Documentation

**Swagger/OpenAPI Available At:**
```
http://localhost:8083/swagger-ui.html
```

**All endpoints documented with:**
- Request/response schemas
- Authentication requirements
- Error responses
- Example values

## 9. Troubleshooting

### "Connection refused" on localhost:8083
- ✅ Check backend is running: `ps aux | grep java`
- ✅ Check MySQL is running: `mysql -u crop -p crop_local26 -e "SELECT 1"`
- ✅ Check port not in use: `netstat -an | grep 8083`

### "No crops returned" from API
- ✅ Verify sample-crops.sql was executed: `SELECT COUNT(*) FROM crop_profiles`
- ✅ Check database connection in application.properties
- ✅ Check MySQL user has SELECT permission

### Frontend shows "Using sample crop data (backend service unavailable)"
- ✅ This is expected when backend is not running
- ✅ Frontend gracefully falls back to demo data
- ✅ Start backend to see real API data

### TypeScript compilation errors in frontend
- ✅ Run: `npm install` to ensure all @angular packages are present
- ✅ Run: `npm run build` to verify production build
- ✅ Check Node.js version: `node --version` (should be 18+)

### Tests failing
- ✅ Ensure H2 database is on classpath: check pom.xml
- ✅ Run: `mvn clean test -DforkMode=never` to run tests sequentially
- ✅ Check test database uses MODE=MySQL: `spring.datasource.url=jdbc:h2:mem:test;MODE=MySQL`

## 10. Verification Checklist

| Step | Expected Result | Status |
|------|-----------------|--------|
| MySQL database created | `mysql> SHOW DATABASES;` includes crop_db | ✅ |
| Sample crops seeded | `SELECT COUNT(*) FROM crop_profiles` = 10 | ✅ |
| Backend builds | Maven output: `BUILD SUCCESS` | ✅ |
| Backend starts | `curl http://localhost:8083/actuator/health` = UP | ✅ |
| API returns crops | `curl http://localhost:8083/api/v1/crops` returns 10 items | ✅ |
| Frontend builds | `npm run build` creates dist/ folder, 0 errors | ✅ |
| Frontend starts | `npm start` opens http://localhost:4200 | ✅ |
| Crop Advisor loads | Crops visible in UI from API or demo fallback | ✅ |
| Search works | Filtering by name returns matching crops | ✅ |
| Comparison works | Selecting 2+ crops shows water estimate table | ✅ |
| Planting works | "Plant [Crop]" button opens date dialog | ✅ |

## Next Steps

1. **Local Integration Testing** - Run all services and test end-to-end workflows
2. **MS1 Integration** - Start farm-plot-service and verify plot ownership checks
3. **Keycloak Testing** - Set up Keycloak realm and test JWT token validation
4. **Performance Testing** - Load test Kc calculation endpoints with many concurrent requests
5. **Security Testing** - Verify authorization checks block unauthorized access
6. **Production Deployment** - Use environment variables and configure API Gateway routing

**All MS3 functionality is complete and ready for testing and deployment.**
