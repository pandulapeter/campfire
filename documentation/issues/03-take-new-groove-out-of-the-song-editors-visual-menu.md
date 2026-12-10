<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Take New groove out of the song editor's Visual menu, which removes the song's groove

**Kind:** bug (product rule broken) · **Severity:** high · **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingMenu.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/backing/EditorBackingPage.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/CLAUDE.md`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSession.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorBackingSavingTest.kt`

## Problem

The root `CLAUDE.md` rule: "A song keeps every groove it holds (only the groove sheet's Remove takes one out)". The song
editor's Visual pane breaks it from its menu. `EditorBackingPage.kt` hands the shared menu the Backing screen's New groove:

```kotlin
menu = {
    BackingMenu(
        onSave = null,
        …
        onNewGroove = rememberNewGroove(session),
        onStartOver = null,
        …
```

`rememberNewGroove` → `BackingSession.newGroove(name)` → `BackingDraftText.withNewGroove(text, name, replaced)` →
`withGrooveReplaced` → `ChordProBacking.withStyleReplaced(text, name, style)`, which takes the old block out and renames
every groove line naming it, whatever the session's `keepsGrooves` (the editor's session is built with
`BackingSession(draft = draft, player = controller.backingPlayer, keepsGrooves = true)` in `EditorBacking.kt`). Probe
(deleted): `BackingDraftText.withNewGroove` on a song whose `{x_campfire_groove: Kick}` names a `Kick` block returns the
song naming `New groove`, with no `Kick` block left. A player who built a groove in the song and taps New groove in the
pane's menu loses it on Save (Revert or Undo still bring it back before Save).

The style row of the same pane already does not offer New groove for a song: `BackingStyleControls` passes
`onNewGroove = newGroove.takeUnless { isSongs }` and offers From scratch instead, which pours a blank groove into the
edited one keeping its name (`BackingSession.pour`), and each section's groove picker adds a picked groove beside the
others (`withSectionGroove(…, keepsGroove = true)`). The menu entry is the one path left that removes.

"New groove" also means four things across the app (the reviewers' unification question): on the Backing screen (menu,
picker header) a blank groove replacing the draft's; on song details a chip opening the Starting point picker, then a copy
named after the section, then a name sheet; in the editor's Text Shortcuts → Backing a silent copy of the meter's first
built-in under a free name ("Folk 2", `EditorBackingWrites.kt` `newGrooveWritten`); and this destructive menu entry.

**Decision needed:** should the editor's Visual menu simply drop New groove (a), or should every New groove in the app be
reworked into one flow through the Starting point picker (b)?

## Fix

Options:

- **(a) Drop the entry from the song editor's menu (recommended).** The pane's style row (Starting point picker, From
  scratch) and the sections' pickers already make grooves there without removing any, so the entry adds nothing but the
  removal. Smallest change, no string, no flow changed elsewhere. The Backing screen keeps its New groove (its draft is
  one groove being edited, where replacing is the point).
- **(b) One New groove everywhere** (the reviewers' proposal): every entry opens the Starting point picker (From scratch
  for blank); in a song's session the pick is a new block beside the others under a free name (`numberedGrooveName`),
  never removing one; the name sheet skipped for a pick left unedited (the UX reviewer: hearing a built-in for a section
  on song details takes New groove → pick → name sheet → Done → step grid → close). Touches `NewGroove.kt`,
  `BackingSession.newGroove`, `SongGrooveEditing.create`, `SongGrooveSheet`, `EditorBackingWrites.kt`, the Backing
  screen's menu and picker, their UI tests, and three `CLAUDE.md` files: a redesign of settled flows before the first
  release, so not recommended now; it can follow as a plan of its own after release.
- **(c) The editor's entry adds a blank groove beside the others** (honouring `keepsGrooves` in `newGroove`). Not
  recommended: in a song no section plays a groove nobody named, so the pane's Play never hears what the step grid then
  edits until a section's picker names it.

Option (a), to be carried out as is:

1. `BackingMenu.kt`: `onNewGroove: () -> Unit` → `onNewGroove: (() -> Unit)?`; the New groove `ActionsMenuItem` moves
   into the `listOfNotNull` as `onNewGroove?.let { ActionsMenuItem(…, onClick = it) }`, like Save and Start over. Its
   KDoc: "The editor's Visual pane has no Save, Save as song…, or Start over (each left null)" → add New groove, "its
   style row's Starting point picker and From scratch making grooves there, never in place of one the song holds".
2. `EditorBackingPage.kt`: `onNewGroove = null`, and drop the `rememberNewGroove` import. `BackingScreen.kt` passes
   `rememberNewGroove(session)` as before (a non-null lambda fits the nullable parameter: no change there).
3. `BackingSession.kt`, KDoc of `newGroove`: say that it replaces the groove edited, so a song's session
   (`keepsGrooves`) calls it only where the song has no groove of its own (`SongGrooveEditing.create`'s `isSongs`, which
   requires `reading.style == null`).
4. `ui/screens/songEditor/CLAUDE.md`: "Its menu: Save as new… (…), New groove, and Preferences" → "Its menu: Save as new…
   (…) and Preferences (no New groove: it would replace the song's groove, which only the groove sheet's Remove takes
   out)".

## Tests

`EditorBackingSavingTest` (A8's gap), beside `Save as new keeps the style a song names as a groove…`: `the Visual menu
offers no New groove on a song`: `openEditBacking()` on `WITH_GRID`, open `backing_actions`, wait for the popup's
`backing_save_as_new` entry, then assert no node `hasText(string(Res.string.backing_new_groove)) and hasAnyAncestor(isPopup())`.
`BackingGroovesTest`'s use of the Backing screen's New groove stays as it is and must still pass.

Run `./gradlew :tools:screenshots:test --tests '*EditorBackingSavingTest*' --tests '*BackingGroovesTest*'`; compile
`:app:desktop:compileKotlin`.
