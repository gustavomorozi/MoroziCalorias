#!/bin/bash
# Ubuntu ou WSL: sudo apt install default-jdk aapt dalvik-exchange zipalign apksigner libandroid-23-java
set -euo pipefail
cd "$(dirname "$0")"; rm -rf out; mkdir -p out/gen out/cls
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}; SENHA=${KS_PASS:-calorias}
# Guarde este arquivo: só com ele um APK novo atualiza o que já está instalado, sem perder os dados.
[ -f calorias.keystore ] || keytool -genkeypair -keystore calorias.keystore -storepass "$SENHA" -keypass "$SENHA" -alias calorias -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Calorias"
python3 montar.py
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A out-assets -I "$JAR" -0 arsc -F out/u.apk
javac -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d out/cls $(find src out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/cls
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f -p 4 out/u.apk out/a.apk
apksigner sign --ks calorias.keystore --ks-pass "pass:$SENHA" --min-sdk-version 26 --out MoroziCalorias.apk out/a.apk
apksigner verify --verbose --min-sdk-version 26 MoroziCalorias.apk | head -5
