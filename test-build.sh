#!/bin/bash
set -eu
cd "$(dirname "$0")"
: "${PLATFORM:=$ANDROID_HOME/platforms/android-35/android.jar}"
mkdir -p out/test
aapt2 link -I "$PLATFORM" --manifest tests/AndroidManifest.xml -o out/tests.apk
cp="$PLATFORM:$(dirname "$(command -v d8)")/core-lambda-stubs.jar"
if [ -n "${ECJ:-}" ];then
 java -jar "$ECJ" -1.8 -proc:none -bootclasspath "$cp" -classpath out/classes -d out/test tests/Check.java
else
 javac -source 8 -target 8 -bootclasspath "$cp" -classpath out/classes -d out/test tests/Check.java
fi
d8 --lib "$PLATFORM" --classpath out/classes --min-api 29 --output out/test out/test/com/framilton/pinshot/Check.class
cd out/test
zip -q ../tests.apk classes.dex
zipalign -f 4 ../tests.apk ../alignedtest.apk
apksigner sign --ks ../local.jks --ks-pass pass:android --out ../test.apk ../alignedtest.apk
