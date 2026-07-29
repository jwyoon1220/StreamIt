#!/usr/bin/env bash
# StreamIt 서버 재배포 스크립트
# 사용법: ./deploy.sh
set -e

cd "$(dirname "$0")"

echo "[1/3] Building JARs..."
./gradlew buildJars --no-daemon

echo "[2/3] Restarting DB service..."
sudo systemctl restart streamit-db.service
sleep 4

echo "[3/3] Restarting Web service..."
sudo systemctl restart streamit-web.service
sleep 6

echo ""
echo "=== Status ==="
systemctl is-active streamit-db.service  && echo "DB:  OK" || echo "DB:  FAILED"
systemctl is-active streamit-web.service && echo "Web: OK" || echo "Web: FAILED"
echo ""
echo "Done. Check logs: sudo journalctl -u streamit-web.service -f"
