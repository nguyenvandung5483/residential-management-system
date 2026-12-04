@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-all.ps1" %*
set "BLUEMOON_EXIT_CODE=%ERRORLEVEL%"
if not "%BLUEMOON_EXIT_CODE%"=="0" (
    echo.
    echo BlueMoon failed to start. See the error above.
    echo Backend log: %~dp0.local\start-backend.log
    echo Backend error: %~dp0.local\start-backend-error.log
    pause
)
exit /b %BLUEMOON_EXIT_CODE%
