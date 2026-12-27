#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

# Ensure JDK 21 binaries (javac, keytool) are on PATH in Termux
if [ -d "/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk/bin" ]; then
  export PATH="/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk/bin:$PATH"
fi

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
APP_DIR="$ROOT_DIR/app"
CACHE_DIR="$HOME/.cache/antigravity-termux-build"
BUILD_DIR="$CACHE_DIR/build"
ANDROID_JAR="$CACHE_DIR/android-34.jar"
KEYSTORE="$CACHE_DIR/antigravity-local.jks"
OUT_APK="$ROOT_DIR/Antigravity.apk"

mkdir -p "$CACHE_DIR"

# 1. Download Android API 34 platform jar if missing
if [ ! -f "$ANDROID_JAR" ]; then
  echo "[1/7] Downloading android-34.jar..."
  curl -fL --progress-bar -o "$ANDROID_JAR" \
    "https://raw.githubusercontent.com/Sable/android-platforms/master/android-34/android.jar"
fi

# 2. Copy resources into Termux internal storage (avoids Android FUSE duplicate readdir)
echo "[2/7] Preparing build workspace..."
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex" \
  "$BUILD_DIR/res/xml" "$BUILD_DIR/res/values" "$BUILD_DIR/res/mipmap-xxxhdpi"

cp "$APP_DIR/res/xml/network_security_config.xml" "$BUILD_DIR/res/xml/"
cp "$APP_DIR/res/values/styles.xml" "$BUILD_DIR/res/values/"
cp "$APP_DIR/res/mipmap-xxxhdpi/ic_launcher.png" "$BUILD_DIR/res/mipmap-xxxhdpi/"

# 3. Compile & link resources
echo "[3/7] Compiling resources with aapt2..."
aapt2 compile --dir "$BUILD_DIR/res" -o "$BUILD_DIR/res.zip"
aapt2 link -I "$ANDROID_JAR" \
  --manifest "$APP_DIR/AndroidManifest.xml" \
  -o "$BUILD_DIR/unaligned.apk" \
  --java "$BUILD_DIR/gen" \
  "$BUILD_DIR/res.zip"

# 4. Compile Java sources (sort -u avoids Android FUSE duplicate readdir)
echo "[4/7] Compiling Java sources..."
javac --release 11 -cp "$ANDROID_JAR" -d "$BUILD_DIR/classes" \
  $(find "$APP_DIR/src" -name '*.java' | sort -u)

# 5. Convert bytecode to DEX and package into APK
echo "[5/7] Converting bytecode to classes.dex with d8..."
d8 --lib "$ANDROID_JAR" --min-api 24 --output "$BUILD_DIR/dex" \
  $(find "$BUILD_DIR/classes" -name '*.class' | sort -u)

(cd "$BUILD_DIR/dex" && aapt add "$BUILD_DIR/unaligned.apk" classes.dex)
zipalign -f 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk"

# 6. Generate local signing keystore if missing
if [ ! -f "$KEYSTORE" ]; then
  echo "[6/7] Generating local RSA signing keystore..."
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -alias antigravity \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass antigravity -keypass antigravity \
    -dname "CN=Antigravity Local, OU=Local, O=Local, L=Local, ST=Local, C=CN"
fi

# 7. Sign & verify APK
echo "[7/7] Signing and verifying APK..."
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-key-alias antigravity \
  --ks-pass pass:antigravity \
  --key-pass pass:antigravity \
  --out "$BUILD_DIR/Antigravity.apk" \
  "$BUILD_DIR/aligned.apk"

cp "$BUILD_DIR/Antigravity.apk" "$OUT_APK"
apksigner verify "$OUT_APK"
echo "Done! Output APK: $OUT_APK ($(du -h "$OUT_APK" | cut -f1))"
