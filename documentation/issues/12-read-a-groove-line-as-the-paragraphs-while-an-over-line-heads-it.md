<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read a groove line as the next section's for as long as an over line heads it, so Prettify never changes what plays

**Kind:** bug (file format) · **Severity:** low · **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProSectionBuilder.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBacking.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCaretSections.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/ChordProParserGrooveLineTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBackingStyleNameTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCaretSectionsTest.kt`,
`documentation/BACKING_FORMAT.md`
**Challenged:** amended — `heading.directiveLines.isNotEmpty()` as the test broke the two writers that read with
`recordsGroups = false` (`withStyleName`, `songGrooveNamed`), whose `heading` is never replaced, so every later
between-section groove line stopped being the song's there; the heading state is now a flag cleared by every section
opened. The plan now says which files the app wrote that change meaning (main builds only, no release).

## Problem

An `{x_campfire_over}` read while no section runs heads the next section opened, however far away (`SectionGroup`
`heading`, taken over in `open` by `headedBy(heading)`). A groove line, though, heads that section only on the very next
written line (`ChordProSectionBuilder.kt`):

```kotlin
fun readSungOver(value: SungOverDirectives.Value?) {
    (group?.takeIf { type != null } ?: heading).read(value, line)
    if (type == null) headingGrooveLine = lineEnd
}
…
fun readGroove(name: String?): Boolean {
    if (type != null) {
        if (lineMode == null) group?.readGroove(name, line)
        return true
    }
    if (line == headingGrooveLine) {
        heading.readGroove(name, line)
        headingGrooveLine = lineEnd
        return true
    }
    songGrooveLines += line
    return false
}
```

So whose a groove line is hangs on strict adjacency. Verified at HEAD with a probe (a grid `Intro` above each):

- `{x_campfire_over: Intro}` / blank / `{x_campfire_groove: folk}` / `[G]Words`: the paragraph is sung over Intro, but
  `folk` is the song's groove (`styleNameOf` = `folk`, the section's `sungOver.groove` = null). A blank line changes
  whose a line is.
- `{x_campfire_over: Intro}` / a groove block `A` (start, track, end) / `{x_campfire_groove: A}` / `[G]Words`: `A` is
  the song's groove. Prettify moves the block to the top, after which the groove line is directly after the over line,
  and `A` becomes the paragraph's (probed: `styleNameOf` null, the section's groove `A`). **Prettify changes what plays**,
  which it must never do.

`ChordProParserGrooveLineTest` pins only the adjacent case (`a line directly after an over line heading a paragraph heads
it too`).

**Decision needed:** whose a groove line is between an over line and the section it heads: (a) the section's, for as
long as the over line heads it (the over line's own persistence: any distance, until a section opens); (b) keep strict
adjacency and only state it in the spec. Recommended: (a): one rule for both lines, and no edit that moves or adds lines
(Prettify, a groove block written at the top) can change the reading; (b) leaves Prettify's reordering defect in place.

## Fix (option a)

1. **`ChordProSectionBuilder`**: replace `headingGrooveLine` (the field, its KDoc, and the assignment in `readSungOver`)
   with `private var isHeadingNext = false`, KDoc "Whether an `{x_campfire_over}` read while no section ran heads the
   next section opened, which a groove line read before it heads too". `readSungOver` sets it where `type == null`;
   `open` clears it for every section opened, outside the `recordsGroups` branch (`if (!isContinuation) isHeadingNext =
   false` before `if (!isContinuation && recordsGroups)`). `readGroove`'s second branch becomes:

   ```kotlin
   if (isHeadingNext) {
       heading.readGroove(name, line)
       return true
   }
   ```

   Not `heading.directiveLines.isNotEmpty()`: `heading` is replaced by a fresh `SectionGroup` only under
   `recordsGroups`, and `withStyleName` and `ChordProCaretSections.songGrooveNamed` read with `recordsGroups = false`,
   where the first over line between sections would then make every later between-section groove line nobody's
   (`withStyleName(…, null)` leaving a song's groove line in place, `songGrooveNamed` adding a second one), while `parse`
   reads it as the song's. Rewrite `readGroove`'s KDoc: "While none runs, it heads the next section
   opened wherever an `{x_campfire_over}` heading that section was read before it (any lines between), as that directive
   does; else it is the song's." A groove line after an over line that heads no section (one at the text's end) is then
   nobody's: it names its groove as in use (`GrooveLines`, every line is a reference) and plays nothing.
2. **Writers of the song's groove line** must now write it before any over line among the directives the song opens
   with, not merely before an adjacent one:
   - `ChordProBacking.songGrooveIndexIn` (used by `withStyleName`) becomes: the header's end
     (`ChordProHeaderLayout.headerEndIndex(lines)`), or the index of the first line before it that is an `OVER` directive,
     whichever is first. KDoc: "…moved before the first `{x_campfire_over}` among them, since a groove line after one
     heading the next section is that section's." Make it `internal` so (3) shares it.
   - `ChordProCaretSections.songGrooveNamed` adds an empty song groove line through `ChordProHeader.insert`, which may put
     it after a header over line. Insert at `ChordProBacking.songGrooveIndexIn(ChordProLines.splitLines(text))` (the line's
     offset, written as `grooveNamed` writes its empty line: a line break before it where the offset is the end of a text
     not ending in one, after it otherwise) instead, keeping the returned caret in its value as now.

   Files whose reading changes: a groove line between sections after an over line heading the next one with another
   line between them (blank, a directive, a groove block) was the song's and becomes that section's. `withStyleName`
   wrote exactly that before this plan (`{title}`, `{x_campfire_over: Intro}`, `{key: G}`: the line after `{key: G}`),
   and `songGrooveNamed` could. Only `main` builds wrote either (no release has written the backing format), so no file
   is migrated (the no-migration ruling); such a file now plays that groove in the section and none as the song's.
   Section writers are unchanged: `ChordProSungSections.writeGroove` writes directly after the over line and
   `ChordProCaretSections.grooveNamed` after the directive line, both still the section's.
3. **Spec** (`documentation/BACKING_FORMAT.md`), `{x_campfire_groove: <name>}`, first bullet: replace

   > A paragraph with no block of its own carries its groove line directly after the `{x_campfire_over}` heading it, or
   > among its lines.

   with

   > A section with no block of its own (a paragraph) carries its groove line after the `{x_campfire_over}` heading it,
   > any lines between them, or among its lines: while an over line heads the next section, a groove line read before
   > that section opens is that section's too. One after an over line that heads no section names nothing.

   and in the `{x_campfire_over: <attributes>}` section replace "The groove the section plays is its own
   `{x_campfire_groove}` line, written directly after this one." with "The groove the section plays is its own
   `{x_campfire_groove}` line, which writers write directly after this one." "Rules for writers", third bullet: "the song's
   in the header" becomes "the song's in the header, before any `{x_campfire_over}` there".
4. **CLAUDE.md**: `backing/CLAUDE.md` first bullet of "The lines": "directly after an `{x_campfire_over}` heading a
   paragraph, that paragraph's" becomes "after an `{x_campfire_over}` heading a paragraph (any lines between, until a
   section opens), that paragraph's"; `grid/CLAUDE.md`'s `{x_campfire_over}` bullet ("else heads the next one opened") add
   "and so does a groove line read while it heads it".

## Tests

`ChordProParserGrooveLineTest` (`grid` = `"{title: T}\n\n{start_of_grid: Intro}\n| G . . . |\n{end_of_grid}\n\n"`, `last` =
the last `ChordProBlock.Section` of the parse):

- `grid + "{x_campfire_over: Intro}\n\n{x_campfire_groove: folk}\n[G]Words"`: `styleNameOf` is null and `last.sungOver` is
  `SungOver("Intro", groove = "folk", ordinal = 0)`.
- `grid + "{x_campfire_over: Intro}\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_groove}\n{x_campfire_groove: A}\n[G]Words"`:
  the same reading (`A` the paragraph's, song none) before and after `ChordProPrettifier.prettify`; assert both readings
  equal (Prettify never changes whose a groove line is).
- The existing `a line directly after an over line heading a paragraph heads it too` stays as is (`rock`, after the first
  paragraph, is the song's).
- `grid + "{x_campfire_groove: rock}\n{x_campfire_over: Intro}\n{key: G}\n{x_campfire_groove: folk}\n\n[G]Words"`:
  song `rock`, paragraph `folk`; and Prettify of it reads the same.
- The writers' reading (`recordsGroups = false`) after a section: with `text` =
  `grid + "{x_campfire_over: Intro}\n[G]Words\n\n{x_campfire_groove: rock}\n\n[C]More"` (`rock` between two paragraphs,
  the over line long used up by the first), `styleNameOf(parse(text))` is `rock`, `withStyleName(text, null)` holds no
  `x_campfire_groove` line, and `withStyleName(text, "folk")` rewrites that line to `folk` and adds none (fails with a
  `heading.directiveLines` test).

`ChordProBackingStyleNameTest`: `withStyleName("{title: T}\n{x_campfire_over: Intro}\n{key: G}\n\n[G]Words", "folk")` is
`"{title: T}\n{x_campfire_groove: folk}\n{x_campfire_over: Intro}\n{key: G}\n\n[G]Words"` (at HEAD it writes the line
after `{key: G}`), and `styleNameOf` of the result is `folk`. In `ChordProCaretSectionsTest`, `ChordProCaretSections.songGrooveNamed` on the
same text writes its empty line before the over line.
