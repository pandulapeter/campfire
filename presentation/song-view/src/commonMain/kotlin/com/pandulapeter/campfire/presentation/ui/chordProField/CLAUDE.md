<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/chordProField

The ChordPro text field (`ChordProTextField`) with its highlighting, the song editor's (`ui/screens/songEditor`), kept
here so that every screen typing ChordPro shares it.

## Layout

- A `BasicTextField` scrolled by a surrounding `verticalScroll` and `horizontalScroll`, not its own `scrollState` (which
  cannot hold room after the last line). **It never wraps**: tab staff lines must stay one screen line each. Margins and
  the bottom room are the field's decorator, so presses there place the caret.
- `ChordProLinesField` is the field over a few lines standing among other content (the Visual pane's items typed as
  written): no scroll downwards, no margins or room after its last line. Its letters and what is drawn with them are
  `ChordProFieldText`, one for both fields, so the two never read or draw a line differently.
- **One `textDirection` for the whole field**, the song's: Skia resolves one for the whole text, and inserted marks
  would shift every offset the layout reports. Left and Right follow each line's own direction (a directive, `#`, tab,
  grid, or delegated line is left to right, a lyric or comment by its letters); only character steps are answered, word
  and line steps stay the platform's. A letterless row of a right-to-left song shows reversed in the field only.
- It runs under the navigation bar and fades out over it (`fadingOverNavigationBar`), but not while the keyboard is past
  the bar, where it ends at the keyboard. Only the keyboard is excluded outside the scroll, read during layout.

## Highlighting

- **The field lays its text out plain and never draws it** (transparent letters): `highlightedLines` draws each line
  alone over it, with its tokens, problems, search matches, and composition (`lineSpans`), lined up by the field's caret
  before the line's first letter (never the line's edge, which Skia leaves short of a right-to-left line's letters) and
  baseline, and only the lines within a viewport-tall step of the scroll, the next, and one above (iOS's bounce
  carries the content lower than the scroll says, and nothing read there redraws it). A keystroke thus
  lays out the whole song once without styles and a few screenfuls of lines with them; a styled layout of the whole song cost
  seconds a letter in a long one (Android draws every line of a layout whatever its clip, the web lost keys' order
  behind such frames). A token whose letters are wider in bold or italic (Hebrew, Arabic, a system font's) keeps that
  style in the field too (`FieldFontStyles`), so the caret stays between the drawn letters (`DrawnLettersTest`). On a
  line of Arabic letters the other tokens are drawn without weight or slant instead (`lineSpans`): Skia shapes its
  spaces and brackets with its letters, so a bold chord moves them, and kept bold in the field the chords of a long
  Arabic or Persian song cost Android most of a second a letter.
- **The drawn lines stay out of Skia's paragraph cache** (`withoutParagraphCache`, `TypedSongCopiesTest`), which keeps
  128 texts whatever their length: a line it takes in between two letters makes it keep the whole song at each. They
  cannot have a font resolver of their own instead (one draws the whole app: `ui/theme`).
- Unreadable directive values (`{time: 5/7}`) are drawn whole in the error colour, and so are the `FieldProblems` handed
  in: the notation engine's messages (the editor's) and the ChordPro problem reader's (`ChordProProblems`: backing lines
  and grids only, never chords over lyrics; a style named is the text's own or a built-in's id; tabs only in the song
  editor, read for the reader's `TabPlayer`, never in the Backing draft), each a range and its reason. Both are read
  after typing rests, off the main thread (`FieldProblems.readChordPro`, `rememberChordProProblems`), and carried over
  to newer text by `problemsIn`.
- **A style's name is underlined** (`STYLE_NAME`), in the value's colour: a style and a grid may share a name, and
  `{x_campfire_style: Riff}` names the first where `{x_campfire_over: Riff}` names the second.
- **A problem's reason shows where a mouse rests on it** (`ProblemHover.kt`, design-system's `HoverTooltip`), musicians'
  wording in every language, the engine's own words after "Notation:". Followed on the main pass, never consumed, so the
  caret and selection work as before. **A finger's way is the caret** (`CaretProblem.kt`): moved into a stretch (a tap,
  an arrow key), never by an edit, it shows the same tooltip, gone once the text changes, the caret leaves, the field
  loses the focus, or the text is dragged.
- **What a backing plays** (`HeardHighlights`, the song editor's Text pane) is drawn behind the letters on the text
  layout (`getPathForRange`), never styled: a style would lay its lines out again on every step. It is read only while
  drawing, so a step redraws the field alone; no colour of the letters changes and a screen reader hears nothing of it.

## Typing brackets

- **A typed `[` or `{` gets its closer** after the caret (`BracketPairing`, tested), one undo step with it, whatever
  follows (the owner's): a chord put inside a word is done once its name is typed. A `[` inside a tune's block gets
  none: ABC's endings (`[1`) and bar lines (`[|`) have no closer. Typed over a one-line selection it wraps it; a closer
  typed before the same closer steps over it; a backspace between an empty pair takes both. Narrowed at the caret,
  since the web reports a typed character as the whole text replaced.

## Pasting a chord sheet

- An edit bringing two non-blank lines or more (a one-line paste looks like a keyboard's committed word) has its chords
  over lyrics converted (headings as sections, no title guessed) unless it lands in a tab, a grid, or delegated
  notation; then the whole song is prettified, caret kept (tested). One undo step with the paste; never the editor's own
  edits; nothing past 50,000 characters.
- A paste with a title of its own into a new song's untouched template replaces the template, on the Visual pane too,
  the template's header lines kept only for what the paste does not declare. One without a title goes in at the caret.
- A change of the whole text into the whole text is first narrowed to what differs: the web reports a typed character
  that way, which would otherwise read as a paste of the song. A paste over the whole text (Select all) cannot be told
  from a keystroke, so it loses the lines it shares with the old text at either end.
