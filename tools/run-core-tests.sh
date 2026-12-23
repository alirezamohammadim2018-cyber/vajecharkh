#!/bin/sh
# Runs the core tests with only kotlinc and the JUnit4 jars (no Android SDK, no Gradle).
set -e
cd "$(dirname "$0")/.."
KOTLINC=${KOTLINC:-kotlinc}; LIBS=${JUNIT_LIBS:-/usr/share/java}
OUT=$(mktemp -d)
CP="$LIBS/junit4.jar:$LIBS/hamcrest-core.jar"
"$KOTLINC" -cp "$CP" -d "$OUT" core/src/main/kotlin core/src/test/kotlin -jvm-target 17 -include-runtime
java -cp "$OUT:core/src/main/resources:$CP:$(dirname "$(command -v "$KOTLINC")")/../lib/kotlin-stdlib.jar" org.junit.runner.JUnitCore \
  ir.farsibazi.core.WordBankTest ir.farsibazi.core.EngineTest ir.farsibazi.core.GeneratorTest \
  ir.farsibazi.core.LayoutTest ir.farsibazi.core.DownloadTest
rm -rf "$OUT"
