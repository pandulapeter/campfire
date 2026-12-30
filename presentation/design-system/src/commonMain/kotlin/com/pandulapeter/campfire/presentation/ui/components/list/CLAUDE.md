<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/components/list

### The fast scroller (`FastScroller.kt`)

- The only scrollbar, on both lists; the letter bubble only on songs. Its column overlays the grid's end padding, so
  cards end before it while sticky headers run under it; the column count always leaves room for it.
- The column is there only while the list scrolls. It animates when the user's doing changes that, and is taken as is
  on first measure and while the library arrives. Decided as the grid is measured, with the flag of the composition
  that gave it its items (a coroutine would hear of the last batch after the screen recomposed as loaded); "loaded" is
  the list's own `isLibraryRead`, since songs are indexed off the main thread and land after `isLoading` turns off.
- **The column's width is read only while laying out** (`FastScrollerColumn.width` is a reader, as are the Done
  buttons' bottom rooms), so the spring re-lays out the cards and composes nothing. Readers are remembered and compared
  by identity, so the grid keeps its measure policy.
- **Nothing in the list is lower beside the column than without it**, or the list would fit, lose the column, scroll, and
  never rest: cards are held by `SongCardHeightTest`, items across the list by `WideItemHeightTest`. Words can be lower in a
  narrower room at any width (one fewer line, or a long word made smaller), so an item across the list that the test finds
  lower lays its words out as they are beside the column at all times (`asWideAsBesideFastScroller`,
  `FastScrollerColumn.spareRoom`), while the edges it draws still reach the list's end.
- A press centers the thumb: at once for a mouse, but **for touch only after a long press or a mostly vertical move past
  slop**, because the column is on Android's back-gesture edge. A tap jumps only on lift; a lift the system consumed for
  back is ignored.
- Thumb and track fade by draw alpha, not a `graphicsLayer`: a layer would clip the bubble, and the web build doesn't
  redraw a layer whose alpha alone changed.
- The bubble is as tall as the app bar's pill (48dp), the letter at its far end under the pill's last button (assuming
  New is detached), so the finger on the thumb doesn't cover it.
- Position is estimated from average item size, excluding the pinned header, as the distance scrolled over that plus
  the distance left (`ScrollMetrics.kt`): each is exact once its end is on screen, so thumb and list reach an end
  together. The estimate shifts as rows of other heights scroll in, so a drag scrolls by the thumb's step plus a
  bounded share of the error, never against the thumb; only a jump over a screen and the two ends are placed absolutely.
  The bottom end is the list's own end even where its last item is taller than the screen (the hint on importing).
- **A held thumb keeps the height it was taken at** (`DraggedThumb`): its height follows that estimate, and on a short
  list of uneven rows a height changing with the scroll changes the fraction asked for, flipping the list between two
  places on every move.
- Haptics (touch only): a tick per row, a notch per section letter and at the ends, the end decided by where the finger
  asked the thumb to be. Pointer events go through a conflated channel read once per frame, so they can't cancel the
  frame wait or a scroll.

### Sticky section headers

- No background or divider; a clickable header takes touches across its row up to the cards' edge (never under the
  fast scroller), its press a rounded row ripple in the second accent (the owner's: never the app bar pill's tone; none on
  the Songs screen's, which lit up under the pointer of a laptop scrolling the list), as far
  from the cards around it as they are from each other, the name centered in it (`SectionHeaderPress.kt`), and **neither the header nor its menu
  button is focusable**: a lazy grid keeps a focused item placed after scrolling away, which stops it drawing later
  pinned headers.
- A row that goes on in the item under its header (a setlist's summary) has one ripple, the header's, drawn over both
  (`SectionHeaderState.continuedPx`): never a ripple in the item itself, which scrolls up under a pinned header and is
  cut there by the fade. A scroll to a header is `animateScrollToHeader`: `animateScrollToItem` snaps to one that is
  pinned.
- The pushed-away pinned header is a visual copy outside the grid, so the grid's clip can't cut it; it moves with its
  row up under the status bar, fading out by the window's top (`leavingSectionHeaderOpacity`). The row extends
  behind the fast scroller so pill and app bar reach measure from one edge.
- Clicking a header scrolls to its section start, keeping `SECTION_START_ROOM` above it, where nothing of the section
  before shows: the pushed header's fraction is measured to the content's start, and `ListTopFade` thins its fade near
  a section start only for that section's cards.
- A grid with sticky headers goes to its top with `animateScrollToTop`, never `animateScrollToItem(0)`, whose guessed
  distance is corrected at every header, so the scroll stalls and restarts.
- `ListTopFade` paints the screen's background over each card under it (a cached gradient, never a shader per card, no
  layer), clipped to the card's own shape inside its cell, since cells overlap while cards travel; its strength is
  worked out once per frame for the list (`derivedStateOf`).
- **Cards measure their places net of the pull** (`ListTopFade.topOf`), never in the window: a card placed again
  mid-pull would count the pull the fade already moves down by, and vanish at once. Their exact places are kept beside
  the clamped ones, since a pull can carry any card under the fade. A pull counts as distance from a section start.
- **The pinned header stays put while iOS's bounce carries the list up** (`heldAtTopWhilePulled`, reading
  `LocalListTopFade`), so the cards fade under a header that is there. Which one is judged by place too, not only by
  the grid's pick: at a list's end a card's last pixels in the top padding make the grid pin the header before the one
  resting in the row. A header below the row travels with its section and fades
  out as it nears the pinned row (`pulledHeaderOpacity`), since a pull pushes no header away. Android's stretch, which
  distorts rather than moves, holds nothing, and the cards' fade never follows it: the header moves with its cards, by
  far less than the finger.
- **Every sticky item is `pinnedOverList()`** (z 0.5): Foundation gives a pinned item no drawing order, and its grids
  place it before rows that then draw over it, its background, and its fade below. Below a dragged setlist row (z 1).
- **Every sticky item animates with `stickyItemAnimation`**: fades only, but while a removal or a fold is staged, since
  Foundation applies a placement animation to a pinned header as if it were at its slot, so a filter or sort moving the
  slot can leave it stuck elsewhere.
- **What is taken out of a list leaves in stages** (`StagedRemoval`): it fades where it stands, then all under it glides
  up as one, headers too. Never `animateItem` alone for cards or chips that can be deleted: it slides them over the one
  still fading. Its fade is a layer every item always has: one added as the fade starts makes the layer of the leaving
  item draw itself, which overflows the native stack.
- **A layer fed by a derived state is a `placedLayer`**, never a `graphicsLayer` block reading it (the header's
  opacity and settling, the pushed copy's fade): a derived state calculated inside a block lets other layers' blocks
  run on Compose's one shared layer scope, and the header keeps a sliding card's translation, drawn in another
  section's place for good.
