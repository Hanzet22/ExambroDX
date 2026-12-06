#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODULE="$ROOT/flutter_module"
SOURCE="$ROOT/flutter_module_source"
PIGEON_KOTLIN_OUT="$ROOT/app/src/tools/java/org/exambrodx/PigeonMessages.g.kt"

command -v flutter >/dev/null 2>&1 || {
  echo "Flutter SDK is required. Install Flutter stable and retry." >&2
  exit 1
}
command -v dart >/dev/null 2>&1 || {
  echo "Dart SDK (bundled with Flutter) is required. Install Flutter stable and retry." >&2
  exit 1
}

# Let Flutter initialize its generated Add-to-App wrapper as part of project
# creation. --no-pub can leave .android uninitialized on some SDK releases.
flutter create \
  --template module \
  --org org.exambrodx \
  --project-name exambrodx_flutter \
  --overwrite \
  "$MODULE"

cp "$SOURCE/pubspec.yaml" "$MODULE/pubspec.yaml"
mkdir -p "$MODULE/lib" "$MODULE/test" "$MODULE/pigeons"
cp "$SOURCE/lib/main.dart" "$MODULE/lib/main.dart"
cp "$SOURCE/test/widget_test.dart" "$MODULE/test/widget_test.dart"
cp "$SOURCE/pigeons/messages.dart" "$MODULE/pigeons/messages.dart"

(cd "$MODULE" && flutter pub get)

# Generate both sides from one contract. Kotlin output lives in the tools source set
# and is intentionally regenerated rather than committed as generated source.
mkdir -p "$(dirname "$PIGEON_KOTLIN_OUT")" "$MODULE/lib/src/pigeon"
(
  cd "$MODULE"
  dart run pigeon \
    --input pigeons/messages.dart \
    --dart_out lib/src/pigeon/messages.g.dart \
    --kotlin_out "$PIGEON_KOTLIN_OUT" \
    --kotlin_package org.exambrodx
)

FLUTTER_INCLUDE="$MODULE/.android/include_flutter.groovy"
if [[ ! -f "$FLUTTER_INCLUDE" ]]; then
  echo "Flutter module bootstrap did not generate the expected Gradle include script:" >&2
  echo "  $FLUTTER_INCLUDE" >&2
  echo "Flutter version:" >&2
  flutter --version >&2
  echo "Generated module directory contents:" >&2
  find "$MODULE" -maxdepth 4 -mindepth 1 -print | sort >&2
  exit 1
fi

if [[ ! -f "$PIGEON_KOTLIN_OUT" || ! -f "$MODULE/lib/src/pigeon/messages.g.dart" ]]; then
  echo "Pigeon did not generate both Kotlin and Dart bindings." >&2
  exit 1
fi

for api in ExambroHostApi ExambroFlutterApi; do
  if ! grep -q "$api" "$PIGEON_KOTLIN_OUT"; then
    echo "Pigeon Kotlin output is missing expected API: $api" >&2
    exit 1
  fi
done

echo "Verified Flutter Add-to-App include script: $FLUTTER_INCLUDE"
echo "Verified Pigeon Dart bindings: $MODULE/lib/src/pigeon/messages.g.dart"
echo "Verified Pigeon Kotlin bindings: $PIGEON_KOTLIN_OUT"
