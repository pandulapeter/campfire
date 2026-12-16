---
name: promo-video
description: Regenerate Campfire's promotional video (30 seconds, Christmas themed, three formats, over music the app plays itself) from the app's current UI with tools/promo-video, check the result, and leave it in ~/Desktop/Campfire Promo Video. Invoke this skill WHENEVER the user asks to regenerate, re-render, refresh, or update the promo video, its soundtrack, or to change one of its scenes, clips, chips, or timings. Not for the store screenshots (that is store-screenshots) or the website and README images (that is website-screenshots).
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# Campfire promo video

How the video is built, and the owner's decisions it keeps, are in `tools/promo-video/CLAUDE.md`; read it first.

## What a run needs

- `tools/screenshots/library/`, the store screenshots' committed library, holding only what the images show of each
  song (`tools/screenshots/CLAUDE.md`), and `tools/promo-video/library/`, the video's carols, laid over it; never point
  the tool at the user's real data folder.
- JDK/Gradle as the repo needs, Node 24 with npm, ffmpeg, and Python 3. The script runs `npm ci` only when
  `node_modules/` is missing, so a broken install fails after the ten-minute footage step: when in doubt, run `npm ci`
  in `tools/promo-video` first. No Gradle may run beside a render (a rebuilt jar breaks later shots silently).

## Steps

1. **Make the change** asked for, by `tools/promo-video/CLAUDE.md`'s rules; a new or changed clip is a `PromoShot` in
   `Promo.kt` (load `code-style` first).
2. **Run** `tools/promo-video/regenerate.sh` in the background: `all` (about 10 minutes, most of it recording the app)
   after a change to the app or to `Promo.kt`; `video` (about 3 minutes) for `src/` alone; `music` (under a minute), then
   `video`, after a change to `soundtrack.cho` or its mix.
   It writes the three `campfire-promo-*.mp4` and `campfire-story-9x16.png` (the icon and name, for stories) to `~/Desktop/Campfire Promo Video`.
3. **Look at the result**: a renamed song file, label, or destination fails the Gradle step loudly, but a changed
   layout records the wrong thing quietly. A contact sheet of each changed clip
   (`ffmpeg -i tools/promo-video/public/clips/<clip>.mp4 -vf "select='not(mod(n\,8))',scale=200:-1,tile=7x2" -frames:v 1 sheet.jpg`)
   shows whether it does what it should on its frames, and one of the vertical video
   (`select='not(mod(n\,45))',scale=180:-1,tile=10x4`) that every scene shows today's UI.
4. **Report** what changed on screen and that the Desktop
   folder was overwritten. Never commit unless asked.
