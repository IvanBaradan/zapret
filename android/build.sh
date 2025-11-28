#!/bin/bash

# Build script for Zapret Android

echo "Building Zapret Android..."

cd "$(dirname "$0")"

# Check if Java is installed
if ! command -v java &> /dev/null; then
    echo "Error: Java is not installed. Please install JDK 8 or higher."
    exit 1
fi

# Check if Android SDK is set
if [ -z "$ANDROID_HOME" ]; then
    echo "Warning: ANDROID_HOME is not set. Trying to find Android SDK..."
    if [ -d "$HOME/AppData/Local/Android/Sdk" ]; then
        export ANDROID_HOME="$HOME/AppData/Local/Android/Sdk"
    elif [ -d "$HOME/Library/Android/sdk" ]; then
        export ANDROID_HOME="$HOME/Library/Android/sdk"
    elif [ -d "$HOME/Android/Sdk" ]; then
        export ANDROID_HOME="$HOME/Android/Sdk"
    else
        echo "Error: Android SDK not found. Please set ANDROID_HOME environment variable."
        exit 1
    fi
fi

echo "Using Android SDK at: $ANDROID_HOME"

# Check if gradle wrapper jar exists
if [ ! -f "gradle/wrapper/gradle-wrapper.jar" ]; then
    echo "Gradle wrapper not found. Running setup..."
    if [ -f "setup_gradle.sh" ]; then
        chmod +x setup_gradle.sh
        ./setup_gradle.sh
    else
        echo "Error: Gradle wrapper not found and setup script is missing."
        echo "Please download gradle-wrapper.jar manually or run setup_gradle.sh"
        exit 1
    fi
fi

# Make gradlew executable
chmod +x gradlew

# Build APK
./gradlew assembleRelease

if [ $? -eq 0 ]; then
    echo ""
    echo "Build successful!"
    echo "APK location: app/build/outputs/apk/release/app-release.apk"
else
    echo ""
    echo "Build failed!"
    exit 1
fi

