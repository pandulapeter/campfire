<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/visual

The song editor's Visual pane's song, drawn as sung and edited in place (`VisualSong`), wired to the draft by the
workbench's `VisualSongHost`.

- **The parts are the song's blocks in the order written** (`ChordProSongBlocks`, `ui/chart`'s `SongPart`): a block of
  grids is drawn as the chord lane's sections (one holding lyrics too as its grids, its words left to Text), any other
  as a head over what it holds (`SongBlock.contents`; its lead, a note or picture standing before it, drawn above its
  head and moving with it, `PartLead`, and the song's tail under the last part, `PartTail`; a section's own sung-over and style lines are its head's, never
  shown as other content). A head's pencil follows its pill, and the rows without one (a suggestion, other content) are
  at most `PART_HEAD_MAX_WIDTH` wide. A head's title (`visualPartTitleOf`): a section's name, else its place ("Section
  2", never its first words); a recall "Chorus (repeated)"; an unlabelled tab, notation, picture, or text block what it
  is. With grids it also says what it is sung over, its times, and its style. A part whose start line names an
  instrument (`{start_of_verse-guitar}`) is named for it ("Verse 1 · Guitar", `ui/players`' `instrumentWrittenFor`),
  and so are a grid (`ui/chart`'s `sectionTitleOf`) and a comment written for one, above its words; a negated or
  unknown selector names nothing.
- **What a part holds** is drawn in order: lines; comments with `SongComment`'s look (`VisualComment`), pressed to
  change or remove in a one-field sheet (`VisualNoteSheet`: Save in the header, Remove at its start; under the field its
  look, the Comment menu's three as chips (`NoteStyleChips`, `withCommentStyled`: a short name stays short, a
  `{highlight}` stays as written until one is picked), a written one's Who it’s for, both written at once, and its Move up
  and Move down (`withCommentMoved`: past one line or item at a time, out of a part into the space before the next and
  into it, the sheet staying on it; `Visual note moved`); anything else
  (tab, notation, picture, chord grid, other lines, a recall) a quiet row (`VisualOtherContent`) whose **Edit in Text**
  (`LocalEditOnText`, the editor's) switches to Text with the caret at its first written line. A tab written for one
  instrument is named by it ("Tab · Guitar"), and two written back to back for different ones are two rows. A tab's or
  tune's selector names the instrument its music is written for, so it is changed on Text, never picked on its row.
  A row with no drawing (other lines, a `#` source comment, a chord grid, a LilyPond or SVG block) shows its first
  three lines as written, in the monospace font (`WrittenLines`, `VisualDrawnContents.writtenOf`); a `{start_of_textblock}`'s
  prose is drawn as the song view draws it.
- **Tabs, `abc` tunes, and `{image}` pictures are drawn under their row** (`VisualDrawnContent`), by song details' own
  song view (`SongLyrics`, one column, no heading: the row names it), as wide as the row, read only: each run's lines as
  a small song of their own (an `abc` block's start and end around them, the song's `{title}` above for a tune named
  the same, `visualDrawnContentsOf`), built in place from the draft when they change, the tune engraved off the main
  thread. As on song details, for the reader's instrument (`LocalVisualContentDrawing`, the editor's): tabs moved to
  it, and of tabs and tunes written for some instruments only the ones song details keeps
  (`ChordProConditionals.holds`); the others stay rows, named as ever. Nothing is transposed, as nothing on the pane is.
  A tab's row has song details' chips (`GridBackingControls`: play, the song from it or the tab alone, and its style),
  its drawing lit as heard (`drawnTabBackingOf`, only for a run starting its tab, whose systems are the tab's own):
  the chart's row of a tab, never its bars again in lane form, since the tab is drawn under it and no note is edited.
  A tune's row is named by it ("Tune · Amazing Grace", `VisualDrawnContents.tuneOf`: its section's label, else its
  first `T:`) and has the same chips (`BackingPlace.Tune`), its style chip writing the style line of its block.
  LilyPond, SVG, and grids among the words stay rows (the song view shows their source); so does all of it on the
  Backing screen, which provides no drawing.
- **Every part moves whole** (handle, long press on its name, or its sheet), the `{tempo}` and `{time}` before it too.
- **The pane's rhythm is the song view's**: a part's head stands a section's gap (`SECTION_GAP`) below whatever comes
  before it (lines, a grid's bars, a comment, a quiet row) and a header's gap (`HEADER_GAP`) above its content, as
  `SectionHead` lays it out; Add section stands a section's gap below the last part.
- **Which parts share a grid's bars is said in words, never by color**: a part played over a grid names it ("Played over
  the bars of Verse"), and a hidden grid names the parts played over it ("Heard under Verse 1, Verse 2",
  `SongChartParts.sungOver`, joined by `joinIsolated`); a tab or a tune does the same, its part's head saying "Heard under"
  whenever the backing is shown (`PlayedOverItems`, the tune found by its name). **Each name is a link to that part** (`ui/chart`'s `HeadNote`,
  `HeadNoteText`, `PartJumps`): primary and underlined, a button of its own the name's shape, keyboard-focusable, read
  as "Go to Verse 1"; it moves the page as a pedal's step does (`pedalStepMillisOf`) until the part's head is at the
  top, which the backing follow takes as the reader's own scroll. On arrival the part flashes a tint behind it (primary,
  faint, rounded; the motion scheme's fast effects in, a short hold, slow effects out, about 700 ms), so that the eye
  finds where it landed; the app has no reduced motion setting to follow. A hidden grid is drawn whenever a link to it
  is (both need the backing), so a link never has to reveal one. Breadcrumbs: `Visual link followed: grid` / `part`,
  `Visual link not followed: <kind> not on the page`.
- **Every part the backing plays has song details' controls after its pencil** (`ui/chart`'s `SectionHeadControls` over
  `GridBackingControls`, with the backing; a grid, a lyric section played over one), on the pencil's own line (never
  after the head's widest line, a note or the timing) a chip's gap from its icon, drawn into the pencil's touch target,
  whose room past the icon would read as a gap between two groups (the pencil is the side panel's style pencil,
  `ui/chart`'s `EditPencil`, a compact ripple round a small icon): the play button, playing the song from its first bar
  on the pane's own session (`ui/workbench`'s `VisualSectionPlay`, `BackingSession.playFrom`) or moving there where it
  plays, and the chip naming the style the part plays (outlined alike whether the part names it or plays the song's),
  which opens the sheet of the song's styles for it (`LocalSongStyleOpener`, `ui/songBacking`: the one place a part's
  style is picked), so which part plays which style is read off the page and its style is two presses away; no grey
  style line on the Visual pane's heads, a hidden grid's style being named by the chips of the parts played over it,
  and no style pill in a part's sheet. A hidden grid has the play button alone. In a window under 600 dp they take a
  line of their own under the pill, so that the name is not cut short. It all stops with the pane.
- **What a lyric section is played over is a note under its head**, as a grid's head names the parts heard under it
  (`ui/chart`'s `HeadNote`): "Played over Intro", the grid's name a link to it, while the play and style chips on the
  head's line say only how it plays, so the bars and their style never stand in each other's place. **Add backing**
  stands in the note's place on a lyric section holding chords that plays nothing (`canBeGivenBacking`: no recall,
  which plays its chorus's; nothing with the backing hidden), with no "No backing" beside it: an outlined chip like the
  style chip, a plus and "Add backing", read as "Add backing to Verse 1" (`songView`'s `AddBackingChip`, `SectionHead`'s
  `noteAction`). As backing lands it crossfades into the note naming the bars, the play and style chips
  travelling in. A tap gives the part backing, one undo step (`ui/workbench`'s `AddedBacking.kt`,
  `:libs:chordpro`'s `ChordProAddedBacking`): over a grid already holding its chords, else a hidden grid of them made
  for it (named first in `ui/chart`'s `NewBarsNameSheet`, offering the part's name, numbered where it would bind another), which every other part
  of the same chords playing nothing is played over too. Bars the song holds that its chords match or come close to
  (`offeredBarsOf`): one matching is taken at once; otherwise a dropdown (`ui/chart`'s `AddBackingMenu`), said once per
  group: under "Bars with this part’s chords" their names in primary, New bars only where none match (it would play
  the matching bars anyway), then past a divider "Bars with similar chords", plain, each saying how many chords
  differ. So a part reuses the bars the song plays it over rather than copying them or taking an intro a few chords
  off. No sheet opens, nothing plays, and the part holds still on the screen as the grid comes in above it (`PartJumps.holdStill`). The part's sheet offers the
  same. Breadcrumbs: `Visual backing added: new bars` / `shared bars` with the parts played over them, `bars the song
  holds`, `Visual backing not added: <reason>`.
- **The backing is followed as song details follows it** (`songView`'s `BackingFollower`, provided by `VisualSongHost`
  over `visualGridBackingOf`), however it was started: the part heard shows stop and its pill fills, the chord and the
  words heard are lit, and what was played is dimmed by song details' rules (`visualPlayOrderOf`: a part, or a line sung
  while its part has lines ahead). A grid's bars are the chord lane's, lit and dimmed by the lane (`ui/chart`). The page
  keeps the grid section or the line heard in view (`ui/chart`'s `VisualBackingFollow`, brought in as it starts),
  suspended by the reader's own scroll until another part is heard, and never while a line is typed into. A part played
  over a grid is followed by its lines alone: the grid's bars, written elsewhere (a hidden grid's lit and filling under
  it), never pull the page to them; a grid is followed only where it plays at its own place (`ChordLane.isFollowedAt`).
- **A part's sheet** (`VisualSectionSheet`, nothing to save): for a lyric section its name (`VisualSectionNames`: the
  label typed into `ui/chart`'s `SectionNameField`, its placeholder the kind's name; the kinds' chips under it set the
  environment, clearing a label that only repeats a kind, so the song view names it in the reader's language; every part
  keeping what it plays), Repeat for a chorus, Add
  section below, Who it’s for (`VisualPartPlayers`, the Shortcuts' choices, only where its own start line takes a
  selector), Merge with the one above (where `withBlockMerged` can), Use chords of… (lyric sections holding chords,
  its own kind first), and what plays under it (`ui/chart`'s `SungSectionContent`); for every part Duplicate, Move up,
  Move down, and Remove in the header while another part is left. A recall or any other part gets those four only. A
  part removed or merged is drawn as it was, title too, inert, until the sheet has slid out.
- **Add section** stands at the song's end (`AddPartButtons`): the kinds, Other…, and Repeat chorus where a chorus is
  written out (`LyricSectionKindMenu`), an empty section typed into at once; **Add** beside it (`AddMenu`, `PartAddition`)
  ends the song with a note (its sheet first), a tab (the Shortcuts' empty staff for the instrument the pane reads tabs
  on), or sheet music (the Shortcuts' `abc` header), after anything following the last part; a lyric part's sheet has
  the same Add beside Add section below, writing right after the part; with the backing, **Add
  bars** adds a grid, a menu of names of its own, so it stays a button beside Add.
  In the editor the Shortcuts' **Who it’s for** button ends the row (`LocalWritingFor`): a section, grid, or note the
  pane adds (here, a sheet's Add section below, a line's Note) is written for its instrument where its start takes a
  selector (`ChordProConditionals.withSelectorOnAdded`); a split, a recall, and Add backing are not.
- **Lines are drawn as the song view draws them** (`SongLineWithChords`), the chord heard lit; a chordless line keeps a
  chord row's room; a chord row's marks are typed on Text.
- **A line's words selected are typed into in place** (`VisualLineEditing`, one line at a time): the line becomes
  `SongLineWithChords`' field, laid out as drawn, a quiet container drawn behind it (`typedLineBackdrop`, moving
  nothing), kept above the touch keyboard. Each chord stays over its letters (`ChordProLyricWords`); brackets and a zero
  width space typed are left out. Enter splits the line; Backspace at the start (a zero width space before the words,
  `VisualLineFieldState`) joins it to the lyric line above in its part, or takes out the stanza gap above. Under it
  stand its actions (`TypedLineActions`, pills taking no focus): Chord at the caret (also Ctrl / Cmd + K), Note (a
  comment after the line, `withCommentAdded`), Move up and Move down (arrows, also Ctrl / Cmd + Shift + Up and Down;
  `withLineMoved`: past the line beside it, across a stanza gap, at a part's edge into the nearest part typed into, a
  stanza left empty taking its gap; enabled where a line typed into stands that way), Delete line (typing going on
  above, else below), and New section from here (`withBlockSplit`, not on a part's first line; Ctrl / Cmd + Enter cuts
  it into the part's own kind, a paragraph's into a verse). Moving and cutting go on typing in the line, at the caret.
  Joining is the part sheet's Merge with the one above. No right-click menu.
- **Keys and screen readers**: Up or Down on a field's first or last row goes on typing in the line above or below
  (`typedLinesOf`, across stanza gaps and parts). A line not typed into is one node (`lyricLineSemantics`): its press
  "Edit words", its actions Add chord and, per chord, Change, Remove, and Move left / right by a word. A press that only
  stops the page's fling does nothing (`LocalIsPageScrolling`).
- **An empty line exists only on the screen** (`VisualLineEditing.pending`): a blank line would end a paragraph. Add
  line, Enter at the end of a line's words (at their start: before it), and a part with no line ("Type the words",
  `EmptyPartLine`) start one; its first character writes it (`withLinesAdded`). Enter on it, or typing ending, drops it.
  A line emptied of words and chords leaves the text and is pending at its place; a paragraph's only line takes the
  paragraph, and typing ends. The pending line and the line it is written as (or a line emptied and the pending line it
  leaves) are one field in one place of the composition (`PartRows`, keyed by the typing session), so the text input
  session goes on and a touch keyboard keeps the word or syllable it is composing. Typing ends at a press outside the
  line, Escape, or the touch keyboard put away, the focus going back to the editor (`LocalTypingEndFocus`). A change
  from elsewhere that moves the text's lines, or puts another line where the one typed into was (an undo of a part
  moved), ends the typing, a line being named by its index (`OutsideLineMoves`); one of that line's words alone it
  follows.
- **Lines pasted** into a line (two with words or more) are read as Text reads a paste, one undo step, typing ending
  (`workbench/PastedLyrics.kt`; ChordPro kept as written): sections or directives of its own go after the part, a part
  holding nothing (no comment or tab either) going; else the first stanza after the line, each further one a verse after
  the part. A song with no line offers **Paste lyrics** under its first empty part (`pasteTargetOf`). Either paste is
  first cropped to its song by the page model (`CropPastedLyricsUseCase` through `LocalPastedLyricsCrop`: a page's
  clutter and the lines heading the song with its title and artist left out, ChordPro and a paste with no song found
  kept whole), so it lands a moment after it is made.
- **A line's gestures are one detector** (`lyricLineGestures`): a tap and a drag never both take a press, and a press
  moved more up or down than sideways is the page's scroll; places are read from the drawing (`LyricLinePlacement`).
  - **A chord selected** opens its sheet (`LyricChordSheet`: `ui/chart`'s `ChordPicker`, Remove), a pick written at
    once, its line kept above the sheet (`PickedChordPlace`); a place a chord is being added at is marked "+".
  - **A place on the chord row selected** opens Add chord over the character under it, written before it, after any
    chord already there (`ChordProLyricChords`).
  - **A chord dragged sideways** follows the finger on a chip and lands where its first character then stands. An
    annotation or a chord row's mark is neither picked nor dragged.
- **Every edit is one undo step of the editor's field**, written into the draft's text as it is when it runs; a part is
  named by its place among the blocks, a chord by its line and bracket. A draft moved from outside the pane
  (`BackingSession.moves`) closes the part's, chord's, and note's sheets (`OpenedLyricSheets`). A run of typing is one
  step (`TypingRun`).
- **With the Backing tracks off** (`isBackingShown`) only the song's own editing stays: no suggestions, Add bars, or
  anything of styles, a grid's timing, or backing on heads and sheets; a lyric part's sheet keeps its tempo and time
  signature (`PartTimingControls`, over `ChordProBlockTimings`, the grid sheet's controls), which the dock and the
  metronome read without the backing too (breadcrumbs `Visual section tempo set` / `reset`, `time signature set`). A grid hidden from the song is not drawn
  (`shownBlocksOf`): a part moved over one passes it (`blockOffsetOf`), so the text keeps the order shown.
- Breadcrumbs, never words or chord names: `Visual section renamed` (`: typed`, once per sheet) / `players set: <instrument>` / `duplicated` / `repeated` / `moved` / `dragged` /
  `removed` / `added` / `inserted` / `merged`, `Visual chorus repeated`, `Visual chords copied`, `Visual chord picked` /
  `added` (each `: suggested`, `: typed`) / `moved` / `removed` (also by a screen reader's action), `Visual line added`,
  `Visual line edited` (once per line typed into) / `split`, `Visual line removed` (`: emptied`), `Visual line moved` /
  `not moved: nowhere to go`, `Visual section split`, `Visual lines joined`, `Visual lyrics pasted` (`: converted`,
  `: ChordPro`) / `not pasted: nothing to paste` / `refused`, `Visual note edited` / `styled: <look>` / `removed` / `added: <look>` / `players set: <instrument>`,
  `Visual edit on Text: <kind>`, `Visual part's backing played` / `stopped`.
