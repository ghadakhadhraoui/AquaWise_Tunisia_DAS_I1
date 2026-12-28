# MS3 (Crop & Soil Management) Implementation Analysis

**Date:** 2026-12-27  
**Status:** Pre-Implementation Analysis Complete  
**Git Checkpoint:** Initial state captured (commit f786df0)

## 1. CURRENT STATE ASSESSMENT

### 1.1 Backend - Crop Suitability Service (MS3)

**Location:** `Backend/crop-suitability-service/`

**What EXISTS (Fully Implemented):**
- ✅ **CropSuitabilityApplication.java** - Spring Boot app with Feign clients, Eureka, OpenAPI/Swagger, JWT/OAuth2
- ✅ **Data Model (All 4 Entities):**
  - `CropProfile` - Crop catalogue with name, source
  - `KcStage` - Crop coefficient stages (crop_id, stage, kc value)
  - `CropAssessment` - Suitability assessment records
  - `Planting` - Planting records with plot_id, crop_id, owner_sub, plantedOn date
- ✅ **Repositories** - All 4 entities have JpaRepository implementations
- ✅ **API Security** - OAuth2 JWT configured, /hello and /actuator/health endpoints public
- ✅ **MS1 Integration** - FeignClient for `farm-plot-service` with internal endpoint `/internal/plots/{id}/access`
- ✅ **Authorization** - Feign authorization forwarding through request interceptor
- ✅ **Endpoints (Partial):**
  - POST `/api/v1/crops` - Create crop profile
  - POST `/api/v1/crops/{id}/kc-stages` - Add Kc stage
  - GET `/api/v1/crops/{id}/kc-stages/{stage}` - Get specific Kc stage
  - GET `/api/v1/crops` - Catalogue (returns crops with Kc stages)
  - POST `/api/v1/crop-assessments` - Create assessment (calls MS1 for plot ownership)
  - GET `/api/v1/crop-assessments/plots/{plotId}` - Get assessments for plot
  - POST `/api/v1/plantings` - Create planting (calls MS1 for plot ownership)
  - GET `/api/v1/plantings/plots/{plotId}` - Planting history (sorted by date)
  - GET `/api/v1/crops/plots/{plotId}/active` - Get active planting Kc stage

**What is MISSING / INCOMPLETE:**

| Feature | Status | Issue |
|---------|--------|-------|
| **Database Configuration (application.properties)** | ❌ MISSING | No `spring.datasource.*` config - needs MySQL connection for `crop_db` |
| **Daily Kc Calculation Endpoint** | ❌ MISSING | Required by MS4; currently no endpoint returns daily Kc values |
| **Crop Comparison Endpoint** | ❌ MISSING | Frontend needs side-by-side crop comparison data |
| **Crop Search/Filter** | ❌ PARTIAL | Only GET /crops exists; no search, type filter, or pagination |
| **Crop Details Endpoint** | ❌ MISSING | No dedicated endpoint for single crop details with full data |
| **Suitability Assessment Logic** | ❌ INCOMPLETE | Currently always returns "UNKNOWN" or "WARNING"; no actual rule evaluation |
| **Sample Data / Seed Data** | ❌ MISSING | No flyway/liquibase migrations or seed crops |
| **Error Handling** | ⚠️ PARTIAL | FeignException handled but limited detail; no general @ControllerAdvice |
| **Tests** | ❌ MINIMAL | Only CropSuitabilityApplicationTest (health check); no integration tests |
| **Docker Properties** | ⚠️ PARTIAL | application.properties missing db config for docker profile |

### 1.2 Frontend - Crop Advisor Page

**Location:** `Frontend/src/app/features/crops.ts` and `crops.html`

**Current State:**
- ✅ **Layout & Design** - Dark green sidebar, cream background preserved; responsive
- ✅ **Navigation** - Integrated with existing dashboard
- ✅ **Demo Data** - Using `CROPS`, `CROP_NAMES` from `demo-model.ts`
- ✅ **Features Implemented:**
  - Crop search by name
  - Crop type filter (All crops, Vegetable, Tree)
  - Crop comparison checkbox (shows water estimates at 6mm ET₀)
  - Comparison table with suitability, stage, Kc, water/day
  - "Plant crop" / "Edit planting" actions
- ✅ **State Management** - Using Angular signals and reactive forms

**What is MISSING:**
| Feature | Status | Issue |
|---------|--------|-------|
| **Backend API Integration** | ❌ MISSING | Currently uses only demo data; no HttpClient calls to MS3 |
| **Real Crop Catalogue** | ❌ MISSING | No fetch from `/api/v1/crops` |
| **Real Suitability Assessment** | ❌ MISSING | No call to POST `/api/v1/crop-assessments` |
| **Real Planting Workflow** | ❌ MISSING | Form submit not connected to backend |
| **Planting History Display** | ❌ MISSING | No fetch from GET `/api/v1/plantings/plots/{plotId}` |
| **Crop Details Modal/Page** | ❌ MISSING | No detailed view of Kc stages, growth timeline |
| **Loading States** | ⚠️ PARTIAL | HTML structure prepared but no async data fetching |
| **Error Handling** | ❌ MISSING | No network error messages shown |
| **Empty State** | ✅ Exists | Shows when plot not selected |

### 1.3 Database Configuration

**Current Database:**
- **Databases:** MySQL 8.4.4 container (`mysql` service in docker-compose.yml)
- **MS3 Database:** `crop_db` with user `crop` / `crop_local26` (defined in init.sql)
- **JPA/Hibernate:** Set to `update` DDL strategy (auto-creates tables)

**Missing from application.properties:**
```properties
# Should be added to crop-suitability-service/src/main/resources/application.properties
spring.datasource.url=jdbc:mysql://localhost:3306/crop_db
spring.datasource.username=crop
spring.datasource.password=crop_local26
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false  # Set to true for debugging
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect
```

### 1.4 MS1 Integration Status

**MS1 (Farm Plot Service) Availability:**
- **Status:** ✅ Available
- **Service Name:** `ms1-farm-plot` (port 8081, registered to Eureka)
- **Internal Endpoint:** `GET /internal/plots/{plotId}/access`
  - Purpose: Verify plot ownership
  - Input: `plotId` (UUID) + Bearer token in Authorization header
  - Output: Plot object if owned by authenticated user
  - Error Codes: 401/403 (not authorized), 404 (plot not found), 503 (service unavailable)
- **Integration Method:** OpenFeign with automatic header forwarding

**Operations Requiring MS1:**
1. ✅ Crop assessment creation - must verify plot ownership first
2. ✅ Planting creation - must verify plot ownership first
3. ✅ Planting history retrieval - only return plantings for owned plots
4. ✅ Active crop lookup - only for owned plots

**Operations Independent of MS1:**
1. ✅ Crop catalogue browse
2. ✅ Kc stage lookup
3. ✅ Crop comparison

---

## 2. MS3 REQUIRED FUNCTIONALITY (from specification)

| # | Feature | Backend Ready? | Frontend Ready? | Integration Ready? | Priority |
|---|---------|---|---|---|---|
| 1 | Crop profiles (catalogue) | ✅ Partial | ✅ Partial | ⚠️ DB Config | HIGH |
| 2 | Crop details (with Kc stages) | ⚠️ Needs endpoint | ⚠️ Needs modal | ❌ | HIGH |
| 3 | Crop growth stages (Kc values) | ✅ Partial | ⚠️ Uses demo | ⚠️ DB Config | HIGH |
| 4 | Kc coefficients | ✅ Partial | ⚠️ Uses demo | ⚠️ DB Config | HIGH |
| 5 | Kc calculations (daily values) | ❌ Missing | ❌ Missing | ❌ | HIGH |
| 6 | Crop suitability assessment | ⚠️ Skeleton only | ✅ Form ready | ⚠️ DB Config | HIGH |
| 7 | Planting creation | ✅ Partial | ⚠️ Uses demo form | ⚠️ DB Config | HIGH |
| 8 | Planting history | ✅ Partial | ❌ Missing | ⚠️ DB Config | MEDIUM |
| 9 | Daily Kc info for MS4 | ❌ Missing | N/A | ❌ | HIGH |
| 10 | Crop comparison | ✅ Partial | ✅ Works with demo | ⚠️ DB Config | MEDIUM |

---

## 3. IMPLEMENTATION PLAN

### Phase 1: Backend Database & Configuration (HIGH PRIORITY)
1. Add database configuration to `application.properties`
2. Verify tables are auto-created by Hibernate
3. Create database seed data (sample crops with Kc stages)
4. Write database initialization script or Flyway migration

### Phase 2: Backend API Completion (HIGH PRIORITY)
1. Complete crop suitability assessment logic (SuitabilityRules)
2. Add daily Kc calculation endpoint for MS4
3. Add crop details endpoint (single crop + all stages)
4. Add crop search/filter with pagination
5. Enhance error handling with @ControllerAdvice
6. Write integration tests for all endpoints

### Phase 3: Frontend Integration (HIGH PRIORITY)
1. Create MS3 API service (HttpClient wrapper)
2. Connect crop catalogue to real backend
3. Connect crop search/filter
4. Connect crop comparison (fetch Kc stages)
5. Connect suitability assessment form
6. Connect planting creation
7. Connect planting history display
8. Add loading/error states

### Phase 4: Testing & Validation (HIGH PRIORITY)
1. Run Maven tests for MS3
2. Test all endpoints with Postman/curl
3. Test MS1 integration (plot ownership)
4. Test Angular build
5. Test Angular component with real data
6. Verify no other modules affected

---

## 4. RISK ANALYSIS

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|-----------|
| **MS1 unavailable during testing** | Medium | High | Use circuit breaker; test with mock responses |
| **Database connection fails** | Low | High | Test locally with docker-compose before push |
| **Breaking Frontend changes** | Low | High | Work only in crops.ts/crops.html; use git branches |
| **Demo data dependency** | Low | Medium | Complete backend first, then frontend |
| **Missing Keycloak tokens** | Low | High | Test with valid JWT from Keycloak instance |
| **Hibernate DDL conflicts** | Low | Medium | Backup DB; use flyway for explicit migrations |

---

## 5. FILES TO CREATE/MODIFY

### Backend Files to CREATE:
- Database seed/migration (SQL or Flyway)
- API service documentation

### Backend Files to MODIFY:
- `application.properties` - Add database config
- `CropController.java` - Add missing endpoints, complete assessment logic
- `SuitabilityRules.java` - Implement actual assessment
- `CropSuitabilityApplicationTest.java` - Add integration tests

### Frontend Files to CREATE:
- `src/app/services/ms3-crop.service.ts` - API service
- Component tests for crops.ts

### Frontend Files to MODIFY:
- `crops.ts` - Replace demo data with API calls
- `crops.html` - Add loading/error states (minimal HTML changes)

---

## 6. DEPENDENCIES

**Backend Dependencies (Met):**
- Spring Boot 4.0.9
- Spring Cloud 2025.1.4
- Spring Data JPA
- OpenFeign
- MySQL Connector
- OAuth2 JWT

**Frontend Dependencies (Met):**
- Angular 19+
- RxJS (toSignal support)
- Reactive Forms

---

## 7. TESTING STRATEGY

### Unit Tests:
- Suitability rules logic
- Kc calculation logic
- Repository queries

### Integration Tests:
- CropController endpoints with H2 test DB
- MS1 Feign client with mock server
- Database CRUD operations

### End-to-End Tests:
- Frontend + Backend integration (crop search → details → assessment → planting)
- Plot ownership verification through MS1

### Manual Tests:
- API endpoints with Postman
- Frontend UI with real backend
- Error scenarios (invalid crop, unauthorized plot, MS1 unavailable)

---

## 8. SUCCESS CRITERIA

✅ **Backend:**
- [ ] All 9 endpoints implemented and tested
- [ ] Daily Kc calculation available for MS4
- [ ] Database configuration functional
- [ ] Integration tests passing
- [ ] No errors in Maven build

✅ **Frontend:**
- [ ] Crop catalogue loads from backend API
- [ ] Search and filter work with real data
- [ ] Suitability assessment submits to backend
- [ ] Planting creation works with MS1 validation
- [ ] Planting history displays
- [ ] Loading and error states shown
- [ ] Angular build passes
- [ ] No design regression

✅ **Integration:**
- [ ] MS1 plot ownership verification works
- [ ] No other modules affected
- [ ] Git history clean with descriptive commits

---

## Next Steps
1. Add database configuration to `application.properties`
2. Create sample crop data
3. Implement missing backend endpoints
4. Create MS3 API service in Angular
5. Connect Frontend components to real API
6. Run full test suite
7. Validate end-to-end workflows
