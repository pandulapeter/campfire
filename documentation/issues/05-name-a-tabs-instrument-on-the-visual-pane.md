<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Name the instrument of a tab written for one on the Visual pane ("Tab · Guitar")

**Challenged:** amended — the run-merging rule is made exact (only a start line's selector splits a run; the lines inside a run join it whatever they read), the `other` instrument is excluded, and the `VisualPartTitle` change is dropped: for an unlabelled tab block `environmentNameOf("tab")` names the head before `onlyContentKindOf` is reached, so the change would touch only odd cases and duplicate the row. A re-locate line for the parallel `editor-grooves` rework is added.

**Kind:** UX  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/SongBlockContent.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSongBlockContents.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockContentsTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/OtherContentNames.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualLyricPart.kt`,
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/tabs/TabPlayers.kt` (visibility of `instrumentOfSelector`),
`presentation/resources/src/commonMain/composeResources/values*/strings.xml` (all 15),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorVisualSectionsTest.kt` (or a new `EditorVisualTabNamesTest.kt` beside it)

## Problem

The editor's Visual pane draws what it does not edit as one quiet row: an icon, a name, and Edit on Text
(`VisualOtherContent`). A tab's row is named by its kind alone (`VisualLyricPart.kt`, `PartContent`):

```kotlin
is SongBlockContent.Other -> VisualOtherContent(
    icon = otherContentIconOf(content.kind),
    name = otherContentNameOf(content.kind),
    line = content.line,
    breadcrumb = content.kind.name.lowercase(),
)
```

`otherContentNameOf(SongBlockContent.Kind.TAB)` is `song_editor_section_tab` ("Tab"). The demo song House of the Rising
Sun (`files/demo/traditional_american-house_of_the_rising_sun.cho`) writes the same picking pattern for five
instruments:

```
{start_of_tab-guitar: Picking pattern}
{start_of_tab-ukulele: Picking pattern}
{start_of_tab-mandolin: Picking pattern}
{start_of_tab-banjo: Picking pattern}
{start_of_tab-bass: Picking pattern}
```

The Visual pane shows five identical parts, each headed "Picking pattern" and each holding a row "Tab · Edit on Text".
The reader only ever sees its own instrument's (`ChordProTabs.select`), but the editor shows all five, and nothing
tells them apart.

The selector is lost before the pane: `SongBlockContent.Other` carries only `kind`, `line`, and `lastLine`.
`ChordProSongBlockContents.kindOf` reads the environment through `ChordProEnvironments.startOfEnvironment`, which
removes the selector (`withoutSelector`). `ChordProEnvironments.selectorOf(name)` already reads it from a start line's
directive name. `addRun` also merges consecutive runs of one kind, so two tabs for different instruments written back
to back inside one section would be one row.

## Fix

1. **`libs/chordpro`.** Add `val selector: String?` to `SongBlockContent.Other` (public, `explicitApi`: KDoc it as "the
   instrument selector of a tab or delegated environment's start line, as written (`guitar`, `piano`, `guitar!`), null
   where it has none"). In `contentsOf`, for a line whose directive starts an environment, take
   `ChordProEnvironments.selectorOf(directive.name)` and pass it to `addRun` with `isStart = true`; every other line
   passes `isStart = false`. The rule in `addRun`: a line that is not a start joins the run before it where that run is
   of its kind, whatever the run's selector (the tab's own lines, its `{end_of_tab}`); a start line joins it only where
   the kind **and** the selector are the same (two `{start_of_tab-guitar}` in a row stay one run, as today), and
   otherwise opens a run of its own carrying its selector. Kinds that never have a selector (`PICTURE`, `OTHER`
   directives) keep merging exactly as today, their selector being null on both sides. Give the new field
   no default value only if every construction site is in this module (it is: `addRun`). Put it after `kind` and update
   the one constructor call.
2. **`presentation/song-view`.** Name a tab with a selector by its instrument:
   - Add `otherContentNameOf(content: SongBlockContent.Other)`, or pass the selector to the existing function.
   - For `Kind.TAB` with a selector naming an instrument (`instrumentOfSelector(selector)`; make it public in
     `presentation/state`'s `ui/tabs/TabPlayers.kt`, or move it beside `instrumentLabel`), the name is a new string
     `visual_content_tab_for` = `"Tab · %1$s"` with `instrumentLabel(instrument)` ("Tab · Guitar", "Tab · Ukulele").
   - A negated selector (`guitar!`), one naming no instrument, one naming `UserPreferences.Instrument.OTHER` (which
     would read "Tab · Other"), and a tab with no selector keep "Tab".
   - Leave `VisualPartTitle` alone. An unlabelled tab block's head comes from `environmentNameOf(block.environment)`
     ("Tab", the environment stripped of its selector) before `onlyContentKindOf` is reached, and a block holding a
     guitar and a ukulele tab still has the one kind `TAB` there, so the head stays "Tab" and the rows under it name the
     instruments.
   - Keep the `breadcrumb` the kind alone (no content in logs).

   Option: put the instrument in the part's head ("Picking pattern · Guitar") instead of the row. The row is where the
   kind is named and where Edit on Text sits, so it is recommended. The head stays the writer's label.
3. **Strings.** Add `visual_content_tab_for` to `values/strings.xml` and to every `values-*` (cs, de, el, es, fr, he, hu,
   it, nl, pl, pt, ro, sk, uk), each in its language's word for a tab as `song_editor_section_tab` already has it
   ("Ταμπλατούρα · %1$s"). Read the `code-style` skill on strings first. The separator " · " keeps the order
   language-neutral and needs no grammar for the instrument's case.
4. Note in `ui/visual/CLAUDE.md` (the quiet rows) that a tab written for one instrument is named by it.

`SongBlockContent.Other` has no other construction site than `addRun` and `ChordProBlockContentsTest` (whose
`Other(Kind.TAB, 3, 7)` calls gain `selector = null`, or the new field goes last with no default and the test is updated);
no presentation code destructures it. Its only presentation readers are `VisualLyricPart.PartContent` and
`VisualPartTitle.onlyContentKindOf` (which reads `kind` only and is unaffected).

Re-locate if the parallel `editor-grooves` branch has landed first: it reworks the Visual pane's groove and tempo head,
which may move `VisualLyricPart.kt`; find `PartContent` by the quoted `is SongBlockContent.Other -> VisualOtherContent(`
call.

## Tests

- `ChordProBlockContentsTest` (`libs/chordpro` `commonTest`):
  - A section holding `{start_of_tab-guitar}`…`{end_of_tab}` then `{start_of_tab-ukulele}`…`{end_of_tab}` has two
    `Other(TAB)` contents with selectors `guitar` and `ukulele`. Today they are merged into one.
  - A plain `{start_of_tab}` has selector null.
  - `{start_of_tab-guitar!}` keeps `guitar!`.
  - A tab's own lines after a `{start_of_tab-guitar}` stay in its run (one `Other` from the start line to `{end_of_tab}`).
- A UI test in `tools/screenshots` (beside `EditorVisualSectionsTest`): open a song written into `libraryFiles` with the
  demo House of the Rising Sun's five `{start_of_tab-…: Picking pattern}` blocks in the editor on Visual. Assert nodes with the texts "Tab · Guitar", "Tab · Ukulele", "Tab · Mandolin", "Tab · Banjo", and
  "Tab · Bass" exist (built from the string resources, not literals), and that a song with a selector-free tab still
  shows "Tab".
