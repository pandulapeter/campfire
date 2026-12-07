<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# backing

The backing style format (`documentation/plans/backing-track.md`), read and written by `ChordProBacking`. The tokens and
instrument ids are stored values, written into the user's files: never renamed or reused for something else.

```
{x_campfire_backing: Driving rock}
{start_of_x_campfire_backing: name="Driving rock"}
kick:          x . . . x . x .
bass:          R . . R 5 . R .
rhythm guitar: . . X . . . X . | . . X . X - X .
pad:           ~
{end_of_x_campfire_backing}
```

- `{x_campfire_backing: <id or name>}` names the style a song plays: a built-in's id, or the `name` of a style
  environment (exact, trimmed). It is custom metadata (`ChordProMetadata.custom`), which nothing draws.
- The environment is delegated, like `abc`: no chords, markup, or `#` comments of ChordPro's inside it, and the parser
  leaves it out of the song altogether (not even a `Verbatim` run), so the song view and the PDF never draw it, and the
  section it stands in goes on around it. Its name is the `name="…"` attribute, or a value written as no attributes.
- A track is a line `<instrument>: <steps>`, or `<name> <instrument>: <steps>` where two tracks share an instrument. A
  line opening with `#` or `{`, and one with no header before a colon, is no track.
- Instruments (`BackingInstrument`, any case): `kick`, `snare`, `hat`, `openhat`, `rim`, `clap` (drums), `bass`,
  `guitar`, `pad`. Any other is kept as written and muted.

| Token | Step |
|---|---|
| `.` | rest |
| `x` / `X` | a hit / an accented hit: a drum's hit, or the whole chord struck |
| `R` (`r`) `3` `5` `7` `8` | the chord's root, third, fifth, seventh, or the root an octave up |
| `-` | the sound before lasts through this step too (after a rest, a rest) |
| `~` | the whole chord, held until the next step that sounds or the bar's end |
| `\|` | between the bars of a longer pattern, with or without spaces |
| `strum` | the whole pattern: the grid's own strum row (`\|S`) |

- Reading is total: any other token is a rest, and a bar of no steps is none. A bar's step count is its subdivision
  (eight steps in 4/4 are eighths), each bar and each track its own.
- `withStyle` edits the text: a track line still reading as its track is kept as written, as is every other line of
  the environment, and a rewritten or added line takes the column of the track lines before it. An unchanged style is
  the text itself. `linesOf` writes a new environment aligned in one column.
- Not v1, with room left: a `part="…"` attribute (the writer never rewrites an environment's start line, so any
  attribute beside `name` is kept) and fills (a header ending in a word that is no instrument, such as `kick fill:`,
  is a muted track to this reader, so a fill written later is silent here rather than played as a beat).
