<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Swipes over a song on Windows

For a session on a Windows computer with a touchpad and, if possible, a touchscreen. One swipe is one step: a column, a page,
or a song. The owner approved how it feels on a Mac, and that must not change.

## What was seen, and what was done about it

| Seen on Windows | Taken to be | Done |
| --- | --- | --- |
| After a sideways swipe on the touchpad, more of them the same way did nothing. | The touchpad's momentum runs on without the pause or the sudden drop that told the next swipe apart on a Mac. | A swipe that picks up speed again is another one (`SwipePace`). |
| In a small window, one drag on the touchscreen went over several pages. | Only the fling was held to a step, not the drag. | The drag is too (`SongDragBounds`, `PagerDragBounds`). |

The first cause is a guess, as no Windows touchpad has been recorded. The second was reproduced in a test and is certain.

## What must stay

- `SwipeReaderTest` replays swipes recorded on a Mac (`MacTrackpadSwipes`). It runs on Windows too. Never edit the
  recordings or what is expected of them to make a change pass.
- The code is shared: no `if (isWindows)` in it. A Windows touchpad that needs other rules gets a recording of its own beside
  the Mac's, and one set of rules that satisfies both.
- Read `ui/screens/songDetails/stepping/CLAUDE.md` first.

## Before trying it

1. `gradlew :presentation:feature-song-details:desktopTest --tests "*stepping*"` and
   `gradlew :tools:screenshots:test --tests "*SetlistSwipeTest*"`. Both pass on a Mac: a failure is a finding.
2. `gradlew :app:desktop:run`: the debug app, with a library of its own.
3. Make a setlist of three songs, each several columns long, the middle one ending in a picture or a line of its own that is
   easy to recognize as its end.

The layout is in the song's preferences: *paged by column*, *paged* down, and *continuous*. Swipes are the owner's to make;
the session watches the log and changes the code.

## Touchpad

In each layout, in a window of the default size and in a narrow one:

| Do | Expect |
| --- | --- |
| Five sideways swipes with a second between them | Five steps |
| Five as quickly as possible, the same way | Five steps, none lost, none doubled |
| Two on, two back, quickly | Back where it began |
| One hard swipe, then wait until everything rests | One step, and nothing after it |
| A gentle swipe during the momentum of a hard one | It moves the song; it is not ignored |
| A slow sideways drag with two fingers, paged by column | The song follows and rests on a column |
| Swipes to the end of the middle song | Its last column rests on the screen before the next song comes |
| Swipes down, *paged* down | One page each, never another song |
| Swipes down, *continuous* | Free scrolling, as in any app |
| A swipe down that drifts sideways | Never another song |
| Ctrl and a scroll, and a pinch | The text size changes, no page turns |

## Mouse

| Do | Expect |
| --- | --- |
| One notch down, *paged* down | One page |
| One notch with Shift, or a tilted wheel, paged by column | One column |
| A wheel spun fast | Several steps, at most about six a second |
| One notch down, *continuous* | An ordinary scroll |

## Touchscreen

In a full window, and in one as narrow as it goes:

| Do | Expect |
| --- | --- |
| A flick, sideways and, *paged*, down | One step |
| A drag that goes on far outside a narrow window | One step, however far it goes |
| A short, quick flick at a song's last column | The next song |
| A drag past the middle song's last column in one movement | It stops at that column |
| A second flick before the first has come to rest | Two steps in all |
| A tap at a side of the page | One step, as before |

There is no overshoot at the ends on a desktop: Compose has none there.

Then the web build in Edge or Chrome on the same computer: the first two touchpad rows, the first mouse row, and the first
two touchscreen rows.

## If a touchpad swipe is still lost or doubled

Record before changing anything. In `Modifier.steppedBySwipes` (`SwipeSteps.kt`), print
`uptimeMillis`, `wheelNotches()`, and what `SwipeReader` answered for every scroll event, temporarily. Record five slow swipes,
then ten quick ones, then five back, and count what the reader made of each. Look for:

- the time between steps, and whether it is rounded to about 16 ms;
- the size of the steps: 1 notch is taken for 100 dp, and `FLICK_SPEED`, `NOTCH_DISTANCE`, and `PICKED_UP_DISTANCE` count in dp;
- the first step of a swipe: one of 40 dp or more is taken for a mouse's notch;
- how the momentum ends, and what the first steps of the next swipe look like over it.

Put the recording beside `MacTrackpadSwipes` with a test of its count, see it fail, and only then change the rules until every
recording passes. Remove the print.

## Done when

The tables hold. Then remove this plan and its roadmap entry in the same commit.
