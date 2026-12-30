@echo off
rem AquaWise on Windows. Needs Docker Desktop. Usage: aquawise start ^| stop ^| status ^| test ^| demo-data ^| monitoring ^| logs SERVICE
setlocal
cd /d "%~dp0"
set "COMPOSE=docker compose -f Backend/docker-compose.yml"
set "MONITORING=docker compose -f monitoring/docker-compose.yml"
rem The live checks run inside Docker, so Python is not needed on this computer.
set "RUN=docker run --rm --network aquawise-ms4-complete_default -e PYTHONPATH=/validation/api -v "%CD%\validation:/validation:ro" -v "%CD%\Documentation\aquawise-realm.json:/realm.json:ro" -v "%CD%\Backend\leaf-screening\tests\images:/images:ro" aquawise-ms4-complete-leaf-screening"
if "%~1"=="" goto help
docker info >nul 2>&1
if errorlevel 1 (
  echo Docker does not answer. Start Docker Desktop, wait until it is ready, then try again.
  exit /b 1
)
if /i "%~1"=="start" goto start
if /i "%~1"=="stop" goto stop
if /i "%~1"=="status" goto status
if /i "%~1"=="test" goto test
if /i "%~1"=="demo-data" goto demo
if /i "%~1"=="monitoring" goto monitoring
if /i "%~1"=="logs" goto logs
goto help

:start
echo The first start downloads and builds everything. It can take a long time. Later starts are short.
%COMPOSE% up --build -d --wait --wait-timeout 900
if errorlevel 1 (
  echo A container did not become healthy. This list shows which one. Then use: aquawise logs SERVICE
  %COMPOSE% ps -a
  exit /b 1
)
echo Waiting until the Gateway finds every service...
%RUN% python -B -u /validation/api/wait_ready.py || exit /b 1
echo.
echo AquaWise is ready: http://localhost:4200
echo Accounts farmer, farmer2 and viewer: see "users" in Documentation\aquawise-realm.json
echo New database? Create a demonstration farm with: aquawise demo-data
exit /b 0

:stop
%MONITORING% stop 2>nul
%COMPOSE% stop
echo Stopped. All data is kept. Start again with: aquawise start
exit /b 0

:status
%COMPOSE% ps -a --format "table {{.Service}}\t{{.Status}}"
exit /b %ERRORLEVEL%

:test
%RUN% python -B -u /validation/ms4/scenario.py || exit /b 1
%RUN% python -B -u /validation/leaf-ai/leaf_scenario.py || exit /b 1
%RUN% python -B -u /validation/api/api_audit.py || exit /b 1
echo ALL LIVE CHECKS PASSED
exit /b 0

:demo
%RUN% python -B -u /validation/demo/demo_data.py %2
exit /b %ERRORLEVEL%

:monitoring
%MONITORING% up -d --wait
if errorlevel 1 exit /b 1
echo Dashboard: http://localhost:3000/d/aquawise    Prometheus: http://localhost:9090/targets
exit /b 0

:logs
%COMPOSE% logs --tail 80 %2
exit /b %ERRORLEVEL%

:help
echo Usage: aquawise COMMAND
echo   start          build and start the 14 containers, then wait until they are healthy
echo   stop           stop them and keep all data
echo   status         show the state of every container
echo   test           check the running application with real requests
echo   demo-data      create one demonstration farm for the account farmer (or: demo-data farmer2)
echo   monitoring     start Prometheus and Grafana for MS4 and MS5
echo   logs SERVICE   show the last lines of one service, for example: aquawise logs ms4
exit /b 2
