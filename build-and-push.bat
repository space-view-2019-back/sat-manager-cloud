@echo off
chcp 65001
setlocal enabledelayedexpansion

REM --------------------------
REM Define basic variables
REM --------------------------
set NAMESPACE=sat-manager
set REGISTRY=swr.cn-south-1.myhuaweicloud.com
set REGISTRY_URL=%REGISTRY%/%NAMESPACE%

REM Define services to build and push
REM set services=sat-telemetry-processing
set services=sat-basic sat-gateway sat-information sat-instruction sat-telemetry-processing sat-telemetry-statistics sat-space-dynamics
REM set sat-ais-handle sat-ais-monitor

REM Define retry settings
set MAX_RETRIES=3
set RETRY_DELAY=30

REM --------------------------
REM Version and environment
REM --------------------------
REM [GET Version from git commit timestamp]
for /f "tokens=*" %%i in ('git log -1 --format^=%%cd --date^=format:%%Y%%m%%d%%H%%M%%S') do (
    set VERSION=%%i
    echo [INFO] Using version from last commit time: !VERSION!
)

REM [ENVIRONMENT CONFIG]
set ENV=test
set LOG_MAX_SIZE=300m

REM Check if VERSION is set
if "%VERSION%"=="" (
    echo [ERROR] Failed to get commit timestamp. Exiting...
    exit /b 1
)

REM --------------------------
REM Maven Package with parallel build
REM --------------------------
REM echo [INFO] Starting Maven parallel package...
REM mvn -T 1C clean package -DskipTests

REM --------------------------
REM Docker Build
REM --------------------------
echo [INFO] Starting Docker Compose parallel build...
echo [INFO] Building with VERSION=%VERSION% ENV=%ENV%
echo [INFO] Building services: %services%

REM Enable Docker BuildKit for better performance
set COMPOSE_DOCKER_CLI_BUILD=1
set DOCKER_BUILDKIT=1

REM Set up proxy for docker build
set HTTP_PROXY=http://127.0.0.1:7890
set HTTPS_PROXY=http://127.0.0.1:7890
REM Set NO_PROXY to exclude internal addresses and SWR registry
set NO_PROXY=localhost,127.0.0.1,swr.cn-south-1.myhuaweicloud.com

REM Clean up existing .env file if exists
if exist .env (
    echo [INFO] Removing existing .env file...
    del .env
)

REM Create a new .env file for docker-compose
echo [INFO] Creating new .env file with build parameters...
echo REGISTRY_URL=%REGISTRY_URL%> .env
echo VERSION=%VERSION%>> .env
echo ENV=%ENV%>> .env
echo LOG_MAX_SIZE=%LOG_MAX_SIZE%>> .env
REM Add proxy settings to .env file
echo HTTP_PROXY=%HTTP_PROXY%>> .env
echo HTTPS_PROXY=%HTTPS_PROXY%>> .env
echo NO_PROXY=%NO_PROXY%>> .env

REM Execute docker-compose build with parallel flag for specified services
docker-compose --env-file .env -f docker-compose.yaml build --parallel %services%

REM Clean up temp env file
del .env

REM --------------------------
REM Huawei Cloud SWR Login
REM --------------------------
echo [INFO] Logging in to Huawei Cloud SWR...
docker login -u cn-south-1@O7QOWTFQVJZYI6NDCKUL -p 2e013a795113715fec69b74f2f10e56659d01ba2c42fe38cc6a8bad6ac9bffd8 %REGISTRY%

REM --------------------------
REM Tag and Push Images with progress display and retry mechanism
REM --------------------------
echo [INFO] Starting to push specified images...

for %%s in (%services%) do (
    echo [INFO] Pushing image: %%s
    set "REMOTE_TAG=%REGISTRY_URL%/%%s:%VERSION%-%ENV%"
    set retry_count=0

    :retry_push_%%s
    docker push !REMOTE_TAG!
    if !errorlevel! equ 0 (
        echo [INFO] Successfully pushed image: %%s
    ) else (
        set /a retry_count+=1
        if !retry_count! lss %MAX_RETRIES% (
            echo [WARN] Failed to push %%s, attempt !retry_count! of %MAX_RETRIES%
            echo [INFO] Waiting %RETRY_DELAY% seconds before retry...
            timeout /t %RETRY_DELAY% /nobreak > nul
            echo [INFO] Retrying push for %%s...
            goto :retry_push_%%s
        ) else (
            echo [ERROR] Failed to push image %%s after %MAX_RETRIES% attempts
            exit /b 1
        )
    )
)

echo [INFO] All specified images push completed successfully.