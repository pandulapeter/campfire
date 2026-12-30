<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/screens/songDetails/dock

What song details shows of a song's playing (its chords and scales, the instrument and tuner, the click), the song
itself starting at its first line. The first section's key and capo are the app bar's key chip (`../CLAUDE.md`).

## Where it is

- **Under the pages, outside the pager**, so the pages are shorter rather than covered: no line is ever under it and a
  rested page's last line is unfaded. One `surfaceContainer` surface rounded at its top, never collapsed, no divider or
  shadow.
- **Its height is the song's, never a screen's of it**: stepping through a song never changes it, and a setlist's next
  song may. A new height animates, the grid waiting for it, so the pages never jump; a change while neither the song nor
  the switches changed is data arriving and snaps. What a song has is kept by file name, so a song opened again has its
  dock on its first frame.
- **A side panel** at the song's end, **only with the diagrams**, which fill it: without them it would hold only the
  tempo chip, and with the metronome alone lose the metronome panel's stepper and accents. **In pages**, only from
  `WindowSize.EXPANDED`: beside a panel a phone on its side wraps a long-lined song's lines (`PageCountTest`). **In one
  column scrolling by itself**, any window holding the narrowest column beside the panel: that song is never wider than
  a column, so the rows would cost every screen lines for nothing. Its width is bounded (`dockPanelWidthOf`, whose KDoc
  says why no wider). The switch travels, and the song's start never moves.
- **A change of its rows is staged**, as a change of the song's look is, since it happens in view behind the
  Preferences sheet: what leaves fades out with the old layout held, then the height and places glide on one spring,
  then what arrives fades in. The rows stand on the dock's bottom. A change of the layout alone glides at once, and data
  arriving snaps.
- **An import preview's card floats over the dock**, always under the song: beside a side panel too, never at the
  panel's head, which keeps its column whole.
- Read by screen readers after the app bar and before the song.

## Its rows

- **Decided by the switches, then by the song**: a song with no diagram to draw or no scale to suggest lays the dock out
  as that switch off would, never a row saying it has none. No row, no dock. Never a tempo chip in an import preview.
- **An instrument without shapes** (Other, the violin) has no diagrams but keeps the instrument card, the way back to an
  instrument with them, never a side panel. **The diagrams switched off** keep the card while it holds the tuner: the
  switch takes the diagrams, not the tuner and its instrument. **A song with no diagram to draw** keeps the card too: the
  instrument, its tuning, and the tuner are the player's, not the song's.
- **Its tier is the window's**: a short window narrower than the panel's gets one row with a chip per chord; any other
  gets two, diagrams at a `{chord}`'s size where they fit the share of the window that costs no page turn, else smaller.
  **The owner chose diagrams on an upright phone at the cost of up to two pages on a long song**, and its 8 dp padding
  at one more in some cases, which `PageCountTest` holds.
- **Where the controls stand**: without diagrams the instrument card and the tempo chip end the one row, unless the
  room between them has no space for a few scale chips (`FEW_SCALES_ROOM`; the controls' widths measured as text
  before layout); then they take a row of their own (never in a short window). A window with the room never spends
  a row on the controls alone, though some chips then wait for a scroll (the owner's). They take it in place of the metronome panel too where the panel's
  least width does not fit beside the card.
- **Over a setlist's pager bar**, controls with nothing between them move onto it: the card alone always, the card and
  the tempo chip where all fit; never the tempo chip alone, which would leave the bar lopsided.
- **The tempo chip always stands in the dock's bottom end corner**, and the instrument pill starts the chords' row. In
  one row, what scrolls keeps at least `DOCK_MIN_SCROLLING_ROOM`, so a card of long names is cut short rather than taking
  the row. The pill and the tempo chip stand still and what scrolls fades only where it meets them; at the screen's edge
  a row runs to it, padded instead. Over a bottom inset the vertical padding is halved, the inset parting them from the
  edge.
- **In the side panel** the pill and the tempo chip are as wide as the panel's content (never widening it) and stand
  still, the diagrams scrolling between them; an odd last diagram no wider than the one above stays in that column. A
  key's label heads its chords on a line of its own, as wide as that content, never a cell among the diagrams.
- **Beside the panel the scale suggestions are one row under the song**, never in the panel, where wrapped they break
  into ragged stacks, a chip a line pushes the diagrams down, and a row scrolling sideways shows too little.

## Its contents

- The dock shows the page the pager is on or heading for, crossfading as it turns.
- **The tempo chip and the instrument pill are outlined tonal pills**, set apart from the chord and scale chips (the
  song's) by their outline rather than by a chevron (the app bar's key chip is outlined only). Their fill is the dock's
  own `surfaceContainer`: they are part of the surface, and any other fill stood them out of it; never the highest
  container, as light as `secondaryContainer` in every light scheme. A screen reader reads the tempo chip as one
  description.
- **The instrument card is the app's `InstrumentPill`**, never a pill of the dock's own, opening the instrument's and
  the tuning's sheets, read only mode included (the instrument is the device's). It is **where a song's
  instrument is changed**: the Playing sheet has no pill, and the tuner sheet and the dock's scale
  sheets only where the dock has no card (`isDockInstrumentCardShown`), so neither is about an instrument with no way to
  change it. Its names shrink to 11 sp before they are cut
  short, the card's size unchanged.
- **It holds the tuner**, built as the tempo chip is, so the row reads tune, the diagrams, play, mirrored at the row's
  two edges. Only with the Dock's Tuner switch on, never in an import preview; the song's menu holds the tuner wherever
  the card does not.
- **On a narrow window** (under 600 dp) the tall card and tempo chip are smaller, eased across the width rather than
  snapped, so a long tuning shrinks and is cut short rather than taking the diagrams' room. The side panel keeps the
  full size.
- **The tempo chip**: the tempo of the page's stretch, as wide as the widest tempo so play / stop never moves. The click
  is the screen's, not a page's. Its sheet holds no time signature, which is the file's (Song defaults). Read only
  mode's opens nothing; the click still plays.
- **Play / stop is the metronome mark**, never a play mark, which a section's backing and auto scroll already draw on
  the screen (the owner's): it swings only while the click itself ticks (not under a backing whose clicks are silenced),
  and says it sounds without the visual beat too. The mark is drawn only there, never again before the number.
- **The click and the backing never share a button** (the owner's): the tempo chip's play / stop is the click's alone,
  under a backing sounding or silencing its clicks. The backing's play and stop is never the dock's, whatever its
  switches (`../CLAUDE.md`).
- **The scale chips**: a group none of whose sections has a line on the screen is faded back as the diagrams are, still
  opening their sheets. The home group is one like the others. Nothing fades while no range is known, nor on a screen no
  group holds a section of.
- **The diagrams**: the chords played on the screen are drawn as they are and the rest faded back to 60 %, never the
  disabled 38 %, so no colour is spent on the mark and nothing looks unplayable; nothing fades before the song is laid
  out, nor in a song the screen holds whole. **What is on the screen is its lines, never whole sections**, so a section
  taller than the screen marks on each page only its chords there. The screen is the one a step or a fling comes to rest
  on, else the one shown now; only new lines recompose. A chord opens the chord sheet, not in performance mode (it
  writes the player's pick), yes in an import preview; a scale chip its sheet, read only mode included.
- **What is on the screen comes first** (`DockOrder.kt`, tested): a stable partition, on-screen first and faded after,
  each in the song's order; a song in several keys keeps each key's chords under its label. **The home scale group
  always stays first**, as nothing but its place names it. Items glide, then the row scrolls back to the first item on
  the screen, so the chords a page needs are in sight without a reach.
- **It moves only when the reader is not**: the order follows what is on the screen once it has held for 400 ms (never
  every range a drag passes), at most every 1.5 s (a self-scrolling column passes sections steadily, and the dock would
  never stand still), never while a finger, a button, or a mouse is on the dock or one of its rows is scrolling. A song
  opens in its order, the first one known taken at once, so nothing moves after the screen has come in. **Leaving the
  fullscreen mode, the scale chips fade in last**, once the song is laid out beside the dock: any sooner, they are in the
  fullscreen page's order and seen gliding out of it.
- A chord or scale sheet opened from the dock pauses a self-scrolling column and resumes it on closing.
- Breadcrumbs name kinds only.
