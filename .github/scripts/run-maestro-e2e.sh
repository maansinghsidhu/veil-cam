#!/usr/bin/env bash
set -euo pipefail

export PATH="$HOME/.maestro/bin:$PATH"
mkdir -p maestro-artifacts maestro-artifacts/buttons maestro-artifacts/i18n

if ! command -v maestro >/dev/null 2>&1; then
  echo "Installing Maestro CLI..."
  curl -Ls "https://get.maestro.mobile.dev" | bash
fi
maestro --version

if ! python3 -c "import PIL" >/dev/null 2>&1; then
  echo "Installing Pillow for contact sheets..."
  python3 -m pip install --quiet pillow
fi

APK=$(find app/build/outputs/apk/foss/debug -name "*.apk" | head -n 1)
echo "Installing $APK..."
adb install -r "$APK"

# Suppress background ANR dialogs (e.g. Pixel Launcher) before Maestro starts
adb shell settings put secure show_first_crash_dialog 0 || true
adb shell settings put global anr_show_background 0 || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true

# Clear logcat buffer before E2E run for strict 0-crash assertion
adb logcat -c

# Start background screen recording (max 180s) for PR visual review
adb shell screenrecord --time-limit 180 /sdcard/maestro-run.mp4 &
REC_PID=$!

MAESTRO_EXIT=0
if [ -d ".maestro" ] && [ -n "$(find .maestro -maxdepth 1 \( -name '*.yaml' -o -name '*.yml' \))" ]; then
  maestro test .maestro/ \
    --format junit \
    --output maestro-artifacts/maestro-report.xml \
    --debug-output maestro-artifacts/debug || MAESTRO_EXIT=$?
else
  echo "::error::No .maestro/*.yaml flows found!"
  MAESTRO_EXIT=1
fi

# Collect screenshots written by takeScreenshot into maestro-artifacts/buttons/
find . "$HOME/.maestro" -type f -name "[0-9][0-9]_*.png" ! -path "./maestro-artifacts/buttons/*" ! -path "./maestro-artifacts/i18n/*" -exec cp -f {} maestro-artifacts/buttons/ \; 2>/dev/null || true
echo "Collected button screenshots:"
ls -la maestro-artifacts/buttons/ || true
adb exec-out screencap -p > maestro-artifacts/final-screen.png || true
adb shell pkill -2 screenrecord || true
wait "$REC_PID" || true
sleep 2
adb pull /sdcard/maestro-run.mp4 maestro-artifacts/maestro-run.mp4 || true

# Capture full logcat from Maestro E2E flows and assert zero fatal crashes
adb logcat -d > maestro-artifacts/logcat.txt || true
CRASH_HITS=$(grep -E "FATAL EXCEPTION|Process: io.appfactory.veilcam|ANR in io.appfactory.veilcam" maestro-artifacts/logcat.txt || true)
if echo "$CRASH_HITS" | grep -q "io.appfactory.veilcam"; then
  echo "::error::Logcat 0-crash assertion FAILED for io.appfactory.veilcam!"
  grep -A 25 -E "FATAL EXCEPTION|ANR in io.appfactory.veilcam" maestro-artifacts/logcat.txt | head -n 80
  exit 1
fi
echo "PASS: Logcat 0-crash assertion verified for io.appfactory.veilcam."

# Run 13-language real emulator screenshot sweep + generate contact sheets
python3 .github/scripts/capture_i18n_and_sheets.py

exit $MAESTRO_EXIT
