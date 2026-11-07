# Сборка установщиков

Требования: Node.js 20 или новее, npm.

```bash
npm install
npm test                 # тесты логики
npm run check            # проверка синтаксиса
npm run build:win        # установщик Windows (.exe), нужна Windows или Wine
npm run build:linux      # AppImage для Linux
```

Перед сборкой положите `ciadpi` (или `ciadpi.exe`) в папку `bin` и скопируйте tg-ws-proxy в `resources/tg-ws-proxy` (см. README в этих папках). Без них программа откроется, но Aether и Vanta сообщат, что компонент не найден.

Релизы на GitHub: прикрепите установщик `.exe` для Windows и `.AppImage` для Linux к релизу с тегом `vX.Y.Z`. Программа выбирает файл по расширению. Тег должен быть номером версии, например `v2.0.1`.

## Сборка AppImage на Windows
AppImage собирается только в Linux-среде. Electron-builder на Windows скачивает Linux-утилиту `mksquashfs`, которую Windows не запускает, поэтому сборка падает с ошибкой «mksquashfs: file does not exist». Режим разработчика и права администратора здесь не помогают.

Собирайте в WSL (Ubuntu):
1. В PowerShell от администратора: `wsl --install -d Ubuntu`, затем перезагрузка и первый запуск Ubuntu.
2. В Ubuntu установите Node.js 20 и утилиты сборки:
   ```
   curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
   sudo apt install -y nodejs squashfs-tools
   ```
3. Скопируйте проект внутрь WSL (не в /mnt/c, там сборка медленнее и есть проблемы с правами). Например, распакуйте архив `localbypass-desktop.zip` в `~/localbypass-desktop`.
4. В папке проекта:
   ```
   npm install
   npm run build:linux
   ```
5. Готовый файл `dist/LocalBypass-Linux.AppImage`. Он доступен из Windows по пути `\\wsl$\Ubuntu\home\<пользователь>\localbypass-desktop\dist`.

Сборка Windows-установщика (`npm run build:win`) работает на Windows без WSL.
