<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read a style line's attributes as ChordPro writes them, bare values included

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStyleLines.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBackingTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBackingStyleWritersTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`
**Challenged:** amended — the image directive's tokenizer is not reused: it would change how lines valid today read
(`name = "Rock" time = "3/4"`, read today as `Rock` in 3/4, would become a nameless 4/4 style; `6=8 feel`, a name
today, would become a nameless style). The existing walker is widened instead, and a value reads as attributes only
where today's reading accepts it or it has a `name` key, so every value read today reads the same.

## Problem

`BackingStyleLines.attributesOf` returns null, which makes the whole value the style's name, unless every attribute's
value is quoted:

```kotlin
val quote = value.getOrNull(index)?.takeIf { it == '"' || it == '\'' } ?: return null
```

A probe at `2aed926c9` read these style lines (each followed by a `kick` track):

| Value | Name read | Meter |
|---|---|---|
| `name=Rock time=3/4` | `name=Rock time=3/4` | 4/4 |
| `name="Rock" time=3/4` | `name="Rock" time=3/4` | 4/4 |
| `name="Rock", time="3/4"` | `name="Rock", time="3/4"` | 4/4 |
| `name="Rock" time="3/4"` | `Rock` | 3/4 |

ChordPro's own attributes take bare values (`{image: src=a.png width=200}`). Anyone writing a style by hand gets a
style that nobody's `{x_campfire_backing: Rock}` finds, in the wrong meter, and a rename then writes
`name="name=Rock time=3/4"`.

## Why not `ChordProImageDirectives.attributes`

It reads a key as everything up to whitespace or `=`, and takes no whitespace around `=`. Over values today's walker
reads, it answers differently:

- `name = "Rock" time = "3/4"`: today `Rock`, 3/4 (the walker skips whitespace around `=`). The image tokenizer gives
  bare `name`, then a key `""` with an empty value, then a bare `"Rock"`: "at least one has a key" holds (the empty
  key), so the style would be nameless and in 4/4.
- `6=8 feel`, `Rock = Pop`: today the whole value is the name (a bare value refuses attributes). The image tokenizer
  gives a key `6` (or `""`): a nameless style that `{x_campfire_backing: 6=8 feel}` no longer finds.

## Fix

In `BackingStyleLines`, widen the walker rather than replace it; nothing moves out of `backing/`:

1. `attributesOf` reads, left to right, whitespace between items: `key = value` as now (whitespace allowed around
   `=`, the key `[A-Za-z0-9_-]+`, lowercased), the value either quoted (`"` or `'`, as now) or bare (up to the next
   whitespace); and any other run of non-whitespace as a bare word. An unclosed quote runs to the end of the value. Each
   item keeps its written text (`written`, from its key's first character to its value's last, quotes included), and
   records whether it was quoted.
2. The value is attributes where **today's reading accepts it** (every item `key="quoted"`, no bare word or bare value)
   **or where one item is a `name` key**; otherwise the whole trimmed value is the name, as now. So `name=Rock
   time=3/4`, `name="Rock" time=3/4`, and `name="Rock", time="3/4"` read `Rock` in 3/4, while `6=8 feel`,
   `Driving rock`, `Rock = Pop`, and a bare `time=3/4` alone stay names exactly as today. A bare word among attributes
   (the `,` above) is neither name nor meter.
3. `Header.otherAttributes` keeps every item but `name` and `time` as written (`written`), bare words included, so
   nothing a later version wrote on the line is lost when it is rewritten.
4. `renamed` uses the same reading, so a bare `name=Rock` is rewritten where it stands, quoted.
5. The writer keeps quoting every value it writes (`name="…" time="3/4"`): only reading widens.

A bare value runs to whitespace, so `name=Rock, time=3/4` reads the name `Rock,`: ChordPro separates attributes by
whitespace alone, and the comma is the writer's, kept as written on a rename.

Update `backing/CLAUDE.md`'s "The lines": "A value written as no attributes is the name" becomes "attributes as ChordPro
writes them, a value quoted or bare; a value that is not all quoted attributes and has no `name` is the name".

## Tests

In `ChordProBackingTest`:

- `a style line's attributes are read with bare values and stray words between them` (the first three rows above read
  `Rock` in 3/4).
- `a style line read today reads the same`: `name = "Rock" time = "3/4"` is `Rock` in 3/4; `6=8 feel`, `Rock = Pop`,
  `Driving rock`, and `time=3/4` are names, each found by a `{x_campfire_backing}` naming it.

In `ChordProBackingStyleWritersTest`:

- `a bare name is renamed in place and other bare attributes are kept as written`
  (`name=Rock time=3/4 part=verse` renamed to `Pop` gives `name="Pop" time=3/4 part=verse`).
- `a changed meter keeps a bare attribute as written`.
