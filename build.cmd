@echo off
setlocal

rem Builds the debug APK.
rem JDK 21 is picked up from JAVA_HOME if it is set; otherwise Gradle uses
rem org.gradle.java.home from %USERPROFILE%\.gradle\gradle.properties or the
rem java on PATH.

cd /d "%~dp0"

if defined JAVA_HOME (
  if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] JDK not found: %JAVA_HOME%
    echo         Set JAVA_HOME to a JDK 21, or unset it.
    exit /b 1
  )
  echo === JAVA_HOME : %JAVA_HOME%
)

call gradlew.bat assembleDebug %*
if errorlevel 1 (
  echo.
  echo [FAILED] build failed.
  exit /b 1
)

echo.
echo [OK] app\build\outputs\apk\debug\app-debug.apk
endlocal
