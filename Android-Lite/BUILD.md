# Сборка LocalBypass (Android)

## 1. Что нужно установить
- **Android Studio** (последняя стабильная версия). Вместе с ним приходит JDK 17 (JBR).
- **Android SDK 35** (SDK Manager → SDK Platforms → Android 15).
- **NDK** и **CMake 3.22.1** (SDK Manager → SDK Tools → включите *NDK (Side by side)* и *CMake*).
  NDK нужен для ndk-build, без него сборка остановится на задаче `runNdkBuild`.

## 2. Нативные библиотеки
В папке `app/src/main/jniLibs` уже лежат готовые `libtgwsproxy.so` для arm64-v8a и armeabi-v7a.
Сборка их не удаляет и не перезаписывает.
- `libhev-socks5-tunnel.so` собирается ndk-build во время сборки и копируется в `jniLibs` задачей `copyHevLib`.
- `libbyedpi.so` собирается CMake.

Не удаляйте `libtgwsproxy.so`: без него Vanta не запустится.

## 3. Ключ подписи (делается один раз)
Ключ — это ваша личная подпись. Все будущие версии должны подписываться **этим же ключом**, иначе Android не установит обновление поверх старого приложения.

**Создайте ключ** в папке вне проекта, например `C:\keys\`. В терминале (Android Studio → Terminal) выполните:
```
keytool -genkeypair -v -keystore C:\keys\localbypass-release.jks -alias localbypass -keyalg RSA -keysize 2048 -validity 10000
```
`keytool` спросит пароль хранилища (store password), пароль ключа (key password) и данные владельца (имя можно указать любое).
Запишите оба пароля.

**Важно:**
- Сохраните файл `localbypass-release.jks` и пароли в надёжном месте (менеджер паролей, резервная копия). Потеря ключа означает, что обновить приложение уже нельзя: придётся публиковать новое приложение с другим именем пакета.
- Никому не передавайте ключ и не выкладывайте его в GitHub.

## 4. Подключите ключ к проекту
Создайте файл `keystore.properties` в **корне проекта** (рядом с `settings.gradle.kts`):
```
storeFile=C:/keys/localbypass-release.jks
storePassword=ВАШ_ПАРОЛЬ_ХРАНИЛИЩА
keyAlias=localbypass
keyPassword=ВАШ_ПАРОЛЬ_КЛЮЧА
```
Путь пишите с прямыми слешами `/`. Файл уже внесён в `.gitignore`, в репозиторий он не попадёт.

Если `keystore.properties` нет, release-сборка будет без подписи, и такой APK не установится на телефон.

## 5. Сборка
**Через Android Studio:** Build → Generate Signed Bundle / APK → APK → release. Если `keystore.properties` заполнен, Gradle подпишет APK ключом из него, отдельно выбирать ключ не нужно.

**Через командную строку** (из корня проекта):
```
gradlew assembleRelease
```
Готовый файл: `app/build/outputs/apk/release/app-release.apk`.

## 6. Проверка подписи
```
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```
Должна появиться строка `Verified using v2 scheme (APK Signature Scheme v2): true`.
`apksigner` лежит в `Android SDK\build-tools\<версия>\`.

## 7. Публикация
1. Поднимите версию по `VERSION_GUIDE.md`.
2. На GitHub создайте релиз с тегом `v<versionName>`.
3. Прикрепите APK и переименуйте его в `LocalBypass.apk` (именно это имя нужно: по нему работают ссылки и QR-коды в приложениях). Полный набор файлов и имена — в `desktop/RELEASING.md`.

## 8. Если сборка упала
- **`NDK not configured`** или ошибка на `runNdkBuild`: установите NDK в SDK Manager, затем повторите.
- **`libtgwsproxy.so` пропал**: восстановите папку `app/src/main/jniLibs` из архива проекта. Сборка её не удаляет, так что такого быть не должно; если пропал, значит файлы удалены вручную или другой программой.
- **Ошибка подписи**: проверьте пути и пароли в `keystore.properties`, путь должен указывать на существующий файл.
- Для остальных ошибок пришлите текст из вкладки **Build**.
