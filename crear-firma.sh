#!/data/data/com.termux/files/usr/bin/bash
# Se ejecuta en Termux, en tu celular. Crea la clave de firma y la guarda en los secretos de GitHub.
# La clave y la contraseña nunca se muestran ni se suben al repositorio.
set -euo pipefail
REPO=papuano07/mi-musica

pkg install -y openjdk-17 gh git openssl-tool
termux-setup-storage || true
sleep 5
gh auth status >/dev/null 2>&1 || gh auth login --web --git-protocol https

if gh secret list -R "$REPO" | grep -q KEYSTORE_BASE64; then
  echo "Ya hay una firma guardada. No la reemplazo, porque se romperían las actualizaciones."
  exit 1
fi

DEST="$HOME/storage/downloads/RESPALDO-firma-mi-musica"
[ -e "$DEST" ] && { echo "Ya existe $DEST. No lo sobrescribo."; exit 1; }
mkdir -p "$DEST"
PASS=$(openssl rand -hex 24)
keytool -genkeypair -keystore "$DEST/firma.p12" -storetype PKCS12 -storepass "$PASS" -keypass "$PASS" \
  -alias mimusica -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Mi Musica"
printf 'alias: mimusica\ncontrasena: %s\n' "$PASS" > "$DEST/clave.txt"

base64 -w0 "$DEST/firma.p12" | gh secret set KEYSTORE_BASE64 -R "$REPO"
printf '%s' "$PASS" | gh secret set KEYSTORE_PASSWORD -R "$REPO"
printf '%s' "$PASS" | gh secret set KEY_PASSWORD -R "$REPO"
printf '%s' mimusica | gh secret set KEY_ALIAS -R "$REPO"

echo
echo "LISTO. Respaldo en Descargas/RESPALDO-firma-mi-musica"
echo "Guárdalo en un lugar privado y bórralo de Descargas."
