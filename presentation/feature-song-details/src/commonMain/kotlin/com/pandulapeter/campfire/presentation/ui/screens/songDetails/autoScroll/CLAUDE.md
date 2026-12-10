<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/songDetails/autoScroll

A song in one column that scrolls by itself (`SongLayout.CONTINUOUS`, Preferences' Layout), the other way of reading
than the pages `stepping/` turns. Paging cannot scroll on its own: in a row of columns the bottom of one and the top of
the next share a height, so any motion takes away what is still to be read.

## The layout

- An unmeasured single column, still cut into a chunk a line, so `SongRows` reports every line's top and how many lines
  each chunk plays (lyrics, tab or grid lines, an engraved staff system's bars two a line, none for a title).
- The step buttons stay (nudging, and going on to the setlist's songs, named Scroll up / down); the dots leave. Play /
  stop sits just above the next button (its triangle pointing down, unlike the metronome's), disabled once nothing is
  left to play and gone only for a song that fits, its place kept when it is not; only while playing do the countdown and above it the speed slider grow out of
  it. Paused, the column holds nothing else: a still countdown and a slider by the edge read as a scrollbar.
- **The countdown** runs until the scroll can go no further (the last screen at rest, when playing stops), not until the
  last line passes the reading line; it follows every drag, fling, nudge, fold, and speed change.
- A fling is not capped to a step here.
- **The column scrolls on under the navigation bar** and fades out over it (and `EDGE_FADE_SIZE` above it) in the
  background color, as strongly as there is song left below, so the bar's buttons never stand on a line (`fadingOverNavigationBar`).
  Not where the inset is none (the desktop, the web) or in a setlist, whose pager bar stands over it.

## The pace

- **Time is spent on lines, not pixels**: each line takes the same time, its chunk's height moving past the reading line
  (a third down) in it; what plays no line (a folded section, a chunk of no height) passes at the song's average speed.
  A pinch, a resize, or a wrapped line changes the speed on screen, never the pace through the song.
- **A line's time**: the file's `{duration}` shared over its lines, else two bars at the playing tempo (overrides
  included) and the file's time signature, four seconds with neither.
- **A later `{tempo}` or `{time}` changes the pace from its line on**: a line under it takes two of its own bars, so a
  stretch at half the tempo scrolls half as fast, and a `{duration}` is shared out by those weights rather than evenly
  (`OwnPace.weightOf`, `AutoScrollTrack`, tested). The click changes at the same line (`ui/metronome/CLAUDE.md`).
- **With the Metronome feature off too**, which draws no line for a change: the song is still played by it, so the pace
  follows the changes the layout joined over (`SongLyricsModel.joinedTimings`), each from the section after it, since a
  change inside a section then cuts no line to change at.
- **A lead-in**: started at its top, the song holds still while the lines from its first to the reading line are played
  at its pace (`AutoScrollTrack.leadInSeconds`, tested), so nothing moves before it is read and a written intro is
  waited out; the countdown counts it, a pause under a sheet keeps its place, a song a setlist plays on to gets one,
  and anything moving the song ends it, as a drag or a pedal does. Preferences' Lead-in before scrolling
  (`isAutoScrollLeadInEnabled`, on by default) switches it off. Over the slider, the seconds until the song moves grow
  in while it holds, rounded up, and leave as it ends (never showing 0). Breadcrumb: `Auto scroll: held for the lead-in`.
- **The speed is a share of that pace**, per song (percent, 25–400, synced, none stored at 100), on a logarithmic slider
  faster downwards, its middle the song's own pace. Written once a drag ends; the dragged value plays meanwhile and
  holds until the store says the same. Read only mode writes it too (a device preference); an import preview never
  does, except that a one-song preview rewritten into its song once imported hands it over and writes it.

## What moves and what stops it

- **The clock is the scroll position**: each frame moves the song by the speed where it is, skipping frames anything else
  moves it in. A drag, fling, tap, or pedal only moves the reader; playing goes on. A relayout while playing holds the
  song until the reader is back in place, then plays on.
- Step keys, tap halves, and step actions nudge four chorded lines, at most a page (smoothly, playing or not); a press
  mid-nudge nudges on from where it is headed. Past either end they go on to the setlist's neighbour as a step does.
- **Through a setlist** (Preferences' Keep scrolling through the setlist, `shouldAutoScrollThroughSetlist`, a setlist
  only, never an import preview) it plays on as the pager moves on to the next song, by a step past the end, a swipe, the
  pager bar, or Shift + Down, the next song playing from its top at its own pace and speed; at a song's end it waits,
  still playing (the countdown at none), for the setlist to move on, but never moves on itself; the last song's end
  stops it as before. Onward is counted from the settled page (`playsOnTo`, tested), so a step back stops it and a swipe
  onward let go of keeps playing. Breadcrumb: `Auto scroll: played on to the next song`.
- It stops only when asked, at the song's end (but within a setlist played through), on another page (but onward
  through one), with the layout back to pages, under anything drawn over
  the screen, or on `ON_STOP` (another app, a minimised window, a hidden tab); it never starts by itself, nor again once
  what covered it has gone. **A chord's or a scale's sheet only pauses it** (`AutoScrollCover`, tested: over song
  details they open only from the dock, and one opened from another is still one): it plays on once the sheet is put
  away, unless anything else stopped it meanwhile (another cover, the page, `ON_STOP`). Breadcrumbs: `Auto scroll: …`.
- **A song's backing playing takes it away** (`SongAutoScrolling.isTakenByBacking`, `followBacking`): a playing column
  stops as the backing starts (`Auto scroll: stopped by a backing`), and the button is disabled, saying why, until the
  backing stops; it never starts again by itself, and the speed is not touched. The page follows the backing's line
  instead (`../CLAUDE.md`, "A song's backing").
- **The first step back while it plays stops it**, and the click and the backing with it, or those by themselves while
  only they play (`SongBackStop`; the engine whole, so a click a backing joined does not play on); only the next leaves the
  screen. The back gesture is the screen's own handler (`StopPlaybackOnBack`, `ui/navigation`), so a predictive one
  never previews the screen leaving, and turns the scroll's button to play while dragged (and back if cancelled); Escape
  reaches it through `Navigator.navigateBack` (`ScreenPlayback`), the web's Back through a history entry of its own
  (`BrowserRoutes`). The app bar's arrow is not a step back but a press to leave: it pops the screen at once.
- The layout is asked over the first song opened (never by the onboarding), as the song details notes say. Until it is
  answered, the layout follows the window's shape (one column for a window taller than wide, else pages,
  `ui/preferences/FitUnchosenSongLayoutToWindow`), so the question opens with that one picked and the song under it
  already laid out so; never while a song is open (anywhere in the back stack, and until its pop has settled), so a
  turned phone never takes a pick back: a pick put away without Confirm lasts while its song is open and is refitted
  once it is closed, and a song open from launch keeps the stored layout.
