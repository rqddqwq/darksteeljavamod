#!/bin/sh
# Temporary verification script: compile the mod sources against the cached
# Mindustry dependencies jar and report any errors.
set -e

CACHE="$HOME/.gradle/caches/modules-2/files-2.1/Anuken/Mindustry/v160"
DEP=$(find "$CACHE" -name '*.jar' | head -1)
if [ -z "$DEP" ]; then
    echo "NO_DEP_JAR_FOUND"
    exit 1
fi
echo "DEP=$DEP"

OUT=/tmp/ds_verify_classes
rm -rf "$OUT"
mkdir -p "$OUT"

find src -name '*.java' > /tmp/ds_sources.txt
echo "SOURCE_COUNT=$(wc -l < /tmp/ds_sources.txt)"

javac -nowarn -encoding UTF-8 -source 17 -target 17 \
    -cp "$DEP" -d "$OUT" @/tmp/ds_sources.txt 2>&1 | head -40

echo "JAVAC_EXIT=$?"
echo "--- compiled classes ---"
ls "$OUT/darksteel/content/"
