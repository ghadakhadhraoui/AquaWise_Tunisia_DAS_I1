# MS4 local Git checkpoint plan

Run these commands from the isolated integration worktree **after commit approval**. Review each staged diff before its commit. The proposed sequence has four commits. The Gateway import and the MS4 route are separate so the imported code retains Emna’s Git authorship and source commit. Swagger, weekly persistence, and Feign share one MS4 commit because they edit the same POM and configuration, and Feign updates the weekly provider contract and tests. That leaves one documentation and demo-tools commit.

```powershell
git status --short --branch
git branch --show-current
git diff --cached --name-only
```

Confirm that the branch is `integration/ms4-local-demo` and the index is empty.

## 1. Import Emna's Gateway (A1)

The module at `e80a6783d40043c2dcc3fb1fb8799c22057201ae` matches the module at the fetched `origin/emna-dridi` tip `48e090e`. Stage the original subtree directly into the index. This retains original blob content and file modes and does not change the working files. The source author is obtained from Emna’s commit. The commit message records the source branch and SHA.

- `Infrastructure/api-gateway/.gitattributes`
- `Infrastructure/api-gateway/.gitignore`
- `Infrastructure/api-gateway/.mvn/wrapper/maven-wrapper.properties`
- `Infrastructure/api-gateway/mvnw`
- `Infrastructure/api-gateway/mvnw.cmd`
- `Infrastructure/api-gateway/pom.xml`
- `Infrastructure/api-gateway/src/main/java/tn/aquawise/gateway/ApiGatewayApplication.java`
- `Infrastructure/api-gateway/src/main/java/tn/aquawise/gateway/RandomLoadBalancerConfig.java`
- `Infrastructure/api-gateway/src/main/resources/application.properties`
- `Infrastructure/api-gateway/src/test/java/tn/aquawise/gateway/ApiGatewayApplicationTests.java`

```powershell
$source = 'e80a6783d40043c2dcc3fb1fb8799c22057201ae'
$author = git show -s --format='%an <%ae>' $source
git restore --source=$source --staged -- Infrastructure/api-gateway
git diff --cached --name-status
git diff --cached --check
git commit --author="$author" -m "Import Emna Dridi's AquaWise API Gateway" -m "Source-branch: origin/emna-dridi" -m "Source-commit: $source"
```

## 2. Route MS4 through the Gateway (A2)

The route is the only file difference between the import and the working Gateway.

```powershell
git add -- Infrastructure/api-gateway/src/main/java/tn/aquawise/gateway/ApiGatewayApplication.java
git diff --cached
git commit -m 'Route MS4 water estimates through Eureka Gateway'
```

## 3. Save the MS4 implementation (B, C and D)

The exact file list below includes the Swagger annotations and configuration, weekly business workflow and migration, Feign clients and JWT boundary, and both new test suites. It excludes generated output and the existing unchanged calculator and health tests.

```powershell
$ms4Files = @(
    'Backend/water-demand-service/pom.xml'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/calculator/WaterDemandCalculator.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/controller/WaterDemandController.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/config/Ms4SecurityConfiguration.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/config/OpenApiConfiguration.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/DailyEstimate.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/PlanIdentity.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeekEstimate.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlan.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlanController.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlanErrors.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlanException.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlanProvider.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlanService.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/WeeklyPlanStore.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/feign/AgroEnvironmentClient.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/feign/CropSuitabilityClient.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/feign/FarmPlotClient.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/feign/FeignWeeklyPlanProvider.java'
    'Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/weekly/feign/WeeklyFeignConfiguration.java'
    'Backend/water-demand-service/src/main/resources/application.properties'
    'Backend/water-demand-service/src/main/resources/application-weekly-feign.properties'
    'Backend/water-demand-service/src/main/resources/application-weekly-plans.properties'
    'Backend/water-demand-service/src/main/resources/db/migration/V1__weekly_water_plans.sql'
    'Backend/water-demand-service/src/test/java/tn/aquawise/waterdemand/weekly/WeeklyPlanIntegrationTest.java'
    'Backend/water-demand-service/src/test/java/tn/aquawise/waterdemand/weekly/feign/FeignWeeklyPlanHttpTest.java'
)
git add -- @ms4Files
git diff --cached --name-status
git diff --cached --check
git commit -m 'Add MS4 OpenAPI, weekly persistence and Feign integration'
```

## 4. Save MS4 documents and evaluation tools (E)

```powershell
$demoFiles = @(
    'Documentation/API-Contracts/water-demand-service.md'
    'Documentation/Technical-Document/ms4-local-gateway.md'
    'Documentation/Technical-Document/ms4-evaluation.md'
    'Documentation/Technical-Document/ms4-git-checkpoint.md'
    'scripts/evaluation/MS4Demo.Common.ps1'
    'scripts/evaluation/Start-MS4Demo.ps1'
    'scripts/evaluation/Stop-MS4Demo.ps1'
    'scripts/evaluation/vscode-tasks.json'
)
git add -- @demoFiles
git diff --cached --name-status
git diff --cached --check
git commit -m 'Document MS4 integration and add portable evaluation scripts'
```

## Transfer with a Git bundle

The bundle transfers committed history without publishing a branch. Keep the source worktree and the earlier ZIP checkpoint. Use a fresh folder on the receiving computer.

```powershell
git status --short --branch
git log -4 --oneline
$bundle = Join-Path (Split-Path (Get-Location).Path) 'AquaWise-MS4-Phase5.bundle'
if (Test-Path -LiteralPath $bundle) { throw "Bundle already exists at $bundle" }
git bundle create "$bundle" integration/ms4-local-demo
git bundle verify "$bundle"
Get-FileHash -Algorithm SHA256 "$bundle"
```

Copy the bundle through your chosen transfer medium. Check its SHA-256 on the receiving computer and clone it into a new directory. Then follow the evaluation setup.

```powershell
git clone -b integration/ms4-local-demo 'C:\path\to\AquaWise-MS4-Phase5.bundle' AquaWise_MS4_Evaluation
Set-Location AquaWise_MS4_Evaluation
git status --short --branch
```

[MS4 evaluation guide](ms4-evaluation.md)
