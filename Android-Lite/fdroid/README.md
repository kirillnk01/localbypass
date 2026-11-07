# LocalBypass

Обход блокировок сайтов и Telegram на Android и компьютере (Windows, Linux) без root и без собственных серверов. Весь трафик идёт через ваше устройство.

## Возможности
- **Aether**: локальный обход на базе ByeDPI. Десять готовых конфигураций, автоподбор рабочей, проверка сайтов.
- **Vanta**: локальный прокси для Telegram, VPN не нужен.
- **Кастомизация**: темы, палитры, форма кнопки питания, сезонные эффекты (дождь осенью, снег зимой), обои и стикеры.
- **Резервная копия**: один ZIP-файл со всеми настройками, обоями и стикерами. Переносится между Android и компьютером.
- **Язык**: русский и английский.

## Установка
- **Android**: `LocalBypass.apk` со страницы релизов: https://gitlab.com/kirillnk/localbypass/-/releases
- **Windows**: `LocalBypass-Windows-Setup.exe` из того же релиза.
- **Linux**: `LocalBypass-Linux.AppImage`. Сделайте исполняемым: `chmod +x LocalBypass-Linux.AppImage`.
- **F-Droid**: версия `1.12.3_fdroid`. Обновления приходят через F-Droid.

## Сборка из исходников
### Android
1. Android Studio, JDK 17.
2. Rust 1.85+ и `cargo-ndk` (`cargo install cargo-ndk`), Android NDK через SDK Manager.
3. Выберите вариант `playDebug` или `playRelease` и соберите. Библиотека Vanta собирается из `native/tgwsproxy` автоматически. Пропустить: `-PskipTgws` (Vanta тогда не работает).

### Компьютер (Windows, Linux)
```
cd desktop
npm install
npm start            # запуск
npm run build:win    # установщик Windows
npm run build:linux  # AppImage
```
Бинарник обхода `ciadpi` кладётся в `desktop/bin/` (см. `desktop/bin/README.md`).

## Структура
- `app/` — Android-приложение (Kotlin, Compose).
- `native/tgwsproxy/` — исходники Telegram-прокси (Rust, GPL-3.0), см. `UPSTREAM.md`.
- `app/src/main/cpp/` — ByeDPI и hev-socks5-tunnel.
- `desktop/` — версия для Windows и Linux (Electron).
- `fdroid/` — метаданные и тексты для F-Droid.

## Лицензия
GPL-3.0. Сторонние компоненты: ByeDPI (MIT), hev-socks5-tunnel (MIT), tg-ws-proxy (MIT), tg-ws-proxy-android (GPL-3.0), JNA, ZXing и др. Полный список — в разделе «О приложении».

## Поддержка
Ошибки и вопросы: https://gitlab.com/kirillnk/localbypass/-/issues. Новости: https://t.me/localbypassfuckrkn
