#!/bin/bash

# Script to download Gradle wrapper

echo "Downloading Gradle wrapper..."

GRADLE_VERSION="8.2"
WRAPPER_DIR="gradle/wrapper"
JAR_URL="https://raw.githubusercontent.com/gradle/gradle/v${GRADLE_VERSION}/gradle/wrapper/gradle-wrapper.jar"

# Create directory if it doesn't exist
mkdir -p "$WRAPPER_DIR"

# Download gradle-wrapper.jar
if command -v curl &> /dev/null; then
    curl -L -o "$WRAPPER_DIR/gradle-wrapper.jar" "$JAR_URL"
elif command -v wget &> /dev/null; then
    wget -O "$WRAPPER_DIR/gradle-wrapper.jar" "$JAR_URL"
else
    echo "Error: curl or wget not found. Please install one of them."
    exit 1
fi

if [ $? -eq 0 ]; then
    echo "Gradle wrapper downloaded successfully!"
else
    echo "Failed to download Gradle wrapper."
    echo "Please download manually from: $JAR_URL"
    exit 1
fi

echo "Setup complete!"

