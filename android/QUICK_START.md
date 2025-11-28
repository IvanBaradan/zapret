# Быстрый старт - Сборка Zapret Android

## Шаг 1: Установите зависимости

### Windows

1. **Java JDK 8+**
   - Скачайте: https://adoptium.net/
   - Установите и добавьте в PATH

2. **Android SDK Command Line Tools**
   - Скачайте: https://developer.android.com/studio#command-tools
   - Распакуйте в `C:\Android\Sdk` (или другое место)
   - Установите компоненты:
     ```cmd
     cd C:\Android\Sdk\cmdline-tools\bin
     sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
     ```

3. **Настройте переменные окружения:**
   ```cmd
   setx ANDROID_HOME "C:\Android\Sdk"
   setx PATH "%PATH%;%ANDROID_HOME%\platform-tools"
   ```

### Linux/Mac

1. **Java JDK 8+**
   ```bash
   # Ubuntu/Debian
   sudo apt install openjdk-11-jdk
   
   # Mac
   brew install openjdk@11
   ```

2. **Android SDK**
   ```bash
   mkdir -p ~/Android/Sdk
   cd ~/Android/Sdk
   wget https://dl.google.com/android/repository/commandlinetools-linux-9477386_latest.zip
   unzip commandlinetools-*.zip
   cd cmdline-tools/bin
   ./sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
   ```

3. **Настройте переменные:**
   ```bash
   export ANDROID_HOME=$HOME/Android/Sdk
   export PATH=$PATH:$ANDROID_HOME/platform-tools
   ```

## Шаг 2: Настройте Gradle Wrapper

### Windows
```powershell
cd android
.\setup_gradle.ps1
```

### Linux/Mac
```bash
cd android
chmod +x setup_gradle.sh
./setup_gradle.sh
```

## Шаг 3: Соберите APK

### Windows
```cmd
cd android
build.bat
```

### Linux/Mac
```bash
cd android
chmod +x build.sh
./build.sh
```

## Шаг 4: Установите на устройство

```cmd
adb install app\build\outputs\apk\release\app-release.apk
```

## Готово!

APK находится в: `android/app/build/outputs/apk/release/app-release.apk`

## Решение проблем

**Ошибка: "ANDROID_HOME not set"**
- Установите переменную окружения ANDROID_HOME
- Перезапустите терминал

**Ошибка: "Gradle wrapper not found"**
- Запустите `setup_gradle.ps1` (Windows) или `setup_gradle.sh` (Linux/Mac)

**Ошибка: "SDK not found"**
- Установите Android SDK через sdkmanager
- Проверьте путь в ANDROID_HOME

**Ошибка компиляции**
- Проверьте версию Java: `java -version`
- Должна быть версия 8 или выше
- Попробуйте: `gradlew clean build`

