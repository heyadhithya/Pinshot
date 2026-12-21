#!/bin/bash
set -eu
cd "$(dirname "$0")"
: "${PLATFORM:=$ANDROID_HOME/platforms/android-35/android.jar}"
rm -f out/classes.dex out/res.zip out/base.apk
rm -rf out/classes
mkdir -p out/classes
echo "8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82  lib/zxing-core-3.5.3.jar" | sha256sum -c -
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$PLATFORM" --manifest AndroidManifest.xml -o out/base.apk out/res.zip
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -1.8 -classpath lib/zxing-core-3.5.3.jar -proc:none -bootclasspath "$PLATFORM:$(dirname "$(command -v d8)")/core-lambda-stubs.jar" -d out/classes *.java io/nayuki/qrcodegen/*.java
else
 javac -classpath lib/zxing-core-3.5.3.jar -source 8 -target 8 -bootclasspath "$PLATFORM:$(dirname "$(command -v d8)")/core-lambda-stubs.jar" -d out/classes *.java io/nayuki/qrcodegen/*.java
fi
d8 --lib "$PLATFORM" --min-api 29 --output out lib/zxing-core-3.5.3.jar out/classes/com/framilton/pinshot/*.class out/classes/io/nayuki/qrcodegen/*.class
cd out
zip -q base.apk classes.dex
zip -q -j base.apk ../lib/NOTICE ../lib/Apache-2.0 ../LICENSE ../lib/Nayuki.txt
zipalign -f 4 base.apk aligned.apk
if [ ! -f local.jks ]; then
 keytool -genkeypair -keystore local.jks -alias local -storepass android -keypass android -keyalg RSA -validity 9000 -dname CN=Pinshot
fi
apksigner sign --ks local.jks --ks-pass pass:android --out Pinshot.apk aligned.apk
apksigner verify --verbose Pinshot.apk
