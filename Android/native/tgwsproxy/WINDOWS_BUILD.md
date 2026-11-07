# Сборка libtgwsproxy.so на Windows

Результат: `app\src\play\jniLibs\arm64-v8a\libtgwsproxy.so` и `armeabi-v7a\libtgwsproxy.so` (для обычной сборки `play`).
Для F-Droid эта библиотека не нужна.

## 1. Android Studio и NDK
1. Установите Android Studio.
2. Откройте **SDK Manager → SDK Tools** и отметьте **NDK (Side by side)**. Нажмите Apply.
3. Проверьте путь: `%LOCALAPPDATA%\Android\Sdk\ndk\<версия>`. Скрипт берёт первую найденную версию.
4. Если SDK стоит в другом месте, задайте переменную: `setx ANDROID_SDK_ROOT "D:\путь\Sdk"`.

## 2. Rust (версия 1.85 или новее)
1. Скачайте `rustup-init.exe` с https://win.rustup.rs/x86_64 и запустите с настройками по умолчанию.
2. Откройте **новое** окно PowerShell и выполните:
   ```
   rustup update stable
   rustc --version
   ```
   Версия должна быть 1.85.0 или выше. Если нет, повторите `rustup update stable`.

## 3. Сборка
1. Откройте PowerShell в папке `LocalBypass\native\tgwsproxy`.
2. Запустите:
   ```
   .\build_so.bat
   ```
3. В конце должно быть `=== BUILD SUCCESS ===` и размеры файлов.

## 4. Что прислать, если не получилось
Скопируйте весь вывод окна, начиная с первой строки ошибки (ошибки обычно начинаются со слов `error[` или `Error:`). Укажите версию `rustc --version` и версию NDK из папки `ndk`.

## 5. После успешной сборки
Соберите обычную версию в Android Studio или командой `gradlew.bat :app:assemblePlayRelease`. Библиотека войдёт в APK автоматически.
