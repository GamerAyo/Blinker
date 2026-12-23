#!/bin/sh
# Puts the loose files into the folders Gradle expects, then builds.
set -e
cd "$(dirname "$0")"
rm -rf src
mkdir -p src/main/java/dev/layerblinker src/main/resources/assets/layerblinker/lang
cp BlinkerScreen.java Config.java Engine.java LayerBlinkerClient.java src/main/java/dev/layerblinker/
cp fabric.mod.json src/main/resources/
cp en_us.json src/main/resources/assets/layerblinker/lang/
cp icon.png src/main/resources/assets/layerblinker/
V=9.9.4
if [ ! -x "/tmp/gradle-$V/bin/gradle" ]; then
  curl -fsSL -o /tmp/gradle.zip "https://services.gradle.org/distributions/gradle-$V-bin.zip"
  unzip -q -o /tmp/gradle.zip -d /tmp
fi
"/tmp/gradle-$V/bin/gradle" --no-daemon "$@"
