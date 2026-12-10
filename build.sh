#!/usr/bin/env bash
# Compila os módulos em ordem de dependência com javac e executa os testes (sem Gradle/Maven/JUnit).
set -euo pipefail
cd "$(dirname "$0")"
OUT=build-out; rm -rf "$OUT"; mkdir -p "$OUT"
MODULES=(nexus-testkit nexus-command-model nexus-command-lexer nexus-command-parser nexus-command-compiler
         nexus-audit-log nexus-transaction-manager nexus-intent-engine nexus-execution-runtime)
CP=""
for m in "${MODULES[@]}"; do
  [ -d "$m/src/main/java" ] || continue
  mkdir -p "$OUT/$m/classes"
  javac --release 17 -Xlint:all -Werror -d "$OUT/$m/classes" ${CP:+-cp "$CP"} $(find "$m/src/main/java" -name '*.java')
  CP="${CP:+$CP:}$OUT/$m/classes"
done
TESTCP="$CP"
TESTDIRS=""
for m in "${MODULES[@]}"; do
  [ -d "$m/src/test/java" ] || continue
  mkdir -p "$OUT/$m/test-classes"
  javac --release 17 -Xlint:all -Werror -d "$OUT/$m/test-classes" -cp "$TESTCP" $(find "$m/src/test/java" -name '*.java')
  TESTCP="$TESTCP:$OUT/$m/test-classes"
  TESTDIRS="$TESTDIRS $OUT/$m/test-classes"
done
java -cp "$TESTCP" nexus.testkit.Runner $TESTDIRS
