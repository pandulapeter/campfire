<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Rename every style line of a name, and hand step 10 the format rules it must settle before the first release

**Kind:** bug (rename) and product (format)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBacking.kt`,
`.../chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonTest/.../chordpro/backing/ChordProBackingStyleWritersTest.kt`,
`documentation/plans/backing-track.md` (step 10)
**Challenged:** amended — the owner has ruled that all of step 10 lands before the first release, so no shipped
version ever reads a step-10 file: "this version plays the first part and keeps the rest" (rule 2's behaviour, its
fixture tests, the `CLAUDE.md` rewrite, and decision 3's sheet change) would pin behaviour step 10 itself replaces, and
is dropped. Kept: the rename of every style line of a name (a defect today, with hand-written duplicates), and the
format questions, moved into step 10 as constraints it settles, with the rule for versions after the first release.

**Decided (default taken, not asked):** closed membership (a style is its style and track lines), no version
attribute, and a track of an instrument Campfire does not know keeps its instrument row (a typed `kik:` must stay
fixable).

## Problem

1. `withStyleRenamed` rewrites only the first style line of the name (`blocks.firstOrNull { … }`). A text holding two
   style lines of one name (hand-written, or a copy pasted twice) is renamed into two styles, the second, shadowed until
   now, taking the old name's place: exactly what `withoutStyle` removes every block of a name to avoid ("a shadowed one
   never takes its place").
2. Step 10 of `documentation/plans/backing-track.md` adds parts (`part="verse"`), a fill per part, a chain, and swing,
   and says only "the format for the fill and the chain is decided in this step". Today's writers each handle one block:
   `withStyle` writes over the first block of the name, `BackingDraftText.withTimeSignature` refits only that one (a
   second part keeps its old meter, and a part line written without `time` reads 4/4 whatever the first says),
   `stylesIn` lists each block as a style of its own (the step-8 picker of the library's styles would list a
   two-part style twice), and `ChordProMetadataBuilder` puts every unknown `x_` directive into `ChordProMetadata.custom`
   (a new `{x_campfire_fill}` line would ride along in every summary). None of this is wrong for one-part styles; all
   of it is step 10's to settle, before anything ships.

## Fix

1. `withStyleRenamed`: rewrite the style line of **every** block of the name with `BackingStyleLines.renamed`, each in
   its place, every other attribute and line kept as written; the `{x_campfire_backing}` line as now. The "already a
   style's" check stays by name. `backing/CLAUDE.md`'s `withStyleRenamed` bullet: "rewrites the `name` of every style
   line of the name, where it stands".
2. In `backing-track.md`, step 10, add under "Parts and fills by section" the constraints its format decision answers,
   with these recommendations for the owner:
   - **Membership closed (recommended)**: a style is its style lines and track lines, nothing else. Parts are style
     lines of one name with a `part` attribute; swing and the chain are attributes of the first part's line
     (`swing="0.6"`, `chain="verse verse chorus"`); a fill is a track header word (`kick fill:`, which an older reader
     takes for a muted track of an unknown instrument). No new `x_campfire_*` directive joins a style, so nothing joins
     `ChordProMetadata.custom` and no writer can orphan a line. (Open membership would need every `x_campfire_*` line
     between two style lines to be the block's, and those names kept out of `custom`.)
   - **A part's meter** is the first part's, written on the first line alone (`time` on a later part's line ignored), so
     `withTimeSignature` refits every part together.
   - Every writer handles every part: `withStyle` writes a part over its own line (matched by `part`), `refitted` refits
     each, `stylesIn` and the picker list a style once, `withoutStyle` already removes every part.
3. Add to `backing/CLAUDE.md` (replacing "Not v1, with room left") the rule for versions **after** the first release,
   which does not depend on step 10's choices: **an app never rewrites what it cannot fully read**. An unknown attribute
   is kept as written (true today), an unknown step token is kept (plan 17), and a track of an unknown instrument plays
   muted and is written back as it was (a meter change moves its steps by beats as any track's, its header kept; the
   pattern length kept, plan 17). A change a reader of the first release could not degrade to "plays less, loses
   nothing" takes a new directive name, which that reader ignores; no version marker.

**Decisions** (the owner's, at step 10):

1. Membership: closed (recommended) or open, as above.
2. Version marker: none (recommended), or `version="2"` on the style line, which a reader of the first release would
   read as "play what you can, lock the whole style in the groovebox, refuse `withStyle`" (a `BackingStyle` property,
   a locked state, a new translated string): only worth it if a planned change cannot degrade.
3. Re-instrumenting a track of an unknown instrument from the track sheet: today the sheet offers every instrument,
   which turns a later version's `kick fill:` into a `kick kick:` track playing every bar. Hiding the instrument row
   where `instrument == null` protects that, but also stops a user fixing a typed `kik:` from the sheet (only Remove,
   then Add track, or the editor). Recommended: keep it, since a fill's header (`kick fill:`) shows the name the user
   would be overwriting; decide with step 10's fill format.

## Tests

`ChordProBackingStyleWritersTest`:

- `a rename renames every style line of the name`: two blocks named `Rock` (the second with `part="chorus"` and a
  bare attribute), renamed to `Pop`: both lines renamed in place, every other attribute as written, the backing line
  renamed, every other line byte for byte.
- `a rename never brings a shadowed style forward`: after the rename above, `styleIn(text, "Rock")` is null.

Step 10's own tests cover parts, fills, chains, and swing.
