# Инструкция по сборке Zapret Android

## Требования

1. **Java Development Kit (JDK) 8 или выше**
   - Скачайте с https://adoptium.net/ или https://www.oracle.com/java/
   - Установите и добавьте в PATH

2. **Android SDK**
   - Скачайте Command Line Tools с https://developer.android.com/studio#command-tools
   - Распакуйте в удобное место (например, `C:\Android\Sdk`)
   - Установите необходимые компоненты:
     ```bash
     sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
     ```

3. **Gradle Wrapper**
   - Gradle wrapper уже включен в проект
   - Если gradle-wrapper.jar отсутствует, скачайте его:
     ```bash
     # Windows PowerShell
     Invoke-WebRequest -Uri "https://raw.githubusercontent.com/gradle/gradle/v8.2.0/gradle/wrapper/gradle-wrapper.jar" -OutFile "gradle\wrapper\gradle-wrapper.jar"
     ```

## Настройка окружения

### Windows

1. Установите переменные окружения:
   ```cmd
   set ANDROID_HOME=C:\Android\Sdk
   set PATH=%PATH%;%ANDROID_HOME%\platform-tools;%ANDROID_HOME%\tools
   ```

2. Или через PowerShell (постоянно):
   ```powershell
   [System.Environment]::SetEnvironmentVariable("ANDROID_HOME", "C:\Android\Sdk", "User")
   ```

### Linux/Mac

```bash
export ANDROID_HOME=$HOME/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/tools
```

## Сборка проекта

### Автоматическая сборка (рекомендуется)

**Windows:**
```cmd
cd android
build.bat
```

**Linux/Mac:**
```bash
cd android
chmod +x build.sh
./build.sh
```

### Ручная сборка

1. Перейдите в директорию проекта:
   ```cmd
   cd android
   ```

2. Соберите APK:
   ```cmd
   gradlew.bat assembleRelease
   ```

3. APK будет находиться в:
   ```
   app\build\outputs\apk\release\app-release.apk
   ```

## Установка на устройство

1. Включите "Отладка по USB" на Android устройстве
2. Подключите устройство к компьютеру
3. Установите APK:
   ```cmd
   adb install app\build\outputs\apk\release\app-release.apk
   ```

## Решение проблем

### Ошибка: "ANDROID_HOME not set"
- Установите переменную окружения ANDROID_HOME
- Убедитесь, что путь правильный

### Ошибка: "Gradle wrapper not found"
- Скачайте gradle-wrapper.jar (см. выше)
- Или установите Gradle глобально и используйте `gradle` вместо `gradlew`

### Ошибка: "SDK not found"
- Установите Android SDK через sdkmanager
- Убедитесь, что установлены platform-tools и build-tools

### Ошибка компиляции
- Проверьте версию JDK (должна быть 8+)
- Убедитесь, что все зависимости загружены
- Попробуйте: `gradlew clean build`

## Альтернативный способ (без Android SDK)

Если у вас нет Android SDK, можно использовать Docker:

```bash
docker run --rm -v "$PWD/android":/project -w /project android-builder gradlew assembleRelease
```

Или использовать онлайн сервисы для сборки Android приложений.

