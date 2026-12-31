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

The song renderer, drawn by song details and in pieces by the editor's Visual pane (`ui/visual`); `model/` builds what
it draws, `grid/` places it.

### Rendering

- Tabs are columns of characters that must line up. **Nothing on the page scrolls sideways.**
- **A song has one direction**, whatever the UI's: the body is laid out in it and every lyric line is a paragraph of
  it, so chords follow one another leftwards in an RTL song. Each chord hangs from its character in its run's
  direction. The step buttons' inset and the interface's sentences keep the screen's direction.
- **Music is always LTR** (chord names, tab, grid, preformatted runs, engraved notation), drawn from the song's start
  edge as one block: in an RTL song a run moves right by the line's width less its widest row over all its slots (as
  the PDF's `atLineEnd`), so its slots keep their columns. Only the drawing moves; sizes and intrinsics are unchanged.
- A `{chordcolour}` or `{textcolour}` is moved towards black or white only as far as reading on the theme's surface
  needs; the PDF prints them black.
- Chords are drawn over the lyrics, not composed. Lyrics under a wider chord are padded with non-breaking spaces; a
  padded line may break only between two chords at a word boundary, and never before a chord row's mark (`x4`, `|`),
  which would lose what it repeats or ends, between words a chord's name reaches over, which would cut the name off at
  the column's edge, or before a chord without words of its own, which would stand over an empty row. Markup spans move with the words; padding stays unformatted.
- **The rows a line goes on in are set in** (`CONTINUATION_INDENT`), their chords with them, or a line broken by its
  column reads as two of the song's: one measure for the page and the audience screen, no preference. Only lyrics:
  tabs, grids, and preformatted runs keep their columns. Never the PDF (`ui/print`).
- **Chords written inline** (`LocalChordsInline`) are text among the words, never broken between two
  rows and isolated in a right-to-left line; the light on a chord is then that on the words it stands before.
- **A background behind each chord** (`LocalChordBackgrounds`) hangs into the room around its name: a name never moves off
  its syllable or the keyline for it, only chords that would touch move their words, and no line grows taller. The chord
  a backing plays is turned inside out (its name in the color, outlined, on the light its words stand on), since a light
  behind a solid background would not show and a lighter fill could be another song's `{chordcolour}`. Whatever is drawn
  in the chords' color has one, wherever the song names it: `[N.C.]`, rows without lyrics, grids, tabs, and sheet music
  included; annotations, row marks (a tab's too), a strum's arrows, and diagrams, which are no names over music, have
  none. Inline it stands in for the brackets; over a tune, touching ones are cut back, never the music respaced.
- Because chords are drawn, a chorded line's content description is its ChordPro form (`[Am]There is a…`); an engraved
  tune's is its title, its chords, and its words, never its ABC source.
- Each run of tab lines is one block, since its columns only line up measured together; so is each verbatim run, always
  preformatted, since a tied ABC line full of dashes would pass for a staff.
- **An `abc` run** is headed "Sheet music" (screen and PDF): ABC is how it is written, which a reader need not know.
  `SongLyrics` is handed its width at rest, so a tune rendered before is notation on its first frame and a push hiding
  the rail engraves once. It keeps the text's slots (more than it is ever engraved as): slot *n* draws staff system
  *n*, the last one the rest, which a column cannot cut; each answers its height for any width at once, and a rendering
  arriving measures again only the chunks that draw a tune.
- A staff's dashes and bar lines are strokes under its text (the PDF rules the same). Tablature is engraved at
  abc2svg's tab staff sizes, so it reads as one engraving with the sheet music. Preformatted runs stay monospaced.
- **Grids are drawn as bars**, for the screen and the PDF alike, from the bars a backing plays: `%` and `%%` kept as
  signs (a file writing one means it); every bar of a run is as wide as its widest, whatever rows that costs (the
  owner's: a wider bar reads as a longer one), and a run too wide breaks every line after the same bar. Read aloud as chords and
  beats, never bar characters. A drawn bar is the heard one with the same grid environment, line, and bar index.
- **A hidden grid is never drawn** (screen and PDF), and a section of nothing else goes with its heading; the backing
  reads it from the song as built.
- **A picture** answers its height at any width from its header's size, so it is placed before it is decoded; its room
  joins the measurements' keys only in a song holding a picture. On song details a long press or a right click opens
  the viewer, a tap stepping the song; a drawing the song writes out opens none, being drawn in the text's color.
- **A picture within a line** is room in the drawn text alone (`songLayout/PictureRooms`), as the chords' padding is:
  the line's own positions, which strokes, chords, and edits are kept by, never count it. One that cannot be drawn
  takes no room and says nothing, as a notice would move the words. It is at most 12 em by 8 em, so that no line
  outgrows a page, and no wider than its column; a row may end on either side of a wide one.

### Backing on the page

- **A grid's play chip has no style chip**: a part's style is picked on the editor's Visual pane alone. The bar heard
  fills from its left edge (music is LTR), held at the beat's end until the next is heard.
- **A lone unnamed grid row among lyrics has no heading of its own** (it would add a line per sung line): the section's
  heading plays it, so a verse charted a row over each line plays as one verse. A section of two or more played grids
  heads each with a row of its own, only with a backing. The chips never change what the song measures (a card's title
  row is as tall as them with or without them).
- Only the section heard shows stop. A heading fills with the bars of its play heard, so a folded one can be followed;
  it glides as the lit bar does, so a tempo change is never glided past. A recalled section fills, stops, and
  lights its chords and words only on the drawing of the play heard.
- **What the backing has played is dimmed by the loop's order, not the page's**, so a part played again is not dimmed
  while that play is ahead, but for a repeated grid's lines, dimmed behind the line heard in every pass; never a tab or
  tune while it is heard, nor a change of tempo or time while the song is played by it. A part has a layer only while it is dimmed or fading, so a page that has played nothing draws none.
  **Within the line heard, what is behind the light is dimmed by position**, at the step the light moves in (a grid's
  bar, the words sung to a chord, a tab's or tune's bar, alone too), with its light: a repeat or loop undims. A line
  played takes its pieces' dimming over (`playedDimmingWithin`), never dimming one twice nor letting it flash back.
  **Nothing dimmed comes back while the song plays on** (`SungPlayedWalkTest`): a line's words are dimmed by the place
  its play has reached (`sungPlaceOn`), never by the words lit, which a chord after the last word or a silence lacks.
  **A pause holds the page** (`BackingHearing.isHeld`), through its resume's count-in: dimmed as played, the bar it
  comes in at lit at its first moment, never filled, no fret or note lit; the page is not followed meanwhile.
- **The page follows the backing once** (`BackingFollower`), never a collector per line: each line reads it only in its
  drawing, so a page with a backing does no work per frame while nothing plays, and a bar heard redraws only the lines
  it moves between. A line's light moves one crossfade at a time.
- **Sung over a grid**, the words sung to the chord heard are drawn in its colour over the bar's light, which reads on
  any theme where the colour alone may not; none where the section's chords do not match its grid's.
- **A tab's backing**: its chip plays the song from it unless its file leaves it out (`play="false"`), else loops it
  alone. A section of tabs alone plays, lights, and is styled as one part, a page writing each system as a tab of its own.
  Every fret, as every note of a tune, is lit in its turn by the beat heard and the tempo, and never past the
  beat heard; a fret is lit whole at once, as it is struck, only the one before it fading out (a digit crossfading
  into its colour reads as late), a tune's note crossfades, one shorter than the crossfade cutting it short; a moment
  the move to the reader's strings dropped is not lit. A section sung over a tab lights its own chords, never the tab.
  A tab looping alone dims no line and lights no section's words: its loop counts bars of its own.

### The song's chords and scales

- The song starts at its first line: song details draws its chords and scale suggestions in its dock, the PDF its own.
  On the page only a `{chord}` draws diagrams, where it stands.
- Scale suggestions: while chords and Scale suggestions are on; kept in read only mode (a scale sheet writes nothing);
  none for a songbook or a song playing over `MAX_PLAYED_CHORDS` chords.
- Groups are pinned by `SongScaleGroupsTest`; the home names nothing, since most of the song is played over it, and a
  chorded part no scale holds is still named, with no chips. The chord sheet keeps the full list.

### Folding (keys in `model/`)

- Every section with a header folds, and every tab or grid run in one but a lone unnamed grid row. Saved per song in
  `UserPreferences.foldedSections`, the reader's: never in a setlist, an export, or sync; a rename carries it.
  Performance mode folds nothing but draws the pill, so it lays out alike; with Collapsible sections off an unnamed
  section has no pill unless it holds a play button (an empty one is only a gap).
- **A tap, click, or right click on a header folds or unfolds it at once**, with no menu between; on song details the
  header keeps that tap, so it never steps the song. Where there is no toggle the header steps like the rest. Buttons
  inside the song keep their taps.
- A fold re-measures only its section, and is staged: a fold fades its body out first and is saved only then, an
  unfold is saved at once and fades in once the page has mostly made room. Only opacity is animated: a height still
  animating would be measured halfway.

### Layout (`SongSectionsLayout`)

- **A fold holds the columns in place for 900 ms** before re-centering, or the header just pressed would move and a
  second press miss.
- A song scrolling by itself is an unmeasured single column cut a chunk a line, so its rows name every line.
- The editor's Visual pane and a songbook (over `MAX_CUT_SECTION_COUNT` sections) keep a plain unmeasured single
  column, neither cut nor narrowed: the search would rerun every pinch frame, and typing would move pieces.
- **Every row shorter than the screen is followed by space down to its bottom**, so a rest shows one row; only where
  the song scrolls anyway, never on the editor's Visual pane.
- **A strip** scrolls sideways, so the scroll gives it no width: it is handed the viewport's.
- **Text measurements are app-wide per style set** (the last three, main thread only), so a song opened after another
  at one size finds its fragments measured.
- **Motion**: a single change glides every section, card, and divider; continuous changes (pinch, resize, the dock)
  follow directly. **Only places are animated, never sizes** (no `animateBounds`): content is arranged once at its new
  size, not re-wrapped every frame; a card, only a background, is the exception. One spring for all. **A tune's first
  rendering is data arriving**: placed at once, never springing the song during an enter transition.
- **A section is keyed by what it is, not what it shows**, so it glides rather than being composed afresh; it is
  followed by its first baseline, so words a chord row grows over glide from where they were.
- **A change of how the song is shown is staged** (read only mode too): what it takes away fades out while the page is
  held, then the new page glides, then what it brings fades in.
- Each section is a traversal group indexed in song order, or screen readers read across the columns.
