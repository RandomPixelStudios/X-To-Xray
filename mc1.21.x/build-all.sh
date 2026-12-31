#!/bin/sh
# Builds the jars for all Minecraft 1.21 versions into the folder "jars".
set -e
cd "$(dirname "$0")"
mkdir -p jars
for target in 1.21.11 1.21.10 1.21.8 1.21.5 1.21.4 1.21.3 1.21.1; do
  rm -rf build/libs
  ./gradlew build -Ptarget=$target --console=plain -q
  for jar in build/libs/*.jar; do
    case $jar in *-sources.jar|*-gametest*.jar) ;; *) cp "$jar" jars/ ;; esac
  done
done
ls jars
