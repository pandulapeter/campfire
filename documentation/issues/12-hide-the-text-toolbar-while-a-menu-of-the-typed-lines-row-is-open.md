<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hide the text toolbar while a menu of the typed line's row is open on the Visual pane, and bring it back as it closes

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** Android, iOS (the platforms' floating text toolbar)
**Files:** new `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CoveredTextToolbar.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualLyricLine.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/RememberLyricLineField.kt`
(the field's modifier, Android's half), new
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CoveredTextToolbarTest.kt`.
Lane V, after lane P; after plan 09 in the lane (both touch `VisualLyricLine.kt` and `RememberLyricLineField.kt`).
**Challenged:** amended — on Android the field never reads `LocalTextToolbar`: Compose foundation 1.13 turns
`ComposeFoundationFlags.isNewContextMenuEnabled` on there (`ComposeFoundationFlags.android.kt`), and
`TextFieldSelectionState.showTextToolbar` then goes through `LocalTextContextMenuToolbarProvider`
(`TextContextMenuToolbarHandlerNode.show`), so the planned wrapper would change nothing on the platform the bug was
seen on. It is kept for iOS (skiko leaves the flag off), and Android gets a filter of the new menu's items.

## Problem

With words of a line selected by a long press on Android, the floating Cut / Copy / Select all toolbar stays over the
line's Add and More menus once one opens, hiding their entries (Picture, Tab, Italic, Underline). Bold, Italic,
Underline, and the colours act on the selection (`TypedLineActionsAtCaret`'s `onFormatted(format, selection())`), so on
a phone the toolbar covers the very entries a selection is made for. The toolbar is the platform's window, drawn over
every popup of the app; nothing the menus do can stack above it.

Not planned here: the selection handles covering the row's More button. They are Compose's own popups under the
selection's ends, with no API to move or shrink them; a selection ending elsewhere, or a handle dragged, uncovers it.

## Fix

Two paths, since Compose shows the toolbar two ways. `OverlayState.isAnyMenuOpen` (`LocalOverlayState`) already counts
every `OverflowMenu`, which Add, More, the picture menu, and the bars and colour menus all are, and the row's menus
take no focus (`ui/visual/CLAUDE.md`), so the field keeps its selection while one is open.

1. **Android** (the new text context menu, on by default there): give the line field
   `Modifier.filterTextContextMenuComponents { !isCovered() }` (public, `androidx.compose.foundation.text.contextmenu
   .modifier`), `isCovered` reading `overlayState.isAnyMenuOpen` through `rememberUpdatedState`, added to the field's
   modifier in `rememberLyricLineField` (`LyricLineField.modifier`). The toolbar's data is read as snapshot state
   (`AndroidTextContextMenuToolbarProvider` invalidates its `ActionMode` on a data change), so the items leave as a menu
   opens and come back as it closes, with the toolbar's own position. **Verify on the emulator first**
   (`platform-verification`): select words, open More; if an `ActionMode` with no items still draws an empty bubble,
   stop and report rather than reimplement the toolbar: a `LocalTextContextMenuToolbarProvider` of the app's own could
   not wrap the platform's (`platformTextContextMenuToolbarProvider` is internal), and one drawn over `TextToolbar`
   would drop the system's own items (Translate, Assist, Autofill).
2. **iOS** (the old path, `LocalTextToolbar`): `CoveredTextToolbar(toolbar: TextToolbar, isCovered: () -> Boolean) :
   TextToolbar`: `showMenu(…)` stores the request (rect and callbacks) and passes it on only while `!isCovered()`;
   `hide()` clears it and hides; `status` reports `Shown` while a request is stored (as `SteadyTextToolbar` does, so the
   field does not ask again every frame, and iOS closing its menu by itself does not make the field forget it).
   `onCoveredChanged(isCovered: Boolean)` hides the platform's toolbar as a menu opens and shows the stored request
   again as the last one closes; Compose keeps calling `showMenu` with each new rect while the selection moves, so the
   stored rect is current. In `VisualLyricLine`, around `SongLineWithChords` while a field is typed into:
   `CompositionLocalProvider(LocalTextToolbar provides covered)`, `covered` remembered over `LocalTextToolbar.current`
   and `{ overlayState.isAnyMenuOpen }`, with `LaunchedEffect(covered) { snapshotFlow { overlayState.isAnyMenuOpen }
   .collect(covered::onCoveredChanged) }`. The desktop and the web read the same local but show no floating toolbar
   (their right-click menu is `ContextMenuArea`'s, and the pane's fields offer none), and Copy, Cut, and Paste by keys
   do not go through the toolbar, so the wrapper changes nothing there.

## Tests

`CoveredTextToolbarTest`, over a fake `TextToolbar` recording its calls: a menu shown while uncovered reaches the
platform; covering hides it and a `showMenu` while covered does not reach it, `status` staying `Shown`; uncovering shows
the last stored request again; `hide()` while covered leaves nothing to show on uncovering. Android's filter is one
modifier over a Compose API, checked on the emulator (step 1); the desktop has no floating toolbar, so no UI test can
show either half.
