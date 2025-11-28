# PowerShell script to download Gradle wrapper

Write-Host "Downloading Gradle wrapper..."

$gradleVersion = "8.2"
$wrapperDir = "gradle\wrapper"
$jarUrl = "https://raw.githubusercontent.com/gradle/gradle/v$gradleVersion/gradle/wrapper/gradle-wrapper.jar"

# Create directory if it doesn't exist
if (-not (Test-Path $wrapperDir)) {
    New-Item -ItemType Directory -Force -Path $wrapperDir | Out-Null
}

# Download gradle-wrapper.jar
try {
    Invoke-WebRequest -Uri $jarUrl -OutFile "$wrapperDir\gradle-wrapper.jar" -ErrorAction Stop
    Write-Host "Gradle wrapper downloaded successfully!" -ForegroundColor Green
} catch {
    Write-Host "Failed to download Gradle wrapper. Error: $_" -ForegroundColor Red
    Write-Host "Please download manually from: $jarUrl" -ForegroundColor Yellow
    exit 1
}

Write-Host "Setup complete!" -ForegroundColor Green

