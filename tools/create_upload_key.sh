#!/bin/bash
# Makes the key that signs the versions of Swasthly sent to Google Play.
# Run it once, by yourself, in the Terminal app. The key and its password are kept
# in ~/Swasthly-private, outside the project, and are never shown.
set -euo pipefail
umask 077

folder="$HOME/Swasthly-private"
key="$folder/upload-key.jks"
settings="$folder/upload-key.properties"
keytool="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool"

if [ -e "$key" ] || [ -e "$settings" ]; then
  echo "There is already a key in $folder. Nothing was changed."
  exit 1
fi

echo "Choose a password: at least 12 letters or numbers, without spaces or symbols."
echo "Save it in your password manager. You won't see it while typing."
read -rsp "Password: " KEY_PASSWORD; echo
read -rsp "Again: " again; echo
if [ "$KEY_PASSWORD" != "$again" ]; then echo "They are different. Please run this again."; exit 1; fi
if ! [[ "$KEY_PASSWORD" =~ ^[A-Za-z0-9]{12,}$ ]]; then echo "Please use 12 or more letters and numbers."; exit 1; fi
export KEY_PASSWORD

mkdir -p "$folder"
"$keytool" -genkeypair -keystore "$key" -alias upload -keyalg RSA -keysize 4096 -validity 10950 \
  -dname "CN=Swasthly" -storepass:env KEY_PASSWORD -keypass:env KEY_PASSWORD
printf 'storeFile=%s\nalias=upload\npassword=%s\n' "$key" "$KEY_PASSWORD" > "$settings"

echo
echo "Done. Now back up this file somewhere safe, away from this Mac: $key"
