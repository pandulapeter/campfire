<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Run the keyboard flow in Hebrew and at the largest text size, and mark steps 1 and 2 of the flow tests done

**Challenged:** amended — the Hebrew songs' titles are Latin transliterations and the search reads only titles,
artists, and tags, so the Hebrew typed is the editor's line, not the search query; the word count is the hook's
(`check_sizes.py`'s `words()`, without the license header), not `wc -w`.

**Kind:** tests  ·  **Severity:** medium  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/sheet/KeyboardUpFlowTest.kt`,
`documentation/plans/flow-tests.md`, `tools/screenshots/CLAUDE.md`, `documentation/ROADMAP.md` (only if its line on the
plan says something now untrue), and the app code a flow proves wrong (see the Tests section)

Flows 9 and 10 of step 2 of `documentation/plans/flow-tests.md`, "the same in Hebrew and at the largest text size":
plan 05's keyboard flow run again. If plan 05 did not land, write `KeyboardUpFlowTest.kt` as plan 05's flow 8 section
says first (its file is still in this folder) and land both in this plan's commit; if 05 was skipped for a defect,
skip this plan's flows too and do only the documentation step, with step 2 marked as partly done.

## Goal

The same user session in a right-to-left language and at the biggest system text size, where most of the review's
layout bugs were: fields under the keyboard, cut off buttons, and text typed from the wrong side.

## Fix

1. In `KeyboardUpFlowTest.kt`, add two `@Test`s calling plan 05's `keyboardFlow(appearance)`:
   - `TestAppearance(language = AppLanguage.HEBREW)` (`"he"`, right to left; `string(…)` returns the Hebrew texts).
     Pass the Hebrew songs as `songs` (`campfire_tests-shir_aroch.cho`, `campfire_tests-shir_laderech.cho`, under
     `tools/screenshots/src/test/resources/songs`). Their titles are Latin transliterations ("Shir Aroch"), only
     their lyrics Hebrew, and the songs search matches titles, artists, and tags only (`SearchIndex.kt`): search
     for a title as written in the file, and make the line typed into the editor Hebrew, which is where text typed
     from the wrong side would show. Close tests
     to crib: `chrome/LayoutDirectionTest.kt` and `screens/songEditor/EditorDirectionTest.kt` (Hebrew lines set from
     the right).
   - `TestAppearance(textScale = 2f)`: the largest system text size the tests use (Android's 200%; no shared constant
     exists, `SheetKeyboardBudgetTest.kt` and `ScaleSheetTitleTest.kt` pass `2f`). At 2f, a control in a row that
     scrolls may need `tapScrolledTo` (`AppTestNavigation.kt`). Add a check that the buttons the flow taps are whole
     with `TextFit.kt`'s `textLayout(matcher)` and `isWhole` (it explains why `didOverflowWidth` is not used).
   Each extra assertion the language or the size needs goes into `keyboardFlow` behind the appearance, kept small.
2. `documentation/plans/flow-tests.md`: the Status line says which steps are done. Replace
   `**Status:** not started.` with a line saying steps 1 and 2 are done (the restart in `runAppTest` and the ten flows,
   naming the test classes' packages or the `*FlowTest` naming so they can be found) and steps 3 and 4 are still to
   do, keeping the sentence on the goal. Leave Why, Steps 3 and 4, and Rules as they are; in step 2's text, say where
   the flows live if it reads better. Name only the flows that landed (check `git log` for plans 02 to 05; a plan
   still in `documentation/issues/` did not land, and its flows are listed as still to do).
3. `tools/screenshots/CLAUDE.md`, "UI tests": add one line naming the flows (`*FlowTest`, one per screen's package,
   each restarting in the middle with `restart()`, sharing about five minutes of CI) and fix any line the flows made
   untrue. The file is past its 1,500-word module budget (`MODULE_WORDS`; 1,871 words at commit `14c950ac4` as
   `.github/scripts/check_sizes.py`'s `words()` counts them, without the license header): make room by tightening
   other lines of the same section so that count does not grow.
4. `documentation/ROADMAP.md`: its entry "**Automated tests of whole flows**" links the plan and stays (steps 3 and 4
   remain); change it only if a word of it is now untrue.

## Tests

Run while iterating:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.dialogs.sheet.KeyboardUpFlowTest'
```

and the whole `./gradlew :tools:screenshots:test` before the commit, then `./gradlew desktopTest :tools:screenshots:test`
as the run's last check. Budget: **about 50 seconds** for the two new `@Test`s together (the `time` attribute of
`tools/screenshots/build/test-results/test/TEST-com.pandulapeter.campfire.presentation.ui.dialogs.sheet.KeyboardUpFlowTest.xml`,
minus the first `@Test`'s share). Then add up the `time` of every `*FlowTest` class and `FirstRunTest`, and write the
total in the report: the ten flows' budget is about five minutes on this runner. No fixed waits.

Run `python3 .github/scripts/check_doc_names.py tools/screenshots/CLAUDE.md` after the edit: it lists names in
backticks the repository does not have.

**A flow that fails on a real defect** (a field under the keyboard, a button cut off, Hebrew typed or shown from the
wrong side) gets the defect fixed in the app first, in its own commit with a test, then this plan's commit; read the
owning package's `CLAUDE.md` and `presentation/CLAUDE.md` first. A defect whose fix is not small stops the flow: revert
its code, land the rest and the documentation (naming it as still to do), and say why in the report. Never `@Ignore`.
