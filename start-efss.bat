@echo off
title EFSS Flash Sale Launcher
echo ============================================================
echo   EFSS - E-commerce Flash Sale System (1-Click Launcher)
echo ============================================================
echo.

echo [1/3] Starting PostgreSQL Docker container (flash_sale_db)...
docker start flash_sale_db >nul 2>&1
if %errorlevel% neq 0 (
    echo   Note: flash_sale_db not found or Docker Desktop not open.
    echo   Trying docker compose up -d postgres...
    docker compose up -d postgres
)

echo [2/3] Launching Spring Boot Backend (port 3001)...
start "EFSS Backend (Java 21 - Port 3001)" cmd /k "cd /d %~dp0 && java -jar backend\target\efss-backend-1.0.0.jar"

echo [3/3] Launching Next.js Frontend (port 3000)...
start "EFSS Frontend (Next.js 16 - Port 3000)" cmd /k "cd /d %~dp0 && npm.cmd --prefix frontend run dev"

echo.
echo ============================================================
echo   Storefront:  http://localhost:3000
echo   Login:       http://localhost:3000/login
echo   Admin:       http://localhost:3000/admin
echo   Swagger API: http://localhost:3001/api/docs
echo ============================================================
echo.
pause
