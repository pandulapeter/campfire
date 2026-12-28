<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: column editing and several carets in the editor

**Status:** not started, and waiting: it adds to what the web does with every typed letter, where Compose 1.13 loses
their order already (CMP-11260, CMP-11268, and CMP-11238, under the roadmap's Blocked). It starts on the Compose release
that fixes that, so that the desktop and the web go together, with a spike. Checked against the code on 2026-12-28.

**Goal:** a column of a tab staff, or the same place on several lines, is changed at once. The field never wraps, so a
column of the text is a column on screen.

- Alt / Option + drag selects a column. Alt / Option + Shift + click adds a caret, or removes the one there.
- Typing, Backspace, Delete, the arrows, copy, cut, and paste act at every caret.
- Escape or a plain click goes back to one caret, and everything else the editor does goes back to one first.

**Left out of this stage, and decided after it is used:** carets added by a double press of a modifier, by the next
occurrence of a word, or at line ends; a column selection mode with its menu item; the middle mouse button; the
toolbar's writes at every caret; carets mapped through a transposition or Prettify; and undo bringing the carets back.

## Decisions

- **Desktop and desktop browsers only** (`isDesktopPlatform`). Android, iOS, and a touch-driven web page keep one caret,
  and none of the code below runs there. A hardware keyboard's composition (´ then e is é on a Mac) has to work at every
  caret.
- **The field's own selection is the primary caret.** `TextFieldState` holds one selection, so the *secondary* ones live
  beside it in `MultiCarets`, never saved.
- **No virtual space.** A caret is always at a real offset; a column over a shorter line puts one at that line's end.
- **Every edit at all carets is one `TextFieldState.edit`**, so one undo step.
- **Carets merge** wherever two touch or overlap after a change, the primary kept if it is one of them.
- **No new screen, setting, or platform value**: the Mac's modifiers are told by `isAppleKeyboard`. The two gestures
  join the shortcuts sheet, in every language. Should the spike need a key of its own, it is a `KeyShortcut`.

## Where it goes

Into `:presentation:song-view`, package `ui/chordProField/multiCaret`, beside the internals it uses. `ChordProTextField`
takes `multiCarets: MultiCarets? = null` and hands it to `ChordProFieldText`; `ChordProLinesField`, the Visual pane's
lines over the same text, never does. What it extends:

- **`FieldInput`** (`ChordProFieldText.kt`): `BracketPairing.then(PastedTextFormatting)`. `BracketPairing` steps aside
  unless the edit is one change, so the replay goes after it, and the pairing itself runs per caret.
- **`EditorArrowKeys.kt`**: moves by grapheme (`nextGraphemeOffset`, `previousGraphemeOffset`) and by each line's own
  direction. Every caret moves through the same functions.
- **`EditorField.undo` and `redo`** (`:presentation:feature-editor`), which the keys (`undoShortcuts`) and the bar's
  buttons both call.
- **`ui/platform/Clipboard.kt`** for copy and cut.

## Situations

| Situation | Behaviour |
|---|---|
| A letter, Enter, a composed letter, a replaced selection | At every caret |
| `[` or `{` typed; a closer typed before one; Backspace in an empty pair | Paired, stepped over, and taken out at each caret by itself (`pairedBracketEdit`) |
| Backspace at the start of a line | Joins the line there; carets that meet merge |
| A paste with as many lines as there are carets | A line for each caret; otherwise all of it at each, never prettified |
| Copy or cut | Every selection's text in text order, one a line; with nothing selected, nothing |
| Left, Right, Up, Down, Home, and End, with Shift too | Every caret; Up and Down keep their column over a short line |
| Page Up, Page Down, the document's start or end, Ctrl / Cmd + A | One caret |
| Undo, redo | One caret first |
| Every toolbar write (formatting, sections, `{chorus}`, tabs, grids, pictures, chords), a menu's sheet, a transposition, Prettify, Use the whole page, the chords-above-lyrics card | One caret first |
| Find opened, a match replaced, a revert, a save respelling the text, a file changed by a sync | One caret first |
| Another pane, and back | One caret |
| A right click, for the field's menu | One caret first |
| Text dropped into the field | One caret first |
| A caret inside a stretch in the error colour (`FollowCaretProblem`) | No tooltip while there are several |
| A right-to-left song | The column goes by x on screen, each line's offsets sorted afterwards |
| Escape with several carets | One caret, and the editor stays open |
| The field losing the focus | The carets are kept and not drawn |
| An edit that cannot be read as one change at the primary | One caret, the edit let through as it is |

## Steps

Each lands alone with its tests, and nothing is reachable before step 3.

1. **Spike, thrown away**: a field with one hard-coded secondary caret, on the desktop app and in Chrome, Firefox, and
   Safari. Its answers go into this plan:
   - whether consuming Backspace, Delete, an arrow, or Enter in `onPreviewKeyEvent` keeps the browser's hidden input
     from changing too. If not, those keys go through the replay;
   - whether typed and composed letters reach the `InputTransformation` with `originalSelection` and their ranges;
   - whether Escape consumed by the field stays out of the web's back handling (`startForwardingEscapeKey`);
   - whether copy goes by the key or by the browser's `copy` event;
   - whether a press reports Alt and Shift, and one consumed in the Initial pass leaves the field's caret alone. Alt +
     drag moves windows under some Linux window managers: what is left there.
2. **The model**, pure, in `commonTest`: the carets as a list with a primary, sorted and merged; one edit applied at
   each, from the last to the first; a column between two points, over an interface `TextLayoutResult` implements and a
   monospace fake stands in for. Generated texts and carets hold two invariants: an edit at several carets is the same
   edits made one at a time from the last, and no caret ever stands outside the text or inside a grapheme.
3. **A column dragged, drawn, and typed over.** The pointer (content coordinates, less the decorator's start padding; a
   drag past the viewport's edge scrolls it), the secondary selections behind the text and every caret in front of it,
   blinking together with `cursorBrush` transparent meanwhile, and `CaretReplay` between `BracketPairing` and
   `PastedTextFormatting`. The replay does nothing with one caret. It first narrows the change to what differs, by the
   rule `pairedBracketEdit` uses, taken out so that both share it, since the web reports a typed letter as the whole
   text replaced. Everything in the table that goes back to one caret does so from this step on.
4. **Backspace, Delete, and the arrows** at every caret.
5. **Copy, cut, and paste.**
6. **Carets added by a click**, and the gestures in the shortcuts sheet.

Steps 3 to 6 each bring a UI test (`tools/screenshots`): a column of the demo song's tab dragged and typed over, then
each step's own. The package gets a `CLAUDE.md` with what the spike ruled out.
