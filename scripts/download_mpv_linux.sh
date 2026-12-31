#!/bin/bash
set -euo pipefail

RELEASE_TAG="native-libmpv-linux-v1"
ASSET_NAME="libmpv-linux-x86_64.tar.xz"
DOWNLOAD_URL="https://github.com/ensodai/avalon-media-card/releases/download/${RELEASE_TAG}/${ASSET_NAME}"
ARCHIVE_SHA256="9670fb3493831d726a281d2a4a6fa96af4a546b1fd92768906f8ad334b867ee4"
LIB_SHA256="d0bf82d9dc4db3e7ed9530380b01727e63577f32afc0e611e97f38adc0324925"

CLIENT_DIR="client/src/jvmMain/resources/linux-x86-64"
DESKTOP_DIR="desktopApp/src/jvmMain/resources/linux-x86-64"

check_installed() {
    local file_path="$1"
    [ -f "$file_path" ] && [ "$(sha256sum "$file_path" | awk '{print $1}')" = "$LIB_SHA256" ]
}

if check_installed "$CLIENT_DIR/libmpv.so.2" && check_installed "$DESKTOP_DIR/libmpv.so.2"; then
    echo "[MPV Linux] libmpv.so.2 (${RELEASE_TAG}) уже установлен. Скачивание пропущено."
    exit 0
fi

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

echo "[MPV Linux] Скачивание ${DOWNLOAD_URL}..."
curl -fSL -o "$TMP_DIR/$ASSET_NAME" "$DOWNLOAD_URL"

ACTUAL_SHA256="$(sha256sum "$TMP_DIR/$ASSET_NAME" | awk '{print $1}')"
if [ "$ACTUAL_SHA256" != "$ARCHIVE_SHA256" ]; then
    echo "[MPV Linux] ОШИБКА: несовпадение SHA-256 архива (ожидался $ARCHIVE_SHA256, получен $ACTUAL_SHA256)."
    exit 1
fi

echo "[MPV Linux] Распаковка libmpv.so.2..."
tar -C "$TMP_DIR" -xJf "$TMP_DIR/$ASSET_NAME" libmpv.so.2

mkdir -p "$CLIENT_DIR" "$DESKTOP_DIR"
cp "$TMP_DIR/libmpv.so.2" "$CLIENT_DIR/libmpv.so.2"
cp "$TMP_DIR/libmpv.so.2" "$CLIENT_DIR/libmpv.so"
cp "$TMP_DIR/libmpv.so.2" "$DESKTOP_DIR/libmpv.so.2"
cp "$TMP_DIR/libmpv.so.2" "$DESKTOP_DIR/libmpv.so"

echo "[MPV Linux] Успешно установлен libmpv.so.2 (${RELEASE_TAG})."
