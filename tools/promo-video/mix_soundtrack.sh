#!/usr/bin/env bash
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.
#
# Mixes the instruments Campfire played (PromoSoundtrack.kt) into the video's soundtrack as a record of a band
# in a room is mixed: every strummed and picked instrument in two takes, left and right, each cut to its own range, the
# drums pressed together, and all of it in one room. Nothing sounds that the app did not play.
#
#   ./mix_soundtrack.sh <folder of WAV files> <soundtrack.m4a>
set -euo pipefail
STEMS="$1"
OUT="$2"
BAR=1.5

# The bar (from 0) each track is unmuted on while the band is built, the ones the app unmutes it on (`ENTRANCES` in Promo.kt);
# one not named here plays from the start.
ENTRANCES="bass:1 guitar:2 guitar-2:2 keys:3 vibraphone:3"

# name:bus:gain in dB:place from -1 (left) to 1 (right):its own filters
TRACKS=(
  "kick:drums:-2:0:highpass=f=42,equalizer=f=3200:t=q:w=1:g=4,equalizer=f=350:t=q:w=1:g=-3"
  "snare:drums:-1:-0.08:highpass=f=120,lowpass=f=12000,equalizer=f=200:t=q:w=1:g=2"
  "clap:drums:-2:0.2:highpass=f=300"
  "tambourine:drums:0:0.3:highpass=f=2500,lowpass=f=12000"
  "crash:drums:-6:-0.3:highpass=f=350,lowpass=f=9000"
  "bass:band:1:0:highpass=f=38,equalizer=f=800:t=q:w=1:g=2"
  "guitar:band:1:-0.85:highpass=f=130,equalizer=f=300:t=q:w=1:g=-2,equalizer=f=3500:t=q:w=1:g=2"
  "guitar-2:band:2.5:0.85:highpass=f=150,equalizer=f=400:t=q:w=1:g=-2,equalizer=f=2600:t=q:w=1:g=2"
  "mandolin:band:6:-0.6:highpass=f=300"
  "mandolin-2:band:6:0.6:highpass=f=300"
  "keys:band:0:0.35:highpass=f=180"
  "vibraphone:band:-8:-0.35:highpass=f=250"
  "organ:band:-7:0.15:highpass=f=180,lowpass=f=5000"
  "lead:tune:5:-0.12:highpass=f=250,equalizer=f=2500:t=q:w=1:g=2"
  "lead-2:tune:5:0.3:highpass=f=350"
  "lead-3:tune:-4:0.1:highpass=f=400"
)

inputs=()
graph=""
drums="" band="" tune=""
index=0
for track in "${TRACKS[@]}"; do
  IFS=: read -r name bus gain place filters <<<"$track"
  inputs+=(-i "$STEMS/$name.wav")
  # Constant power, so that a part is as loud at the side as in the middle.
  read -r left right <<<"$(python3 -c "import math; a = (1 + $place) * math.pi / 4; print(math.cos(a) * 2 ** 0.5, math.sin(a) * 2 ** 0.5)")"
  entrance="$(tr ' ' '\n' <<<"$ENTRANCES" | awk -F: -v name="$name" '$1 == name { print $2 }')"
  mute=""
  [ -n "$entrance" ] && mute="volume=0:enable='lt(t,$entrance*$BAR-0.004)',"
  graph+="[$index:a]${mute}$filters,volume=${gain}dB,pan=stereo|c0=$left*c0|c1=$right*c0[$name];"
  printf -v "$bus" '%s' "${!bus}[$name]"
  index=$((index + 1))
done
labels() { grep -o '\[' <<<"$1" | wc -l | tr -d ' '; }
# The room: noise dying away in under a second, another on each side, after the few milliseconds a wall is away.
room="$STEMS/room.wav"
ffmpeg -loglevel error -y -f lavfi -i "aevalsrc='(random(0)*2-1)*exp(-7.5*t)*gte(t,0.012)|(random(1)*2-1)*exp(-7.5*t)*gte(t,0.017)':s=48000:d=0.9" \
  -af "highpass=f=250,lowpass=f=6500" -c:a pcm_f32le "$room"
inputs+=(-i "$room")
graph+="${drums}amix=inputs=$(labels "$drums"):normalize=0,asplit[dry][pressed];"
graph+="[pressed]acompressor=threshold=-28dB:ratio=6:attack=8:release=90:makeup=4,volume=-9dB[squash];"
graph+="[dry][squash]amix=inputs=2:normalize=0,asplit[drums][drumsend];"
graph+="${band}amix=inputs=$(labels "$band"):normalize=0,acompressor=threshold=-18dB:ratio=2:attack=20:release=140,asplit[band][bandsend];"
graph+="${tune}amix=inputs=$(labels "$tune"):normalize=0,asplit[tune][tunesend];"
graph+="[drumsend]volume=-5dB[a];[tunesend]volume=1dB[b];[bandsend]highpass=f=250,volume=-3dB[c];[a][b][c]amix=inputs=3:normalize=0[send];"
graph+="[send][$index:a]afir=irnorm=2,volume=ROOMdB[room];"
graph+="[drums][band][tune][room]amix=inputs=4:normalize=0"
# The finale, in its new key, is a step louder than what leads to it.
graph+=",volume=eval=frame:volume='if(lt(t,11*$BAR),0.86,if(lt(t,12*$BAR),0.93,1))'"
# The tape: a soft bend at the top that thickens the whole, then a compressor holding it together.
graph+=",volume=2dB,asoftclip=type=tanh:oversample=4,acompressor=threshold=-12dB:ratio=1.6:attack=25:release=180,lowpass=f=15000:p=1[mix]"
graph="${graph/ROOM/${ROOM_GAIN:--14}}"
premix="$STEMS/premix.wav"
ffmpeg -loglevel error -y "${inputs[@]}" -filter_complex "$graph" -map "[mix]" -t "$(python3 -c "print(20 * $BAR)")" -c:a pcm_f32le "$premix"
loudness="$(ffmpeg -i "$premix" -af ebur128 -f null - 2>&1 | awk '/I:/ { value = $2 } END { print value }')"
gain="$(python3 -c "print(-13.5 - ($loudness))")"
ffmpeg -loglevel error -y -i "$premix" -c:a aac -b:a 256k \
  -af "volume=${gain}dB,aresample=192000,alimiter=limit=0.7:attack=3:release=60:level=disabled,aresample=48000,afade=t=out:st=$(python3 -c "print(20 * $BAR - 0.8)"):d=0.8" "$OUT"
