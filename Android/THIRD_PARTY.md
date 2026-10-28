# Сторонние компоненты

| Компонент | Версия (коммит) | Источник | Лицензия | Где используется |
|---|---|---|---|---|
| ByeDPI (core) | ba532298de7b | https://github.com/hufrea/byedpi | см. LICENSE-byedpi-core.txt | app/src/main/cpp/byedpi, libbyedpi.so |
| ByeByeDPI (JNI-обёртка, CMake, закреплённые коммиты) | см. ниже | https://github.com/romanvht/ByeByeDPI | GPLv3 | cpp/CMakeLists.txt, byedpi-jni.c, hev-jni.c, main.h, jni/Android.mk, jni/Application.mk |
| hev-socks5-tunnel | 4d6c334dbfb6 | https://github.com/heiher/hev-socks5-tunnel | MIT (LICENSE-hev-socks5-tunnel.txt) | app/src/main/jni/hev-socks5-tunnel |
| tg-ws-proxy-android (готовая libtgwsproxy.so) | ee0d1b245383 (HEAD на момент сборки) | https://github.com/amurcanov/tg-ws-proxy-android | GPLv3 | app/src/main/jniLibs/*/libtgwsproxy.so |
| tg-ws-proxy (оригинал Flowseal) | — | https://github.com/Flowseal/tg-ws-proxy | MIT | основа ядра Vanta |
| JNA | 5.14.0 | https://github.com/java-native-access/jna | Apache 2.0 / LGPL | доступ к libtgwsproxy.so |
| Jetpack Compose, Material 3 | BOM 2024.09.03 | Google / AndroidX | Apache 2.0 | UI |

ByeByeDPI закреплён на коммитах submodule-ов, которые указаны в его репозитории:
byedpi: ba532298de7b28cfe854aea83d061369d13ca290, hev-socks5-tunnel: 4d6c334dbfb68a79d1970c2744e62d09f71df12f.

Так как проект включает код под GPLv3, приложение распространяется под GPLv3. При публикации APK выложите исходники всего проекта и сохраняйте уведомления об авторских правах.
