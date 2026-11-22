# Источник libtgwsproxy.so

- Проект: https://github.com/amurcanov/tg-ws-proxy-android
- Коммит: 540e588d15fbdf806f694fbe0b952ff044d39a07 (Merge PR #281, 2026-10-06)
- Лицензия: GNU GPL v3 (файл LICENSE в этой папке)
- Файлы скопированы из upstream без изменений: `src/`, `Cargo.toml`, `Cargo.lock`.

Библиотека, которую сейчас использует Vanta на Android (`app/src/play/jniLibs/`), побайтно совпадает с
`jniLibs` в upstream. Мы её не пересобирали, поэтому сборка из этих исходников может дать другой файл.
Для F-Droid нужно собрать её из исходников (см. build_android.sh) и проверить сборку.
