#!/usr/bin/env sh
set -eu

PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
BUILD_DIR=$(mktemp -d "${TMPDIR:-/tmp}/ncfu-core-tests.XXXXXX")
trap 'rm -rf "$BUILD_DIR"' EXIT INT TERM

find "$PROJECT_DIR/app/src/main/java/ru/ncfu/campus/core" \
     "$PROJECT_DIR/app/src/test/java/ru/ncfu/campus/core" \
     -name '*.java' -print > "$BUILD_DIR/sources.txt"

javac --release 11 -d "$BUILD_DIR/classes" @"$BUILD_DIR/sources.txt"
java -cp "$BUILD_DIR/classes" ru.ncfu.campus.core.CoreTests

if [ "${1:-}" = "--live" ]; then
    java -cp "$BUILD_DIR/classes" ru.ncfu.campus.core.LiveApiSmoke
fi
