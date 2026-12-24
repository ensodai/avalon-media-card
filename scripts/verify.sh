#!/usr/bin/env bash
set -euo pipefail

FULL_BUILD=false
if [[ "${1:-}" == "--full" ]]; then
  FULL_BUILD=true
fi

echo "==> [1/3] Custom detekt rules tests & Konsist architecture tests"
./gradlew :build-logic:detekt-rules:test :architecture-tests:test

echo "==> [2/3] Detekt static analysis across all modules (detektAll)"
./gradlew detektAll

if [[ "$FULL_BUILD" == "true" ]]; then
  echo "==> [3/3] Full multiplatform & plugin compilation (compileAll)"
  ./gradlew compileAll
else
  echo "==> [3/3] Skipped compileAll (pass --full to compile all targets and plugins)"
fi

echo "==> ALL GATES PASSED"
