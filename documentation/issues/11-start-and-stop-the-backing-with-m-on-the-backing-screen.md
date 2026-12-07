<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Start and stop the backing with M on the Backing screen, its play button's tooltip naming the key

**Kind:** product  ·  **Severity:** low  ·  **Platforms:** desktop, web (and any keyboard on a tablet)
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/MetronomeController.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingControls.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/KeyShortcut.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/ShortcutScope.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/ShortcutListing.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/ShortcutDescriptions.kt`,
`presentation/design-system/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/ShortcutListingTest.kt`,
`presentation/feature-settings/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/shortcuts/ShortcutFeaturesState.kt`,
`presentation/resources/src/commonMain/composeResources/values*/strings.xml` (`shortcut_backing_play`, new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/CLAUDE.md`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`
**Challenged:** amended — the shortcuts sheet gets the one Backing group plan 22 also needs (`ShortcutScope.BACKING`, M
`alsoIn` it, described per scope by `descriptionIn`) instead of rewording `shortcut_metronome` and listing the Metronome
group for the backing; the `ShortcutFeatures` field is named `areBackingTracksEnabled` for both plans.

**Decided (default taken, not asked):** M plays and stops the backing on the Backing screen.

## Problem

`MetronomeController.toggleMetronomeByKey` accepts only two screens:

```kotlin
val isAccepted = when (val top = backStack.lastOrNull()) {
    CampfireDestination.Metronome -> true
    is CampfireDestination.SongDetails -> top.importPreview == null && …
    else -> false
}
```

On the Backing screen M does nothing, so nothing starts or stops the backing from a keyboard, and the play button's
tooltip (`PlayStopButton` in `BackingControls.kt`, `CampfireTooltip(label = label)`) names no key. Both the desktop
(`appShortcutOf` → `AppShortcut.ToggleMetronome` → `toggleMetronomeByKey`) and the web (`PlainKeyShortcutsEffect`, the
same call) go through this one function, so one change serves both.

## Fix

**Decision** (the owner's): what M does on the Backing screen.

1. **Recommended: play and stop**, as M is the play button's key on the tab and the song. In `toggleMetronomeByKey`,
   `CampfireDestination.Backing -> FeatureSwitches.of(userPreferences.value).areBackingTracksEnabled`, and for it a
   `toggleBacking()` instead of `toggleMetronome()`: `if (backingPlayer.isPlaying.value) backingPlayer.stop() else
   backingDraft.text.value?.let(backingPlayer::start)`, logged "Keyboard: backing". `PlayStopButton` passes
   `shortcut = KeyShortcut.METRONOME` to its `CampfireTooltip`, as `MetronomePanel` does.
2. The click toggle: M sounds or silences the backing's clicks (`toggleMetronome` already does under a backing). It
   would do nothing from silence, so the backing still has no key.

The shortcuts sheet, one design with plan 22 (which only adds Undo and Redo to the group made here):
`ShortcutScope.BACKING`, after `METRONOME`, titled with the existing `backing` string (`ShortcutScope.title`), listed
while `ShortcutFeatures.areBackingTracksEnabled` (a new field, filled in `shortcutFeatures` from
`FeatureSwitches.of(userPreferences).areBackingTracksEnabled`). `KeyShortcut.METRONOME` gets
`alsoIn = setOf(ShortcutScope.BACKING)`, and `descriptionIn` names it there with a new string `shortcut_backing_play`,
"Start or stop the backing", translated into every language (`values-hu`, `-ro`, `-de`, `-es`, `-fr`, `-it`, `-he`,
`-pt`, `-pl`, `-cs`, `-sk`, `-uk`, `-nl`, `-el`) with each language's existing word for the backing (`backing_*`
strings). `shortcut_metronome` and the Metronome group's gate (`isMetronomeEnabled`) stay as they are, so the
Metronome group never promises a backing with the Backing tracks off, nor the Backing group a click. T stays the
Metronome group's alone. Rewording one string or adding one costs the same fifteen translations; this keeps each group
saying what M does there, and the `when (scope)` in `lists` and `title` makes the new scope impossible to leave out.

KDocs to update: `KeyShortcut.METRONOME` ("on a song and on the Metronome tab alike"), `ShortcutScope` (the new
`BACKING`: the Backing screen, while it is on top), `ShortcutFeatures` (what the Backing tracks switch leaves out),
`toggleMetronomeByKey`. `ui/metronome/CLAUDE.md`: "M (tab and song, not an import preview) toggles it" gains "and on
the Backing screen, the backing". `ui/screens/backing/CLAUDE.md`, "Pinned": play and stop answer M.

## Tests

- `BackingFlowTest` (passing `ImpersonatedPlatform.WINDOWS` in `TestWindow.DESKTOP`, as the keyboard tests do): `M plays
  and stops the Backing screen’s draft`: open the Backing screen, `onRoot().performKeyInput { pressKey(Key.M) }`, wait
  until the `SilentMetronome` plays a pattern with an accompaniment, press M again, wait until it is stopped; the play
  button's tooltip names `keys(KeyShortcut.METRONOME)` on hover.
- `ShortcutListingTest`: `the backing group lists M only with the backing tracks on` (and the Metronome group is absent
  with the metronome off and the backing tracks on), and that M's description in the Backing group is
  `shortcut_backing_play`, in the Metronome group `shortcut_metronome`.
