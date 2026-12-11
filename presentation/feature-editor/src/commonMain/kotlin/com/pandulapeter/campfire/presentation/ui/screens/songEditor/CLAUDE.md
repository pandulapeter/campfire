<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/songEditor

The raw ChordPro editor. **Nothing but Save ever writes the file**: the menus' sheets, transposition, Prettify, Replace,
and revert all edit the field (one undo step each).

## App bar

- **The title opens the About the song sheet over the draft**, as song details' does (`appBarTitleTouchTarget`, a
  chevron after it, no ripple, a press dimming it), the 48dp bar's target reaching only its own height.
- Title row: undo/redo, Save, overflow menu; Close rather than Back. Ctrl / Cmd + Z, Shift + Z, and Y step the field's
  history from anywhere in the editor, not only from the focused field (`EditorShortcuts.kt`). The control row holds the
  transposition stepper and Text / Visual / Preview, the two controls that do not write at the caret, so they stay when
  the rest folds.
- **One pane at a time, in every window**: no Split, since Visual shows the song taking shape as it is edited. The
  editor opens on Text or Visual, whichever was last picked, Visual until a pick (`UserPreferences.isEditorVisualShown`,
  the device's; Preview is never remembered), so the song menu has one Edit song file. **Opened from song details**,
  the caret is at the start of the line read there (`SongEditor.startLine`): Text scrolls it into view without focusing
  the field (no keyboard over a song opened to look at), Visual jumps to its part; each once (`EditorField`). After a
  Save, leaving takes song details to the caret's line (`songDetails`); unsaved or discarded, nothing moves. Visual is offered whatever the
  Backing tracks switch says (the owner's), the backing hidden from it while the switch is off. The pane choice is drawn
  whenever the row is, so the stepper is never alone; where its labels would not fit whole beside the stepper, at their
  full size and ending clear of the edge (360dp, the Text pane's toggle beside them), it takes a line of its own under
  it.
- Where the keyboard leaves under 240dp the control row animates away and its Shortcuts chevron moves into the title
  row; only visibility follows the keyboard, so the user's pane comes back.
- Keyboard up in a short window: 48dp title row, lines 18sp apart at unchanged letter size, and on Android the status
  bar hidden.
- Menu: Find and Find and replace first (promoted to buttons where the bar keeps the title 160dp wide); About the song
  over the draft in every pane; Prettify; the directives reference; Preferences on the Backing page, with the Backing
  tracks on (the count-in and mixer the panes play by); Revert last, behind a confirmation so it can't be mistapped next
  to Save, done through the field's editing so it is undoable. No Export or Delete: those belong to the list and the
  viewer.
- Sheets from the menu or the About the song sheet the title opens edit a snapshot of the draft, applied as field edits.
  They stay up when the file leaves the library, since the draft remains.

## Notation

**The field is in the reader's notation, the file always in standard** (tested). Under a numbering the field is in
letters and only the preview numbers: correcting a `{key}` would otherwise move every chord at Save, and a half-typed
key leaves numbers nothing to count from.

- Tab string names and a placed row of bracketed chords convert with the chords, columns kept; a file opened and saved
  unedited is byte-for-byte unchanged.
- Field-vs-file comparisons (unsaved state, draft reopened) are made in the field's notation; the stored draft is in the
  file's, so it survives a notation change.
- A chord typed in an alternative spelling is saved one way, and the save brings the field to what was written.
- Transposition converts to standard, transposes, and converts back. Settings cannot change the notation under an open
  editor, since selecting a top level screen clears the stack.

## Transposition, caret, and undo

- The stepper rewrites the file text: no amount or reset; it shows the song's key, else the key its chords are in as a
  `{key}` would name it (`rememberStepperKey`, off the main thread), or `?` (a `{key}` naming no key too). Anything it
  can move (a chord, a tune, a `{key}`) enables it; an `abc` tune moves through a `%%transpose` line it writes, updates,
  or removes.
- Every whole-text rewrite (transposition, Prettify, sheet edits, save respelling, file-follow) keeps the caret and
  selection next to their text. A revert keeps the offset.
- Over 50,000 characters, a whole-document rewrite (transposition, revert, Replace all of several matches) clears the
  undo history first, since each is recorded as the whole text twice.

## Pasting a chord sheet

- A pasted chord sheet is converted by the field itself (`ui/chordProField`).
- **Chords above the lyrics** (`ChordLinesAboveBanner`): bracketed chords typed on a line of their own, spaced out over
  a lyric (`:libs:chordpro`'s `ChordProChordLinesAbove`), bring a card under the bar, laid out as Use the whole page's,
  whose action sets them into the lyric lines (one undo step) and whose close button keeps them for this editor; the
  menu's Prettify moves them too, so a closed card is never the only way. Asked, never done (not after a paste either):
  an indented row of chords may be an instrumental bar. The card does not look past 50,000 characters.

## The field and panes

- The field is `:presentation:song-view`'s `ChordProTextField` (`ui/chordProField`, whose `CLAUDE.md` holds its rules).
- Both panes run under the navigation bar and fade out over it (`fadingOverNavigationBar`).
- The preview lays out against a height ignoring the keyboard, so sliding it moves neither pane's composition nor the
  columns.
- Scroll states live next to the `TextFieldState`, not in the panes, which are recomposed from scratch when the panes
  change places. The panes are `weight(1f)`, not `fillMaxSize()`, or a long song overflows instead of scrolling.
- Ctrl / Cmd + S is heard by the whole editor, which takes focus on open and whenever panes change, except that a field
  being typed in keeps focus across a change that still shows it (rotation).
- Insertion rows leave whenever the field is not shown (Preview, Visual).
- An editor opened on a selection (a shared song's filled-in title) focuses the field, asks for the keyboard, and
  scrolls to the selection once the keyboard has settled, so the first key typed replaces it.
- **Bold, Italic, and Underline toggle** (tested): tags around or at the ends of the selection that set the style in any
  spelling are taken off (a span only loses what sets it), else `<b>`, `<i>`, or `<u>` wraps it, line by line, since
  markup is read within one. Only where the parser reads markup (a lyric line, a comment's value); a tab, grid,
  delegated, other directive, Campfire 3 heading (`{c: Verse 1}` with no environment open), or `#` line is left alone.
- **What abc2svg and the ChordPro problem reader find is drawn in the error colour** (`rememberFieldProblems`), half a
  second after typing stops: each tune engraved for its messages apart from the preview (whose tune is the reader's), so
  positions are the text's; marks follow later edits, those inside one dropped until the next check. The page is
  `AbcRenderer.TEXT_LINE_WIDTH` wide, so only the text breaks lines.

## Visual (`backing/`)

- The Backing screen's workbench (`:presentation:song-view`'s `ui/workbench`) over the field's own text (its key, capo,
  tempo, and time signature being the About the song sheet's Song defaults, from the title, edited nowhere on the pane):
  Styles (a chip for each of the song's styles, then New style), and Chart, always shown whole, no Text view and no
  undo of its own. **A song's styles are picked and edited here alone**, song details and the Preview only playing them
  (`ui/songBacking`, `EditorStyleSheets`): a Styles chip opens the style sheet on its style (its steps, swing,
  Reset, rename, Remove, and the song's other styles), a part's style chip the song's styles, each read from and
  written into the field (`EditorStyleWrites`: a pick at once, the style sheet as it closes, one undo step each;
  nothing while paused, the field being the draft). Each edit is written into the field as the stretch that changed,
  keeping the caret and, in a long song, the history (`EditorBackingField`, `replaceChanged`), so the bar's Undo, Save,
  and the unsaved question are the editor's; a run of one control's edits (the tempo's slider) is one undo step. A
  style made in the song, from a starting point too, is written in full; a built-in the song already names by its id
  stays so while unchanged (`ui/backing`).
- **From `WindowSize.EXPANDED` the side panel is the style sheet** (`SongStylePanel`, `ui/workbench`): no style sheet
  opens over the pane (`SongBackingControls.inPlace`), a part's style chip shows its style in the panel as its
  styles' sheet opens, a row's pencil shows its own, and each edit is the pane's session's, an undo step of the field
  at once.
- **Nothing is pinned at its top** (no transport, click, or menu; song details has the click): its play and stop is the
  editor's one floating button (below). Save style as new… (the style kept as a library style, the song untouched) is
  the style sheet's header's and the side panel's title's, Ctrl / Cmd + Shift + S the panel's style's while the pane
  is shown (none under a sheet); no New style, which would replace the song's style, only Remove taking one out. The
  sections unmoved, and no key pill of the chart's, the control row's stepper being the song's key, never shown twice.
  The retired Edit backing's address opens the editor on Visual (`SongEditor.startsOnBacking`, not remembered as the
  player's pick).
- The chart is the song drawn and edited in place (`ui/visual`'s rules): its sections with their lines and chords, its
  grids as the chord lane's. Its Edit on Text (`EditOnText.kt`) switches to Text with the caret at the line named (the
  draft's, counted from the end, since a built-in style named by id is a copy in the draft's header: `fieldLineOf`),
  typing at once (`EditorFocus.typesWhenFieldShown`). A song with chords and no grid is offered **Add backing to every
  section** at the head of its chart, a line and a button (`SuggestionRow`, `isAddBackingOfferedFor`, tested), never
  done by itself: the player came to edit the song. It gives every lyric section holding chords that plays nothing its
  backing as each part's own Add backing does (`ui/visual`), one undo step (`withBackingAddedEverywhere`, each grid
  labelled as the pane heads its part, `addedBackingLabelsOf`). Opened from the Tempo sheet's offer
  (`SongEditor.addsBacking`, which implies Visual and is never in the address, `BrowserRoutes.validate` clearing it) it
  is done once the draft has its first text, the player's own request (`EditorBacking.takeAddBackingRequest`, held in a
  `rememberSaveable`), nothing where the text has nothing to back. The offer stays until the song has a grid.
  Breadcrumbs: the pane picked, the offer shown (once per editor), the request, and what Add backing wrote
  (`ui/visual`'s).
- **With the Backing tracks off** (`isBackingShown`) the pane is the chart alone, the song's own editing: no play
  button, style, tempo, or Chart heading, no Add backing, no keys handed to the controller (nothing can play, so
  nothing is lit), and in the chart none of the backing (`ui/visual`'s rules). Only hidden: the file is the same
  whichever way the switch stands.

## Preview

- **Shows the text as written**: none of the reader's transposition (the file's own `{transpose}` applies), and it
  ignores the Chords and Metronome switches.
- **Plays the song's backing as song details does** (Backing tracks on, `rememberEditorGridBacking`): each section's
  heading has its play chip (the song from there, played once, its own capo and tempo), its styles being the Visual
  pane's to pick. The text size preference reaches the preview but not the field (source; scaling would break tab
  columns).
- Typing in a tune keeps its staff until the new one is engraved, so the sections under it hold still.

## Playing the backing in every pane

- **One play and stop over all three panes** (`EditorPlayFab` over `BackingPlayFab`, `EditorPaneArea`), so it stays put
  as they change places (gliding beside the Visual pane's side panel in a wide window, `songColumnEndRoom`), there from
  the first frame, over the navigation bar and the keyboard, while the Backing tracks are on; each pane's song keeps
  `BACKING_PLAY_FAB_ROOM` clear at its bottom (the field inside its scrolling). While anything plays, wherever it was
  started, it stops it; else the Preview plays the song from its first bar as song details does, Text and Visual the
  pane's loop. Space presses it in the Preview while nothing is typed, M on Visual, nothing on Text.
- **Whatever plays goes on as the panes change places** and stops only as the editor closes or the Backing tracks are
  switched off (`FollowFieldAndStopWithEditor`), or a style sheet opens; never carried into song details, which plays
  the saved file at the reader's own pitch and tempo. The loop follows the field in every pane, typing on Text once it
  rests (`BackingDraft.TYPING_REST_MILLIS`, so a half-typed chord is never heard), an undo, a redo, or a press of play
  at once. A song played from the Preview's chips plays the text it had as the Preview was left.
- **Every pane shows what is heard, whichever started it**: the Visual pane reads the player itself; the Preview takes
  what song details' playback does not name for the panes' draft (`rememberGridBacking`'s `isPlayedElsewhere`, a style
  looped alone counted in the song's bars), its chips' stop stopping it too. Text lights as the Backing screen's Text
  view does (`SongTextPlayhead`): the grid bar heard at its own place, the song's style's steps, and the lyric line
  sung over a grid, read off the main thread only while the backing plays, nothing while typing has not rested. What
  plays is read from the field in the standard notation (`EditorBackingField.standardTextOf`), the ranges from the
  field's own, so every notation lights alike (tested in each).

## Unsaved text and the draft

- An untouched field follows its file (`ui/state/songText/CLAUDE.md`). Every way out goes through
  `Navigator.navigateBack`, which asks save / discard / cancel; the draft lives in the view model because that dialog
  saves it.
- **The dialog's Save leaves only after the write succeeded**: until then the editor holds the only copy, so a failed
  write keeps the editor (and a closing desktop window) open.
- A draft reopened on launch is unsaved like any other (update gate, way out, web `beforeunload`). An editor composed in
  a restored process waits for draft recovery, so a long document gets its text from the draft, not the file.
- A failed first read shows the details screen's failed state (Retry, Close).

## Pictures (`state/editor/EditorImages`)

- The Image button (never in read only mode; Ctrl / Cmd + Shift + I while the field shows, not on the web) asks Photos
  or Files in a popup where there is a photo library (`EditorImagePick`); the keys unfold the Shortcuts and open that
  same popup, the button scrolling itself into view. It keeps what it picks as draft pictures, off the library, and
  inserts their directives at the caret as one undo step (`ImageLines.kt`, tested); a pick the editor closed under keeps
  nothing.
- The text's names are held from the pruning a beat after typing pauses, once draft recovery is over. Save moves the
  draft pictures the text names into the library and writes the song under one pruning hold, renames applied
  (`SaveWithDraftImagesUseCase`). The draft shelf is emptied once no editor is left and nothing is unsaved, not at Save,
  so an undo after it still finds its picture; a launch keeps only what the stored draft names.

## A new song from a pasted or shared text

- Opened on `NEW_SONG_FILE_NAME`, which no file has: nothing read, written, or synced before Save. A missing title and
  artist come from the share's page title (`ui/state/importing`), else localized placeholders, the title selected. Its
  draft goes to disk at once (it is then the only copy of an iOS share).
- Always unsaved, so Close asks; Discard leaves nothing behind. **Save needs a title** (a kept placeholder is one);
  Revert is off.
- **Use the whole page** (`WholePageBanner`, `state/editor/WholePageOffer`): a page the import cropped opens with a card
  under the bar (`WarningCard`'s colors, edged like the field's text, one button row tall, its gaps gone while typing in
  a short window), there from the first frame, whose action puts the whole page's conversion in the field (one undo
  step) and whose close button dismisses it; either, or any change of the text, takes it away for good, animated.
  Nothing of it is kept past the process.
