#!/usr/bin/env bash
# End-to-end smoke test on an Android emulator (run by smoke-test.yml).
#
# Installs the debug APK, drops a generated audio file into Music/, taps it to play, opens
# Now Playing and the lyrics screen, runs the whole-library lyrics lookup, and finally fails
# the job if the app crashed (FATAL EXCEPTION in logcat) or its process is gone.
#
# Job logs are not reachable from every environment, so the crash trace is also re-emitted as
# workflow annotations (::error::), which the GitHub API exposes.
set -uo pipefail

APP=com.offlinemusic.player
OUT="$GITHUB_WORKSPACE/smoke"
mkdir -p "$OUT"
FAILED=0

adb wait-for-device
for i in $(seq 1 30); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
  sleep 2
done
echo "== device: Android $(adb shell getprop ro.build.version.release | tr -d '\r'), $(adb shell wm size | tr -d '\r') ==" 

note() { echo "::notice title=smoke::$*"; echo "== $* =="; }

# Tap the centre of the node whose text/content-desc is $1 ("lowest" = pick the match nearest
# the bottom of the screen). uiautomator can't dump a UI that never goes idle (the playing
# bars animate forever), so $2/$3 give a fallback coordinate for that case.
tap_text() {
  local want="$1" pick="${2:-}" fx="${3:-}" fy="${4:-}"
  for attempt in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    if adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1; then
      local xy
      xy=$(python3 - "$want" "$pick" "$OUT/ui.xml" <<'PY'
import re, sys
want, pick, path = sys.argv[1], sys.argv[2], sys.argv[3]
xml = open(path, encoding="utf-8", errors="replace").read()
hits = []
for node in re.findall(r"<node [^>]*>", xml):
    text = re.search(r' text="([^"]*)"', node)
    desc = re.search(r' content-desc="([^"]*)"', node)
    label = (text.group(1) if text else "") or (desc.group(1) if desc else "")
    if label == want:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", re.search(r' bounds="([^"]*)"', node).group(1)))
        hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
if not hits:
    sys.exit(1)
hits.sort(key=lambda p: p[1])
print(*hits[-1] if pick == "lowest" else hits[0])
PY
      ) && { echo "tap '$want' at $xy"; adb shell input tap $xy; return 0; }
    fi
    sleep 2
  done
  if [ -n "$fx" ]; then
    echo "'$want' not found in the UI dump — tapping fallback coordinate ($fx, $fy)"
    adb shell input tap "$fx" "$fy"
    return 0
  fi
  echo "::error title=smoke::Could not find '$want' on screen"
  adb exec-out screencap -p > "$OUT/error-${want// /_}.png" 2>/dev/null || true
  return 1
}

crashed() { grep -q "FATAL EXCEPTION" "$OUT/logcat.txt"; }

collect_logcat() { adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true; }

report() {
  collect_logcat
  local pid; pid=$(adb shell pidof "$APP" 2>/dev/null | tr -d '\r')
  if crashed; then
    python3 - "$OUT/logcat.txt" <<'PY'
import re, sys
text = open(sys.argv[1], encoding="utf-8", errors="replace").read()
m = re.search(r"FATAL EXCEPTION.*?(?=\n\d\d-\d\d \d\d:\d\d:\d\d\.\d+ +\d+ +\d+ [A-Z] |\Z)", text, re.S)
trace = re.sub(r"\s+", " ", m.group(0) if m else text[-5000:])[:6300]
print("CRASH TRACE >>>", trace[:3000])
for i in range(0, len(trace), 900):
    print(f"::error title=App crashed (part {i // 900 + 1}/{(len(trace) + 899) // 900})::{trace[i:i + 900]}")
PY
    return 1
  elif [ -z "$pid" ]; then
    echo "::error title=smoke::App process is gone but no FATAL EXCEPTION was logged"
    return 1
  fi
  echo "app alive (pid $pid), no crash"
  return 0
}

note "install"
adb install -r -g app/build/outputs/apk/debug/app-debug.apk 2>&1 | tail -1

note "add a 20 s WAV to /sdcard/Music"
python3 - <<'PY'
import math, struct, wave
w = wave.open("/tmp/smoke.wav", "wb"); w.setnchannels(1); w.setsampwidth(2); w.setframerate(44100)
w.writeframes(b"".join(struct.pack("<h", int(9000 * math.sin(2 * math.pi * 440 * i / 44100))) for i in range(44100 * 20)))
w.close()
PY
adb shell mkdir -p /sdcard/Music
adb push /tmp/smoke.wav /sdcard/Music/smoke.wav | tail -1
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Music/smoke.wav >/dev/null 2>&1 || true
sleep 3
rows() { adb shell content query --uri content://media/external/audio/media --projection _id:title 2>/dev/null | tr -d '\r' | grep -c "Row:" || true; }
if [ "$(rows)" = "0" ]; then
  echo "broadcast scan did not index the file — rebooting so MediaProvider rescans /sdcard/Music"
  adb reboot
  for i in $(seq 1 60); do
    [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
    sleep 3
  done
  sleep 10
fi
echo "MediaStore audio rows: $(adb shell content query --uri content://media/external/audio/media --projection _id:title 2>/dev/null | tr -d '\r' | grep 'Row:' | head -3)"

note "launch"
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
sleep 6
adb exec-out screencap -p > "$OUT/01-home.png" 2>/dev/null || true

note "tap the song"
tap_text "smoke" || FAILED=1
sleep 8
adb exec-out screencap -p > "$OUT/02-playing.png" 2>/dev/null || true
adb shell dumpsys media_session 2>/dev/null | tr -d '\r' | grep -B2 -A14 "$APP" | head -40 > "$OUT/media_session.txt" || true
echo "media session:"; grep -E "state=|package=|active=" "$OUT/media_session.txt" | head -6 || true
report || FAILED=1

note "open Now Playing via the mini-player"
tap_text "smoke" lowest 540 2010 || FAILED=1
sleep 3
adb exec-out screencap -p > "$OUT/03-now-playing.png" 2>/dev/null || true

note "open the lyrics screen"
tap_text "Lyrics" "" 807 147 || FAILED=1
sleep 8
adb exec-out screencap -p > "$OUT/04-lyrics.png" 2>/dev/null || true
report || FAILED=1
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell input keyevent KEYCODE_BACK; sleep 2

note "whole-library lyrics lookup (Home ⋮)"
tap_text "Lyrics options" "" 1030 180 || FAILED=1
sleep 2
tap_text "Get lyrics for all songs" || FAILED=1
sleep 8
adb exec-out screencap -p > "$OUT/05-batch.png" 2>/dev/null || true
report || FAILED=1

note "let it play for a while"
sleep 20
adb exec-out screencap -p > "$OUT/06-still-playing.png" 2>/dev/null || true
report || FAILED=1

echo "logcat lines: $(collect_logcat; wc -l < "$OUT/logcat.txt")"
grep -E " E AndroidRuntime| W Lyrics | E MediaSession| F ExoPlayer|PlaybackException" "$OUT/logcat.txt" | head -30 || true
if [ "$FAILED" != "0" ]; then
  echo "::error title=smoke::Smoke test failed — see the annotations above"
  exit 1
fi
echo "::notice title=smoke::SMOKE OK — app installed, played, no crash"
echo "SMOKE OK"
