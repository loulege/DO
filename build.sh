#!/bin/sh
# 构建 DO 安卓安装包（不依赖 Gradle）：aapt2 → javac → d8 → zipalign → apksigner
# 需要：JDK 17、Android SDK（platforms;android-34、build-tools;34.0.0）、zip
# 可选环境变量：ANDROID_SDK / JAVA_HOME / AAPT2 / ZIPALIGN / KEYSTORE / KEYSTORE_PASS
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)

SDK=${ANDROID_SDK:-$HOME/android-sdk}
BT=${BUILD_TOOLS:-$SDK/build-tools/34.0.0}
JAR=${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}
JH=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-arm64}
AAPT2=${AAPT2:-$BT/aapt2}
ZALIGN=${ZIPALIGN:-$BT/zipalign}
KS=${KEYSTORE:-$ROOT/keystore.jks}
KS_PASS=${KEYSTORE_PASS:-dayapp123}
OUT=$ROOT/out
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "[1/6] 编译资源"
"$AAPT2" compile --dir "$ROOT/res" -o "$OUT/res.zip"
"$AAPT2" link -o "$OUT/base.apk" -I "$JAR" --manifest "$ROOT/AndroidManifest.xml" \
  -R "$OUT/res.zip" --java "$OUT/gen" --min-sdk-version 26 --target-sdk-version 34 \
  --version-code ${VC:-8} --version-name ${VN:-1.7}

echo "[2/6] 编译 Java"
find "$ROOT/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JH/bin/javac" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" \
  -d "$OUT/classes" @"$OUT/sources.txt"

echo "[3/6] 转 dex"
find "$OUT/classes" -name '*.class' > "$OUT/classlist.txt"
"$BT/d8" --lib "$JAR" --min-api 26 --output "$OUT/dex" @"$OUT/classlist.txt"

echo "[4/6] 打包"
cp "$OUT/base.apk" "$OUT/app.apk"
(cd "$OUT/dex" && zip -q -j ../app.apk classes.dex)
"$ZALIGN" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"

echo "[5/6] 签名"
if [ ! -f "$KS" ]; then
  "$JH/bin/keytool" -genkeypair -keystore "$KS" -alias myrili \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -storepass "$KS_PASS" -keypass "$KS_PASS" -dname "CN=DO"
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KS_PASS" --out "$ROOT/DO.apk" "$OUT/aligned.apk"

echo "[6/6] 校验"
"$BT/apksigner" verify "$ROOT/DO.apk"
ls -lh "$ROOT/DO.apk"
echo "完成 -> $ROOT/DO.apk"
