#!/bin/bash
set -e
cd "$(dirname "$0")"
: "${ANDROID_JAR:?set ANDROID_JAR to android.jar}"
: "${LIBXPOSED_JAR:?set LIBXPOSED_JAR to libxposed api jar}"
: "${KEYSTORE:?set KEYSTORE}"; : "${KEY_ALIAS:?set KEY_ALIAS}"
: "${KEYSTORE_PASS:?set KEYSTORE_PASS}"; : "${KEY_PASS:?set KEY_PASS}"
rm -rf out dex && mkdir out dex
javac -encoding UTF-8 -source 8 -target 8 -cp "$ANDROID_JAR:$LIBXPOSED_JAR" -d out src/io/github/gloriagem91081_arch/spotifybannerhide/MainHook.java
d8 --lib "$ANDROID_JAR" --output dex out/io/github/gloriagem91081_arch/spotifybannerhide/*.class
aapt package -f -M AndroidManifest.xml -I "$ANDROID_JAR" -F unsigned.apk
zip -j unsigned.apk dex/classes.dex >/dev/null
zip -r unsigned.apk META-INF >/dev/null
zipalign -f 4 unsigned.apk aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" --ks-pass "pass:$KEYSTORE_PASS" --key-pass "pass:$KEY_PASS" --out SpotifyBannerHide.apk aligned.apk
echo BUILD_OK $(stat -c%s SpotifyBannerHide.apk)
