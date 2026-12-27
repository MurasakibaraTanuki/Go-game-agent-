#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -encoding UTF-8 --release 8 -d "$classes" \
  android/src/org/gomasters/mobile/{PuzzleLibrary,PuzzleCatalog,GameRecord}.java \
  android/tools/BuildPuzzleCatalog.java
java -cp "$classes" org.gomasters.mobile.BuildPuzzleCatalog goproblemsSGF "${1:?expected output path}"
