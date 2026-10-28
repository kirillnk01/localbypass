# LocalBypass 1.7 — инструкция для разработчика

Telegram-канал проекта: https://t.me/localbypassfuckrkn

Пользовательская инструкция: см. `GUIDE.md`. Список изменений: `CHANGELOG.md`.

## Состав проекта

```
app/src/main/
├── cpp/                       ByeDPI (core), JNI-обёртка, CMakeLists.txt
├── jni/                       ndk-build для hev-socks5-tunnel (как в ByeByeDPI)
│   ├── Android.mk, Application.mk
│   └── hev-socks5-tunnel/     исходники туннеля (MIT)
├── jniLibs/                   libtgwsproxy.so (готовая сборка, GPLv3) и лицензии
├── AndroidManifest.xml
├── res/                       иконка, строки, тема
└── java/com/localbypass/app/
    ├── MainActivity.kt         вкладки, навигация (Overlay), запуск/остановка
    ├── LocalBypassApp.kt       инициализация, приёмник статусов, переподключение, история
    ├── state/
    │   ├── Status.kt           OFF, STARTING, ON, STOPPING, ERROR
    │   ├── StatusBus.kt        broadcast статусов между процессами
    │   ├── AppState.kt         все настройки (SharedPreferences) и StateFlow
    │   ├── AppLog.kt           журнал в app.log
    │   └── History.kt          история сеансов в sessions.txt
    ├── vpn/
    │   ├── AetherVpnService.kt ByeDPI → VpnService → hev → SOCKS5 (процесс :aether)
    │   ├── AetherController.kt единая точка запуска/остановки
    │   ├── NativeCore.kt       JNI-мост к libbyedpi.so
    │   ├── AetherPresets.kt     10 встроенных конфигураций, свои конфигурации, теги
    │   ├── AetherTileService.kt плитка быстрых настроек
    │   └── BootReceiver.kt     автозапуск после перезагрузки
    ├── tg/
    │   ├── VantaProxyService.kt  foreground-сервис прокси
    │   ├── VantaController.kt
    │   └── TgNative.kt           JNA-мост к libtgwsproxy.so
    ├── net/Probe.kt            замеры задержки (прямо и через SOCKS5)
    ├── util/                   валидация, ByeArgs, буфер обмена, QR, share, Diagnostics
    └── ui/                     экраны (Welcome с пейджером, Aether, Vanta, Settings, About, AppPicker)
```

## Конфигурации Aether

- Встроенные конфигурации — строки аргументов из `proxytest_strategies.list` (ByeByeDPI, GPLv3). Не выдумывайте флаги: проверяйте по этому файлу.
- Выбранная конфигурация хранится в `aether_preset` (идентификатор `b1`…`b10` или `custom:<имя>`).
- `AetherController.start` передаёт в сервис готовую строку аргументов через `EXTRA_ARGS`. Сервис не знает о списке конфигураций.
- Смена конфигурации во время работы: `AppState.pendingRestart = true`, затем остановка. `LocalBypassApp` запускает сервис заново после статуса OFF с паузой 1.5 с.

## Ключевые решения

**Aether в отдельном процессе.** ByeDPI хранит состояние в глобальных переменных нативного кода и не может быть запущен повторно в том же процессе. Поэтому сервис работает в `:aether`, а при остановке процесс завершается (`Process.killProcess`). Статусы между процессами передаются broadcast-ами (`StatusBus`).

**Приёмник статусов только в основном процессе.** `LocalBypassApp.isMainProcess()` проверяет имя процесса. Иначе переподключение и запись истории выполнялись бы дважды.

**Состояние STOPPING.** Пока сервис завершается, кнопка заблокирована. Это устраняет гонку при быстром повторном включении.

**Аргументы ByeDPI.** Первым элементом всегда идёт `ciadpi` (ByeDPI читает `argv` с индекса 1), затем `--ip 127.0.0.1 --port 1080`, затем стратегия или свои параметры. Свои параметры проверяются `ByeArgs.parse`.

**Исключение приложений.** Через `Builder.addDisallowedApplication` для каждого выбранного пакета. Сам LocalBypass всегда исключён, иначе был бы цикл.

**Vanta через JNA.** `libtgwsproxy.so` экспортирует C-функции `StartProxy`, `StopProxy`, `SetCfProxyCacheDir`, `GetSecretWithPrefix`, `FreeString`. Интерфейс `TgLib` повторяет их сигнатуры.

**Почему не xjasonlyu/tun2socks.** Это Go-проект, для Android его нужно собирать через cgo или gomobile с NDK. ByeByeDPI уже содержит hev-socks5-tunnel на C, который делает то же самое. Чтобы подключить Go-версию, нужно заменить `NativeCore.startTunnel` на экспорт Go-библиотеки и добавить сборку через `go build -buildmode=c-shared`.

## Сборка

### Требования
- Android Studio Ladybug (2024.2) или новее.
- Android SDK 35 (compileSdk), минимальный Android 8.0 (minSdk 26).
- NDK и CMake 3.22.1: `Settings → Languages & Frameworks → Android SDK → SDK Tools`.
- JDK 17 (встроен в Android Studio).

### Шаги
1. `File → Open` и выберите папку проекта.
2. Дождитесь Gradle Sync. При первой сборке:
   - задача `runNdkBuild` вызывает `ndk-build` и собирает `libhev-socks5-tunnel.so` в `jniLibs`;
   - CMake собирает `libbyedpi.so` из `app/src/main/cpp`.
3. `Build → Build Bundle(s) / APK(s) → Build APK(s)` для отладочной сборки.
4. Для релиза: `Build → Generate Signed Bundle / APK`. Ключ храните вне репозитория.

### Если сборка падает

| Ошибка | Что сделать |
|---|---|
| `NDK not configured` | Установите NDK через SDK Manager, затем `File → Sync Project`. |
| `runNdkBuild: ndk-build not found` | Проверьте путь `Android SDK → NDK`. Должна быть папка с `ndk-build`. |
| `CMake 3.22.1 was not found` | Установите CMake нужной версии в SDK Tools. |
| `jni.h not found` | Установите NDK и CMake. JNI-заголовки входят в NDK. |
| `Unresolved reference: TrafficStats` | Не должно быть, `android.net.TrafficStats` входит в SDK. Проверьте `compileSdk = 35`. |
| `Duplicate class` для JNA | Удалите лишние зависимости JNA, оставьте `net.java.dev.jna:jna:5.14.0@aar`. |
| `Cannot access class 'androidx.compose...'` | Синхронизируйте BOM: версия `compose-bom:2024.09.03`. |

Компоненты собраны из проверенных коммитов (см. `THIRD_PARTY.md`). Исходный код Kotlin в этой поставке не компилировался в среде разработки: первую сборку делайте в Android Studio и сообщайте об ошибках.

## Тестирование

### Ручной чек-лист
- [ ] Первый запуск: приветствие открывается, кнопка «Перейти к Aether» работает.
- [ ] Aether: кнопка → системный запрос VPN → «Защищённое соединение активно», таймер идёт, скорость обновляется.
- [ ] Aether: «Проверить соединение» показывает время ответа.
- [ ] Aether: выключение кнопкой и через уведомление. Статус «Останавливаю…» виден, кнопка неактивна.
- [ ] Aether: быстро выключить и сразу включить. Сервис должен запуститься без ошибок.
- [ ] Aether: исключить приложение из VPN, проверить, что оно ходит напрямую.
- [ ] Aether: неверные параметры ByeDPI подсвечиваются и не сохраняются.
- [ ] Aether: переподключение. Вызовите обрыв туннеля (например, включите режим полёта на секунду) и проверьте, что сервис поднимется сам.
- [ ] Плитка быстрых настроек включает и выключает Aether.
- [ ] Vanta: включить, «Применить в Telegram» открывает Telegram, прокси подключается.
- [ ] Vanta: QR-код сканируется, ссылка копируется.
- [ ] Vanta: порт, занятый другим приложением, даёт понятную ошибку.
- [ ] Vanta: «Создать новый ключ» доступен только при выключенном прокси.
- [ ] Настройки: тема переключается без перезапуска; тактильный отклик включается и выключается.
- [ ] Настройки: копирование и вставка настроек работают; секрет Vanta не копируется.
- [ ] Журнал: открывается, делится, очищается.
- [ ] История: появляются записи после каждого сеанса Aether.
- [ ] Автозапуск: включить, перезагрузить телефон, проверить запуск (на Android 12+ может не сработать для Vanta, это ограничение системы).

### Журнал для отладки
- Внутри приложения: `Настройки → Открыть журнал`.
- Через adb: `adb logcat -s Aether:* Vanta:* Reconnect:* Boot:* ByeDPI:* hev-tunnel:* tgwsproxy:*`.

## Известные ограничения

- Не проверено на реальных устройствах в этой поставке. Первым шагом убедитесь, что сборка проходит и Aether подключается.
- ByeDPI и hev-socks5-tunnel собираются только под `arm64-v8a` и `armeabi-v7a`. Для x86 нужно добавить ABI в `Application.mk` и CMake.
- Автозапуск Vanta после перезагрузки может быть запрещён Android 12+. Aether при этом работает, если VPN уже разрешён.
- Текст интерфейса на русском, локализаций нет.
- Google Play часто отклоняет приложения для обхода блокировок. Для публикации используйте GitHub Releases.

## Лицензия

Проект распространяется под GPLv3: в нём используются GPLv3-компоненты (ByeByeDPI-обёртка, libtgwsproxy.so). При публикации APK выкладывайте исходники всего проекта и сохраняйте файлы `LICENSE-*.txt` и `THIRD_PARTY.md`.


## Как выпустить обновление (для разработчика)

1. В `util/Update.kt` укажите репозиторий в константе `UPDATE_REPO`, например `"ваш_логин/localbypass"`.
2. Соберите подписанный релизный APK (см. `BUILD.md` или раздел 5 инструкции по сборке). Используйте один и тот же ключ подписи для всех версий: иначе установка обновления не пройдёт.
3. В `app/build.gradle.kts` увеличьте `versionCode` и поставьте `versionName`.
4. На GitHub: **Releases → Draft a new release**.
   - Tag: `v1.8.1` (версия из `versionName` с префиксом `v`). Для бета-версии: `v1.9.0-beta.1`.
   - Прикрепите APK, имя файла должно заканчиваться на `.apk`.
   - Для беты отметьте **Set as a pre-release**. Обычный релиз не отмечайте.
   - В описании напишите, что изменилось: первые строки показываются пользователю в окне обновления.
5. Опубликуйте. Пользователи с включённым автообновлением получат релиз при следующем запуске.

Проверка, что APK подходит: `versionName` внутри APK должен совпадать с тегом без `v`. Иначе приложение отклонит файл как непроверенный.
