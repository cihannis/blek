#!/usr/bin/env bash
# Android Studio olmadan APK üretir (Debian/Ubuntu):
#   sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
# Derleme için API 35 sınıfları Maven Central'daki Robolectric paketinden bir kez indirilir.
set -euo pipefail
cd "$(dirname "$0")"
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
RES_JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
CACHE=${KIVRIM_CACHE:-$HOME/.cache/kivrim}
API_JAR=$CACHE/android-35.jar
V=15-robolectric-12650502
if [ ! -s "$API_JAR" ]; then
  mkdir -p "$CACHE"
  curl -fL -o "$API_JAR.part" "https://repo1.maven.org/maven2/org/robolectric/android-all/$V/android-all-$V.jar"
  mv "$API_JAR.part" "$API_JAR"
fi
SRC=app/src/main OUT=build/apk
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes"
# Paket adı Gradle'da "namespace" ile verilir; aapt ise manifestte ister.
sed 's/<manifest /&package="com.kivrim.oyun" /' $SRC/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
aapt package -f -m -J "$OUT/gen" -M "$OUT/AndroidManifest.xml" -S $SRC/res -I "$RES_JAR" -0 arsc \
  --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 1.2 -F "$OUT/ham.apk"
javac -nowarn -encoding UTF-8 --release 8 -classpath "$API_JAR" -d "$OUT/classes" \
  $(find $SRC/java "$OUT/gen" -name '*.java') 2>&1 | grep -v '^warning: \[options\]\|^[0-9]* warning' || true
[ -f "$OUT/classes/com/kivrim/oyun/MainActivity.class" ]
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/classes.dex" "$OUT/classes"
(cd "$OUT" && aapt add ham.apk classes.dex >/dev/null)
zipalign -f 4 "$OUT/ham.apk" "$OUT/hizali.apk"
apksigner sign --ks tools/debug.keystore --ks-pass pass:android --out build/kivrim.apk "$OUT/hizali.apk"
apksigner verify --min-sdk-version 26 build/kivrim.apk
ls -l build/kivrim.apk
