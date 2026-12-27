@echo off
title EFSS Public URL Launcher (Cloudflare Tunnel)
echo ============================================================
echo   EFSS - Share Public HTTPS URL (Frontend + API + WebSocket)
echo ============================================================
echo.
echo [1/2] Starting Unified Gateway on http://127.0.0.1:8080 ...
start "EFSS Gateway (Port 8080)" cmd /k "cd /d %~dp0 && node infra\public-gateway.mjs"
timeout /t 2 /nobreak >nul

echo [2/2] Opening Cloudflare Quick Tunnel (copy the https://*.trycloudflare.com link)...
echo.
"%~dp0.tools\cloudflared.exe" tunnel --url http://127.0.0.1:8080 --edge-ip-version 4 --no-autoupdate
pause
