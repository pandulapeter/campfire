<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Reserve the groove name `none` as "no groove here", played as silence, and state how a groove name falls back

**Kind:** bug (file format) · **Severity:** low · **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBacking.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/GrooveReferenceProblems.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProProblem.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/CLAUDE.md`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProProblemsTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBackingStyleWritersTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoopGrooves.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooves.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSectionGroovesTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGroovesTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/GrooveNameSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/GrooveSavingHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SongGrooveSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProField/FieldProblemReason.kt`,
`presentation/resources/src/commonMain/composeResources/values/strings.xml` and the 14 others
(`values-cs`, `values-de`, `values-el`, `values-es`, `values-fr`, `values-he`, `values-hu`, `values-it`, `values-nl`,
`values-pl`, `values-pt`, `values-ro`, `values-sk`, `values-uk`, each `strings.xml`),
`documentation/BACKING_FORMAT.md`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStyle.kt` (KDoc)
**Challenged:** amended — the new "How a groove name resolves" says a `requires` groove is passed over (as the code
does), but "Rules for writers", `backing/CLAUDE.md`, and `BackingStyle.needsNewerVersion`'s KDoc still said it plays the
automatic groove; all three now agree. Added what happens to a groove already named `none` on `main` builds, and that
plan 36 (lane W) must pass the new `isNameReserved` to its library rename's `GrooveNameSheet`.

## Problem

`{x_campfire_over: none}` is reserved ("sings the section over nothing"), but the groove name `none` is not. A later
version that wants "this part plays no groove" has no name 6.0.0 reads that way: `{x_campfire_groove: none}` today is
looked up as the file's own groove `none`, then a built-in of that id, then passed over
(`presentation/music/.../backing/BackingLoopGrooves.kt`, `GrooveResolver.resolve`, and its caller in `BackingLoop.kt`):

```kotlin
val groove = play.groove?.let { resolver.resolve(it, meter) }
    ?: resolver.resolve(sectionGrooves.getOrNull(play.grid.environment), meter)
    ?: resolver.resolve(songGrooveName, meter)
```

So 6.0.0 would play the grid's or the song's groove there: more, not less, against "a change must degrade to plays
less". Meanwhile nothing stops a user's file from taking the name (verified at HEAD with a probe): a block
`label="none"` named by `{x_campfire_groove: none}` reads with no problem (`ChordProProblems.of` empty),
`withStyleRenamed(text, "A", "None")` renames to it, and `{x_campfire_groove: none}` with no such block is marked
`UNKNOWN_GROOVE` like any typo.

Found on the way, in the same paragraph of the spec: "How a groove name resolves" says a name that finds nothing, or a
groove of another meter, plays "nothing: the automatic groove of the meter". The code passes it over for the next level
instead (the section's line, then its grid's, then the song's, then automatic), and
`BackingSectionGroovesTest` pins that (`a section naming a groove that is not there or not of the meter plays the song’s`).
The spec is rewritten below to say what is played.

The arranger already plays a groove of no tracks as silence over its bars (the Backing screen's new groove,
`BackingDraftText.withNewGroove`: "a style of no track in the grid's meter, which plays silence"), so "no groove" needs no
new notion: the play's bars pass, lit as usual, with nothing struck.

**Decision needed:** what `{x_campfire_groove: none}` means in 6.0.0: (a) no groove: the part's bars play in silence, the
name reserved (never a groove's, refused by every name field, a block of that name marked); (b) reserve the name only (it
falls through to the grid's or the song's groove as an unknown name does), leaving the meaning to a later version.
Recommended: (a): only it lets a later version's "no groove here" degrade to "plays less" in 6.0.0; (b) keeps the name
free of clashes but a later version's line would still play the song's groove here.

## Fix (option a)

1. **`ChordProBacking`**: `public fun isReservedName(name: String?): Boolean = SungOverDirectives.isReserved(name)` (any
   case, trimmed, spaces, hyphens, and underscores ignored, the grid's rule), KDoc: "Whether [name] is `none`, which names
   no groove: a part naming it plays none, and no groove is ever named so." `withStyleRenamed` returns [text] where the
   new name is reserved, beside the existing "empty or already a style's" check:

   ```kotlin
   if (renamedBlocks.isEmpty() || typed.isEmpty() || isReservedName(typed) || blocks.any { it.name == typed }) return text
   ```

2. **`GrooveReferenceProblems.addTo`**: a reserved name in a groove line is no problem (leave it out of the
   `UNKNOWN_GROOVE` filter); a start line whose label is reserved is a new `ChordProProblem.Kind.RESERVED_GROOVE_LABEL` at
   the name, and is neither counted as defined nor marked `SHADOWED_GROOVE`. `ChordProProblem.Kind` gets it after
   `SHADOWED_GROOVE`, KDoc in the voice of `RESERVED_GRID_LABEL`'s: "A groove's start line labelling it `none`, which a
   groove line names no groove by: the groove is never played by that name."
3. **`GrooveResolver.resolve`** (`BackingLoopGrooves.kt`): before the cache, a reserved name resolves to silence in the
   play's meter, never to a groove of the file or a built-in:

   ```kotlin
   if (ChordProBacking.isReservedName(trimmed)) {
       return ResolvedGroove(name = trimmed, style = BackingStyle(name = trimmed, tracks = emptyList(), beats = timeSignature.beats, unit = timeSignature.unit), kind = BackingStyleKind.CUSTOM)
   }
   ```

   A comment states why `CUSTOM`: it is what the text names, and with no track nothing is mixed or lit. The fall-through
   chain in `BackingLoop.kt` is unchanged, so `none` stops it at the level that names it (a section's `none` silences
   that section even where the song plays a groove).
4. **Names the app gives**: `numberedGrooveName` (`SongGrooves.kt`) treats a reserved name as taken
   (`if (name !in taken && !ChordProBacking.isReservedName(name)) return name`, the sequence's `first` likewise), so a
   copy of a groove called `None` becomes `None 2`; `isGrooveNameFree` returns false for a reserved name.
   `GrooveNameSheet` gains a parameter `isNameReserved: (String) -> Boolean`: while it holds for the trimmed text the field
   is in its error state, says `backing_section_name_reserved` under it ("“none” means no backing, so pick another
   name.", every locale already has it), and Done is disabled; the taken message is shown only otherwise. Callers:
   `SongGrooveSheet` (both) pass `ChordProBacking::isReservedName`; `GrooveSavingHost` passes
   `{ !question.isSong && ChordProBacking.isReservedName(it) }` (a song may be called "None").
5. **Strings**: `field_problem_reserved_groove_label` beside `field_problem_reserved_grid_label` in all 15
   `strings.xml`, English "“none” means no groove, so no groove is ever played by that name. Rename it.", each language
   following its `field_problem_reserved_grid_label`'s wording and quotes; `FieldProblemReason.kt` maps the new kind to it.
6. **CLAUDE.md**: `backing/CLAUDE.md`, "The lines", first bullet, add: "`none` (`isReservedName`, the grid's rule) names
   no groove: a part naming it plays silence; renames refuse it, and a block labelled so is marked." `edit/CLAUDE.md`,
   **Names** paragraph: "`none`, a directive naming nothing, and a section bound by no label are no problem" becomes
   "`none` (an over line's or a groove line's), a directive naming nothing, and a section bound by no label are no
   problem; a groove's start line labelled `none` is (`RESERVED_GROOVE_LABEL`)". `ui/backing/CLAUDE.md`, the source
   bullet: after "in the style the song's groove line names (…)" add "; `none` names silence (no groove, the bars still
   passing)".
7. **Spec** (`documentation/BACKING_FORMAT.md`), "How a groove name resolves": replace the whole section body

   > A name (in a `{x_campfire_groove}` line) is first found by where the line stands: a lyric section's own, else the
   > grid's it is sung over, else the song's (see `{x_campfire_groove}`). It is compared trimmed,
   > without `[` `]`, and, where it holds both quote kinds, without its double quotes. It names:
   >
   > 1. the file's own groove of that name, the first one where several share it; else
   > 2. a built-in groove of that id; else
   > 3. nothing: the automatic groove of the meter plays.
   >
   > The automatic groove also plays where the named groove is written for another meter than the grid's, or `requires` a
   > feature the reader does not know. A built-in groove never changes once released: an improved one ships under a new id.

   with

   > A play's groove is named, in this order, by a lyric section's own groove line, the groove line of the grid it is sung
   > over (or of the grid at its own place), and the song's (see `{x_campfire_groove}`). A name is compared trimmed,
   > without `[` `]`, and, where it holds both quote kinds, without its double quotes. It names:
   >
   > 1. `none` (any case, spaces, hyphens, and underscores ignored): no groove; the play's bars pass in silence; else
   > 2. the file's own groove of that name, the first one where several share it; else
   > 3. a built-in groove of that id.
   >
   > A name that finds none of these, or a groove written for another meter than the play's grid, or one that `requires`
   > a feature the reader does not know, is passed over for the next name in that order; where none is left, the
   > automatic groove of the meter plays. A built-in groove never changes once released: an improved one ships under a
   > new id, and none is ever called `none`.

   "Reserved characters and words", last bullet becomes:

   > - `none` (any case, spaces, hyphens, and underscores ignored) is never a grid's name nor a groove's:
   >   `{x_campfire_over: none}` means no grid, `{x_campfire_groove: none}` no groove. Writers never label a grid, a
   >   section, or a groove so.

   "Rules for writers", second bullet: "…which makes an older reader keep the groove exactly as written, read only, and
   play the automatic groove in its place;" becomes "…which makes an older reader keep the groove exactly as written,
   read only, and pass its name over as one that finds nothing (see "How a groove name resolves");".
8. **The same claim elsewhere**: `backing/CLAUDE.md`'s "Later versions" bullet "…and the player plays the automatic
   style in its place" becomes "…and the player passes its name over, as a name that finds nothing
   (`GrooveResolver`)"; `BackingStyle.needsNewerVersion`'s KDoc "…and it plays as the automatic style of its meter: it
   plays less, never wrong" becomes "…and a name naming it is passed over by the player, as one that finds nothing".

**A groove already named `none`.** No release has written the backing format, so only a `main` build may hold one (a
song's block, a Backing screen draft, a library file saved before this plan). It is kept as written and never renamed
by itself (the no-migration ruling): its start line is marked `RESERVED_GROOVE_LABEL` in the editor, every line naming
it plays silence, the picker still lists a library groove of that name (picking it writes a block and a line that play
silence and are marked), and the groove sheet's rename (`isGrooveNameFree` for any other name) is the way out. Only the
token is reserved: no locale's word for none is.

**Lane W, plan 36**: its library rename opens `GrooveNameSheet`, which now takes `isNameReserved`; it passes
`ChordProBacking::isReservedName` (a library groove is a groove), and its `isLibraryNameFree` refuses a reserved name
too. The orchestrator carries this into plan 36.

## Tests

- `ChordProProblemsTest`: `"{x_campfire_groove: none}\n\n{start_of_grid}\n| G |\n{end_of_grid}"` has no problem (at HEAD:
  `UNKNOWN_GROOVE`); `"{x_campfire_start_of_groove: label=\"None\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_groove}"`
  has one, `RESERVED_GROOVE_LABEL`, whose range covers `None`.
- `ChordProBackingStyleWritersTest`: with `text` =
  `"{x_campfire_groove: A}\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_groove}"`,
  `withStyleRenamed(text, "A", "None")` and `withStyleRenamed(text, "A", "no-ne")` are `text` (at HEAD: renamed);
  `isReservedName(" NONE ")` is true, `isReservedName("nothing")` false.
- `BackingSectionGroovesTest` (its `songStyle` plays `Kick` as the song's groove): `loopOf(*songStyle, *section("Verse", null), *section("Chorus", "none"))`:
  the chorus's span plays a groove named `none` of no tracks, and the kick track has hits in bars 0 and 1 only; with
  `"{x_campfire_groove: none}"` in place of the song's line and no section groove, no track has a hit. A section naming
  `Nothing` (no such groove) still plays the song's (the existing test).
- `SongGroovesTest`: `numberedGrooveName("None", emptyList())` is `"None 2"`; `isGrooveNameFree(reading, from = "A", name = "none", builtIns = emptyList())`
  is false.
