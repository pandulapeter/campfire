<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: an audience screen read from a distance

**Status:** not started; needs the owner's decisions below. The first version shows the performer's whole page, set as large
as it fits (`presentation/feature-audience`). On a dense page that is too small for the back of a room, and the only
choice is lyrics with or without chords.

## Goal

What the audience sees is large enough for the back row, follows the place the performer is at, and holds only what the
performer picked. It keeps today's rules: it never steers, slows, or interrupts the performer, never takes the keyboard,
and shows black outside a song.

## Views

1. **Whole page**, as now.
2. **Section**: the section being played, alone.
3. **Lines**: the two to four lines being sung, with the next one faded under them.

One of them is picked where the mode is today (`AudienceMode`), and text size becomes a consequence of the view, not a
setting of its own.

## Knowing the place

Best source first; each falls back to the next:

1. A backing or a tab playing, or the song scrolling by itself: the beat already lights the line sung.
2. The performer's own steps, by pedal, key, or tap. A page holds several sections, so a step says only which page: the
   view then starts at the page's first section.
3. Neither: the whole page. A view never guesses a line by a timer.

Zoomed in, the performer needs a way to move the audience on without turning their own page. The candidate is a preview of
the audience's screen on the performer's, tapped at the section to show.

## What is shown

The Audience page of the Preferences says what is left out of every view
([audience-screen-preferences.md](audience-screen-preferences.md), which comes first); the view itself is picked in the pill,
like the mode. Tabs, notation, and drawings stay the player's own.

## Motion

A line sung moves up as the next one comes in, one movement at a time, in time with the beat where there is one. No
crossfade, and none of it on a screen just connected.

## Technical shape

- `AudienceFrame` gains the place (section, line) and the view; the song is sent once and the place as it changes, so that
  an animation never waits for a page to be set. This is also the format the Chromecast receiver reads
  ([audience-screen.md](audience-screen.md)), so it comes first.
- `AudienceTypesetter` sets a section or a few lines at one size kept for the whole song, or the size jumps at each step.

## Steps

1. The place in the frame, from playback and from steps, with tests of each source and its fallbacks.
2. The section view, without motion.
3. The lines view and its motion.
4. The performer's preview.

## Decisions for the owner

- Whether the section view should become the default.
- Whether a tap on the performer's page may move the audience, or only the preview.
