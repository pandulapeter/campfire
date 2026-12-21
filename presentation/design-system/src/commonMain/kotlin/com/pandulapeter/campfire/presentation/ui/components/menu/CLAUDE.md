<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/components/menu

- **An overflow menu expands into buttons wherever there is room** (`ActionsMenu`), one at a time in menu order, the
  overflow button last. Neighboring icon buttons overlap touch targets by 12dp; an overflow button 8dp more, since its
  dots are a sliver of ink.
- **Some entries stay in the menu whatever the room** (`isAlwaysInMenu`): a setlist's every entry but Choose songs; a
  song's Update file name, Duplicate, Export, and Delete; every editor entry but Find and Find and replace. A song card
  never expands: its builder overload builds entries only once the menu opens, so it assumes there is always one.
- **Every overflow button opens a dropdown**, touch included. Long press and right click (`ContextClick.kt`, which beats
  the row's clickable, since Android clickables answer a right click like a left), and Shift + F10 where it has the
  focus (the context menu key arrives as no `Key` on the desktop or the web), open the same dropdown from the row's
  button, which is always there, since a gesture announces itself to nobody. Never branch an overflow button on
  `isDesktopPlatform`: a new one goes through `ActionsMenu` with a width budget, and menus that belong together start
  alike (Edit first, then assignments). The entries kept in the menu stay there: a clean UI beats a saved tap.
- `OverflowMenu` counts open menus (for the desktop Escape handler outside the composition), and
  `OverflowMenuState.select` runs an entry once per opening: a `DropdownMenu` stays tappable during its exit, so a
  double tap on Export would export twice.
- **A menu over a field typed into takes no focus** (`isFocusable = false`), so the field keeps its keyboard and its
  typing: Escape closes it at the app's root before the field hears it (Android moves the focus out on an Escape nobody
  consumes), and a press outside it, which reaches what is under it too, only closes it, ending no typing.
- **A dropdown's padding above and below its entries scrolls with them**, so a menu that scrolls is never cut off at a
  blank strip on either edge: the menu is drawn here (`MenuDropdown`, in Material's `DropdownMenuPopup`), the padding
  inside its scroll. A sheet or viewer a screen hosts itself counts itself in as one of the open menus (`CountAsOverlay`).
- **A dropdown picks its own side** (`MenuPositionProvider`, `menuPlacement`): below its button where it fits above the
  keyboard (or the bottom inset), else above, else on the larger side, cut to it and scrolling; over the button only
  where neither side has room for an entry. Material's placing measures the window without the keyboard on iOS and
  put a menu under a field typed into behind it. The room is `PopupRoom`'s (the window less the system bars and
  keyboard), resolved once in `CampfireApp` as its own local (`OverlayState` outlives an Android activity; the insets
  belong to its view), read only while measured, so no closed menu resolves insets and a resize recomposes nothing.
  Across, as Material's `DropdownMenu` places one (`menuLeft`), with no margin off the window's edges, so a menu from a
  button at the edge ends where the button does. The arrow keys walk a focusable menu's entries from a focus target it
  takes.
- **Every menu and dropdown is an `OverflowMenu`** (no other `DropdownMenu`), since each one registers itself with
  `LocalMenuTour` while composed, which is how the screen tour (`ScreenTour`) finds every menu to open. Provided only by
  the tour; null otherwise.
