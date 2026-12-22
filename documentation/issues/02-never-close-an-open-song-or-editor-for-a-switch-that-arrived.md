<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Never close an open song or editor for a feature switch that arrived through sync

**Kind:** bug  ·  **Severity:** high (unsaved text lost)  ·  **Platforms:** all
**Files:** `presentation/state/.../ui/navigation/Navigator.kt`, `NavigationState.kt`, `FeatureDestinationsTest.kt`, `presentation/music/src/commonTest/.../NavigatorTest.kt`, `ui/navigation/CLAUDE.md`

**Challenged:** amended — the example's home screen corrected, import previews and dropped tools spelled out, the web question answered.

## Problem

```kotlin
// Navigator.kt:340
fun followFeatureSwitches(features: FeatureSwitches) {
    val rooted = backStack.rootedAt(features)
    if (rooted != backStack.toList()) updateBackStack { clear(); addAll(rooted) }
}
```

`rootedAt` cuts the stack at the first screen of a feature switched off. The KDoc says the switches are flipped in
Settings and the onboarding, "neither of which is cut". With preferences sync the Songs or Setlists switch can arrive
from another device: the editor is taken off the stack without the `UnsavedChanges` question, `onEditorClosed` drops the
draft, and the text typed is gone. Without an editor, a song being played on stage closes mid-song. Both
`selectTopLevelDestination` and `navigateBack` refuse exactly this.

## Fix

A second pure function beside `rootedAt`, used by `followFeatureSwitches` alone:

- the root becomes the home screen the switches leave, as now;
- a top level screen above it whose feature is off is dropped alone, rather than cutting the stack there;
- everything else stays, in its order: **`SongDetails` and `SongEditor` whatever the switches say**, an import's preview
  (a `SongDetails` too, whose closing drops the import) and the screens over them included.

Only what is kept above the root differs from `rootedAt`, so the two share the rest of its body. So
`[Songs, SongDetails, SongEditor]` with the songs off becomes `[Backing, SongDetails, SongEditor]` (the first main
screen left), and Back leads from the song there. `rootedAt` itself, which also reads a typed or bookmarked address,
stays as it is. `Navigator.kt` is at its limit of 500 lines: the function goes into `NavigationState.kt`, and the KDoc
there may not grow the file.

Checked: song details and the editor read the library, the setlists, and the override maps, none of which a switch
empties; the Preferences sheet falls back to its first page where the Song page is off; a draft reopened on launch with
the songs off is no longer cut either. Switched back on, the songs become home with the Backing screen between them and
the song, one more Back, which is accepted.

On the web the address of a kept song is only written, never read back, while the page stays: a changed depth is
followed by a traversal of the app's own. Two ways do cut it, both accepted since neither loses text
(`restoreNavigationState` refuses over unsaved text): a reload opens the home screen, and the browser's Forward to an
entry above the song goes to the home screen. No change in `BrowserRoutes.kt`.

## Tests

`FeatureDestinationsTest`: the cases above, with a setlist's song, with Setlists alone off (`[Songs, SongDetails]`),
with a tool switched off between, and an import's preview kept. `NavigatorTest`: `followFeatureSwitches` with unsaved
text keeps the editor, and Back from the song then lands on the new home screen. Correct the KDoc's claim about where
switches change, and name the exception beside `rootedAt` in `ui/navigation/CLAUDE.md`.
