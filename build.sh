#!/bin/sh
# Build a standalone study. Never deploy to the running application.
set -eu
cd "$(dirname "$0")"
app=${MW_HOME:-/Applications/MotiveWave.app/Contents}
sdk=${MW_SDK:-"$app/Java/mwave_sdk.jar"}
if [ ! -r "$sdk" ]; then
  printf >&2 'Set MW_SDK to your local mwave_sdk.jar.\n'
  exit 1
fi
case "${1:-test}" in
  build|test) ;;
  *) echo "Usage: ./build.sh [build|test]" >&2; exit 2 ;;
esac
mkdir -p build dist
work=$(mktemp -d build/dckr.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/src" "$work/classes" "$work/tests"

# Some desktop builds strip InnerClasses from Enums.class. The same public
# SDK types then need their binary spellings in the temporary compiler input.
lint=all
if ! javap -classpath "$sdk" -verbose com.motivewave.platform.sdk.common.Enums | grep -q '^InnerClasses:'; then
  lint=all,-auxiliaryclass
fi
prepare() {
  if [ "$lint" = all ]; then
    cp "$@" "$work/src/"
  else
    for file do
      sed 's/Enums\./Enums$/g' "$file" > "$work/src/$(basename "$file")"
    done
  fi
}

prepare src/com/qseworks/dckr/*.java
javac --release 25 -encoding UTF-8 -Xlint:"$lint" -Werror -proc:none -classpath "$sdk" \
  -d "$work/classes" "$work/src/"*.java
name=double-close-key-reversal.jar
jar --create --file "$work/$name" --date=2025-01-01T00:00:00Z --no-manifest -C "$work/classes" com

if [ "${1:-test}" = test ]; then
  # Tests load the actual packaged JAR, with local runtime support on the classpath.
  prepare test/com/qseworks/dckr/*.java test/headless/Settings.java
  javac --release 25 -encoding UTF-8 -Xlint:"$lint" -Werror -proc:none -classpath "$work/$name:$sdk" \
    -d "$work/tests" "$work/src/"*Test.java "$work/src/Settings.java"
  cp="$work/$name:$sdk:$app/Java/*:$app/javafx/*"
  java -Djava.awt.headless=true -cp "$cp:$work/tests" com.qseworks.dckr.JarTest "$work/$name"
  java -Djava.awt.headless=true -cp "$work/tests:$cp" \
    com.qseworks.dckr.StudyTest "$work/$name"
fi
mv "$work/$name" "dist/$name"
printf 'Built dist/%s\n' "$name"
