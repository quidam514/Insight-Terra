@echo off
rem Builds the latest debug APK, copies it to latest\InsightTerra-latest.apk
rem and opens that folder in Explorer when done.
setlocal
cd /d "%~dp0"

call "%~dp0gradlew.bat" :app:assembleDebug
if errorlevel 1 goto :failed

set "APK=app\build\outputs\apk\debug\app-debug.apk"
set "LATEST_DIR=latest"
set "LATEST=%LATEST_DIR%\InsightTerra-latest.apk"

if not exist "%APK%" (
    echo No debug APK was produced at %APK%.
    goto :failed
)

if not exist "%LATEST_DIR%" mkdir "%LATEST_DIR%"
if exist "%LATEST%" del /q "%LATEST%"
copy /y "%APK%" "%LATEST%" >nul
if errorlevel 1 goto :failed

echo.
echo APK ready: %CD%\%LATEST%
explorer /select,"%CD%\%LATEST%"
exit /b 0

:failed
echo.
echo Build failed.
exit /b 1
