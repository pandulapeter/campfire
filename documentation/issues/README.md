<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 73rd review: what is left

The 73rd review (the backing tracks since the 72nd sweep, reviewed at `cfc99bd0f` on 2026-12-08) left twenty-one plans;
twenty are done, each a commit of its own on `main` naming what it fixed. One is left, with the measurements the
review took.

## Left: plan 23, awaiting a look on a device

`23-keep-each-chart-sections-state-with-the-section-so-its-bars-do-not-slide-after-a-move.md`: after a chart section is
dropped in a new place, each slot of the reorderable column is drawn with another section's data, and each section's
Add bar button carries `animatePlacement`, so between sections of unequal bar counts the button may be seen travelling
to its new place (an incidental animation). The code says so, but the offscreen UI harness could not show it: with the
fix switched off the bars and the button jumped straight to their places, so no test could be seen failing and the fix
(one pure function, `slotGenerationsOf`, used as `key(generations[index])`) was not landed. Move a short section past a
long one on a phone or the desktop build: where the Add bar button slides, carry out the plan with its unit test alone;
where it does not, delete the plan and this folder.

## Measured

Plan 04 (lightening what each draft edit arranges) dropped itself on its own rule after plans 01 and 02 landed: a
120-bar chart of 15 sections under a copy of the rock style arranges in 1.6 ms median on the desktop (2.98 ms at most)
and 3.4 ms in headless Chrome (14.4 ms at most); its parse and grids take 0.4 ms and 0.6 ms, its voicings 0.1 ms.
`AccompanimentRenderer.loopOf` was not timed (`:presentation:music` cannot see it), and nothing was measured on a phone.

## Decisions

Taken by the owner on 2026-12-08 and built: a pattern restarts at each section's start and runs on through its repeat
passes, the loop always the chart's own length; a section with no chord plays its bars once any chord sounds in the
chart; the sync deletion guard also asks when a run would delete more than half of one collection and at least five of
its files; step 10 builds tempo and meter per section before the release too; leaving the Backing screen with a groove
unsaved asks nothing, only Edit backing on a song does.
