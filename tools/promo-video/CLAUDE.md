<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# tools/promo-video

The promotional video: 30 seconds, Christmas themed, in three formats, over music Campfire plays itself. The app is
recorded headlessly from its real UI (`PromoShot`s in `tools/screenshots`' `Promo.kt`), the music is a song of the app's
own format (`soundtrack.cho`) played by its backing engine (`PromoSoundtrack.kt`) and mixed by `mix_soundtrack.sh`, and
the motion graphics are a Remotion composition (`src/Promo.tsx`). `./regenerate.sh [all|music|footage|video]` builds it
into `~/Desktop/Campfire Promo Video`, overwriting what is there; running and checking it is the `promo-video` skill. Not
a Gradle module, and CI runs none of it.

Remotion is not open source (free for individuals and companies of up to three people). It is a tool, never shipped,
so the app does not credit it.

## Timing

- 4/4 at 160 BPM, 60 fps: a beat is 22.5 frames, a bar 90, and the video exactly the song's 20 bars (1800 frames). Every
  scene starts on a bar (`S` in `Promo.tsx`, which `cue-sheet.md` tells in words).
- **A scene's length or the tempo changes `Promo.tsx`, `soundtrack.cho`, the bars named in `mix_soundtrack.sh`,
  `FRAMES_PER_BAR` in `Promo.kt`, and `cue-sheet.md` together.** A clip starts on its scene's first frame (the import's
  as the song lands in the phone), so what it does on a beat is at a frame of the clip.

## The music

- **The backing seen is the one heard.** The Backing screen's draft and the song's style are read from `soundtrack.cho`
  (`PromoLibrary.kt`), never written twice, and nothing plays over those four bars that the screen does not show: no
  tune, crash, or fill. The bar each track is unmuted on is
  `PROMO_ENTRANCES` in `Promo.kt`, which the soundtrack is played by too: an instrument enters on its own first stroke
  (never cut in by the mix, which lets a stroke before it ring in), softly, over a chord the key is settled in. The
  app's song writes the chorus's chords itself: change them with the soundtrack's.
- Lively, in a major key, and mixed as a record of a band in a room is: two takes of every strummed instrument left and
  right, one reverb, highs cut above what a microphone would bring.
- "Every note you just heard was played by Campfire." is on screen, so it has to stay true: the mix sets levels, places,
  and loudness, and adds no sound of its own. Every song heard or shown is in the public domain.
- In a lead line's tab, two-digit frets never stand side by side: they read as one fret.

## What assumes today's app

- `Promo.kt` assumes the bar of Jingle Bells its first chorus starts on, where the chorus's play chip, the key chip, and
  the Playing sheet's stepper are, the order of the style's tracks, the setlist's grip indexes, how long the
  import's loading stage takes to record, and the frames above.
- `WebPage.tsx` draws a made-up site holding the words of `PastedChordSheet.kt`: change them together.
- The claims on screen are text in `Promo.tsx`: the feature chips, the number of built-in styles, the instruments the
  Chords clip switches to, the transposition badge, the platform list, and "Free. No ads. No account. Offline."
- The app is recorded in its orange theme throughout, beside its default purple and orange icon. Green and the default
  theme's purple were tried, and sank into the painting's blue.
- The line being sung stands near the top of the screen, never in its middle.
- The chips' icons are the app's vector drawables, converted by `drawables_to_svg.py`.

## The songs on screen

- `library/` is the data folder laid over the screenshots' library for every shot: the owner's Christmas setlist, taken
  from their own library, and the other carols the Songs screen shows. Everything in it is in the public domain, its
  covers and pictures included, since the videos are used in ads. A cover is named by the SHA-256 of its song's `cover`
  address. Only the pictures a shot shows are kept.
- `PromoLibrary.kt` gives its Jingle Bells the soundtrack's style as it is read, so the file's own need not match.

## Decisions the owner made (keep them)

- Every song a shot lists has cover art, and the devices' scene shows songs with their sheet music and pictures.

- Short: the 30-second cut is the video, and the minute-long one before it is gone.
- Features are demoed live in recorded clips, not illustrated with graphics. The web page a song is shared from is the one
  drawing, since no real site may be shown: a browser's window of its own, outside the phone.
- Tasteful, never an AI or stock cliché: no Santa, in the app's recordings either.
- Christmas by a real painting, Harald Sohlberg's "Winter Night in the Mountains" (1914, in the public domain,
  `backdrop/`), its star over the type on the last chord, and by carols on screen (`winter.tsx`). It is credited in the
  outro. Only fine, crisp snow falls before it, off the type and behind the devices: string lights, light out of focus,
  glows, drawn firs, and snow drawn on the devices were tried and looked like stock footage.
- **No stairs where a recording meets its frame**: the bezel is a ring painted over a screen that runs on under it
  (`Framed` in `kit.tsx`), never a screen clipped to rounded corners, and the video is drawn at twice its size and
  scaled down.
- Timeless: nothing calls a feature new.
- One backdrop through every scene, the light theme's included; no grain but the canvas's own.
- Type is the app's bundled Inter, and JetBrains Mono for the badge's chord, with no fallback font: a symbol the fonts
  lack is an icon instead.
- No glows or tight shadows around devices, chips, or icons (they encoded as blocky halos): one wide, faint shadow parts a
  device from the one behind it, and devices have a thin outline.
- One scene's devices sink out as the next one's glide in, or the screen changes in a phone that stays put: two screens are
  never seen through each other.
- Generic devices, so one video serves every store: no notch or island, and the laptop shows the app's window alone;
  the phones' and tablet's status bars stay.
- Text animates by moving and fading together, never masked or clipped.
- No gradient text or buttons (they read as AI-made, and neither the app nor the website has them); the URL is plain
  text with nothing behind it.
- Headlines look exactly like the store listings', only their size differs: Inter Regular, warm white, letter spacing −5%
  of the size, line height 0.9, centred, both lines alike. In portrait and square, a headline is centred vertically in
  the gap between the frame's edge and its scene's device.
- Type over the backdrop is a warm white (the lines under the name at 85%). Chips are light, over the
  dark screens (dark ones sank into them), their icons all in the light theme's brown. A chip stays at least 40 px inside the portrait frame.
- Bold only for the name and the four promises; everything else is Regular or Medium, the badge's chord JetBrains Mono
  Bold.
- Chips name what the clip does not already show (no "search" chip over a search), and no other app by name.
- Playing backings and importing from websites are the features to lead with, and the music is made in Campfire.
- One thing happens at a time: the import's steps once overlapped, and nobody could follow them. The drawn web page leaves
  early, and the app has the longer part of the scene.
- The first frame already shows the app, since many feeds freeze on it.
- The app is dark everywhere but the light theme's sweep over the laptop.
- Apple's App Store preview videos must be screen captures of the app, so these cannot be used as those.
