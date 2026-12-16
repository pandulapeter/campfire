#!/usr/bin/env bash
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.
#
# Mixes the instruments Campfire played (PromoSoundtrack.kt) into the video's stereo soundtrack: levels, places, and a
# limiter, with nothing added that the app did not sound.
#
#   ./mix_soundtrack.sh <folder of WAV files> <soundtrack.m4a>
set -euo pipefail
STEMS="$1"
OUT="$2"
BAR=1.5

# name:gain in dB:place from -1 (left) to 1 (right)
TRACKS=(
  kick:0:0 snare:1:0.05 hat:0:0.25 rim:3:-0.2 shaker:2:0.35 crash:-5:-0.2 lowtom:-1:-0.15
  bass:-1:0 guitar:0:-0.4 lead:8:0.1 keys:-1:0.4 organ:-1:0.3 pad:-4:0
  ukulele:2:-0.2 mandolin:3:0.2 banjo:3:-0.2 tuner:3:0 click:3:0
)

# The arc of the whole: first bar (0-based):gain in dB, kept until the next. The fire dies down while a song is imported,
# the toolbox leaves the band room to come back, and the last verse is the loudest.
ARC=(0:-1.5 5:-1 9:0 11:-4 16:-0.5 20:-2.5 28:1)

inputs=()
graph=""
labels=""
index=0
for track in "${TRACKS[@]}"; do
  IFS=: read -r name gain place <<<"$track"
  inputs+=(-i "$STEMS/$name.wav")
  # The click is heard in the count-in and under the metronome's two bars alone.
  gate=""
  [ "$name" = click ] && gate="volume=0:enable='not(between(t,0,$BAR-0.02)+between(t,26*$BAR-0.005,28*$BAR-0.02))',"
  graph+="[$index:a]${gate}volume=${gain}dB,pan=stereo|c0=$(python3 -c "print(min(1, 1 - $place))")*c0|c1=$(python3 -c "print(min(1, 1 + $place))")*c0[$name];"
  labels+="[$name]"
  index=$((index + 1))
done
graph+="${labels}amix=inputs=$index:normalize=0,acompressor=threshold=-14dB:ratio=1.8:attack=15:release=160"
graph+=",volume=eval=frame:volume='$(python3 - "$BAR" "${ARC[@]}" <<'PY'
import sys
bar, steps = float(sys.argv[1]), [tuple(map(float, step.split(":"))) for step in sys.argv[2:]]
expression = str(10 ** (steps[-1][1] / 20))
for (_, gain), (end, _) in reversed(list(zip(steps, steps[1:]))):
    expression = f"if(lt(t,{end * bar}),{10 ** (gain / 20)},{expression})"
print(expression)
PY
)'"
premix="$STEMS/premix.wav"
ffmpeg -loglevel error -y "${inputs[@]}" -filter_complex "$graph[mix]" -map "[mix]" -c:a pcm_f32le "$premix"
# One gain for the whole mix, so that the quiet bars stay quiet, to the loudness the video sites play at.
loudness="$(ffmpeg -i "$premix" -af ebur128 -f null - 2>&1 | awk '/I:/ { value = $2 } END { print value }')"
gain="$(python3 -c "print(-14 - ($loudness))")"
# The limiter works at four times the rate, where the peaks between two samples are seen.
ffmpeg -loglevel error -y -i "$premix" -c:a aac -b:a 256k \
  -af "volume=${gain}dB,aresample=192000,alimiter=limit=0.66:attack=3:release=60:level=disabled,aresample=48000,afade=t=out:st=$(python3 -c "print(39 * $BAR - 1.1)"):d=1.1" "$OUT"
