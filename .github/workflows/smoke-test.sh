#!/usr/bin/env bash
# End-to-end smoke test on an Android emulator (run by smoke-test.yml).
#
# Installs the debug APK (optionally over an older build, to exercise the database upgrade),
# drops a generated audio file into Music/, taps it to play, opens Now Playing and the lyrics
# screen, runs the whole-library lyrics lookup, lets it play, and fails the job if the app
# crashed (FATAL EXCEPTION in logcat) or its process is gone.
#
# Job logs are not reachable from every environment, so key facts (where taps landed, what the
# lyrics screen shows, playback state) and any crash trace are also emitted as workflow
# annotations, which the GitHub API exposes.
set -uo pipefail

APP=com.offlinemusic.player
OUT="$GITHUB_WORKSPACE/smoke"
NEW_APK="$GITHUB_WORKSPACE/app/build/outputs/apk/debug/app-debug.apk"
OLD_APK="${OLD_APK:-}"
mkdir -p "$OUT"
FAILED=0

adb wait-for-device
for i in $(seq 1 30); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
  sleep 2
done
echo "== device: Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r')), $(adb shell wm size | tr -d '\r') =="
# Cold-boot grace: the launcher can ANR while the system is still settling on a slow runner.
sleep 20

# Annotations: '%' and '::' have meaning inside workflow commands, so keep them out of the text.
note() { local msg; msg="$(printf '%s' "$*" | sed 's/%//g; s/::/;/g')"; echo "::notice title=smoke::$msg"; echo "== $* =="; }

collect_logcat() { adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true; }
crashed() { grep -q "FATAL EXCEPTION" "$OUT/logcat.txt"; }

# Fails (with the trace as annotations) when the app crashed or vanished since the last logcat -c.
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
  echo "app alive (pid $pid), no crash so far"
  return 0
}

dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1 || true
  [ -s "$OUT/ui.xml" ] || return 1
  return 0
}

# All visible labels, for the annotations.
ui_texts() {
  dump_ui || { echo "(uiautomator could not dump the UI — an animation is probably running)"; return 0; }
  python3 - "$OUT/ui.xml" <<'PY'
import re, sys
xml = open(sys.argv[1], encoding="utf-8", errors="replace").read()
out = []
for node in re.findall(r"<node [^>]*>", xml):
    text = re.search(r' text="([^"]*)"', node)
    desc = re.search(r' content-desc="([^"]*)"', node)
    label = (text.group(1) if text else "") or (desc.group(1) if desc else "")
    label = label.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", '"').replace("&#39;", "'")
    if label and label not in out:
        out.append(label)
print(" | ".join(out)[:1500])
PY
}

# True when a label is on screen (no tap). Retries: uiautomator can miss nodes during animations.
has_text() {
  local i
  for i in 1 2 3 4; do
    ui_texts | grep -qF -- "$1" && return 0
    sleep 3
  done
  return 1
}

# Tap the centre of the node whose text/content-desc is $1 ("lowest" = the match nearest the
# bottom). uiautomator can't dump a UI that never goes idle (the playing bars animate for
# ever), so $2/$3 give a fallback coordinate for that case.
LAST_TAP=""
tap_text() {
  local want="$1" pick="${2:-}" fx="${3:-}" fy="${4:-}"
  rm -f "$OUT/ui.xml"
  for attempt in 1 2 3 4 5 6 7 8; do
    dismiss_anr   # a system "[x] isn't responding" / "[x] keeps stopping" dialog swallows taps
    if dump_ui; then
      local xy
      xy=$(python3 - "$want" "$pick" "$OUT/ui.xml" <<'PY'
import os, re, sys
want, pick, path = sys.argv[1], sys.argv[2], sys.argv[3]
pkgs = [p for p in os.environ.get("TAP_PKG", "").split(",") if p]  # only these packages, e.g. a system dialog over the app
xml = open(path, encoding="utf-8", errors="replace").read()
hits = []
for node in re.findall(r"<node [^>]*>", xml):
    if pkgs and not any(f'package="{p}"' in node for p in pkgs):
        continue
    text = re.search(r' text="([^"]*)"', node)
    desc = re.search(r' content-desc="([^"]*)"', node)
    label = (text.group(1) if text else "") or (desc.group(1) if desc else "")
    label = label.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", '"').replace("&#39;", "'")
    if label == want:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", re.search(r' bounds="([^"]*)"', node).group(1)))
        hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
if not hits:
    sys.exit(1)
hits.sort(key=lambda p: p[1])
print(*hits[-1] if pick == "lowest" else hits[0])
PY
      ) && { LAST_TAP="'$want' via UI dump at ($xy)"; echo "tap $LAST_TAP"; adb shell input tap $xy; return 0; }
    fi
    sleep 2
  done
  if [ -n "$fx" ]; then
    LAST_TAP="'$want' not in UI dump → fallback ($fx, $fy)"
    echo "tap $LAST_TAP"
    adb shell input tap "$fx" "$fy"
    return 0
  fi
  LAST_TAP="'$want' NOT FOUND"
  echo "::error title=smoke::Could not find '$want' on screen"
  adb exec-out screencap -p > "$OUT/error-${want// /_}.png" 2>/dev/null || true
  return 1
}

shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true; }

# Bring the app back to the front if the launcher (or a system dialog) has pushed it away.
ensure_app() {
  dismiss_anr
  if ! dump_ui || ! grep -q "package=\"$APP\"" "$OUT/ui.xml"; then
    echo "app not in front — relaunching"
    adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
    sleep 3
    dismiss_anr
  fi
}

# Dismiss a system dialog if one is covering the screen: "[app] isn't responding" → Wait,
# "[app] keeps stopping" (after a crash) → Close app.
dismiss_anr() {
  if dump_ui && grep -qE "isn't responding|keeps stopping" "$OUT/ui.xml"; then
    echo "a system dialog is up — dismissing it"
    local xy
    xy=$(python3 - "$OUT/ui.xml" <<'PY'
import re, sys
xml = open(sys.argv[1], encoding="utf-8", errors="replace").read()
want = "Close app" if "keeps stopping" in xml else "Wait"
for node in re.findall(r"<node [^>]*>", xml):
    if f'text="{want}"' in node:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", re.search(r' bounds="([^"]*)"', node).group(1)))
        print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
    ) && [ -n "$xy" ] && adb shell input tap $xy
    sleep 3
  fi
}

# ---------------------------------------------------------------- install ----
UPGRADE=""
if [ -n "$OLD_APK" ] && [ -f "$OLD_APK" ]; then
  echo "== upgrade path: install the previous build first =="
  adb install -r -g "$OLD_APK" 2>&1 | tail -1
  adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
  sleep 10
  collect_logcat
  UPGRADE="previous build $(crashed && echo CRASHED || echo 'ran fine') → new build installed over it (DB migration); "
  adb shell am force-stop "$APP"
fi
echo "== install the new build =="
adb install -r -g "$NEW_APK" 2>&1 | tail -1

# ------------------------------------------------------------------- song ----
echo "== add a 600 s WAV named after a well-known song (long enough that it never ends during the test) =="
python3 - <<'PY'
import math, wave
w = wave.open("/tmp/The Weeknd - Blinding Lights.wav", "wb")
w.setnchannels(1); w.setsampwidth(1); w.setframerate(8000)
w.writeframes(bytes(int(127 + 100 * math.sin(2 * math.pi * 440 * i / 8000)) for i in range(8000 * 600)))
w.close()
PY
adb shell mkdir -p /sdcard/Music
adb push "/tmp/The Weeknd - Blinding Lights.wav" "/sdcard/Music/The Weeknd - Blinding Lights.wav" | tail -1
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Music/The%20Weeknd%20-%20Blinding%20Lights.wav" >/dev/null 2>&1 || true
sleep 3
rows() { adb shell content query --uri content://media/external/audio/media --projection _id:title:duration 2>/dev/null | tr -d '\r' | grep "Row:" || true; }
if [ -z "$(rows)" ]; then
  echo "broadcast scan did not index the file — rebooting so MediaProvider rescans /sdcard/Music"
  adb reboot
  for i in $(seq 1 60); do
    [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
    sleep 3
  done
  sleep 10
fi
INDEXED="$(rows | head -1)"
echo "MediaStore: $INDEXED"

# ------------------------------------------------------------------ launch ---
echo "== launch the new build =="
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
sleep 6
dismiss_anr
shot 01-home
report || FAILED=1
GUEST_PING="$(adb shell ping -c 1 -W 3 lrclib.net 2>&1 | tr -d '\r' | head -1)"
GUEST_HTTP="$(adb shell wget -q -O - -T 8 http://example.com 2>&1 | tr -d '\r' | grep -o 'Example Domain' | head -1)"
echo "guest network (log only): ping lrclib.net → $GUEST_PING; wget example.com → ${GUEST_HTTP:-<failed>}; props: $(adb shell getprop 2>/dev/null | tr -d '\r' | grep -iE 'net.dns|wifi.interface|gsm.network.type' | head -4 | tr '\n' ' ')"
HOME_TEXTS="$(ui_texts)"
note "$UPGRADE""installed + launched; MediaStore row: $INDEXED; home shows: $HOME_TEXTS"

echo "== tap the song =="
# Newer MediaProviders may still be scanning when the app first queried (duration=NULL,
# "No music found") — rescan once before giving up.
if ! has_text "The Weeknd - Blinding Lights"; then
  echo "song not listed yet — rescan library"
  tap_text "Rescan library" >/dev/null 2>&1 || true
  sleep 4
fi
tap_text "The Weeknd - Blinding Lights" || FAILED=1
sleep 8
shot 02-playing
adb shell dumpsys media_session 2>/dev/null | tr -d '\r' | grep -A 16 "package=$APP" | head -24 > "$OUT/media_session.txt" || true
SESSION="$(grep -oE 'state=[0-9]+\([A-Z]+\)|active=true|active=false' "$OUT/media_session.txt" | head -3 | tr '\n' ' ')"
report || FAILED=1
note "play: $LAST_TAP; media session: ${SESSION:-<none found>}"

echo "== open Now Playing via the mini-player =="
tap_text "The Weeknd - Blinding Lights" lowest 540 2010 || FAILED=1
NP_TAP="$LAST_TAP"
sleep 3
shot 03-now-playing

echo "== open the lyrics screen =="
tap_text "Lyrics" "" 807 147 || FAILED=1
sleep 10
shot 04-lyrics
report || FAILED=1
LYRICS_TEXTS="$(ui_texts)"
FIND="(no 'Find lyrics' button — lyrics were already looked up)"
if printf '%s' "$LYRICS_TEXTS" | grep -q "Find lyrics"; then
  # Explicit request → ignores the Wi‑Fi-only gate → exercises the LRCLIB "found" path,
  # the cache write and the synced-lyrics UI (highlight + auto-scroll).
  echo "== tap 'Find lyrics' =="
  tap_text "Find lyrics" || true
  FIND="$LAST_TAP"
  sleep 2
  # The snackbar (gone in a few seconds) says which branch ran: offline / unreachable / nothing.
  SNACK="$(ui_texts | sed 's/.*Find lyrics//' | cut -c1-200)"
  sleep 12
  shot 04b-lyrics-found
  report || FAILED=1
  LYRICS_TEXTS="$(ui_texts)"
fi
NET="$(adb shell dumpsys connectivity 2>/dev/null | tr -d '\r' | grep -iA1 'Active default network' | tail -1 | cut -c1-160)"
note "network: $NET; now playing: $NP_TAP; lyrics: $LAST_TAP; find lyrics: $FIND; lyrics screen shows: $LYRICS_TEXTS"
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell input keyevent KEYCODE_BACK; sleep 2

ensure_app
echo "== whole-library lyrics lookup (Home ⋮ → allow mobile data → Get lyrics for all songs) =="
BATCH="skipped"
if tap_text "More options" "" 1007 157; then
  sleep 2
  # The emulator's network reads as metered; allow it so the batch isn't held back by Wi‑Fi-only.
  if tap_text "Lyrics over mobile data"; then BATCH="mobile data allowed ($LAST_TAP); "; else BATCH="could not toggle mobile data; "; fi
  sleep 2
  if tap_text "More options" "" 1007 157; then
    sleep 2
    if tap_text "Get lyrics for all songs"; then BATCH="${BATCH}started ($LAST_TAP)"; else BATCH="${BATCH}menu item not found"; fi
    sleep 2
    BATCH="${BATCH}; snackbar: $(ui_texts | sed 's/.*Get lyrics for all songs//' | cut -c1-160)"
    sleep 10
    shot 05-batch
  fi
fi
report || FAILED=1

echo "== sound boost (Home ⋮ → Sound boost (2×)) =="
BOOST="skipped"
VERSION_TXT=""
if tap_text "More options" "" 1007 157; then
  sleep 2
  # Home ⋮ ends with "Music 1.1.0" — plus "(build N)" when built by build-apk.yml with the
  # workflow run number (app/build.gradle.kts); this smoke APK is built without it.
  VERSION_TXT="$(ui_texts | grep -oE 'Music [0-9]+\.[0-9]+(\.[0-9]+)?( \(build [0-9]+\))?' | head -1)"
  if [ -z "$VERSION_TXT" ]; then
    echo "::error title=smoke::Home ⋮ does not show the version/build line; menu shows: $(ui_texts | sed 's/%//g; s/::/;/g' | cut -c1-300)"
    FAILED=1
  fi
  if tap_text "Sound boost (2×)"; then BOOST="toggled ($LAST_TAP)"; else BOOST="item not found"; fi
  sleep 3
fi
report || FAILED=1

echo "== let it play for 25 s =="
sleep 25
shot 06-still-playing
report || FAILED=1
adb shell dumpsys media_session 2>/dev/null | tr -d '\r' | grep -A 16 "package=$APP" | head -24 > "$OUT/media_session_end.txt" || true
END_SESSION="$(grep -oE 'state=[0-9]+\([A-Z]+\)|position=[0-9]+' "$OUT/media_session_end.txt" | head -2 | tr '\n' ' ')"
note "batch: $BATCH; sound boost: $BOOST; version line: ${VERSION_TXT:-<none>}; after 25 s the media session reports: ${END_SESSION:-<none found>}; app pid: $(adb shell pidof "$APP" | tr -d '\r' | cut -d' ' -f1)"

echo "== background playback: Home, then screen off for 30 s — still playing, service foreground, notification up? =="
# dumpsys media_session lists the session's PlaybackState; the exact text differs per version
# ("state=PlaybackState {state=playing(3), position=…"), so state/position are parsed loosely and the
# raw lines go into the summary.
session_line() { adb shell dumpsys media_session 2>/dev/null | tr -d '\r' | grep -A 30 "package=$APP" | head -40; }
sess_state() { session_line | grep -oE '\{state=[A-Za-z_]+\([0-9]+\)' | head -1 | grep -oE '[0-9]+'; }   # 3 = PLAYING, 2 = PAUSED, 6 = BUFFERING, 1 = STOPPED
sess_pos() { session_line | grep -oE 'position=[0-9]+' | head -1 | cut -d= -f2; }
sess_active() { session_line | grep -oE 'active=(true|false)' | head -1; }
sess_raw() { session_line | grep -E 'active=|state=|position=' | head -5 | tr -s ' ' | tr '\n' ';' | cut -c1-500; }
svc_dump() { adb shell dumpsys activity services "$APP" 2>/dev/null | tr -d '\r'; }
svc_info() {
  local d fg
  d="$(svc_dump)"
  printf '%s' "$d" | grep -q "ServiceRecord.*PlaybackService" || { echo "gone"; return; }
  fg="$(printf '%s' "$d" | awk '/ServiceRecord.*PlaybackService/{f=1} f && /isForeground=/{print; exit}' | grep -oE 'isForeground=[a-z]+' | head -1)"
  echo "exists ${fg:-isForeground=?}"
}
notif_dump() {
  local d
  d="$(adb shell dumpsys notification --noredact 2>/dev/null | tr -d '\r')"
  printf '%s' "$d" | grep -q "NotificationRecord" || d="$(adb shell dumpsys notification 2>/dev/null | tr -d '\r')"
  printf '%s' "$d"
}
notif_n() { notif_dump | grep -c "pkg=$APP " || true; }
app_pid() { adb shell pidof "$APP" | tr -d '\r' | cut -d' ' -f1; }
ensure_app
adb shell input keyevent KEYCODE_HOME; sleep 4
BG_SVC_HOME="$(svc_info)"
adb shell input keyevent KEYCODE_SLEEP; sleep 30
BG_STATE_OFF="$(sess_state)"; BG_POS_OFF="$(sess_pos)"; BG_ACTIVE_OFF="$(sess_active)"; BG_RAW_OFF="$(sess_raw)"
BG_SVC_OFF="$(svc_info)"; BG_NOTIF_OFF="$(notif_n)"; BG_PID_OFF="$(app_pid)"
adb shell input keyevent KEYCODE_WAKEUP; sleep 3
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true; sleep 2
adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
sleep 4
dismiss_anr
BG_POS_BACK="$(sess_pos)"; BG_PID_BACK="$(app_pid)"
BG_MINI="no"; has_text "Pause" && BG_MINI="yes"

BG="yes"
case "$BG_STATE_OFF" in
  3|6) BG_PLAY="yes (state $BG_STATE_OFF)";;
  *)
    # State text not parseable on this version: an active session whose position advanced is
    # playback continuing.
    if [ "$BG_ACTIVE_OFF" = "active=true" ] && [ -n "$BG_POS_OFF" ] && [ -n "$BG_POS_BACK" ] && [ "$BG_POS_BACK" -gt "$BG_POS_OFF" ]; then
      BG_PLAY="yes (state text unparsed; active=true and position advanced)"
    else
      BG_PLAY="NO"; BG="NO"
      echo "::error title=smoke::Background playback: with the screen off the media session is not playing (state=${BG_STATE_OFF:-?}, ${BG_ACTIVE_OFF:-active=?}, position ${BG_POS_OFF:-?} → ${BG_POS_BACK:-?})"
      FAILED=1
    fi;;
esac
if [ -z "$BG_PID_OFF" ]; then
  BG="NO"; echo "::error title=smoke::Background playback: app process gone with the screen off"; FAILED=1
fi
case "$BG_SVC_OFF" in
  "exists isForeground=true") ;;
  gone) BG="NO"; echo "::error title=smoke::Background playback: PlaybackService not running while playing"; FAILED=1;;
  *) BG="NO"; echo "::error title=smoke::Background playback: PlaybackService is ${BG_SVC_OFF} while playing"; FAILED=1;;
esac
if [ "${BG_NOTIF_OFF:-0}" = "0" ]; then
  BG="NO"; echo "::error title=smoke::Background playback: no media notification while playing with the screen off"; FAILED=1
fi
BG_ADV="n/a"
if [ -n "$BG_POS_OFF" ] && [ -n "$BG_POS_BACK" ]; then
  if [ "$BG_POS_BACK" -gt "$BG_POS_OFF" ]; then BG_ADV="yes ($BG_POS_OFF → $BG_POS_BACK ms)"; else BG_ADV="no ($BG_POS_OFF → $BG_POS_BACK ms)"; fi
fi
note "background playback: $BG — playing: $BG_PLAY; after Home: service $BG_SVC_HOME; screen off 30 s: service $BG_SVC_OFF, notification records ${BG_NOTIF_OFF:-0}, pid ${BG_PID_OFF:-none}; back in the app: position ${BG_POS_BACK:-?} ms (advanced: $BG_ADV), pid ${BG_PID_BACK:-none}, mini-player shows Pause: $BG_MINI; session (screen off): ${BG_RAW_OFF:-<none>}"
report || FAILED=1

echo "== notifications: an upgraded install that never granted them gets the one-time prompt =="
PROMPT="skipped (API < 33)"
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then
  adb shell pm revoke "$APP" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
  adb shell am force-stop "$APP"; sleep 2
  adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
  sleep 4
  dismiss_anr
  PROMPT="not shown"
  if has_text "send you notifications"; then PROMPT="shown"; fi
  if [ "$PROMPT" = "shown" ]; then
    # The dialog's buttons are "Allow" or "ALLOW" depending on the Android version; the dialog's
    # package is com.android.permissioncontroller (AOSP) or com.google.android.permissioncontroller
    # (Google-APIs images). Fallback: the bottom-most "Allow" on screen (the dialog is centred, the
    # Home card's Allow sits near the top).
    TAP_PKG=com.android.permissioncontroller,com.google.android.permissioncontroller tap_text "Allow" >/dev/null \
      || TAP_PKG=com.android.permissioncontroller,com.google.android.permissioncontroller tap_text "ALLOW" >/dev/null \
      || tap_text "Allow" lowest >/dev/null || true
    sleep 3
    GRANTED="$(adb shell dumpsys package "$APP" | tr -d '\r' | grep -E "POST_NOTIFICATIONS: granted=" | head -1 | grep -oE "granted=[a-z]+")"
    if [ "$GRANTED" != "granted=true" ]; then
      echo "::error title=smoke::Notification prompt: tapped Allow but POST_NOTIFICATIONS is ${GRANTED:-unknown}"
      FAILED=1
    fi
    PROMPT="shown, Allow tapped → ${GRANTED:-unknown}"
  else
    echo "::error title=smoke::Notification prompt: no system prompt after revoking POST_NOTIFICATIONS on an upgraded install; screen shows: $(ui_texts | sed 's/%//g; s/::/;/g' | cut -c1-300)"
    FAILED=1
  fi
fi
note "notification permission prompt (existing install, permission revoked): $PROMPT"
report || FAILED=1

echo "== crash reporter: force a crash, relaunch, expect the report dialog =="
adb shell am crash "$APP" >/dev/null 2>&1 || true
sleep 6
dismiss_anr
adb shell am start -W -n "$APP/.MainActivity" | grep -E "Status|Error" || true
sleep 6
dismiss_anr
shot 07-crash-report
CRASH_TEXTS="$(ui_texts)"
if printf '%s' "$CRASH_TEXTS" | grep -q "closed unexpectedly"; then
  if tap_text "Copy & close"; then sleep 2; fi
  note "crash reporter: report dialog shown after a forced crash ($(printf '%s' "$CRASH_TEXTS" | grep -o 'Music crashed at[^|]*' | head -1 | cut -c1-40)); dialog gone after Copy: $(ui_texts | grep -q 'closed unexpectedly' && echo NO || echo yes)"
else
  echo "::error title=smoke::Crash-report dialog did not appear after a forced crash; screen shows: $(printf '%s' "$CRASH_TEXTS" | sed 's/%//g; s/::/;/g' | cut -c1-300)"
  FAILED=1
fi
adb logcat -c
sleep 2
report || FAILED=1

echo "== queue restore: after the crash + relaunch the mini-player still offers the song; ▶ resumes at the saved position =="
RESTORE=""
sleep 2
if tap_text "Play"; then     # the mini-player's ▶ (content-desc) — only "Play" node on Home
  sleep 5
  R_STATE="$(sess_state)"; R_POS="$(sess_pos)"
  if [ "${R_STATE:-0}" = "3" ] && [ "${R_POS:-0}" -gt 60000 ]; then
    RESTORE="after the forced crash + relaunch, ▶ resumed at $((R_POS / 1000)) s of the saved position (state $R_STATE)"
  else
    RESTORE="state=${R_STATE:-?} position=${R_POS:-?}"
    echo "::error title=smoke::Queue not restored: after ▶ the media session reports state=${R_STATE:-?} position=${R_POS:-?} (expected PLAYING at > 60000 ms)"
    FAILED=1
  fi
else
  RESTORE="no ▶ in the mini-player"
  echo "::error title=smoke::Queue not restored after the crash + relaunch: no Play button in the mini-player; screen shows: $(ui_texts | sed 's/%//g; s/::/;/g' | cut -c1-300)"
  FAILED=1
fi
note "queue restore: $RESTORE"
report || FAILED=1

echo "== per-file artwork: an MP3 with its own embedded ID3 picture must answer audio/media/<id>/albumart with a JPEG =="
# ID3v2.3 tag with one APIC frame (a 1x1 JPEG) followed by MPEG-1 Layer III frames of zeroes:
# enough for MediaStore to file it as audio and for the thumbnailer to find the picture.
python3 - <<'PY'
import base64, struct
jpeg = base64.b64decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAUDBAQEAwUEBAQFBQUGBwwIBwcHBw8LCwkMEQ8SEhEPERETFhwXExQaFRERGCEYGh0dHx8fExciJCIeJBweHx7/2wBDAQUFBQcGBw4ICA4eFBEUHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh7/wAARCAAgACADASIAAhEBAxEB/8QAFgABAQEAAAAAAAAAAAAAAAAAAAUH/8QAFhAAAwAAAAAAAAAAAAAAAAAAABNh/8QAFwEBAQEBAAAAAAAAAAAAAAAAAAgCB//EABcRAAMBAAAAAAAAAAAAAAAAAAAWYWL/2gAMAwEAAhEDEQA/AMkfQ+kt9D6YV8lJsdKj6H0lvofQr5DHSY+h9Jb6H0o1XhwRjpUfQ+kt9D6FeBjp/9k=")
assert jpeg[:3] == b"\xff\xd8\xff" and jpeg[-2:] == b"\xff\xd9", "not a JPEG"
body = b"\x00" + b"image/jpeg\x00" + b"\x03" + b"\x00" + jpeg          # encoding, mime, type (front cover), description, picture
apic = b"APIC" + struct.pack(">I", len(body)) + b"\x00\x00" + body
def syncsafe(n): return bytes([(n >> 21) & 0x7F, (n >> 14) & 0x7F, (n >> 7) & 0x7F, n & 0x7F])
tag = b"ID3\x03\x00\x00" + syncsafe(len(apic)) + apic
frame = b"\xff\xfb\x90\x00" + b"\x00" * 413                                 # 128 kbps, 44.1 kHz, 417-byte frame
open("/tmp/Cover Test - Embedded Art.mp3", "wb").write(tag + frame * 400)
PY
adb push "/tmp/Cover Test - Embedded Art.mp3" "/sdcard/Music/Cover Test - Embedded Art.mp3" | tail -1
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Music/Cover%20Test%20-%20Embedded%20Art.mp3" >/dev/null 2>&1 || true
sleep 5
MP3_ROW="$(adb shell content query --uri content://media/external/audio/media --projection _id:title:_size 2>/dev/null | tr -d '\r' | grep "Cover Test" | head -1)"
MP3_ID="$(printf '%s' "$MP3_ROW" | grep -oE '_id=[0-9]+' | head -1 | cut -d= -f2)"
ARTWORK="MP3 not indexed by MediaStore"
if [ -n "$MP3_ID" ]; then
  adb exec-out content read --uri "content://media/external/audio/media/$MP3_ID/albumart" > "$OUT/per-file-artwork.bin" 2>/dev/null || true
  ART_SIZE="$(wc -c < "$OUT/per-file-artwork.bin" 2>/dev/null || echo 0)"
  ART_MAGIC="$(head -c 3 "$OUT/per-file-artwork.bin" 2>/dev/null | od -An -tx1 | tr -d ' \n')"
  if [ "${ART_SIZE:-0}" -gt 100 ] && [ "$ART_MAGIC" = "ffd8ff" ]; then
    ARTWORK="per-file thumbnail is a JPEG ($ART_SIZE bytes) for MediaStore id $MP3_ID"
  else
    ARTWORK="NO JPEG for MediaStore id $MP3_ID (size ${ART_SIZE:-0}, magic ${ART_MAGIC:-none})"
    echo "::error title=smoke::audio/media/<id>/albumart returned no picture for a file with an embedded one"
    FAILED=1
  fi
fi
[ -n "$MP3_ID" ] || { echo "::error title=smoke::The test MP3 with an embedded picture was not indexed by MediaStore"; FAILED=1; }
note "artwork: $ARTWORK"

echo "== playlist auto-sort: Favorites is a Title-sorted playlist — songs ♥'d out of order come out A→Z; upgraded DB carries sortMode =="
ensure_app
tap_text "Rescan library" >/dev/null 2>&1 || true      # pick up the MP3 pushed above
sleep 4
ensure_app
# Home → "Recently added" lists the newest song first: ♥ the older one (lowest row) first, so the
# insertion order is reverse-alphabetical and only the automatic re-sort can put them A→Z.
tap_text "Add The Weeknd - Blinding Lights to Favorites" lowest || FAILED=1
sleep 1
tap_text "Add Cover Test - Embedded Art to Favorites" || FAILED=1
sleep 1
tap_text "Library" || FAILED=1
sleep 1
tap_text "Playlists" || FAILED=1
sleep 1
tap_text "Favorites" || FAILED=1
sleep 2
ensure_app
FAV_TEXTS="$(ui_texts)"
shot 09-favorites
FAV_ORDER="$(python3 - "$FAV_TEXTS" <<'PY'
import sys
t = sys.argv[1]
a = t.find("Cover Test - Embedded Art"); b = t.find("The Weeknd - Blinding Lights")
print("songs not both listed" if a < 0 or b < 0 else ("A→Z: Cover Test before The Weeknd" if a < b else "NOT sorted: The Weeknd before Cover Test"))
PY
)"
adb exec-out run-as "$APP" cat databases/offline_music.db > "$OUT/db.sqlite" 2>/dev/null || true
adb exec-out run-as "$APP" cat databases/offline_music.db-wal > "$OUT/db.sqlite-wal" 2>/dev/null || true
DB_INFO="$(python3 - "$OUT/db.sqlite" <<'PY'
import sqlite3, sys
try:
    c = sqlite3.connect(sys.argv[1])
    ver = c.execute("PRAGMA user_version").fetchone()[0]
    cols = [r[1] for r in c.execute("PRAGMA table_info(playlists)")]
    rows = c.execute("SELECT p.name, p.sortMode, s.trackId, s.position FROM playlists p JOIN playlist_songs s ON s.playlistId = p.id ORDER BY p.id, s.position").fetchall()
    print(f"user_version={ver}; playlists columns={cols}; rows={rows}")
except Exception as e:
    print(f"could not read the app database: {e}")
PY
)"
case "$FAV_ORDER" in
  "A→Z"*) ;;
  *) echo "::error title=smoke::Favorites (Title order) did not come out A→Z — $FAV_ORDER; screen shows: ${FAV_TEXTS:0:400}"; FAILED=1 ;;
esac
case "$DB_INFO" in
  *"user_version=4"*"sortMode"*"('Favorites', 'TITLE'"*) ;;
  *) echo "::error title=smoke::Unexpected app database after the upgrade — $DB_INFO"; FAILED=1 ;;
esac
SORT_UI="no"; has_text "Sorted A→Z by title" && SORT_UI="yes"
note "playlist sort: ♥ The Weeknd, then Cover Test → Favorites lists: $FAV_ORDER; 'Sorted A→Z' hint shown: $SORT_UI; db: $DB_INFO"

echo "logcat lines: $(collect_logcat; wc -l < "$OUT/logcat.txt")"
grep -E " E AndroidRuntime| W Lyrics | E MediaSession|PlaybackException| F ExoPlayerImpl| E MediaPlayer|AndroidRuntime: " "$OUT/logcat.txt" | head -30 || true
if [ "$FAILED" != "0" ]; then
  echo "::error title=smoke::Smoke test failed — see the annotations above"
  exit 1
fi
echo "::notice title=smoke::SMOKE OK — installed, upgraded, played, lyrics opened, background playback OK, no crash"
echo "SMOKE OK"
