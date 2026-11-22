#!/bin/sh
# Сборка libtgwsproxy.so для Android из исходников в этой папке.
# Нужны: Rust (rustup), cargo-ndk (cargo install cargo-ndk), Android NDK (переменная ANDROID_NDK_HOME).
# Результат кладётся в app/src/main/jniLibs/<abi>/ (для F-Droid-сборки этот каталог не используется).
set -e
cd "$(dirname "$0")"
cargo ndk -t arm64-v8a -t armeabi-v7a -P 24 -o ../../app/src/main/jniLibs build --release --lib
echo "Готово: app/src/main/jniLibs/<abi>/libtgwsproxy.so"
