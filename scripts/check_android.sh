#!/usr/bin/env bash
set -euo pipefail

ca=${1:?Pass the local TLS lab public CA}
public_ca=$(base64 < "$ca" | tr -d '\r\n')
if [[ $# == 1 ]]; then
  ./gradlew --dependency-verification=strict :app:assembleDebug :app:assembleDebugAndroidTest
  set -- "$ca" app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
fi
if [[ $# != 3 ]]; then
  echo "Pass the CA and either both APK paths or neither APK path." >&2
  exit 2
fi
adb install -r "$2"
adb install -r -t "$3"
mkdir -p app/build/reports
log=app/build/reports/pqlab-instrumentation.txt
adb shell am instrument -w -e pqlabCa "$public_ca" -e pqlabHost "${PQLAB_TEST_HOST:-EMULATOR}" \
  -e pqlabPqCert "${PQLAB_TEST_PQ_CERT:-false}" -e requireHybrid "${PQLAB_TEST_REQUIRE_HYBRID:-false}" \
  dev.navalcode.pqlab.test/androidx.test.runner.AndroidJUnitRunner | tee "$log"
grep -Eq 'OK \([1-9][0-9]* tests?\)' "$log"
