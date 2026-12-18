<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Draw the clear button of both search fields with one Composable

**Kind:** duplication  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/SearchField.kt`,
`…/ui/components/appBar/SearchFieldSlot.kt`, `…/appBar/FloatingPill.kt`, `…/appBar/SearchableTopAppBar.kt`, new
`…/ui/components/SearchClearButton.kt` and `…/ui/components/SearchFieldMetrics.kt`
**Challenged:** amended — step 3 decided (`SearchFieldMetrics.kt`), `FloatingPill.kt` added as a reader of
`FIELD_HEIGHT`, the merged comment and the modifier chain written out, the `RowScope` overload checked, the tests'
claim corrected

## Problem

`SearchField`'s KDoc promises that every search in the app reads as one control ("the same tonal pill, height, text, and
compact clear button"), but the clear button is written twice and nothing keeps the two alike.

`SearchField.kt` holds it as a private Composable, whose KDoc also names the wrong field ("The bar search's button"):

```kotlin
/** The bar search's button that empties the field, offered only once there is something to clear. */
@Composable
private fun ClearButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    onClear: () -> Unit,
) = AnimatedVisibility(
    modifier = modifier,
    visible = isVisible,
    enter = fadeIn() + scaleIn(),
    exit = fadeOut() + scaleOut(),
) {
    // The pill is shorter than a touch target, so the button is laid out at its own size as the bar's is. It takes no
    // focus, so that Tab leaves the field for what follows it rather than stopping at the button.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        // The text field would otherwise show the text cursor over the button on desktop.
        CampfireIconButton(
            modifier = Modifier
                .size(CLEAR_BUTTON_SIZE)
                .pointerHoverIcon(PointerIcon.Default, overrideDescendants = true)
                .focusProperties { canFocus = false },
```

`appBar/SearchFieldSlot.kt` writes the same tree inline in the bar's private `SearchField` (lines 225–244), without the
`focusProperties`, and with `onClick = { searchState.textFieldState.clearText() }`:

```kotlin
            AnimatedVisibility(
                visible = searchState.textFieldState.text.isNotEmpty(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                // The pill is shorter than a touch target, so the button is laid out at its own size the way the
                // section header pills' actions are.
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                    // The text field would otherwise show the text cursor over the button on desktop.
                    CampfireIconButton(
                        modifier = Modifier.size(CLEAR_BUTTON_SIZE).pointerHoverIcon(PointerIcon.Default, overrideDescendants = true),
```

Both files declare `private val CLEAR_BUTTON_SIZE = 32.dp` and `private val CLEAR_ICON_SIZE = 18.dp`, and each a
`FIELD_HEIGHT = 40.dp`: private in `SearchField.kt` (read at its `.height`), internal in `SearchFieldSlot.kt` (read there,
twice in `FloatingPill.kt`, and as `CLOSED_PILL_HEIGHT = FIELD_HEIGHT` in `SearchableTopAppBar.kt`).

The bar's inline `AnimatedVisibility` sits in a `Row`, so it resolves to `RowScope.AnimatedVisibility`; the extracted one
is the plain overload, as `ClearButton` already is. The two differ only in their default `enter` and `exit`, which both
calls pass explicitly, so the rendered output is the same.

`ImportReportSearchField` (`:presentation:feature-import-report`) draws a third clear button on a 48 dp field, at
Material's own size: a different look, no part of this plan.

## Fix

1. Move `ClearButton` into `ui/components/SearchClearButton.kt` as
   `internal fun SearchClearButton(modifier: Modifier = Modifier, isVisible: Boolean, isFocusable: Boolean, onClear: () -> Unit)`,
   with `CLEAR_BUTTON_SIZE` and `CLEAR_ICON_SIZE` private there. KDoc: "The button that empties a search field, offered
   only once there is something to clear. [isFocusable] is false where Tab should leave the field for what follows it
   rather than stop at the button." The button's modifier keeps its order, the focus part last:
   `Modifier.size(CLEAR_BUTTON_SIZE).pointerHoverIcon(PointerIcon.Default, overrideDescendants = true)
   .then(if (isFocusable) Modifier else Modifier.focusProperties { canFocus = false })`. Its comments: above the
   `CompositionLocalProvider`, "// The pill is shorter than a touch target, so the button is laid out at its own size
   the way the section header pills' actions are."; above the `CampfireIconButton`, the desktop cursor comment as it is.
2. `SearchField.kt` calls it where it calls `ClearButton`, with the same `modifier`, `isVisible`, and `onClear`, and
   `isFocusable = false`, the comment "// It takes no focus, so that Tab leaves the field for what follows it rather
   than stopping at the button." above the call. `SearchFieldSlot.kt` calls it in place of the inline tree with
   `isVisible = searchState.textFieldState.text.isNotEmpty()`, `isFocusable = true`, and
   `onClear = { searchState.textFieldState.clearText() }`; the comment above the tree ("Emptying the field and leaving
   the search are two different things…") stays at the call. Both files drop their two size constants and the imports
   only the button used.
3. A new `ui/components/SearchFieldMetrics.kt` holds `internal val SEARCH_FIELD_HEIGHT = 40.dp`, KDoc "The height of
   every search field's pill, the list screens' bar and the fields over a list alike." (a shared constant gets a file
   named for it, as `ListItemMetrics.kt`). Both `FIELD_HEIGHT`s go; their five reads (`SearchField.kt`,
   `SearchFieldSlot.kt`, `FloatingPill.kt` twice, `SearchableTopAppBar.kt`'s `CLOSED_PILL_HEIGHT`) read
   `SEARCH_FIELD_HEIGHT`, imported into `appBar`. The private `SEARCH_FIELD_HEIGHT = 48.dp` of
   `ImportReportSearchField.kt` is in another module and package, so nothing clashes; it stays.

The rendered output and the focus order must not change: whether the bar's button should also be skipped by Tab is the
owner's choice and no part of this plan.

## Tests

None new: nothing observable changes, and `isFocusable` keeps each field's focus order by construction (no test covers
the list field's Tab order). Run `./gradlew :presentation:design-system:desktopTest` and
`./gradlew :tools:screenshots:test --tests '*Search*'`, which types into both kinds of field and presses the list
field's clear button (`SongFilterSearchTest`, in the filter sheet); no test presses the bar's.
