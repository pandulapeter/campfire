<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# tools/promo-video

Two promotional videos, of 58.5 and 30 seconds, each in three formats, over music Campfire plays itself. The app is recorded headlessly from
its real UI (`PromoShot`s in `tools/screenshots`' `Promo.kt`), the music is a song of the app's own format
(`soundtrack.cho`, and `soundtrack-short.cho` for the short one) played by its backing engine (`PromoSoundtrack.kt`) and
mixed by the `mix_soundtrack*.sh` beside it, and the motion graphics are Remotion compositions (`src/Promo.tsx`,
`src/PromoShort.tsx`). `./regenerate.sh [all|music|footage|video [long|short]]` builds them into
`~/Desktop/Campfire Promo Video`, overwriting what is there; running and checking it is the `promo-video` skill. Not a
Gradle module, and CI runs none of it.

Remotion is not open source (free for individuals and companies of up to three people). It is a tool, never shipped,
so the app does not credit it.

## Timing

- 6/8 at 240 eighths a minute, 60 fps: an eighth is 15 frames, the half bar the music is felt in 45, a bar 90, and the
  video exactly the song's 39 bars (3510 frames). Every scene starts on a bar (`S` in `Promo.tsx`, which `cue-sheet.md`
  tells in words).
- **A scene's length or the tempo changes `Promo.tsx`, `soundtrack.cho`, the bars named in `mix_soundtrack.sh` and
  `PromoSoundtrack.kt`, `VIDEO_BPM` in `Promo.kt`, and `cue-sheet.md` together.** A clip starts on its scene's first
  frame (the import's on its third bar), so what it does on a beat is at a frame of the clip: the frame constants in
  `Promo.kt` and the matching ones in `Promo.tsx`.
- What is seen is what is heard: the groovebox's tracks, the transposed key, the Chords tab's instruments, the tuner's
  four plucks, and the metronome's click are each in the music on the bar that shows them.

- **The 30-second video** is 20 bars of 4/4 at 160 BPM (1800 frames), so its bars are as long as the long one's and the
  clips that show no music serve both; the three that do are `PromoShort.kt`'s. It reuses the long video's scenes with
  its own frames as their props: a change to a shared scene is looked at in both.

## The music

- The short video's is the livelier, after the owner asked for it: a folk stomp in a major key, mixed as a record of a
  band in a room is (two takes of every strummed instrument left and right, one reverb, highs cut above what a
  microphone would bring). Its song in the app (`SAINTS` in `PromoShort.kt`) holds the same chords as
  `soundtrack-short.cho`: change them together.

- "Every note you just heard was played by Campfire." is on screen, so it has to stay true: the mix sets levels, places,
  and loudness, and adds no sound of its own. The song is in the public domain.
- In a lead line's tab, two-digit frets never stand side by side: they read as one fret.

## What assumes today's app

- `Promo.kt` assumes where the first verse's play chip, the key chip, and the Playing sheet's stepper are, the bar of the
  song's loop its first verse starts on, the groovebox's track labels, the setlist's grip indexes, the drag and swipe
  positions, where the pasted song's moved chord is drawn, and the frames above.
- `WebPage.tsx` draws a made-up site holding the words of `PastedChordSheet.kt`: change them together.
- The claims on screen are text in `Promo.tsx`: the feature chips, the number of built-in styles, the instruments the
  Chords clip switches to, the transposition badge, the platform list, and "Free. No ads. No account. Offline."
- Brand colors are the website's (`C` in `kit.tsx`); the tag colors are the app's `TagColor` dark variants. The chips'
  icons are the app's vector drawables, converted by `drawables_to_svg.py`.

## Decisions the owner made (keep them)

- Features are demoed live in recorded clips (a backing played, a groovebox's tracks unmuted, a song
  transposed, the Chords tab across instruments, a setlist dragged, a PDF's pages swiped), not illustrated with
  graphics. The web page a song is shared from is the one drawing, since no real site may be shown.
- Timeless: nothing calls a feature new.
- A static backdrop, the store listings' linear gradient (`GRADIENT`), the same through the light-theme scene; no grain.
- Type is the app's bundled Inter, and JetBrains Mono for the badge's chord, with no fallback font: a symbol the fonts
  lack is an icon instead.
- No soft shadows or glows around devices, chips, or icons (they encoded as blocky halos); devices have a thin outline.
- Generic devices, so one video serves every store: no notch or island, and the laptop shows the app's window alone;
  the phones' and tablet's status bars stay.
- Text animates by moving and fading together, never masked or clipped.
- No gradient text or buttons (they read as AI-made, and neither the app nor the website has them); the URL is plain
  text with nothing behind it.
- Headlines look exactly like the store listings', only their size differs: Inter Regular, white, letter spacing −5%
  of the size, line height 0.9, centred, both lines alike. In portrait and square, a headline is centred vertically in
  the gap between the frame's edge and its scene's device.
- Type over the gradient is white (the lines under the name and the subtitle at 80%), since neither brand color reads
  on a backdrop made of both. Dark chips carry the accents: orange and lilac by turns for their icons (one is green),
  lilac for the transposition badge. A chip stays at least 40 px inside the portrait frame.
- Bold only for the name and the four promises; everything else is Regular or Medium, the badge's chord JetBrains Mono
  Bold.
- Chips name what the clip does not already show (no "search" chip over a search), and no other app by name.
- Playing backings and importing from websites are the features to lead with, and the music is made in Campfire.
- The first frame already shows the app, since many feeds freeze on it.
- The app is dark everywhere but the light theme's sweep over the laptop.
- Apple's App Store preview videos must be screen captures of the app, so these cannot be used as those.
