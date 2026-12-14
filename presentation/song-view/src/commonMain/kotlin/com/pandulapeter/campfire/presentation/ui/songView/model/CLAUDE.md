<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/songView/model

### Sections

- **A section cut by a comment, break, or `{transpose}` is drawn whole again** (`joinCutSections`, shared with the PDF),
  so the comment stays between its lines rather than becoming a unit that could land elsewhere. Comments opening or
  ending a section join it, so they fold with it; one between sections is its own unit, never folding. A chorus recall
  is the one cut not joined.
- A later `{transpose}` leaves a "Key: A" line in the reader's transposition and notation, the key of the page's chords
  as the Transposition control names it; omitted where the song has no `{key}` or chords are off.
- Lyrics-only mode drops tab, grid, and verbatim lines (comments inside a tab or grid too), and the info section's key,
  capo, tempo, and time line (the section where nothing else is). **A section left with no line keeps its heading**, the
  singer's cue for an instrumental part, never flagged or "fixed" in a review; only one that is nothing but notation
  (ABC, LilyPond, SVG) goes whole.
- A comment's bracketed chords are transposed and colored, as in the editor.
- **A hidden grid's lines are left out here** (`prepareForDisplay`), never from the song; a section of nothing else goes
  whole, its notes about the grid with it. A section sung over a grid carries its ordinal (`RenderSection.Lines.sung`,
  its first piece only) and each drawn line its `SungLine`: its index among the section's lines as written, counted on
  through its pieces and afresh in a recall, whatever lyrics-only mode or trimmed blanks leave out.
- **A picture is a unit of its own** (`RenderSection.Image`), never joined, cut, or folded, kept in lyrics-only mode;
  one written inside a section cuts it, the rest headed by its fold toggle alone. Its size is part of it (null while
  read), so a picture added measures it again and keys it afresh (it fades in).
- **A `{chord}` diagram cuts its section only where it draws**; one that draws nothing (lyrics-only, no tuning, a chord
  the song lacks) is joined over, and the rest of a section a drawn one cut folds under the section's key plus `~n`. The
  PDF leaves a chord drawn where it stands out of its diagrams (`songRows`), so no diagram is on a page twice; the dock
  keeps every chord.

### Tempo and time changes (product side: `ui/metronome/CLAUDE.md`)

- **A later `{tempo}` / `{time}` is a timing line where it stands**, forcing no page or column (the click follows what
  most of the screen plays, `ui/metronome`), but never joined into its section: the rest of the section is headed by its
  fold toggle alone, folded under the section's key plus `~n`, so switching the Metronome feature does not
  renumber later folds. With the feature off it is joined over like a `{transpose}`, and only remembered beside the
  sections (`SongLyricsModel.joinedTimings`, the section each is in force from), for a song scrolling by itself.
- A timing line with no song line after it is dropped; a change before the first line is in force from the start.
- **A song with a later change shows its opening as a timing line** above its first line (`openingTimingIndex`,
  `Timing.isOpening`): the header's tempo and time, so the opening has a metronome button too. None where something
  written before the first line already is that line, the song changes nothing, or the Metronome feature is off. It is
  no change (`timingSectionsOf` skips it).

### Fold keys

- **A fold is keyed by what the file calls the section** (label as written, else kind) plus occurrence (`chorus#2`), a
  run by its section's key plus its own label or kind (`Intro#1/Picking pattern#1`). Never by position (a verse added
  above would shift every fold), never by the shown heading (translated).
- Unnamed kinds are labelled in the app's language and numbered where a song has several (a preference); only unlabelled
  sections and those labelled with the kind's own name are numbered. The number is `Section.number`, not part of the
  label, so saved folds do not move with the setting. An unnamed `{chorus}` recall takes the repeated chorus's number.
- A run's toggle is labelled by its environment's label, else "Tab" / "Grid" / the verbatim kind ("Sheet music" for
  ABC); back-to-back environments with different labels fold apart; a section that is only one run folds as the section,
  with no second toggle (always so for a verbatim run). A single unnamed grid row among a section's lines has no toggle
  or heading at all (`SectionItem.RunSlot.isFoldable`): it is a lyric's bars, and imported beat charts have one over
  every line.

### Building the model, and the budget

- Built off the main thread except the first page on screen and those before it, so a page never opens empty, and
  applied once the push and the pager have settled (`rememberIsSongScreenQuiet`), so no song is laid out mid-slide; a
  page turning into one built in place meanwhile takes the held result rather than building again.
- **Models are kept by their inputs** (`SongLyricsModelCache`, eight, never a cut one; held by the view model, none for
  an import preview), so a song opened again takes its model, shapes searched, on its push frame. A page building in the
  background still gets its model only after its first frame. `TabReading` compares by value for this (`tabPlayerOf`
  hands back one player per reader).
- **One scale walk a model** (`songScaleAnalysisOf`), shared by the scale suggestions and the chords' key groups
  and degrees, in the in-place first model too so degrees are right on the first frame; never for a songbook. Without a
  home the degrees count from `SongKeys.ofChords` (the capo chart rule).
- **The scales read the sounding song with the file's capo line** (`standardSong`, before `withCapo`): that line only
  says how a capo chart's `{key}` is meant, so the section names the key the capo played sounds in, and its sheet dims
  the neck below that capo. The chord a row is "over" is named as the page names it; its scales stay the sounding ones.
- **`LayoutBudget` caps what is laid out** (3,000 lines, 200,000 characters): every chorded line is measured on the main
  thread, and a concatenated songbook would freeze the app for seconds. The model stops after the last section that fits
  and says so; the file is untouched and the header is built from all of it.
