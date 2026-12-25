#!/bin/sh
# Avvio di RadioLocal su Linux (equivalente di start.bat).
# Richiede curl o wget al primo avvio, per scaricare il JRE con JavaFX.
set -eu

JAR_NAME=RadioLocal.jar
JRE_REPO=https://cdn.azul.com/zulu/bin
JRE=zulu21.28.85-ca-fx-jre21.0.0-linux_x64

BASE_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JRE_DIR="$BASE_DIR/jre"
TMP_DIR="$BASE_DIR/temp"
JAVA="$JRE_DIR/$JRE/bin/java"
JRE_ARCHIVE="$TMP_DIR/$JRE.tar.gz"

# i percorsi dell'applicazione (config, res, log) sono relativi a questa cartella
cd "$BASE_DIR"

if [ "$(uname -m)" != "x86_64" ]; then
    echo "Architettura non supportata: $(uname -m) (serve x86_64)" >&2
    exit 1
fi

if [ ! -x "$JAVA" ]; then
    echo "JRE $JRE non trovato in $JRE_DIR, lo scarico..."
    mkdir -p "$TMP_DIR" "$JRE_DIR"
    if command -v curl >/dev/null 2>&1; then
        curl -fL -o "$JRE_ARCHIVE" "$JRE_REPO/$JRE.tar.gz"
    elif command -v wget >/dev/null 2>&1; then
        wget -O "$JRE_ARCHIVE" "$JRE_REPO/$JRE.tar.gz"
    else
        echo "Serve curl oppure wget per scaricare il JRE" >&2
        exit 1
    fi
    echo "estraggo il JRE"
    tar -xzf "$JRE_ARCHIVE" -C "$JRE_DIR"
    rm -f "$JRE_ARCHIVE"
    rmdir "$TMP_DIR" 2>/dev/null || true
fi

echo "avvio $JAR_NAME"
exec "$JAVA" -jar "$BASE_DIR/dist/$JAR_NAME" "$@"
