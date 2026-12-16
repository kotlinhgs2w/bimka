#!/usr/bin/env bash
# Build the standalone Android app using only the official SDK and a JDK.
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
bt="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
[[ -f "$jar" && -x "$bt/d8" ]] || {
    echo 'Install platforms;android-35 and build-tools;35.0.0 with sdkmanager.' >&2
    exit 2
}

src="$PWD/app/src/main"
out="$PWD/build"
mkdir -p "$out"
tmp="$(mktemp -d)"
trap 'rm -rf -- "$tmp"' EXIT
mkdir "$tmp/classes" "$tmp/dex" "$tmp/gen"
"$bt/aapt2" compile --dir "$src/res" -o "$tmp/res.zip"
assets=()
if [[ -d "$src/assets" ]]; then assets=(-A "$src/assets"); fi
"$bt/aapt2" link -I "$jar" --manifest "$src/AndroidManifest.xml" \
    --java "$tmp/gen" "${assets[@]}" -o "$tmp/raw.apk" "$tmp/res.zip"

compiler=(javac)
if ! command -v javac >/dev/null; then
    compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
mapfile -d '' -t sources < <(find "$src/java" "$tmp/gen" -name '*.java' -print0)
"${compiler[@]}" -source 8 -target 8 -Xlint:-options -encoding UTF-8 \
    -bootclasspath "$jar" -d "$tmp/classes" "${sources[@]}"
(cd "$tmp/classes" && zip -q -r "$tmp/input.jar" .)
"$bt/d8" --release --min-api 24 --lib "$jar" --output "$tmp/dex" "$tmp/input.jar"
(cd "$tmp/dex" && zip -q -0 "$tmp/raw.apk" classes*.dex)
"$bt/zipalign" -f 4 "$tmp/raw.apk" "$tmp/aligned.apk"

if [[ -n "${RDM_KEYSTORE:-}" ]]; then
    : "${RDM_KEY_ALIAS:?Missing RDM_KEY_ALIAS}"
    : "${RDM_STORE_PASS:?Missing RDM_STORE_PASS}"
    export RDM_KEY_PASS="${RDM_KEY_PASS:-$RDM_STORE_PASS}"
else
    echo "Using a temporary test certificate. Do not publish this APK as an update."
    RDM_KEYSTORE="$tmp/test.p12"
    RDM_KEY_ALIAS=test
    export RDM_STORE_PASS="$(openssl rand -hex 20)"
    export RDM_KEY_PASS="$RDM_STORE_PASS"
    keytool -genkeypair -storetype PKCS12 -keystore "$RDM_KEYSTORE" \
        -storepass:env RDM_STORE_PASS -keypass:env RDM_KEY_PASS \
        -alias test -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=Real Drive Mobile Test'
fi
apk="$tmp/REAL-DRIVE-MOBILE.apk"
"$bt/apksigner" sign --ks "$RDM_KEYSTORE" --ks-key-alias "$RDM_KEY_ALIAS" \
    --ks-pass env:RDM_STORE_PASS --key-pass env:RDM_KEY_PASS \
    --out "$apk" "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose --print-certs "$apk"
"$bt/zipalign" -c 4 "$apk"
unzip -tq "$apk"
"$bt/aapt" dump badging "$apk" > "$tmp/meta.txt"
grep -F "package: name='com.realdrive.mobile'" "$tmp/meta.txt"
grep -F "launchable-activity: name='com.realdrive.mobile.MainActivity'" "$tmp/meta.txt"
"$bt/dexdump" "$tmp/dex/classes.dex" > "$tmp/dex.txt"
grep -Fq "Lcom/realdrive/mobile/MainActivity;" "$tmp/dex.txt"
mv "$apk" "$out/"
(cd "$out" && sha256sum REAL-DRIVE-MOBILE.apk | tee REAL-DRIVE-MOBILE.apk.sha256)
