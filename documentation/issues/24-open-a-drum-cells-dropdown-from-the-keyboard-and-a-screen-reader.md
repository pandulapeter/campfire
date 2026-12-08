# Open a drum cell's dropdown from the keyboard, and offer its choices to a screen reader

**Kind:** accessibility  ·  **Severity:** low  ·  **Platforms:** desktop and web (keyboard); all (screen readers)
**Files:** `presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/list/ContextClick.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/KeyShortcut.kt`,
`…/components/shortcuts/ShortcutDescriptions.kt`, `…/components/shortcuts/ShortcutListing.kt` (the pair's row),
`presentation/design-system/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/components/shortcuts/ShortcutListingTest.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/CLAUDE.md`
(the shortcuts bullet) and `…/components/menu/CLAUDE.md` (the long press and right click bullet),
`presentation/resources/src/commonMain/composeResources/values*/strings.xml` (one string, every language),
`…/backing/StepTrackCells.kt`, `…/backing/CLAUDE.md` ("A cell opens a dropdown"),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`

(`…/components/` is `presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/`,
`…/backing/` is `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/`.)
**Challenged:** amended — the callers of `onContextClick` are listed below (the plan named three of six); the UI test's key sending and custom-action steps were wrong and are corrected.

## Problem

`StepTrackCells.kt`, `StepCell`:

```kotlin
.then(if (isDrum) Modifier.onContextClick(open) else Modifier)
.combinedClickable(
    role = Role.Button,
    onClick = if (isDrum) ({ onChanged(::drumStepTapped) }) else open,
    onLongClick = open.takeIf { isDrum && !isDesktopPlatform },
),
```

A drum cell's Enter (the click) toggles a hit and a rest; its dropdown (rest, hit, accent) opens only on a long press
where `isDesktopPlatform` is false, or on a secondary mouse button (`ContextClick.kt`'s `onContextClick`, a
`pointerInput` that answers only `isSecondaryMouseDown()`). On the desktop app and on the web without a touch screen
(`isDesktopPlatform = !hasTouchScreen()` there), a keyboard-only user can focus a drum cell and toggle it, but never
reach an **accent**. A screen reader on those platforms hears no long-click action either, since `onLongClick` is null
there.

The app has no shared keyboard answer to a context menu today: `onContextClick` (`ContextClick.kt`) is used by the song
rows (`SongListItem.kt`, which `SongListRow.kt` and `SetlistSongRow.kt` fill), the missing song rows (`MissingSongListItem.kt`), the drum cell,
and, in `:presentation:song-view`, a picture (`SongImageBlock.kt`, `opensViewer`, where a tap steps the song) and a fold header (`FoldGestures.kt`, `headerGestures`), and the rows get away
without one because each has an overflow button reached by Tab. Custom accessibility actions are already used for the
same need elsewhere (`SetlistSongRow.kt`'s Move up / Move down, `SongChordsSection.kt`'s chord shapes).

## Fix

Options:

- **A. The shared context click answers the keyboard's context menu keys**: `onContextClick` also opens on the Menu
  key and on Shift + F10 (the platforms' keyboard context menu), heard when the element or something inside it has
  focus, so every control with a right click (the drum cell, the song rows) has the same keyboard way to it. Costs a
  `KeyShortcut` pair and a string in every language (the table's rule: every key is an entry, matched through it).
- **B. Custom accessibility actions on the drum cell**: one per dropdown choice (Rest, Hit, Accent, their existing
  strings `backing_step_rest`, `backing_step_hit`, `backing_step_accent`), each writing that choice. Serves every
  screen reader on every platform, with no new string, but not a sighted keyboard user.
- **C. Enter opens the dropdown on a drum cell for everyone**: no new key, but the tap's quick toggle, the screen's
  main gesture, is gone.

**Recommended: A and B.** A is the reuse the owner's rule asks for (one shared answer, in the shared modifier) and the
only one that serves a sighted keyboard user; B is cheap and serves screen readers where the long click is absent.

A, exactly:

1. `KeyShortcut.kt`: `CONTEXT_MENU(KeyChord.plain(Key.Menu, label = null), ShortcutScope.APP, ShortcutPlatforms.DESKTOP_AND_WEB)`
   and `CONTEXT_MENU_ALTERNATE(KeyChord.plain(Key.F10, "F10", shift = KeyChord.Shift.REQUIRED), ShortcutScope.APP, ShortcutPlatforms.DESKTOP_AND_WEB)`,
   each with a KDoc. Before writing them, check on the desktop (AWT) and the web which `Key` the context menu key
   arrives as (`Key.Menu` or another); keep only Shift + F10 if no `Key` constant matches it on both.
2. `ShortcutDescriptions.kt`: both described by one new string, `shortcut_context_menu` ("Open the menu of what has the
   focus"), translated into every language of `values*/strings.xml`; `ShortcutListing.kt` lists them as one row with the
   Menu key leading (`rowLead`, as `REDO_ALTERNATE` leads to `REDO`). Extend `ShortcutListingTest` for the pair.
3. `ContextClick.kt`: where `onClick` is not null, add `Modifier.onKeyEvent { event -> if (event.type == KeyEventType.KeyDown && (KeyShortcut.CONTEXT_MENU.matches(event) || KeyShortcut.CONTEXT_MENU_ALTERNATE.matches(event))) { currentOnClick?.invoke(); true } else false }`
   in front of the `pointerInput`. Since the callers put `onContextClick` before their `combinedClickable`, the key
   reaches it from the clickable's focus. Update its KDoc and `…/components/menu/CLAUDE.md`'s "Long press and right
   click … open the same dropdown" with "and the Menu key or Shift + F10 where it has the focus".

B, exactly: in `StepTrackCells`, for a drum track only, read the three words once per row
(`stepChoicesOf(isDrum = true).map { it to stepDescriptionOf(it, isDrum = true) }`, the words a screen reader already
hears as a cell's state, `StepGridLabels.kt`), the list remembered on its three words so the cells still skip, and hand it to each `StepCell`, which adds
`Modifier.semantics { customActions = words.map { (choice, word) -> CustomAccessibilityAction(word) { onChanged { choice }; true } } }`
beside its `combinedClickable`. Per row, not per cell, since a row's cells are composed on every edit (plan 20).

`…/backing/CLAUDE.md`, the cell bullet: "… its long press, right click, or the Menu key opening the dropdown (a rest, a
hit, an accent), which a screen reader also offers as actions".

## Tests

- `ShortcutListingTest`: the pair is one row under the app's group, on desktop and web only.
- A UI test in `BackingFlowTest` (`runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS)`;
  `openBacking()`, then add a kick track as the other tests there do, since the built-in's bass and guitar are not drum
  cells): focus the kick's first cell (`requestFocus()` on its node), press Shift + F10 with
  `performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }` (as `M plays and stops…` uses `pressKey`; the
  scope's `keys(shortcut)` only writes a hint's text, it sends nothing), and assert the dropdown's Accent entry shows; pick it and assert the cell's state description is
  the accent's word. Then the custom action: `SemanticsActions.CustomActions` is a property, not an action, so
  read `onNode(cell).fetchSemanticsNode().config[SemanticsActions.CustomActions]`, take the entry labelled with the Rest
  word, and call its `action()` inside `runOnUiThread`; the cell is a rest again.
- **Callers of the shared modifier and what the keys would do to each** (the modifier only sees a key that bubbles up from
  a focused descendant, and only where `onClick` is non-null): `SongListItem` (songs list, setlist rows): the row and its
  overflow button are focusable, so Menu / Shift + F10 would newly open the row's overflow menu (null while selecting or in
  read only mode, as for a right click); `MissingSongListItem`: the same, new; drum cell: the point of the plan;
  `SongImageBlock` (only where a tap steps the song) and `FoldGestures` header: neither holds focus or a focusable
  descendant, so the keys would not arrive, but a descendant that ever took focus would open the viewer or toggle the fold,
  a new reaction to accept or exclude with a parameter. No row holds a text field (none in these files), and `onKeyEvent`
  (not `onPreviewKeyEvent`) runs after a focused field has had the key, so a field inside such a row keeps any key it
  consumes; neither Menu nor Shift + F10 types a character. Nothing at the root takes either key: `appShortcutOf` maps only
  the entries it lists, so the new ones fall to `else -> null`.
- The song rows keep their existing tests; add one key press there only if a song-list test already focuses a row.
