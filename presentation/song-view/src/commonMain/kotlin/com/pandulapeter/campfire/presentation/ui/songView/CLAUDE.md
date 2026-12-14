<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/songView

The song renderer, drawn by song details and in pieces by the editor's Visual pane (`ui/visual`); `model/` builds what it draws, `grid/` places it.

### Rendering

- Tabs are columns of characters that must line up. **Nothing on the page scrolls sideways.**
- **A song has one direction** (`SongLyricsModel.textDirection`), whatever the UI's: the body is laid out in it and
  every lyric line is a paragraph of it, so chords follow one another leftwards in an RTL song. Each chord hangs from
  its character in its run's direction: a Latin word in a Hebrew line has its chord right of its first character, its
  padding closed in by direction marks so the gap opens on that side. The step buttons' inset and the interface's
  sentences keep the screen's direction.
- **Music is always LTR** (chord names, tab, grid, preformatted runs, engraved notation), drawn from the song's start
  edge as one block: in an RTL song a run moves right by the line's width less its widest row over all its slots
  (`runShiftAtLineEnd`, as the PDF's `atLineEnd`), so a run that fills or wraps barely moves and its slots keep their
  columns. Only the drawing moves; sizes and intrinsics are unchanged.
- A chord with a `{chordcolour}`, and a lyrics line's words with a `{textcolour}`, are drawn in it, moved towards black
  or white only as far as reading on the theme's surface needs (`writtenColorOn`); the PDF, a grayscale image, prints
  them black.
- Chords are drawn over the lyrics, not composed. Lyrics under a wider chord are padded with non-breaking spaces; a
  padded line may break only between two chords at a word boundary (no chord pulled back over the one before), and never
  before a chord row's mark (`x4`, `|`), which would lose what it repeats or ends.
- Markup is drawn as spans (a comment's after the transposition); padding moves the ranges with the words and stays
  unformatted.
- Because chords are drawn, a chorded line's content description is its ChordPro form (`[Am]There is a…`), a tab block's
  its lines; an engraved tune's is its title, its chords as the page names them, and its words, never its ABC source,
  led by the heading only where the tune names itself nothing.
- Each run of tab lines is one block, since its columns only line up measured together; so is each verbatim run, always
  preformatted, since a tied ABC line full of dashes would pass for a staff.
- An `abc` run is engraved once its rendering arrives (`ui/notation`), the text until then or if it fails. `SongLyrics`
  is handed its width at rest (`availableWidth`), whose columns tunes are engraved for, so a tune rendered before is
  notation on its first frame and a push hiding the rail engraves once. Headed "Sheet music" (screen and PDF): ABC is
  how it is written, which a reader need not know, and it may hold chords and several voices. It keeps the text's slots,
  one for each line and each 12 characters of every line (`runSlotCount`, more than it is ever engraved as): slot *n*
  draws staff system *n*, the last one the rest, which a column cannot cut; each answers its height for any width at
  once (scaled down in a narrower column until engraved for it); a rendering arriving measures again only the chunks
  that draw a tune (what they draw is part of their `UnitContent`).
- A staff's dashes and bar lines are strokes under its text (`TabStaffGeometry`, tested; the PDF rules the same):
  strings run bar to bar, broken by every other character; a bar joins the strings above and under it that have one in
  its column.
- Tablature is engraved at abc2svg's tab staff sizes, so it reads as one engraving with the sheet music; its monospaced
  columns only say where things go: frets in the lyrics' face's bold tabular figures, centred on their string and
  column; other lines from the column each word starts at, moved right only where it would touch the word before.
  Preformatted runs stay monospaced. A line of chord names in a tab run is drawn as the page's chords.
- **Grids are drawn as bars** (`songLayout/GridBars.kt` reads them from `:libs:chordpro`'s `ChordProGridBars`, the bars
  a backing plays too, and `GridBarLayout` places them for the screen and the PDF alike): a box per bar, a chord's part
  as wide as its beats or its name, `%` and `%%` kept as signs (a file writing one means it), an empty bar the run's
  most common length. Bars stand in the run's columns, and a run too wide breaks every line after the same bar; a row
  starts with a whole box. Chords in the page's chord style and names, colours from the scheme. Read aloud as chords and
  beats (`gridLineDescription`), never bar characters. A drawn bar is the heard one with the same grid environment,
  line, and bar index (`:libs:chordpro`'s `grid/`).
- A paragraph holding only one tab or grid run is headed "Tab" / "Grid" (screen and PDF).
- **A grid's backing** (song details, `LocalGridBacking`): a grid heading that plays a chord
  has a play chip after it, as tall as the heading (`GridBackingControls`, read only mode naming an unlabelled grid
  chevron-less to hold it; no style chip: a part's style is picked on the editor's Visual pane alone, whose heads add
  it, `GridBacking.onStyleSelected`), and the bar heard is lit, read only by the line's drawing (`GridBarProgress`): a
  faint box, the track, filled from its left edge like a progress bar (music is LTR) through its chords by their beats,
  gliding through each beat by its tempo and held at the beat's end until the next is heard (`gridBarFillEndOf`).
- **Where a backing's play chip stands**: a lone unnamed grid row among lyrics has no heading of its own (it would add a
  line per sung line): the section's heading plays it, its pill or its card's title, so a verse charted a row over each
  line plays as one verse; a lyric section sung over a grid is headed so too (`headedBackingPlace`, a `BackingPlace`). A
  section of nothing but grids, two or more of them played, heads each with a row of its own (`headedGrids`,
  `HeadedGridLines`): its label, else the section's name and its place ("Intro 1"), and its play chip; the rows fold
  with the section, and come only with a backing. Its heading then keeps play alone, and only while folded (from its
  first grid). The chips are alike beside every heading; a card's title row is as tall as them (`backingChipHeight`)
  with or without them, its padding the less, so they never change what the song measures.
- Only the section heard shows stop (`GridBacking.playStateOf`, `screens/songDetails`). A section's pill, a chorus
  card's title row, or a grid's heading fills from its start edge with the bars of its play heard (`sectionProgress`,
  `GridBacking.progressOf`), so a folded one can be followed; empty while another plays, it glides as the lit bar's own
  fill does, so a tempo change is never glided past. A sung section drawn again for a recall fills and stops only on
  the drawing of the play heard (`BackingPlace.Sung.occurrence`, `RenderSection.Lines.sungOccurrence`), its others
  waiting their turn; its chip plays from its own play.
- **What the backing has played is dimmed** while it plays (`SongPlayOrder`, `PlayedDimming`): a grid line once the loop
  is past its last bar, a line sung over a grid once its play is over or a later line is followed, a tab or a tune at
  its place once the loop is past its last bar there (never while it is heard), a chunk whose every played line is (its
  heading with it), each faded and read only by its layer. By the loop's order, not the page's: a
  grid line is heard at its first place, a sung line's n-th place at its n-th play, so a part played again is not dimmed
  while that play is ahead. A chunk the backing plays nothing of is skipped, so it is dimmed the moment it is: with the
  played chunk before it, from the first bar where none is. Stopping fades everything back. A part has a layer only
  while it is dimmed or fading (`dimmedBy`), so a page that has played nothing draws none.
- **The page follows the backing once** (`BackingFollower`, from `SongSectionChildren`), never a collector per line:
  each line takes its own light, fill, or dimming from it and reads it only in its drawing, so a page with a backing
  does no work per frame while nothing plays, and a bar heard redraws only the lines it moves between. A line's light
  moves one crossfade at a time, what is heard meanwhile conflated into the last. The editor's Visual pane follows it
  the same way (`ui/visual`), its parts' order of play built of its own blocks (`SongPlayOrder`'s maps).
- **Sung over a grid**: the chord heard is lit behind its name as a grid's bar is (`SungChordLight`, the same
  `GridBarLight`; `GridBacking.heardSung`), and the words sung to it are drawn in its colour over the same light, which
  reads on any theme where the colour alone may not (`SungWordsLight`, from it to the next chord heard, a line's words
  before its first chord the chord's before, a section's first ones lit over the end of the play before it, `ui/backing`;
  in lyrics-only display too, where they are all that is lit), crossfading
  with the chord; none where the section's chords do not match its grid's. A line is named as the backing names it
  (`model.SungLine`). The rows say where each grid line (`SongRows.gridLines`, a recalled chorus's first place) and each
  sung line is drawn (`sungLines`, every play's place), so the page follows the line heard (`BackingHeardLine`,
  `SongRows.pieceOf`).
- **A tab's backing** (`BackingPlace.Tab`): its label's fold row, or the heading of a section holding it alone (an
  intro of a riff, or a paragraph's "Tab"), has a grid's chips (`GridBackingControls`) where one of its bars sounds; its chip plays the song from it unless its file
  leaves it out (`play="false"`), else loops it alone (`SongBackingPlayback.playTab`). The bar heard is lit from bar line to bar
  line, and the frets of the moment heard drawn in the chord colour (`TabMomentLight`, `TabHeard.momentAt`, never one past the beat heard), found in the drawn rows by reading the drawn run as the playback reads the
  written one (`TabDrawnBars`, `TabRunLight`; `tabRunPlacesOf` counts a tab's systems over its runs); a moment the move
  to the reader's strings dropped is not lit. Followed as one more play (`BackingHeardLine.Tab`, `SongRows.tabSystems`).
  A section sung over a tab lights its own chords, as over a grid, and never the tab (`tabHeardOf`).
  A tab looping alone dims nothing and lights no section's words (`TabHeard.isAlone`, `SongPlayOrder.playedTo`,
  `SongGridBacking.sungHeardAt`): its loop counts bars of its own.
- **An ABC tune's notes heard are lit** behind their heads (`LocalTuneNotesHeard`, `rememberTuneNoteLight`, the
  boxes `NotationSystem.notes` moved to the run's text by `withNoteOffsetsMoved`), at its place and under a section sung
  over it, by the beat (`tuneNotesHeardAt`), each piece a blank line parts found by its text and start. Followed as one more play at its place (`BackingHeardLine.Tune`: the bar's
  notes, `SongRows.tunes` placing each note at the slot drawing its system, `tunePlacesOf` over
  `SongNotations.systemNotes`, the last slot for a system past them); sung over, the sung line is followed.
- **A hidden grid is never drawn** (`songLayout/HiddenGrids.kt`; the screen, the PDF), and a section of
  nothing else goes with its heading; the backing reads it from the song as built.
- **A picture** (`SongImageBlock`, `ui/pictures`) answers its height at any width from its header's size, so it is
  placed right before it is decoded; it is fitted to `LocalSongImageRoom`, the page's room less a row gap (a rest shows
  that much of a row), which joins the measurements' keys only in a song holding a picture. Selecting it opens the
  viewer; on song details (`LocalTapsStepSong`) a long press or a right click does, a tap stepping the song.

### The song's chords and scales

- The song starts at its first line: song details draws its chords and scale suggestions in its dock
  (`screens/songDetails/dock`), the PDF its own (`ui/print`). On the page only a `{chord}` draws diagrams,
  where it stands (`model/`).
- Scale suggestions: while chords and Scale suggestions are on; kept in read only mode (a scale sheet writes nothing);
  none for a songbook or a song playing over `MAX_PLAYED_CHORDS` chords.
- How groups are named and which chips they keep (at most four a group, rarities only as the home scale) is pinned by
  `SongScaleGroupsTest`; the home names nothing, since most of the song is played over it, and a chorded part no scale
  holds is still named, with no chips. The chord sheet keeps the full list.
- The PDF prints them as text under the diagrams; its export option starts on, then as last left.

### Folding (keys in `model/`)

- Every section with a header folds, and every tab or grid run in one but a lone unnamed grid row. Saved per song in
  `UserPreferences.foldedSections`, the reader's: never in a setlist, an export, or sync; a rename carries it.
  Performance mode folds nothing (`presentation/CLAUDE.md`).
- A plain paragraph, and the rest of a section a chorus recall cut, get a chevron-only pill, named for screen readers by
  its first lyric. Performance mode folds nothing but draws that pill, so it lays out alike. A chorus has no pill and
  folds from its whole title row.
- **A tap or click on a header folds or unfolds it at once** (`FoldGestures`), and so does a right click, with no menu
  between; on song details the header keeps that tap, so it never steps the song (everywhere else on the song does).
  Where there is no toggle (performance mode, read only mode) the header takes nothing and steps like the rest. Buttons
  inside the song (a missing picture's, the part picker, the cut-song notice) keep their taps; chord names in the lyrics
  have no gesture here (the editor's Visual pane reads where they were drawn, `LyricLinePlacement`). Breadcrumbs (kinds
  only): `Fold: …` and `Picture: …`.
- A fold re-measures only its section, and is staged (`FoldStage`): a fold fades its body out in place first and is
  saved only then (its chevron turns at once), so the page closes the gap with nothing fading; an unfold is saved at
  once and its body fades in once the page has mostly made room (`fadingIn`'s delay). Only opacity is animated: a height
  still animating would be measured halfway.

### Layout (`SongSectionsLayout`)

- **A fold holds the columns in place for 900 ms** before re-centering, or the header just pressed would move and a
  second press miss.
- A song scrolling by itself is an unmeasured single column cut a chunk a line, so its rows name every line
  (`screens/songDetails/autoScroll`); a staff system plays two bars a line, a tune's title none.
- The editor's Visual pane and a songbook (over `MAX_CUT_SECTION_COUNT` sections) keep a plain unmeasured single column,
  neither cut nor narrowed: the search would rerun every pinch frame, and typing would move pieces. They show tempo and time changes
  as lines.
- **Every row shorter than the screen is followed by space down to its bottom**, so a rest shows one row; only where the
  song scrolls anyway, never on the editor's Visual pane.
- **A strip** (turned by column, `grid/`) is laid out as wide as its columns and scrolls sideways: the scroll gives it
  no width, so it is handed the viewport's (`viewportWidth`). Its rows are its column starts from the song's start edge
  (`SongRows.isAcross`).
- **Text measurements are app-wide per style set** (`SongTextMeasurementsHolder`: the last three, main thread only), so
  a song opened after another at one size finds its fragments and chord names measured.
- A continuation piece shows no header. Chorus cards are drawn behind the chunks, one per piece; page dividers are drawn
  by the layout, not composed.
- **Motion**: a single change glides every section, card, and divider from its old place to its new (`SectionGlides`);
  continuous changes (pinch, resize, title row collapse, the dock) follow directly, only a new grid's jump glided.
  **Only places are animated, never sizes** (no `animateBounds`): content is arranged once at its new size, not
  re-wrapped every frame. A card, only a background, is the exception: its size follows on the same glide, measured in
  its own node. One spring for all (`SongMotionSpec`). Controls, diagrams, and scale chips travel to a new row
  arrangement too, except during a pinch. **A tune's first rendering is data arriving**: that pass places everything at
  once, never springing the song during an enter transition.
- **A section is keyed by what it is, not what it shows** (`sectionKeysOf`), so it glides rather than being composed
  afresh; it is followed by its first baseline, so words a chord row grows over glide from where they were. A chunk or
  control coming with any other single change fades in where it lands, once the glide is mostly done.
- **A change of how the song is shown is staged** (`SongChange`, `songDetails/StagedSongFrame.kt`; read only mode too,
  its fold chevrons leaving and arriving and its unfolded sections held until the page moves): what it takes away fades
  out while the page is held, then the new page glides, then what it brings fades in.
- Each section is a traversal group indexed in song order, or screen readers read across the columns.
