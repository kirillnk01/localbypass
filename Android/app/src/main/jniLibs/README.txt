Нативные библиотеки:
- libtgwsproxy.so (arm64-v8a, armeabi-v7a): готовая сборка из tg-ws-proxy-android (GPLv3).
  Исходники: https://github.com/amurcanov/tg-ws-proxy-android (папка src/, сборка через build_so.bat).
  Эти файлы в проекте не создаются и не удаляются сборкой. Не удаляйте их.
- libhev-socks5-tunnel.so: собирается ndk-build (задача runNdkBuild), затем копируется сюда задачей copyHevLib.
  Копирование только добавляет и перезаписывает этот файл, другие библиотеки не трогает.
- libbyedpi.so: собирается CMake в build/ и упаковывается в APK автоматически, сюда не копируется.

Лицензии: см. файлы LICENSE-*.txt в этой папке и THIRD_PARTY.md в корне.
