#!/usr/bin/env bash
# Installs the APK on a running emulator, searches for words, and fails if the
# dictionary doesn't answer. Screenshots go to the output folder.
# Given the previous build too, first checks that this one installs over it and keeps the user's data.
# Given one signed with only the old public key too, checks that it can't replace this one.
# Usage: smoke-test.sh <apk> <output dir> [previous apk] [old key apk]
set -euo pipefail
APK=$1
OUT=$2
PREVIOUS=${3:-}
OLD_KEY=${4:-}
PKG=io.github.akrishna87.dictionary
mkdir -p "$OUT"

ui() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null && adb exec-out cat /sdcard/ui.xml; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
wait_for() { # text, seconds
  for _ in $(seq "$2"); do ui | grep -q "$1" && return 0; sleep 1; done
  echo "FAIL: never saw '$1' on screen"; ui | grep -o '\(text\|content-desc\)="[^"]\+"' | head -60; shot "fail-$(echo "$1" | tr -c 'A-Za-z0-9' _)"; exit 1
}
tap_text() { # text [dx dy]: tap the centre of the first node starting with text, or dx,dy from its top-left corner
  local b
  b=$(ui | python3 -c "
import re,sys
x=sys.stdin.read()
m=re.search(r'text=\"$1[^\"]*\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x)
if not m: sys.exit(1)
dx,dy='${2:-}','${3:-}'
print(int(m[1])+int(dx),int(m[2])+int(dy)) if dx else print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2)") || true
  [ -n "$b" ] || { echo "FAIL: nothing on screen matching '$1'"; shot "fail-tap"; exit 1; }
  adb shell input tap $b
}

tap_exact() { # text index: tap the centre of the index-th node (from 0) whose text is exactly this
  local b
  b=$(ui | python3 -c "
import re,sys
x=sys.stdin.read()
ms=list(re.finditer(r'text=\"$1\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x))
if len(ms)<=$2: sys.exit(1)
m=ms[$2]
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2)") || true
  [ -n "$b" ] || { echo "FAIL: no node with text exactly '$1' (#$2)"; shot "fail-exact"; exit 1; }
  adb shell input tap $b
}

submit_search() { # text to wait for: press Enter, retrying if the key press was dropped
  for _ in 1 2 3; do
    adb shell input keyevent KEYCODE_ENTER
    for _ in $(seq 8); do ui | grep -q "$1" && return 0; sleep 1; done
  done
  wait_for "$1" 1
}

if [ -f "$PREVIOUS" ]; then
  adb install "$PREVIOUS"
  adb shell am start -n "$PKG/.MainActivity" -a android.intent.action.PROCESS_TEXT -t text/plain --es android.intent.extra.PROCESS_TEXT "serendipity"
  wait_for "good luck in making unexpected" 40 # opening a word adds it to the recent words
  adb install -r "$APK" || { echo "FAIL: this build doesn't install over the published one"; exit 1; }
  adb shell am start -n "$PKG/.MainActivity"
  wait_for "WORD OF THE DAY" 40
  wait_for "serendipity" 5
  shot 0-updated
  if [ -f "$OLD_KEY" ]; then
    said=$(adb install -r "$OLD_KEY" 2>&1) && { echo "FAIL: an APK signed with the old public key still installs over this one"; exit 1; }
    grep -q INSTALL_FAILED_UPDATE_INCOMPATIBLE <<< "$said" || { echo "FAIL: the old-key APK was refused for another reason: $said"; exit 1; }
    echo "refuses an update signed with the old public key"
  fi
  adb uninstall "$PKG"
  echo "updates the published build and keeps its data"
fi

adb install -r "$APK"
adb shell am start -n "$PKG/.MainActivity"
sleep 8 # first launch copies the database out of the APK

wait_for "Search the dictionary" 30
shot 1-home
wait_for "WORD OF THE DAY" 5
wait_for "Search by voice" 5 # the microphone button (launching the recogniser itself needs a phone)

tap_text "Search the dictionary"
adb shell input text "serendip"
wait_for "serendipity" 10
shot 2-search

tap_text "serendipity"
wait_for "good luck in making unexpected" 10
shot 3-word
wait_for "Read this definition" 5 # a speaker on every definition
adb shell input tap $(ui | python3 -c "
import re,sys
m=re.search(r'content-desc=\"Read aloud\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',sys.stdin.read())
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2)")
wait_for "Choose what to hear" 10 # nothing is read until the user picks parts and taps Read
wait_for "Example sentences" 5
shot 3b-read-aloud
tap_exact "Read" 0
wait_for "Stop reading" 15 # only shown once the text-to-speech engine has been found and is talking
wait_for "good luck in making unexpected" 10

adb shell input keyevent KEYCODE_BACK # back to the search screen (a second back would leave the app)
wait_for "serendip" 10
tap_text "serendip" # the search field still holds the last query
adb shell input keyevent KEYCODE_MOVE_END KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL
adb shell input text "abetted"
sleep 1
submit_search "Showing the base form"
shot 4-inflection

tap_text "Thesaurus"
wait_for "All synonyms\|No synonyms\|Broader" 10 # which one depends on the word; the tab itself must work
shot 5-thesaurus

adb shell input keyevent KEYCODE_BACK # close the word; the search field still holds "abetted"
wait_for "abetted" 10
tap_text "abetted"
adb shell input keyevent KEYCODE_MOVE_END KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL
adb shell input text "happy"
wait_for "happy hour" 10 # the suggestions list: the first "happy" is the search field, the second is the row
tap_exact "happy" 1
wait_for "Antonyms" 10 # happy has antonyms (unhappy) under its definitions
shot 5b-antonyms

adb shell input keyevent KEYCODE_BACK # close the word
tap_text "Library"
wait_for "Browse A" 10
wait_for "Shelves" 5
shot 6-library

wait_for "Books" 5
tap_text "See all"
wait_for "public-domain classics" 10
for _ in 1 2 3; do # typing is dropped if the field isn't focused yet, so try again while it is still empty
  ui | grep -q "Find a title" || break
  tap_text "Find a title"
  sleep 1
  adb shell input text "pride"
  sleep 2
done
wait_for "Pride and Prejudice" 10
tap_text "Pride and Prejudice"
wait_for "Back to library" 20
wait_for "universally acknowledged" 20 # the book opens on Chapter 1, not on front matter
shot 7-reader
tap_text "It is a truth" 60 45 # tap the word "It"
wait_for "Full entry" 10
shot 8-define-word
tap_text "Full entry"
wait_for "My note" 10 # the full dictionary entry
adb shell input keyevent KEYCODE_BACK # entry -> book
wait_for "universally acknowledged" 10
adb shell input keyevent KEYCODE_BACK # book -> library
wait_for "Browse A" 10
tap_text "Browse A"
wait_for "Pick a letter" 10
tap_text "Z"
wait_for "words\|Browsing" 10
shot 9-browse

# A misspelling sent from another app's "Define" menu, with punctuation around it, gets suggestions.
adb shell am start -n "$PKG/.MainActivity" -a android.intent.action.PROCESS_TEXT -t text/plain --es android.intent.extra.PROCESS_TEXT "hapinness,"
wait_for "Did you mean" 10
wait_for "happiness" 5
shot 10-did-you-mean
echo "smoke test passed"
