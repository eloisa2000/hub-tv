#!/bin/bash
# Uso: compilar.sh <carpeta de herramientas> <carpeta temporal>   (deja el APK en la carpeta superior)
# La version va en VERSION y tiene que subir cada vez:  VERSION=7 bash compilar.sh ...
# Firma con ../firma.jks (y su clave en ../firma.clave), que no estan en git. Se puede usar otra con FIRMA=/ruta/llave.jks
set -e
F="$(cd "$(dirname "$0")" && pwd -W)"; T="$1"; W="$2/obra-hub";
L="${FIRMA:-$F/../firma.jks}"; C="${L%.jks}.clave"
JB=$(ls -d "$T"/jdk/*/bin); BT=$(ls -d "$T"/bt/*/); AJ="$T/pf/android-7.0/android.jar"
if [ ! -f "$L" ]; then
  echo "AVISO: no encontre $L, asi que cree una firma nueva."
  echo "       El APK no se podra instalar encima de uno firmado con otra llave. Guarda bien los dos archivos."
  head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n' > "$C"
  "$JB/keytool" -genkeypair -keystore "$L" -storepass:file "$C" -keypass:file "$C" -alias hub -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Hub" 2>/dev/null
fi
rm -rf "$W"; mkdir -p "$W/prueba" "$W/clases" "$W/dex" "$W/res/raw" "$W/res/xml" "$W/res/values" "$W/res/drawable-xhdpi"
"$JB/javac" -encoding UTF-8 -d "$W/prueba" "$F"/{Lapiz,Trazo,Dibujos,Config,Clima,Pantalla,Servidor,Cvte}.java "$F"/pruebas/*.java
"$JB/java" -cp "$W/prueba" app.hub.Prueba "$F" & P="$!"
"$JB/javac" -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$AJ" -classpath "$BT/core-lambda-stubs.jar" -d "$W/clases" "$F"/*.java
"$JB/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 24 --lib "$AJ" --output "$W/dex" "$W"/clases/app/hub/*.class
"$JB/java" "$F/herramientas/Iconos.java" "$W/res/drawable-xhdpi" "Hub" "#2C2C2E"
cp "$F/pagina.html" "$W/res/raw/pagina.html"; cp "$F/red.xml" "$W/res/xml/red.xml"; cp "$F/temas.xml" "$W/res/values/temas.xml"; cp "$F"/recursos/*.jpg "$W/res/raw/"
for n in 1 2; do "$JB/keytool" -exportcert -rfc -cacerts -storepass changeit -alias "$("$JB/keytool" -list -cacerts -storepass changeit 2>/dev/null | grep -i "isrg_root_x$n" | sed 's/, [0-9].*//')" > "$W/res/raw/isrg_x$n.pem" 2>/dev/null; done
"$BT/aapt2" compile --dir "$W/res" -o "$W/res.zip"
"$BT/aapt2" link -I "$AJ" --manifest "$F/AndroidManifest.xml" -A "$F/letras" --min-sdk-version 24 --target-sdk-version 24 --version-code "${VERSION:-1}" --version-name "1.${VERSION:-1}" -o "$W/a.apk" "$W/res.zip"
"$JB/jar" --update --file "$W/a.apk" -C "$W/dex" classes.dex
"$BT/zipalign" -f 4 "$W/a.apk" "$W/b.apk"
"$JB/java" -jar "$BT/lib/apksigner.jar" sign --ks "$L" --ks-pass "file:$C" --v1-signing-enabled true --v2-signing-enabled true --out "$W/c.apk" "$W/b.apk"
wait "$P"
cp "$W/c.apk" "$F/../Hub-version-${VERSION:-1}.apk"
echo COMPILADO
