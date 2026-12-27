#!/usr/bin/env bash
set -e
cd ~/aac-suite
cp /opt/aac-ota/tts_server.py /opt/aac-ota/nginx.conf server/
cp /opt/aac-ota/releases/uat/sim.html server/uat_sim.html
cp /opt/aac-ota/releases/prod/index.html server/prod_index.html
git add .
if git diff --cached --quiet; then
  echo "Nothing new to commit."
  exit 0
fi
MSG="${1:-Update Ollies AAC Suite}"
git commit -m "$MSG"
git push
