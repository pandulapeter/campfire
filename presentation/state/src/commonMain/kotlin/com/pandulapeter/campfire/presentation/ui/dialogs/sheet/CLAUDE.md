<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/dialogs/sheet

- Edge to edge on `sheetContainerColor()`, which the date picker's colors repeat.
- `ModalBottomSheet`'s bottom-inset padding is replaced: content gets a `contentPadding` of the remaining bottom inset
  + 16dp, applied inside its scroll so rows pass under the navigation bar. The keyboard pads the column outside the
  scroll, so bringing a focused field into view clears it. Insets are read during layout, following every keyboard
  frame.
- **In a short window** header and pinned controls scroll with the content in one column above the keyboard; the
  content gets the window's height inside that scroll (bounding lazy lists), its bottom padding excluding insets the
  column consumed.
- Every sheet has a close button, tall or not: a picker dragged to full height leaves no scrim to tap. Except a question
  asked until answered (`isDismissibleByTouch` off): no close button, swipe, or scrim, so a stray tap does not put it
  away; back and Escape still do, as for every sheet.
- A title is one line, made smaller, and takes a second only where it fits on one at no size; a sheet with no text input
  may wrap it at its full size, since no keyboard budget counts its header.
- **Content height changes animate**, but a change of the room offered (keyboard, resize) is followed in the same frame
  so the sheet never trails the keyboard. Checklists shift rows by what the sheet still has to grow
  (`followSheetGrowth`) so a ticked row stays under the finger, and a row pinned under the content keeps the sheet's
  bottom edge (`LocalSheetHeightLag`, read where the row's parent is placed, never by the row itself: a row only moved is
  placed again a frame late). A sheet's page switch pinned under its content is a `SheetFooterFrame` (the Preferences'
  page buttons, the style picker's tabs), which does that placing.
- **The sheet keeps the status bar clear itself** (`animateSheetContentHeight`; `contentWindowInsets` is empty):
  Material pads by the sheet's offset, which follows its height a frame late, so a sheet growing to its tallest would
  draw its header under the status bar for a frame. Content is offered only the room below the inset, at every offset (a
  drag never changes it, so the expanded anchor holds); filling it, the sheet reaches behind the status bar with the
  content placed below. A short window with the keyboard up pads the scrolling column by the inset instead.
- **A mouse wheel or trackpad scrolling the content never moves the sheet** (`keepSheetFromWheelScrolls`): Material
  drags the sheet by what the content leaves of each step, and a wheel never lets go for it to settle, leaving it part
  of the way down. A finger still drags the sheet by its content.
- The close button runs `sheetState.hide()` then clears the dialog itself: Material calls `onDismissRequest` only for a
  swipe, scrim, or back, and a hidden sheet whose state is still set leaves an invisible modal layer swallowing the next
  tap.
- From the moment a sheet starts closing its header actions (and keyboard Done) do nothing, so a Save during the slide
  never writes a cancelled draft. A close-button hide counts only if it ran to its end; a close after an action is
  final (drag off, a cut-short hide finished, Material's own hide), so a double tap never leaves an answered sheet up.
- **No press closes a sheet or reaches its content for its first half second** (`isPastDoubleTap`): it is the second of a
  double tap on what opened it. Never until the slide's spring ends, which swallows presses on a sheet that looks still.
- **A sheet's keyboard controller is read inside its content**: the sheet is a window of its own, and one read around it
  asks the window under it, and on iOS the sheet's keyboard then stays up (`keyboardLocals`).
- Every `visibleDialog` sheet dismisses through `dismissSheet(itsOwnDialog)`, a no-op once another dialog took its
  place: a sheet replaced while hiding reports the cancelled animation as a dismissal.
- **Messages are drawn in the topmost open sheet** (`SheetMessages`, `ui/messages/MessagePlaces`), over its content's
  bottom, above the keyboard and the navigation bar, taking none of the pinned height; at the root while no sheet is
  open. A sheet whose last row is what its messages are about (the Playing and Tempo sheets' Move to song file) has them
  over its header (`areMessagesOverHeader`), never over the button to try again with. A sheet stops drawing them as it starts closing, so a message sent then shows at the root. One
  `SnackbarHostState` at the root drives them all; a message already showing stays where it started while that place is
  still open, since a host composed anew replays its enter animation.
