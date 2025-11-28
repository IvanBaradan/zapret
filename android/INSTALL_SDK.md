# Установка Android SDK для сборки

## Быстрая установка

### Вариант 1: Command Line Tools (рекомендуется)

1. Скачайте Android Command Line Tools:
   - https://developer.android.com/studio#command-tools
   - Выберите версию для Windows

2. Распакуйте в `C:\Android\Sdk\cmdline-tools\`

3. Установите необходимые компоненты:
   ```cmd
   cd C:\Android\Sdk\cmdline-tools\bin
   sdkmanager "platform-tools" "platforms;android-30" "build-tools;30.0.3"
   ```

4. Обновите `local.properties`:
   ```
   sdk.dir=C:\\Android\\Sdk
   ```

### Вариант 2: Android Studio (проще, но больше размер)

1. Скачайте Android Studio: https://developer.android.com/studio
2. Установите (SDK установится автоматически)
3. SDK будет в: `%LOCALAPPDATA%\Android\Sdk`
4. Обновите `local.properties` с правильным путем

## После установки SDK

Запустите сборку:
```cmd
cd android
.\gradlew.bat assembleDebug
```

APK будет в: `app\build\outputs\apk\debug\app-debug.apk`

