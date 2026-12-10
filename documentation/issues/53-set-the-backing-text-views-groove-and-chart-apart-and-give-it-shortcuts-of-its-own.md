<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Set the Backing Text view's Groove and Chart apart on a tinted band, and give its Shortcuts rows only what a groove or a chart uses

**Kind:** ux  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextPane.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextEditing.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProField/ChordProTextField.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/EditorShortcuts.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/EditorToolbar.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/ContentInsertions.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/CaretContextInsertions.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/LoadedSongEditor.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingTextTest.kt`

**Challenged:** amended — checked against `main` after lane S: `BackingTextPane` already hands the rows
`editing.whole.state` and `editing.whole.typingRequest` (04), and the rows, their groups, and the Backing menu are as
the tables list them. Changed: (1) the Key change probe is settled by reading the code: `backingLoopOf` reads the
draft through `ChordProTransposer.transpose` (`BackingLoop.kt`), which moves each part by the `{transpose}` in force
there (`isModulated`, `rewriteBy(semitones + offset)`), so a key change is heard and **Key change stays**; (2) with the
formatting keys gone, `BackingTextEditing.active` has no other reader and goes, with the sentences that name it
(`BackingTextPane`'s and `BackingTextEditing`'s KDoc, `ui/screens/backing/CLAUDE.md`'s "B, I, and U" and "only the
formatting keys act on the field that last held the caret"); (3) `BackingTextTest`'s `showShortcuts()` helper, which
other tests call, waits for Title, which the backing's set drops: it waits for Tempo. The band adds no height (the
360 × 640 dp budget is unchanged), the chart still runs under the navigation bar, and `SettingsSectionTitle` draws no
background of its own, so the groove's heading sits on the band.

**Runs after lane S's plans 04, 05, and 06**, which change this code first: 04 points the rows at `BackingWholeDraft`
(`EditorToolbar(textFieldState = whole.state, typingRequest = whole.typingRequest, …)`) and starts `activeArea` on Chart,
05 moves the search to the whole draft, 06 makes `rememberCaretContext` work out the context once typing rests. This
plan only adds a parameter to `EditorToolbar` and a background to one of the two parts, so it sits on top of all three:
keep their changes, and find the code below by the quoted snippets. In lane W, after 43 and 44 (which touch the
workbench's layout) and last in the lane.

## Problem

The owner: "Backing screen: in Text mode, the Groove and Chart inputs should be clearly separated. Also, lots of the
ChordPro shortcuts at the top are completely irrelevant for this usecase - trim to keep it simple."

**The two fields run together.** `BackingTextPane` draws each field under its heading (`BackingTextAreaPart` →
`BackingPart` → `SettingsSectionTitle`, "Groove" and "Chart"), both on the screen's background, the fields borderless
monospace text (`ChordProTextField`). The groove's field takes half the height whatever it holds, so under a four-line
groove the field's empty rest runs straight into the "Chart" heading, and the only cue is that small purple heading
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b2-light-14-text-shortcuts.png`: the groove's lines, white space,
then "Chart" at y ≈ 357 dp on a 360 × 640 dp phone, nothing else marking where one field ends).

**The rows are the song editor's, whole.** `BackingTextPane` calls the editor's `EditorToolbar`, which offers every
directive a song can hold (`metadataInsertions`, `lineKindInsertions`, and `contentInsertions` for the second row
while the caret is in a plain line). On the Backing screen most of it writes lines nothing there reads: a draft has no
title (Save as song asks one), no tags, no tablature, no lyrics to format.

## Fix

### 1. The Groove on a tinted band, the Chart on the page

The groove's part (its heading and its field) gets `MaterialTheme.colorScheme.surfaceContainerLow` behind it, edge to
edge across the window; the chart's part stays on the screen's background and runs to the bottom under the navigation
bar as now. The band's lower edge is where the groove ends and the chart begins, in both themes, whatever the fields
hold.

Why this, not the alternatives:
- **A card per field** (a rounded `Surface` inset 16 dp, as `OnboardingSongPreview` draws one) would end the chart's
  card above the navigation bar, against the app's rule that scrolling content runs under the bars to the window's
  bottom, and costs 16 dp a side on a 360 dp phone the fields scroll sideways in already.
- **A divider** between them is the cue the headings already are, one line thinner: not "clearly".
- **A band on the chart** instead would tint the area under the navigation bar and the keyboard's edge; the groove is
  the short, upper one.

It adds no height: the band is a background, so the 360 × 640 dp budget with the keyboard up is what it is today (the
field holding the caret shown, the other folded to its heading). Folded, the groove's heading stays on its band (a
tinted strip a press brings the caret back from, as today); the chart's folded heading is on the page under it.

Code:
- `BackingTextAreaPart` (in `BackingTextPane.kt`): for `area.area == BackingDraftAreas.Area.GROOVE`, `modifier`
  gains `.background(MaterialTheme.colorScheme.surfaceContainerLow)` before the fold's `clickable` (so the folded
  heading's ripple is drawn on the band), and the field is told the color it fades into.
- `ChordProTextField` gains `edgeFadeColor: Color = MaterialTheme.colorScheme.background` (after `contentPadding`;
  KDoc "The color behind the field, which its scrolled edges fade into: the screen's, unless its host draws it on
  another."), used in place of `colorScheme.background` in `.fieldEdgeFades(scrollState, colorScheme.background, …)`.
  The song editor passes nothing and is unchanged.
- The band's color is the one the app already uses for a tinted panel (`ChordShapeGrid`, `ChordLibraryCell`, the
  onboarding previews); no new color, no new component. Check in a render, light and dark, at 360 × 640 dp and on a
  wide window (plan 44's layout), that the playhead's and the search's highlights and the problems' color still read on
  the band (they are drawn with alpha over whatever is behind).

### 2. The Backing host's own Shortcuts

`EditorToolbar` gains a required parameter `shortcuts: EditorShortcuts` (no default, so each caller says which), and
`EditorShortcuts.kt` (new, `chordProToolbar`):

```kotlin
/**
 * Which Shortcuts the rows offer: a song's, every directive the app shows ([SONG], the song editor's), or a backing
 * draft's ([BACKING], the Backing screen's Text view), only what a groove and a chord chart are written with.
 */
enum class EditorShortcuts { SONG, BACKING }
```

`LoadedSongEditor.kt` passes `EditorShortcuts.SONG` (nothing it shows changes); `BackingTextPane` passes
`EditorShortcuts.BACKING`. `metadataInsertions`, `lineKindInsertions`, and `contentInsertions` (through
`caretContextInsertions`) take it and leave out the dropped entries. Every caret context but the plain line's (a grid's
row, a chord, a groove name, a track line, a groove's start line, a grid's start line, a sung-over line, times, meter)
is the backing's own and stays whole in both sets.

What the Text view shows today, and what it keeps:

**First row**
| Shortcut | Keep | Why |
|---|---|---|
| Title | drop | a draft has no title; Save as song asks one |
| Artist | drop | no song's credits in a draft |
| More details (subtitle, composer, lyricist, arranger, album, year, copyright, duration, cover) | drop | the same |
| Key | keep | the chart's key, which From a song… copies and the chord suggestions read |
| Capo | drop | the Backing screen plays the draft at its written pitch (`BackingSource`'s default pitch): a `{capo}` there moves nothing |
| Key change (`{transpose}`) | keep | a modulation in the chart, which the backing plays: `backingLoopOf` reads the draft through `ChordProTransposer.transpose`, which moves each part by the `{transpose}` in force there |
| Tempo | keep | the backing's tempo, and a tempo change at the caret's grid |
| Time signature | keep | the chart's meter, and a meter change |
| Tag, Language, Link | drop | a draft is no library song to tag, translate, or link |
| Grid menu (Grid, Strum pattern, Chart from chords) | keep | a chart is grids; Chart from chords turns a pasted chord sheet into one |
| Backing menu (Groove, New groove, Add track, Sung over, Grid's groove, Hidden) | keep | the backing's own lines |
| Tab menu | drop | no backing plays a tab |
| Sheet music menu | drop | nor an `abc` tune |
| Comment menu | drop | nothing on the Backing screen shows a comment |

(Image and Attachment are already absent: `imagePick = null`.)

**Second row, caret in a plain line** (`contentInsertions`)
| Shortcut | Keep | Why |
|---|---|---|
| Chord | keep | a chord in brackets, which the chord context then suggests names for |
| Annotation | drop | text over lyrics, which a draft has none of |
| Chord shape menu (`{define}`) | keep | the backing's guitar strikes a `{define}`'s shape (`BackingLoop`'s `voicingOf`) |
| Chord color, Text color | drop | display only, of a song's page |
| Bold, Italic, Underline | drop | no lyrics to format |
| Intro … Outro, Repeat chorus, Named section | drop | lyric sections; a chart's sections are its grids, named by the grid's own Section name |

So `BACKING` shows, first row: `Key · Key change · Tempo · Time signature | Grid ▾ · Backing ▾`; second row on a plain
line: `Chord · Chord shape ▾`. Both rows stay (the second is where every caret context appears).

The formatting keys go with their buttons: in `BackingTextPane` drop `.editorFormattingShortcuts(…)` from the column's
modifier (Ctrl / Cmd + B, I, U then do nothing there, as no button offers them). The search and the undo keys stay.
`BackingTextEditing.active` was read only by those keys: remove it (keep `activeArea`, which the folding and the
search's fallback read), and the sentences naming it: `BackingTextPane`'s KDoc ("and its keys: the search's, the
formatting's, and undo and redo" loses the formatting's; "the formatting keys act on the field that last held the
caret ([BackingTextEditing.active])" goes), `BackingTextEditing`'s class KDoc (which field "is the [active] one"
becomes which area last held the caret, `activeArea`), and `ui/screens/backing/CLAUDE.md` (below).

`EditorToolbar`'s class KDoc gains a paragraph for `shortcuts`; the `@param` list names it. No string is added or
removed.

### 3. Docs

- `ui/screens/backing/CLAUDE.md`, the Text bullet: "Groove over Chart, each headed by its name (`BackingPart`)" gains
  ", the groove's part on a tinted band (`surfaceContainerLow`, edge to edge, the field's fades into it), the chart's on
  the page", and "its Shortcuts rows over them" gains "(the backing's set, `EditorShortcuts.BACKING`: Key, Key change,
  Tempo, Time signature, Grid, Backing; Chord and Chord shape on a plain line; every caret context; no formatting keys)";
  its keys' list "Ctrl / Cmd + F and R, F3, B, I, and U, and Undo and Redo" loses "B, I, and U", and "only the
  formatting keys act on the field that last held the caret (Chart at first, `BackingTextEditing.active`)" goes.
- `ui/chordProToolbar/CLAUDE.md`, "The Shortcuts rows": a bullet "Two sets (`EditorShortcuts`): the song editor's, every
  directive; the Backing Text view's, only what a groove and a chart are written with (the list in `EditorShortcuts`'
  KDoc or `EditorToolbar`'s); the caret contexts are the same in both."
- `ui/workbench/CLAUDE.md`, the Text view paragraph: the band and the set, in a clause each.

## Tests

UI, `BackingTextTest` (`./gradlew :tools:screenshots:test --tests "*BackingTextTest*" --tests "*Editor*"`):
- Rewrite `Text has the song editor’s Shortcuts rows and its search and a Shortcuts button writes into the draft`
  (plan 04 already rewrote its middle to assert where Title and Tempo land): rename it to "Text has the backing's
  Shortcuts rows and its search and a Shortcuts button writes into the draft"; its fold check waits for Tempo
  (`song_editor_insert_tempo`) instead of Title; press Key and Tempo where plan 04 pressed Title and Tempo, asserting
  one `{key:` and one `{tempo:` in the Chart field (and none in the Groove field, as plan 04's assertion has it for
  Title and Tempo). The private `showShortcuts()` helper, which the other tests of the file call, likewise waits for
  Tempo (`song_editor_insert_tempo`, outside a popup) instead of Title.
- New `the backing's Shortcuts leave out what a draft never uses`: Shortcuts shown, none of Title, Artist, Capo, Tag,
  the Tab menu (`song_editor_section_tab`), Bold (`song_editor_format_bold`), or Verse (`song_editor_section_verse`)
  exists; Key, Grid (`song_editor_section_grid`), Backing (`Res.string.backing`), and Chord exist. The song editor's
  existing Shortcuts tests still find Title and Verse (unchanged).
- The band is a look: no assertion beyond the render check in Fix 1 (a pixel test of a background color would pin a
  theme value, not behaviour).

Compile `:presentation:song-view:compileKotlinWasmJs`, `:presentation:feature-editor:compileKotlinDesktop` (or
`:app:desktop:compileKotlin`).
