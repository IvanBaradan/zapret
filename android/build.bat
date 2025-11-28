@echo off
REM Build script for Zapret Android (Windows)

echo Building Zapret Android...

cd /d "%~dp0"

REM Check if Java is installed
where java >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Error: Java is not installed. Please install JDK 8 or higher.
    exit /b 1
)

REM Check if Android SDK is set
if "%ANDROID_HOME%"=="" (
    echo Warning: ANDROID_HOME is not set. Trying to find Android SDK...
    if exist "%LOCALAPPDATA%\Android\Sdk" (
        set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
    ) else if exist "%USERPROFILE%\AppData\Local\Android\Sdk" (
        set "ANDROID_HOME=%USERPROFILE%\AppData\Local\Android\Sdk"
    ) else (
        echo Error: Android SDK not found. Please set ANDROID_HOME environment variable.
        exit /b 1
    )
)

echo Using Android SDK at: %ANDROID_HOME%

REM Check if gradle wrapper jar exists
if not exist "gradle\wrapper\gradle-wrapper.jar" (
    echo Gradle wrapper not found. Running setup...
    if exist "setup_gradle.ps1" (
        powershell -ExecutionPolicy Bypass -File setup_gradle.ps1
    ) else (
        echo Error: Gradle wrapper not found and setup script is missing.
        echo Please download gradle-wrapper.jar manually or run setup_gradle.ps1
        exit /b 1
    )
)

REM Build APK
call gradlew.bat assembleRelease

if %ERRORLEVEL% EQU 0 (
    echo.
    echo Build successful!
    echo APK location: app\build\outputs\apk\release\app-release.apk
) else (
    echo.
    echo Build failed!
    exit /b 1
)

