<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/songDetails/stepping

Pedal stepping and snapping, over the `SongRows` the layout reports (`ui/songView/`).

## Snapping and stepping

- **A fling rests the top of the screen exactly below a row's divider**; a row taller than the screen is landed on at
  its top, then scrolls freely. Rows are measured by content, never trailing space. The top fade is the scroll past the
  current row's top, so a rested row is unfaded.
- Step stops are rows or pages, or sections in an unpaged single column, each `EDGE_FADE_SIZE` above its section.
- Inside a stop taller than the screen a step pages: the screen less the top fade, the bars, and two lines, starting at
  a line; it moves on only once the stop's end is in view. **Decided: a page is at least half the screen** (not two
  thirds), so a chorded line a page cuts at the bottom is whole at the next one's top, below the fade
  (`ReadingWindow.pageHeight`). Back from mid-stop, where the fade covers song, it moves at most a page.
- A press moves at least a line where that skips nothing; the last press hands off only once the whole song is on
  screen. **A press mid-step steps on from its target**: two quick presses are two steps.
- Previous is disabled only at the very top; next only once the end has been on screen (in a setlist on the press after,
  `../CLAUDE.md`): **disabled, never hidden**, so reaching an end moves nothing (`SongFloatingButton`). Only a song that
  fits (nothing to scroll) has neither, save the setlist's way on to the song beside it. In a setlist they go on to the
  next song's top and the previous song's end, wherever either was left (from its top a second press would skip it).
- **The buttons never cover a line** (fullscreen has none, `../CLAUDE.md`): a scrolling song is laid out narrower (shorter
  under a row of them, below). **A song read whole has no buttons, so none are left room for**: whether it is, is asked of
  the whole page first, however it is turned (`GridDecision.kt`), never in a setlist or beside a backing's button, which
  are there whatever the song. An unpaged single column is assumed to scroll.
- The dots count reachable stops.
- **A strip turned by column** (`SongRows.isAcross`) is the same machinery on a sideways scroll (`songPageScroll`):
  stops are column starts, counted from the song's start edge (the scroll reversed where song and screen read
  differently); the viewport and reading window are handed over across (`scrolledViewport`, `ReadingWindow.across`), so
  a height change re-lays out the strip. It leaves a column gap at its reading end (the left in a song read from the
  right, whatever the interface's direction) and fades out over it and the page's padding there, so the next column
  slides in out of the fade. The scroll is sideways from the first frame where the preference asks for it, and turns
  down once the layout says the song is no strip.
- **Turned by column, the buttons and dots are one row along the bottom** (`StepControls`), above the setlist's pager
  bar: previous first, in a strip's reading direction, for every song so turned, a strip or not, so paging a setlist
  never moves them. The song takes the full width; its layout and reading window leave the row's height
  (`STEP_ROW_HEIGHT`, `SongRows.roomUnder`), so the row covers no line.
- **Tap to step**: top half previous, bottom half next (on a strip left and right, mirrored for a song read from the
  right), only for taps nothing inside consumed (a section header takes its tap to fold, a picture none, `ui/songView`);
  never a long press, a right or middle click, a fling-stopping press, or one the system cancelled. A drag under 250 ms
  and a tenth of the height (a strip's width) is still a tap (a strumming hand slides), stepping from where the song was
  at finger-down and replacing the fling. A tap mid-step steps on from its target, as a second pedal press does, though
  the scroll takes its press and its release to stop the step (`StepTapsTest`).
- **Every press that could have been a tap and did not step leaves a breadcrumb** (`Step tap dropped:`) with its reason:
  the song moving freely (a fling stopped), a second pointer, a lost or system-cancelled pointer, a long press, a slide
  past the tap limits but within twice them (a real drag or fling is not logged), or a sideways slide that turned the
  page. A press a child took, and a right or middle click, are no lost tap.
- **A fling goes no further than one step**; a drag goes anywhere. Not in a column scrolling by itself (`autoScroll/`).
- **Sideways, the songs and their columns are one scroll** (`SongsScroll`), never a strip scrolling inside a pager that
  scrolls: Foundation hands a swipe that reached the pager to it alone, and the next songs' columns go by unseen. **No
  column is passed without having been on the screen** (`SetlistSwipeTest`), save in a song read against the interface's
  direction, whose columns lie the other way round from the songs: it is entered at its first column and left for the
  next song from there. How far a swipe goes is the reader's. The pager's scroll runs while a song's own columns move, so
  what waits for another song asks `isBetweenSongs`, never `isScrollInProgress`.
- **Input is Foundation's** (the owner's ruling): the songs follow the fingers, and a trackpad's momentum, throughout. No
  gesture is recognized to play an animation in its place, no momentum is filtered, and no wheel event swallowed.
- **A song is turned to with `turnTo`**, never `animateScrollToPage`: that goes by the pixels counted as it sets off, and the
  next song's dock can take a panel's width from the pages meanwhile, leaving the pager between two.
- The buttons take no focus; the screen retakes lost focus while uncovered, or the next arrow is spent on a focus
  search.
- **A held step key is one step until released** (window focus loss counts as a release): key repeats would chain pages.
  A held arrow still scrolls where there are no buttons.

## Keeping the reader in place

- The scroll keeps pixels across a resize, pinch, fold, or transposition, so at rest a `ReadingAnchor` is recorded: the line
  read, which is the stop's first or, inside a tall stop, the one under the fade. **A new layout is placed with the
  reader already there**, snapped (`placeReflowed`), its sections gliding from where they were seen (`SectionGlideCarry`): one move, or the line read or
  played leaves the screen and comes back (tested). Where a followed backing would be off the screen there, the layout
  opens at what plays. On a page read downwards, a layout of another width ends a fling's glide, the reader at the line
  it showed then. Only a pinch, and what that pass cannot do, waits until the layout has held still for 250 ms and
  scrolls, and **nothing scrolls while the bars still move** (`awaitViewportRest`): that layout stands only until their
  rest. Anchors are taken at rest and after each frame a song scrolls by itself, never from its own moves nor while a
  new layout waits to be followed, so a pinch through many layouts returns to the starting row.
- **The reader's place is a line, or the song's start or end** (`ReaderPlace`), one of them at a time. A step into
  another song, or a swipe by column into it, sets the last two, which every layout and every viewport is answered with
  (in one column a taller dock moves the end alone, with the same rows) until the reader moves from there; a swipe that
  turns nothing is no move, and a fold tapped is one, or the section unfolded would push its header away. A song stepped
  back to that has nothing to scroll once it first settles is seen from its start, which it then keeps; one that scrolled
  keeps its end, a layout it fits in on the way included. Nothing is answered while something scrolls the song. A frame a
  song scrolls by itself and a page turned to what a backing plays are such moves; drawing changes nothing about it.
- A height-only change (the dock animating, a window's bottom edge dragged) only changes row trailing padding, so it is
  followed in the same layout pass, before the scroll places the song: the divider never slides into view.
