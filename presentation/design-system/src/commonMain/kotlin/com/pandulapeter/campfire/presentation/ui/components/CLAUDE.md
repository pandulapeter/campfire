<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/components

The shared building blocks of the screens; subpackages with something to say have their own `CLAUDE.md`.

- **Every control drawn as an icon alone has a tooltip naming it** (`CampfireTooltip`, its text the content
  description): a plain icon button is a `CampfireIconButton`, never a raw `IconButton`; anything else (a filled or
  floating button, a toggle, a clickable `Surface`) is wrapped in `CampfireTooltip`, a parent's `weight` or `align` on
  the wrapper. Hover and long press are the wrapper's own, Material's off: its `TooltipBox` drops a parent's modifier,
  opens on keyboard focus for good (eating Escape), and opens the moment a pointer passes. Hover waits 500 ms, none
  within 300 ms of another tooltip going (timed by a coroutine, not a clock); a press hides it. Material's box and its
  state are made only once the wrapper's hover or long press first asks for a tooltip, beside the control, never around
  it, so that an anchor costs one box and one pointer handler (a long song has dozens). A long press that is already the
  control's (a repeating stepper) leaves hover alone (`isShownOnLongPress`); a label the control sometimes shows itself
  turns it off (`isEnabled`). A toggle's tooltip names what a press does. Drawn as the app's tonal pills are, not
  Material's dark slab. Kept off every inset, keyboard included (`TooltipPosition.kt`, `PopupRoom`). Settings →
  General's Tooltips switch turns every one off (`LocalAreTooltipsEnabled`). `HoverTooltip`: text a mouse rests on.
- **Removing what a sheet, a panel, or a row is about is `RemoveButton`** (`SheetRemoveButton` in a sheet's header): the
  trash icon alone, its tooltip what it takes ("Remove", "Remove cover"), in the content color (the error color is a
  confirmation dialog's); never a text button. A menu's entries keep their text.
- **Every keyboard shortcut is an entry of `shortcuts/KeyShortcut.kt`**, matched through it (`KeyShortcut.X.matches`),
  never by comparing keys by hand, and the control it presses names it (`shortcut` on `CampfireTooltip`,
  `CampfireIconButton`, `PillIconButton`, `ActionsMenuItem`; `menuShortcutHint` in a `DropdownMenuItem`'s trailing
  slot), so a hint is written from the keys that work. Hints show only with a hardware keyboard
  (`LocalShowsShortcutHints`), Apple's symbols on an Apple keyboard (`⌘S`), names translated elsewhere (`Strg+S`).
  **The table's platform column** (`ShortcutPlatforms`) says where a shortcut works: elsewhere it matches nothing and
  shows no hint. The web has no Ctrl / Cmd + N (Chrome opens a window before the page hears it) and no Ctrl / Cmd +
  Shift + I (the editor's Image; the browsers' developer tools) or S (the Backing screen's Save as new; Edge's web
  capture, Firefox's screenshot); Ctrl / Cmd + 1 to 8 and Shift + F10 (a right click's
  menu, heard by `onContextClick`) are the desktop's and the web's only.
- **Its scope column** (`ShortcutScope`) is where the keys are heard and the group the **shortcuts sheet**
  (`dialogs/shortcuts`, Ctrl / Cmd + slash or `?`) and the system lists (Android's Meta + /, iOS's Command-hold overlay,
  `systemShortcutGroups`) show them under (Find and the numbers under the main screens, not "Anywhere", since a song or
  the onboarding has neither); a key heard in several of those places is listed in each (`alsoIn`: Find, which names the
  main screens it searches, `screensSearchedByKey`; Save; M, Undo, and Redo, also the Backing screen's), worded for each
  by `descriptionIn`, an exhaustive `when`, so a new entry is described; `rowLead` puts a pair in one row. Keys meaning
  something else elsewhere (Page Down on a song and in the print preview) are an entry each; the root asks only the
  app-wide ones. Lists show only what works with the features on (`ShortcutFeatures`: no song keys with the songs off,
  nothing whose control read only mode hides, Space only in one column or on a song with a backing
  (`SongSpaceBackings`), worded for what it plays; a song's arrows, Page Up, and Page Down are one row worded for the
  layout and Turn by, `SongStep`), Ctrl / Cmd + Y not on an Apple keyboard, and Ctrl / Cmd + the scroll wheel, which is
  no key, in the sheet only. `?` is Shift + slash (`Shift.IN_LABEL`, written as the character): a US layout's key, so
  elsewhere Ctrl / Cmd + slash, the numpad's slash, or Settings → About open the sheet; `?` does nothing while a text
  field is being typed in.
- **`saveShortcut`**: Ctrl / Cmd + S, **not with Alt** (AltGr arrives as Alt); in a `CampfireBottomSheet` it presses
  the header's `BottomSheetConfirmButton` (library deletion opts out), nothing while disabled or closing. Keys travel
  only along the focus path, so each surface takes focus with a bare focus target as it opens — a sheet a frame in and
  only if nothing has focus yet, so a form's first field keeps the caret. The key is always consumed.
- **`AddressTextField`**: an address is pasted over, not edited, so the field selects all of it on every focus, a tap
  included (the tap's caret arriving with the focus is dropped; later ones go through).
- **`DelayedLoadingIndicator`** (song details, editor, export): fades in after 300 ms, since one local file is nearly
  always read before then; lists keep the plain indicator (the launch screen covers their first read).
- **Edge fades** (`EdgeFade.kt`): over a **known opaque color**, `fadingTopEdge` paints that color (the one directly
  behind, `sheetContainerColor()` in sheets) rather than masking, since a mask costs a viewport-sized offscreen buffer
  every frame; `ListTopFade` paints the screen's background over each card, a song card's labels the card's color;
  masks only for alert dialogs, `fadingUnderStartOverlay`, overscroll, and the masked `fadingHorizontalEdges` (a row's
  size, for a sideways row whose backdrop differs by host: the step grid's rows, the Visual pane's styles).
  `fadingVerticalEdges`: lists in a dialog; in a sheet only content above a pinned row, never content ending at the
  window's bottom. The one exception, `fadingOverNavigationBar`: a song read in one column and both editor panes fade
  out over the navigation bar they run under (the field only with the keyboard down), so its buttons never sit on text.
- **`ShrinkToFit`**, never `TextAutoSize.StepBased`, which never shrinks on Skiko (no ellipsized line reported).
- **`animatePlacement`**: a wrapping row's child travels to its new place instead of jumping; only moves inside the
  parent travel (so a dragged window edge is followed frame by frame), a new layout direction places at once. First in
  the child's modifiers; never in lazy list items, whose reused nodes would travel from the previous item's places.
- **Overscroll** is Compose's own (none on desktop/web) but iOS's bounce, the app's own (`BounceOverscrollEffect`, a port
  of `CupertinoOverscrollEffect` that says how far it carries the content). Foundation skips it when content fits, so short containers
  use the `bounce…` modifiers (`ContentOverscroll.kt`), offering drags to parents first so a fitting sheet still drags
  down, and taking only what the content inside left over (a pager holding one song still lets its strip scroll).
  Installed whether or not the content fits (deciding while composing would compose every row twice); the clip is drawn
  only while it fits (a scrolling container must not clip its cross axis), and never as a layer's clip, which on Android
  can keep the layer's first size. The vertical form draws its own top fade while pulled (`fadingTopEdge` is off at
  scroll zero); list screens pass their `ListTopFade`'s `OverscrollPull`, whose bounce their grid applies too
  (`overscrollEffect`), so one offset covers drags past a scrolling list's ends and a short list's. The pull is where
  the effect draws the content, never the finger (else the fade covers cards still in sight): the bounce's own
  `carried`, the finger's travel under Android's stretch, nothing under the glow before 12.
- **A list's cards compose an animation only once its value first changes** (`ChangeAnimations.kt`:
  `AnimatedContentOnChange`, `AnimatedVisibilityOnChange`, the star's own gate), since a pop or a tab switch composes
  every card at once; `AnimatedContentOnChange`'s resting content is movable, so the arming frame keeps its state (a
  closing menu's fade). **Never nest movable content**: both moving in one frame crashes Compose's runtime. Their icons
  are painters the list shares (`songCard/SongCardPainters`).
- **Every floating control that comes and goes uses `FloatingControlVisibility`**, which draws and fades the shadow
  itself (the control's elevation is zero); never `AnimatedVisibility` with `fadeIn` + `scaleIn`, whose buffer cuts the
  shadow off until it ends.
- **Rows and sliders are `CampfireListItem` and `CampfireSlider`**, never Material's `ListItem` or `Slider` directly.
  A row that does something on a press passes it as `onClick` (a radio row also `isSelected`), never as a `clickable`
  in its modifier: the Expressive list item clips its ripple to its shape (the theme's medium in every state, never
  Material's morph), which a click outside that shape draws as a plain rectangle. A disabled row is the item's
  `isEnabled`, not an alpha of its own. The shape stays 8 dp off the list's edges, its padding 8 dp less so the content
  stays put, and the leading and trailing content are centered however tall the row. `CampfireSlider` keeps the
  `SliderState` for a value its caller holds.
- **Hover and press feedback is always rounded**, never a rectangle: a row's is the theme's medium shape kept
  `ROW_SHAPE_INSET` off the list's edges (`CampfireListItem`, `SwitchListItem`), a menu entry's the same shape 4 dp off
  the menu's (`CampfireMenuItem`, never Material's `DropdownMenuItem` directly), and anything else clickable is clipped
  to its own shape or sits in a surface that clips it.
