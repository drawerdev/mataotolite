@echo off
setlocal

rem Builds the debug APK and installs it with adb.
rem adb is taken from %ANDROID_HOME%\platform-tools if ANDROID_HOME is set,
rem otherwise from PATH.

set "APK=%~dp0app\build\outputs\apk\debug\app-debug.apk"

cd /d "%~dp0"

set "ADB=adb"
if defined ANDROID_HOME set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"

call "%~dp0build.cmd"
if errorlevel 1 exit /b 1

"%ADB%" version >nul 2>&1
if errorlevel 1 (
  echo [ERROR] adb not found: %ADB%
  echo         Set ANDROID_HOME or put adb on PATH.
  exit /b 1
)

echo.
echo === connected devices
"%ADB%" devices

echo.
echo === installing
"%ADB%" install -r "%APK%"
if errorlevel 1 (
  echo [FAILED] install failed. Is the device listed above as "device"?
  exit /b 1
)

echo.
echo [OK] installed.
endlocal
