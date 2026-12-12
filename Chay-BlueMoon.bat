@echo off
setlocal
title BlueMoon - Khoi dong ung dung
cd /d "%~dp0"
if not exist "%~dp0scripts\start-all.ps1" (
    echo Khong tim thay scripts\start-all.ps1. Hay giu file BAT trong thu muc BlueMoon.
    pause
    exit /b 1
)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-all.ps1" -Interactive %*
set "BLUEMOON_EXIT_CODE=%ERRORLEVEL%"
if not "%BLUEMOON_EXIT_CODE%"=="0" (
    echo.
    echo BlueMoon chua khoi dong duoc. Xem nguyen nhan o tren.
    echo Kiem tra cau hinh: chay-bluemoon.bat -CheckOnly
    echo Cho phep nang cap DB co sao luu: chay-bluemoon.bat -AllowMigrations
    echo Backend log: %~dp0.local\start-backend.log
    echo Backend error: %~dp0.local\start-backend-error.log
    pause
)
exit /b %BLUEMOON_EXIT_CODE%
