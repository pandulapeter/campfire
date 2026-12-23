<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: SVG pictures and pictures within a line

**Status:** not started. Prompted by a ChordPro forum question about notating a fermata
([message 4120](https://groups.io/g/ChordPro/message/4120)), whose working answer is this file, the SVG's own lines left
out:

```
Nine [A]months or [G]better <img id="fermata" scale=0.25 w=0 dy=14/>still

{start_of_svg}
id=fermata
<svg xmlns="http://www.w3.org/2000/svg" version="1.0" width="56" height="31">
...
</svg>
{end_of_svg}
```

**Goal:** Campfire shows that song as ChordPro does, on the page and in the PDF.

## What ChordPro does

Read 2026-12-23 in its [image documentation](https://www.chordpro.org/chordpro/directives-image/) and in `Song.pm` and
`Delegate/SVG.pm` on its `master`:

- The lines of `{start_of_svg}` before the first `<svg` are `key=value` options; the directive takes the same ones, and
  its own win.
- A block with an `id` is an asset: it is not drawn where it is written, only where `{image: id=…}` or `<img id=…/>` names
  it. One without is drawn in place.
- `<img …/>` takes `src`, `id`, or `chord` (a chord diagram), and `width`, `height`, `dx`, `dy` (up is positive), `scale`
  (a factor, a percentage, or two of them), `align`, `bbox`, and `w` and `h`, the room it takes in the line: `w=0` takes
  none. Sizes are points, `em`, or `ex`.
- In the song above the picture is written after its use, so names are resolved once the whole song is read.

## What Campfire does now

- `ChordProSvgPictures.withNotices` leaves a block with an `id` out and puts a notice in place of any other.
- `ChordProMarkup` drops `<img>`; the file keeps it.
- `ImageBlocks` resolves `{image: id=…}` to a file only, and only one defined above it.
- `ui/notation` reads only the SVG abc2svg writes and is no general reader. `.svg` files are refused
  (`ImageFormats.isRefusedImage`), as some platforms cannot show them.

## Steps

1. **Draw an SVG.** Decide first between widening the common reader in `ui/notation` and a library: one drawing for every
   platform and for the PDF, no scripts, no address ever fetched, and nothing a small file can expand into (nested
   `<use>`, huge sizes). What it cannot draw keeps the notice. An SVG that names no color is drawn in the text's, so that it
   shows on a dark page.
2. **Blocks and `{image: id=…}`.** The model holds each picture with its options, found by `id` wherever it is written;
   the notice goes where the picture is drawn.
3. **Pictures within a line.** The markup reader keeps `<img>` as a place in the line's text, with the picture's size and
   offsets. Its room counts in the line's width, its height in the line's, and it wraps with the word it touches; chords
   keep their columns, and `w=0` moves nothing. `src` names a library file and is kept, exported, and synced as an
   `{image}`'s is, so whatever collects a song's pictures has to read `<img>` too. `chord` is left out at first.
4. **The PDF** places the same pictures from the same measurements.
5. **`.svg` files** as pictures, once step 1 draws them everywhere.

## Watch for

- An `<img>` that cannot be drawn must not move the words: nothing in its place, or its notice, never the tag.
- Drawings are placed by the words of a line, so a picture in it must not shift the positions they are stored by.
- Editing, transposing, and Prettify keep the tag and the block byte for byte.

## Tests

The model and the reader in `:libs:chordpro`; line widths, wrapping, and chord columns beside `ui/songView`'s; a render of the
song above on the page and in the PDF.
