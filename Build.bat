@echo off
rem Builds the release APK and copies it to latest\InsightTerra-latest.apk.
rem Uses release signing from Gradle when configured, otherwise signs with the debug keystore
rem like scripts/build-local-install-apk.sh, so the APK can be installed directly.
setlocal EnableDelayedExpansion
cd /d "%~dp0"

call "%~dp0gradlew.bat" -PallowEmbeddedPackStoreReleaseFallback=true :app:assembleRelease
if errorlevel 1 goto :failed

set "OUTPUT_DIR=app\build\outputs\apk\release"
set "LATEST=latest\InsightTerra-latest.apk"
if not exist latest mkdir latest
if exist "%LATEST%" del /q "%LATEST%"

if exist "%OUTPUT_DIR%\app-release.apk" (
    copy /y "%OUTPUT_DIR%\app-release.apk" "%LATEST%" >nul
    if errorlevel 1 goto :failed
    goto :done
)

if not exist "%OUTPUT_DIR%\app-release-unsigned.apk" (
    echo No release APK was produced in %OUTPUT_DIR%.
    goto :failed
)

set "SDK_DIR=%ANDROID_HOME%"
if not defined SDK_DIR set "SDK_DIR=%LOCALAPPDATA%\Android\Sdk"
set "APKSIGNER="
for /f "delims=" %%D in ('dir /b /ad /on "%SDK_DIR%\build-tools" 2^>nul') do (
    if exist "%SDK_DIR%\build-tools\%%D\apksigner.bat" set "APKSIGNER=%SDK_DIR%\build-tools\%%D\apksigner.bat"
)
if not defined APKSIGNER (
    echo Could not find apksigner. Set ANDROID_HOME to your Android SDK.
    goto :failed
)

call "%APKSIGNER%" sign --ks "%USERPROFILE%\.android\debug.keystore" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "%LATEST%" "%OUTPUT_DIR%\app-release-unsigned.apk"
if errorlevel 1 goto :failed
if exist "%LATEST%.idsig" del /q "%LATEST%.idsig"

:done
echo.
echo APK ready: %CD%\%LATEST%
exit /b 0

:failed
echo.
echo Build failed.
exit /b 1
