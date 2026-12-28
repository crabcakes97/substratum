#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if command -v "$JAVAC" >/dev/null; then compiler=("$JAVAC" --release 8); else compiler=("$JAVA" -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8); fi
"${compiler[@]}" -d "$work" app/src/main/java/projekt/substratum/modernoms/*.java tests/modernoms/OmsCoreTest.java tests/modernoms/FixtureTransactionTest.java
"$JAVA" -cp "$work" projekt.substratum.modernoms.OmsCoreTest tests/modernoms/fixtures
"$JAVA" -cp "$work" projekt.substratum.modernoms.FixtureTransactionTest tests/modernoms/fixtures
