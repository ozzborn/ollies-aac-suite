#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 4 ]; then
  echo "Usage: ./deploy.sh <uat|prod> <kid|parent|teacher> <version_code> <version_name>"
  exit 1
fi

ENV="$1"
MODULE="$2"
V_CODE="$3"
V_NAME="$4"
OTA_NAME="ollies_app_${MODULE}"

FLAVOR=$(echo "$ENV" | sed 's/./\U&/')
./gradlew ":app-${MODULE}:assemble${FLAVOR}Debug"

APK_PATH="$HOME/aac-suite/app-${MODULE}/build/outputs/apk/${ENV}/debug/app-${MODULE}-${ENV}-debug.apk"
(cd /opt/aac-ota && ./publish.sh "$ENV" "$OTA_NAME" "$V_CODE" "$V_NAME" "$APK_PATH")
