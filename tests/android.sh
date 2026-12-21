#!/bin/bash
set -eu
runner=com.framilton.pinshot.check/com.framilton.pinshot.Check
mkdir -p out
result=0
for mode in core capture video; do
  args=()
  if [[ "$mode" != core ]]; then args=(-e "$mode" yes); fi
  log="out/check-$mode.txt"
  timeout 240 adb shell am instrument -w "${args[@]}" "$runner" >"$log" || result=1
  grep -v '^PHOTO=' "$log" | cut -c1-200
  case "$mode" in
    core) markers=("QR ROUNDTRIP" ORIGINAL ORIENTATION TEMPLATES PDF PROVIDER);;
    capture) markers=(CAPTURE);;
    video) markers=(VIDEO);;
  esac
  for marker in "${markers[@]}"; do
    grep -q "$marker PASS" "$log" || result=1
  done
  grep -q 'INSTRUMENTATION_CODE: -1' "$log" || result=1
done
exit "$result"
