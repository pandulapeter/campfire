<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a song's first open without dropped frames

**Status:** not started; the owner's idea of 2026-12-20, written down by the 86th review. Nothing here is measured yet.

## The concern

A new user installs the app and opens one of the demo songs: the first thing they see of Campfire's main screen is
dropped frames during the opening. This is a first open on a fresh install, on a real phone, of a song nothing has
read or drawn before. A cache of earlier work (the sheet music cache, `sheet-music-cache.md`) does nothing for it by
definition, and neither did the review's fixes to what the first frames show (the dock decided before the page is
laid out, the key chip and the subtitle's key from the first frame, the backing button's halo): those made the first
frame right, not cheap.

The owner's proposal: where the app can foresee that a song cannot be drawn at once, show a loading state inside song
details' content area (the chrome and the dock already there), instead of janking through the opening transition.

## Measure first

Nobody has measured what the frames are lost to. On a fresh install (`platform-verification`: Android's release build
on a real phone or the emulator with the Baseline Profile installed, and an iPhone or the simulator), open each demo
song from the list for the first time and record a frame timeline of the opening (Android: `dumpsys gfxinfo
framestats` or a Perfetto trace, as the skill's profiling recipe has it). Attribute the long frames to one of:

- the song's text read and parsed (`SongTextStore`, `ChordProSong`),
- the page's first layout (`ui/songView`, the grid's measuring of every line, the pages cut),
- sheet music engraved (`ui/notation`, abc2svg in the embedded engine: "Jingle Bells" and every demo tune),
- the backing arranged and its length worked out (`ui/songBacking`, `songBackingPlaysOf`, which the review saw running
  on the main thread),
- chord diagrams and the dock's rows,
- the opening transition itself with all of the above composed under it.

Do the same for a second open of the same song and for a song of 500 lines, so the plan knows whether this is a
first-open cost (class loading, an engine started, fonts) or a per-open one.

## Then choose, in this order

1. **Do the work before the tap.** What is slow and knowable in advance is done when nobody is watching: demo tunes
   engraved as the demo library is planted (`ui/firstRun`), the engine warmed while the list is idle, the first
   screenful's songs read ahead. With the sheet music cache landed, this fills it before the first open.
2. **Move it off the frame.** What can be worked out off the main thread is (`songBackingPlaysOf` is a candidate), with
   the first frame drawn from what is known before it, as the dock and the key chip now are.
3. **A loading state in the content area**, only for what is left and only where it is foreseen: the rule that decides
   must be cheap and known before the first frame (the song has an `abc` block not yet engraved; its text is past a
   length measured to be slow), never a timeout that flips a drawn page back to a spinner. `presentation/CLAUDE.md`
   rules apply: data arriving is made right at its source and never animated over, so the state is what the first
   frame shows and the page takes its place once, by the staged motion, not a crossfade. A song that can be drawn at
   once never shows it.

A loading state for every song would trade jank for a flash on the songs that open fine today; it is the last resort
for the cases 1 and 2 cannot cover.

## Tests

What was slow gets a test that its cost stays in proportion (`:libs:testing`'s `assertTakesTimeInProportion`), and the
first-frame tests the review added are the model for asserting what a first frame shows (`SubtitleKeyTest`, which
checks every frame of the opening with the clock stopped).
