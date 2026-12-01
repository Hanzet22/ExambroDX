#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODULE="$ROOT/flutter_module"
SOURCE="$ROOT/flutter_module_source"

command -v flutter >/dev/null 2>&1 || {
  echo "Flutter SDK is required. Install Flutter stable and retry." >&2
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
mkdir -p "$MODULE/lib" "$MODULE/test"
cp "$SOURCE/lib/main.dart" "$MODULE/lib/main.dart"
cp "$SOURCE/test/widget_test.dart" "$MODULE/test/widget_test.dart"

(cd "$MODULE" && flutter pub get)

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

echo "Verified Flutter Add-to-App include script: $FLUTTER_INCLUDE"
