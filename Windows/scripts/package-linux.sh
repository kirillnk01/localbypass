#!/usr/bin/env bash
# Builds the Linux installers (DEB + AppImage) on a Linux host.
#
# By default the official Linux ByeDPI binary is downloaded during the build,
# because dop/ contains only ciadpi.exe. Pass --no-download to use a ciadpi that
# you placed in dop/ yourself.
set -euo pipefail

cd "$(dirname "$0")/.."

DOWNLOAD=true
for arg in "$@"; do
    case "$arg" in
        --no-download) DOWNLOAD=false ;;
        *) echo "unknown argument: $arg" >&2; exit 2 ;;
    esac
done

if [[ "$DOWNLOAD" == "true" ]]; then
    ./gradlew packageLinux -PdownloadByeDpi=true --console=plain
else
    ./gradlew packageLinux --console=plain
fi

echo
echo "Packages:"
find composeApp/build/compose/binaries -maxdepth 3 -type f \
    \( -name '*.deb' -o -name '*.AppImage' \) -print 2>/dev/null || true
