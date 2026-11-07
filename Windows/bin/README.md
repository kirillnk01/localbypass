# Папка bin: ByeDPI (ciadpi)

Сюда кладётся движок обхода. Программа ищет его по пути:
- Windows: `bin\ciadpi.exe`
- Linux: `bin/ciadpi`

## Сборка ciadpi из исходников (ByeDPI, GPL)
Исходники: https://github.com/hufrea/byedpi (их же использует Android-версия).

### Linux
```bash
git clone https://github.com/hufrea/byedpi.git
cd byedpi
make
cp ciadpi /путь/к/localbypass-desktop/bin/ciadpi
chmod +x /путь/к/localbypass-desktop/bin/ciadpi
```

### Windows (MinGW-w64)
В README ByeDPI сборка для Windows описана так: `make windows CC=x86_64-w64-mingw32-gcc`.
1. Установите MSYS2 и в нём пакет MinGW-w64 (`mingw-w64-x86_64-gcc`), либо используйте любой установленный MinGW-w64.
2. В папке с исходниками byedpi выполните:
   ```
   make windows CC=x86_64-w64-mingw32-gcc
   ```
3. Получится `ciadpi.exe`. Скопируйте его в папку `bin`.

Проверка: запустите `ciadpi --help` (или `ciadpi.exe --help`) из командной строки. Должна появиться справка по параметрам.

## Важно
- Готовые бинарники здесь не поставляются: их нужно собрать самому или взять из доверенного источника.
- Конфигурации (`-d1 -s1+s ...`) проверены на Android-версии и взяты из проекта ByeByeDPI. На ПК поведение может отличаться: подбирайте по сайтам, которые вам нужны.
- Для некоторых конфигураций (например, с `--fake`) на Windows может понадобиться запуск от имени администратора.
