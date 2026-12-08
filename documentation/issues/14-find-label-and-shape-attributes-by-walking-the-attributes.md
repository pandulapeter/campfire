# Find the `label` and `shape` attributes by walking the attributes, never inside another one's quoted value

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProEnvironments.kt`,
`syntax/GridShapes.kt`, `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/GridSectionLabels.kt`,
the tests of each under `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/` (grep `label(` /
`shapeOf` / `directiveOf`; `grid/ChordProGridSectionsTest.kt` for the write), and
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/CLAUDE.md` if it names the regexes

(`syntax/…` is `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/…`.)

**Challenged:** amended — the image directives' walk (`ChordProImageDirectives.attributes`) is not used and not moved:
it reads another grammar than the three regexes (no space around `=`, bare values, keys lowercased), so `label = "x"`
would have lost its label and `Label="x"` gained one. The walk is the one `isAttributes` already does, in
`ChordProEnvironments`, made to hand out what it finds.

Same lane as plans 10, 11, 12, and 13 (`ChordProGridSectionsTest.kt`), in the order 12, 13, 14, 11, 10.

## Problem

Three regexes find an attribute anywhere a space or the value's start is followed by its name:

```kotlin
// syntax/ChordProEnvironments.kt, read by the parser for every environment's label
private val labelAttributeRegex = Regex("(?:^|\\s)label\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")
// syntax/GridShapes.kt, a grid's shape (its margins) for every reader of grid lines
private val shapeAttributeRegex = Regex("(?:^|\\s)shape\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")
// grid/GridSectionLabels.kt, the Backing screen's label writer
private val labelAttributeRegex = Regex("(^|\\s+)label\\s*=\\s*(?:\"[^\"]*\"|'[^']*')")
```

So they match inside another attribute's quoted value. Failing inputs:

- Reading: `{start_of_chorus: title="a label='x'"}` is read with the label `x` (the song view heads the section "x");
  ChordPro reads no label there. `{start_of_grid: note="a shape='1+4x2+4'"}` gives the grid margins it does not have, so
  its first and last cells are drawn and played as labels.
- Writing: `ChordProGridSections.withLabel` on `{start_of_grid: note="no label='x'"}` with "Chorus" replaces inside the
  quoted value, writing `{start_of_grid: note="no label="Chorus""}`, which is no longer attributes
  (`ChordProEnvironments.isAttributes` fails on it), so the whole value becomes the label: the section is then named
  `note="no label="Chorus""`, and the user's attribute is corrupted.

Rare (an attribute value holding ` label=` or ` shape=`), but the write corrupts the file, against "Text edits keep
every other byte" (`libs/chordpro/CLAUDE.md`). A step 10 attribute such as `x_campfire_backing="…"` (plan 11) makes
attributes on start lines more common.

## Fix

What the regexes accept today, all of which must still be read (and nothing more): the name exactly `label` / `shape`
(case matters: `Label="x"` is no label), at the value's start or after whitespace; any whitespace around the `=`
(`label = "x"`, `label= 'x'`); a value in double or single quotes only (a bare `label=Intro` is no attribute here:
`isAttributes` fails on it, and the whole value is then the label, as ChordPro's older form has it); the first match
wins. `label` is read only where the whole value is attributes (`isAttributes`); **`shape` is read in any value**, also
one that is not all attributes (`{start_of_grid: Intro shape="1+4x2+4"}`, `{sog: label=Intro shape='1+4'}`).

`ChordProImageDirectives.attributes` reads none of that the same way (`label = "x"` gives it a bare word `label`, an
attribute with an empty key, and a bare quoted `x`; it takes bare values; it lowercases keys), and the 72nd sweep
settled how image attributes are read, so it stays as it is and is not shared.

1. In `ChordProEnvironments`, beside `isAttributes` and in its grammar (`skipSpaces`, `isNameStart`, `isNamePart`; no
   regex, for the reasons its KDoc gives), one internal walk over a value that hands out each `name = "value"` it
   finds: the name, where the name starts, the value between the quotes, and where the closing quote ends. It reads a
   word at a time: a word that is a name followed by optional spaces, `=`, optional spaces, and a quoted value that
   closes is an attribute, and the walk goes on after its closing quote; anything else (a bare word, `a=b`, a quote
   never closed) is passed over up to the next space. So nothing inside an attribute's quoted value is ever taken for
   an attribute, and in a value that is not all attributes it finds exactly what the regexes' `(?:^|\s)name\s*=\s*"…"`
   found, but for that. `isAttributes` may be written over it (every word an attribute) only if that keeps its
   behaviour and its linear time; otherwise leave it.
2. `ChordProEnvironments.label(value)`: gated by `isAttributes` as now, then the first attribute named exactly `label`,
   an empty value read as none.
3. `GridShapes.shapeOf`: the first attribute named exactly `shape` in the trimmed value, **not** gated by
   `isAttributes`, then the legacy form, as now.
4. `GridSectionLabels.directiveOf`: in the `isAttributes` branch, the first attribute named `label` gives the range to
   replace (from its name's start to its closing quote); taking it out also takes out the whitespace before it, so
   `a="1" label="x" b="2"` becomes `a="1" b="2"` as today. Re-read `directiveOf` first: the review's own fixes after
   `cfc99bd0f` (`ec6f19c40`, `32596e9a3`) changed it; keep them.
5. The three regexes go. `ChordProEnvironments`' KDoc paragraph on `\s` moves to the walk and says what is now true:
   ASCII spaces on every platform, as `isAttributes` reads them.

## Tests

- `ChordProEnvironments.label("title=\"a label='x'\"")` is null; `label("title=\"a\" label='x'")` is `x`;
  `GridShapes.shapeOf("note=\"a shape='1+4x2+4'\"")` is null; `shapeOf("label=\"A\" shape='1+4x2+4'")` is `1+4x2+4`.
  Seen failing before the fix.
- Pinned as they are today (each passes before and after): `label("label = \"x\"")` and `label("label= 'x'")` are `x`;
  `label("Label=\"x\"")` is null; `label("label=Intro")` is `label=Intro`; `label("label=\"a\" label=\"b\"")` is `a`;
  `shapeOf("Intro shape=\"1+4x2+4\"")` and `shapeOf("label=Intro shape = '1+4x2+4'")` are `1+4x2+4`;
  `shapeOf("note=\"abc shape='1+4'")` (a quote never closed) is `1+4`, as the regex found it.
- In `ChordProGridSectionsTest`: `withLabel` on `{start_of_grid: note="no label='x'"}` with "Chorus" writes
  `{start_of_grid: note="no label='x'" label="Chorus"}`, and with `null` on `{start_of_grid: note="a label='x'" label="B"}`
  writes `{start_of_grid: note="a label='x'"}`; `{start_of_grid: a="1" label = "x" b="2"}` relabelled writes
  `{start_of_grid: a="1" label="Y" b="2"}` and unlabelled `{start_of_grid: a="1" b="2"}`.
- Every existing label, shape, and image test stays green; no image test changes.
