#!/usr/bin/env bash
set -euo pipefail

ca=${1:?Pass the local TLS lab public CA}
public_ca=$(base64 < "$ca" | tr -d '\r\n')
./gradlew --dependency-verification=strict :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p app/build/reports
log=app/build/reports/pqlab-instrumentation.txt
adb shell am instrument -w -e pqlabCa "$public_ca" -e pqlabHost "${PQLAB_TEST_HOST:-EMULATOR}" \
  -e pqlabPqCert "${PQLAB_TEST_PQ_CERT:-false}" -e requireHybrid "${PQLAB_TEST_REQUIRE_HYBRID:-false}" \
  dev.navalcode.pqlab.test/androidx.test.runner.AndroidJUnitRunner | tee "$log"
grep -Eq 'OK \([1-9][0-9]* tests?\)' "$log"
