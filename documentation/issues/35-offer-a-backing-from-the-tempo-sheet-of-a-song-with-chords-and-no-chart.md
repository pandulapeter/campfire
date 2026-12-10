<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Offer a backing made from the chords in the Tempo sheet of a song with chords and no chart, opening the editor's Chart from chords

**Kind:** ux (product gap)  ·  **Severity:** high  ·  **Platforms:** all
**Files:**
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/playing/TempoSheet.kt`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/playing/CLAUDE.md`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/CLAUDE.md`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/CLAUDE.md`,
`presentation/feature-song-details/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/playing/BackingOfferTest.kt` (new),
`presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/CampfireDialogs.kt`,
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/navigation/CampfireDestination.kt`,
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/navigation/BrowserRoutes.kt`,
`presentation/state/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/navigation/BrowserRoutesTest.kt`,
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/editor/EditorSession.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/LoadedSongEditor.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/backing/EditorBacking.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/backing/EditorBackingPage.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/CLAUDE.md`,
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongBackingOfferTest.kt` (new)
**Challenged:** amended — the editor's one-shot no longer decides on `sections` while the draft is still loading (null
then, which would have cleared the flag every time), an editor the web's Forward returns to has the flag cleared in
`BrowserRoutes.validate` (`BrowserHistory.goForward` keeps each entry's whole state) so the sheet is not opened again by the browser, and the dead end where the editor
finds nothing to chart logs a breadcrumb.

## Problem

A song with chords and no chord grid (most songs a user imports: every chord sheet, Home on the Range of the demo
library) shows nothing on song details that says it can be played along with a backing. The dock has the tuner card,
the diagrams, and the tempo chip; the app bar has the key chip; the menu holds Preferences, About the song, Edit song
file, Share or export, and Delete song
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/s-light-02-home-on-range.png`,
`/private/tmp/claude-501/s/645932374384/scratchpad/ux/s-light-04-home-actions.png`). The only way is ⋮ → Edit song file
→ Visual (if Text was the last pane) → the "A chart of bars for the backing can be made from this song’s chords." line
(`chart_from_chords_suggestion`) → Chart from chords → Create → Save → Close, then a section's play chip: about nine taps
with nothing on the song's screen pointing there. A guitarist who has never opened the Visual pane never learns that the
Backing tracks feature applies to their songs.

This was not always so: `4baa4093a` opened Edit backing on Chart from chords for such a song, and `98daacd71` (the
owner's, 2026-12-09) removed the song menu's Edit backing so that "the song menu has one Edit song file", the editor
opening on Text or Visual, whichever was last picked. `ui/screens/songDetails/CLAUDE.md` records it: "Edit song file is
the one way into the editor from it … no entry of its own for the backing." A plan must not put that entry back.

**Decision needed:** where should a song with chords and no chart say that a backing can be made from its chords?

## Options

- **A. A line in the Tempo sheet** (the dock's tempo chip opens it; recommended). Under the accents, the editor's own
  `SuggestionRow` (`ui/chart/SuggestionRow.kt`): "Play along with a backing made from this song’s chords." and the
  button "Chart from chords". It opens the editor on Visual with Chart from chords already up; the editor's Save is the
  only write. Cost: one row, one string, one destination flag, one effect in the editor. Touches no menu, so the owner's
  one-Edit-song-file ruling stands. Missing where the dock's click is switched off (the Metronome, or the Dock's
  Metronome, off), which is also where the player said they do not play along with a beat.
- **B. A menu entry "Make a backing…"**, only for a song with chords and no grid, doing the same. Reaches every player
  with the Backing tracks on, but puts back a backing entry in the song menu the owner took out a day earlier.
- **C. Play an automatic backing from the chords, unsaved, from the dock** (a play button for a gridless song that
  charts its chords in memory, `ChordProChartFromChords`, a bar per chord, the automatic groove). The shortest way to
  hear it, but a new playing path in `SongBackingPlayback` for a song without grids (follow, Space, the sections'
  chips, the count-in), a chart nobody saw, and a second definition of "the song's backing" beside the file's: by far
  the most to build and to keep right before the release.

## Fix (option A)

1. **The offer** (`TempoSheet.kt`): after the `OverridesNote`, last in the sheet's scrolling column (a set-once control,
   so it scrolls; the sheet pins nothing new), a `SuggestionRow` shown where `isBackingOfferedFor(song, userPreferences)`
   holds, a pure function beside the sheet (`BackingOffer.kt` in `dialogs/playing`, so it is unit-tested): Backing
   tracks on (`areBackingTracksEnabled`), chords on (`areChordsEnabled`), `song.hasChords`, and the song holding no grid
   (`song.backingChart == null`; check at execution that the scan leaves `Song.backingChart` null exactly where the file
   holds no grid, and use what the scan has for it otherwise). Read only mode needs no check: the tempo chip opens no
   sheet there (`dock/CLAUDE.md`), and an import preview has no tempo chip. Text: the new string
   `song_details_tempo_backing_offer`, "Play along with a backing made from this song’s chords."; button: the existing
   `chart_from_chords` ("Chart from chords"). Added to all 15 `strings.xml` (translated, next to `song_details_dock_tempo`'s
   group).
2. **The press** dismisses the sheet (`dialogHost.dismissSheet(dialog)`) and opens the editor through a new
   `onBackingOffered: (Song) -> Unit` parameter of `TempoSheet`, which `CampfireDialogs.kt` fills with the view model's
   editor session: `EditorSession.openEditor(fileName, opensChartFromChords = true)` (a new defaulted parameter, passed
   into `CampfireDestination.SongEditor`). Breadcrumb at the press: `Tempo sheet: backing offer taken`.
3. **The destination**: `CampfireDestination.SongEditor` gains `val opensChartFromChords: Boolean = false`, documented
   beside `startsOnBacking` and, like it, left out of `contentKey` and out of the address (`BrowserRoutes` writes
   `song/<name>/edit` as now). The web keeps each history entry's whole navigation state (`BrowserHistory.goForward`, a
   reload resolving the address instead), so an editor gone back from and gone forward into again would bring the flag back with a fresh composition (its `rememberSaveable` gone
   with the entry) and open the sheet by itself: `BrowserRoutes.validate`'s `SongEditor` branch returns the entry with
   `opensChartFromChords = false` (`destination.takeIf { … }?.copy(opensChartFromChords = false)`), and its KDoc says
   that an entry returned to never asks for the sheet again. It implies Visual: in `LoadedSongEditor.kt` the
   initial pane is `EditorPanes.VISUAL` where `destination.startsOnBacking || destination.opensChartFromChords || …`,
   still not remembered as the player's pick (as `startsOnBacking` is not).
4. **The editor opens the sheet once**: `EditorBacking` gets a one-shot `shouldOpenChartFromChords` (from the destination,
   held where `panes` is, in a `rememberSaveable`, so a rotation or a process restore never opens it again). In
   `EditorBackingPage.kt`'s `ChartFromChordsOffer`, outside its `AnimatedVisibility`, a `LaunchedEffect(backing)` that,
   while the flag is set, waits for the draft's first text (`snapshotFlow { read }.first { it != null }`: `sections` is
   null while the draft is still loading, which says nothing yet), then clears the flag and, where `sections` of that text
   is non-null, calls `backing.openChartFromChords(sections)`, breadcrumb `Chart from chords opened from song details`
   (the existing "sheet opened" breadcrumb then follows as for the button); where it is null (the file gained a grid
   meanwhile, or the song's chords are none the chart reads, e.g. only in a tab or an `abc` block, which `Song.hasChords`
   may count) nothing opens, the pane showing the song, breadcrumb `Chart from chords not opened from song details:
   nothing to chart`.
   This is the player's own request, so the Visual pane's rule "never a sheet opened by itself" (`songEditor/CLAUDE.md`)
   still holds; say so there.
5. **Writing** is unchanged: Create writes into the field (one undo step), dismissing writes nothing, and only the
   editor's Save writes the file; Close asks as for any unsaved text. With the Backing tracks off, the offer is not shown
   (step 1) and the pane would show no Chart from chords anyway (`isBackingShown`).
6. **Docs**: `dialogs/playing/CLAUDE.md` (the Tempo sheet's contents), `dock/CLAUDE.md`'s Tempo sheet sentence,
   `songDetails/CLAUDE.md`'s "no entry of its own for the backing" sentence (the Tempo sheet's offer is the one way in
   for a song with no chart; the menu still has none), and `songEditor/CLAUDE.md`'s Visual section
   (`SongEditor.opensChartFromChords`).

Checked: 360 × 640 dp, 200 % font, Hebrew: the row is the editor's `SuggestionRow` (a `LabeledControlRow`, text beside
the button where it fits, else above it), inside a scrolling column, so nothing pinned grows. Wide window: the sheet
is the same width-capped sheet. No other plan of this group touches `TempoSheet.kt`; plan 38 rewords
`chart_from_chords_suggestion` beside the new string (both only add or change lines of `strings.xml`).

## Tests

- `BrowserRoutesTest`: `validate` keeps a `SongEditor` whose `opensChartFromChords` is set, with it cleared.
- `BackingOfferTest` (commonTest, feature-song-details): offered for a song with chords and no chart, Backing tracks
  and chords on; not for a song with a chart, a song with no chords, Backing tracks off, or chords off.
- `SongBackingOfferTest` (UI, `TestWindow.PHONE`, Home on the Range): open the tempo chip's sheet, press Chart from
  chords, and see the editor on Visual with the Chart from chords sheet up (its `chart_from_chords_show` switch shown);
  close the sheet without Create and the file is unchanged. A second test: Home on the Range with Backing tracks off
  shows no offer in the Tempo sheet.
