# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Draws the flat, natural, and sharp signs (U+266D, U+266E, U+266F) into the bundled Inter files, which have none, and
the natural sign into the bundled JetBrains Mono files, which have the other two; and Apple's command sign (U+2318),
which neither has, into both.

Inter is the face every chord name is shown in, and without these glyphs a ♭ or ♯ would fall back to whatever font the
platform has (Skia's Roboto on the web, nothing at all in some PDF viewers), so a chord would look and measure
differently on every platform. The signs are built from each file's own stem width and cap height, so the three weights
match the letters around them, and sit raised the way chord symbols set them (`B♭m7`).

The command sign writes a keyboard shortcut on an Apple keyboard (`⌘S`). Without it the web, which has no fonts of its
own, measures a menu's shortcut hint before fetching a fallback for it and wraps the hint onto two lines; drawn from the
font's own stem, it also matches the ⇧ and arrows Inter has.

JetBrains Mono sets the editor, tabs, and chord grids, where a ChordPro `natural` symbol becomes a ♮; one drawn from a
fallback font would be another width and pull the columns after it out of line. A monospaced file (its `post` table
says so) gets only the natural, on its baseline, at its cap height, measured from its `|`, and centred in its one advance
width, as its own flat and sharp are.

Rerunning it replaces the glyphs it drew, so it is run again on any new subset of either font:

    pip install fonttools skia-pathops
    python3 tools/fonts/symbols.py presentation/resources/src/commonMain/composeResources/font/inter_*.ttf \
        presentation/resources/src/commonMain/composeResources/font/jetbrains_mono_*.ttf

Neither font's license reserves a font name, so the modified files keep theirs.
"""

import sys

import pathops
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

FLAT, NATURAL, SHARP = 0x266D, 0x266E, 0x266F
COMMAND = 0x2318

# The shapes below are drawn in Inter's units; a font with another em size has them scaled to it.
DESIGN_UNITS_PER_EM = 2048


def stem_width(font, character):
    """The width of the font's [character], which every stroke of the signs is measured from."""
    glyphs = font.getGlyphSet()
    pen = BoundsPen(glyphs)
    glyphs[font.getBestCmap()[ord(character)]].draw(pen)
    return pen.bounds[2] - pen.bounds[0]


def polygon(points):
    path = pathops.Path()
    path.moveTo(*points[0])
    for point in points[1:]:
        path.lineTo(*point)
    path.close()
    return path


def bar(x0, x1, y_left, rise, thickness):
    """A slanted bar from x0 to x1 whose centre line starts at y_left and rises by `rise`, `thickness` tall."""
    half = thickness / 2
    return polygon([(x0, y_left - half), (x1, y_left + rise - half), (x1, y_left + rise + half), (x0, y_left + half)])


def union(paths):
    result = pathops.Path()
    for path in paths:
        result = pathops.op(result, path, pathops.PathOp.UNION)
    return result


def sharp(stem, bottom, top):
    """Two thin uprights, the right one set higher, crossed by two thick bars rising to the right."""
    vertical = stem * 0.72
    thickness = stem * 0.86
    gap = 250 + stem * 0.25
    overhang = 150 + stem * 0.15
    rise = 190
    stems_left = overhang
    stems_right = stems_left + 2 * vertical + gap
    right = stems_right + overhang
    height = top - bottom
    offset = rise * 0.6
    paths = [
        polygon([(stems_left, bottom), (stems_left + vertical, bottom), (stems_left + vertical, top - offset), (stems_left, top - offset)]),
        polygon([(stems_right - vertical, bottom + offset), (stems_right, bottom + offset), (stems_right, top), (stems_right - vertical, top)]),
    ]
    for centre in (0.36, 0.70):
        paths.append(bar(0, right, bottom + height * centre - rise / 2, rise, thickness))
    return union(paths), right


def natural(stem, bottom, top):
    """The left upright comes down to the lower bar, the right one goes up to the upper bar, each cut along its slope."""
    vertical = stem * 0.72
    thickness = stem * 0.86
    gap = 220 + stem * 0.5
    rise = 150
    width = 2 * vertical + gap
    height = top - bottom
    half = thickness / 2
    slope = rise / width
    low_left = bottom + height * 0.3 - rise / 2
    high_left = bottom + height * 0.66 - rise / 2
    paths = [
        polygon([(0, low_left - half), (vertical, low_left - half + slope * vertical), (vertical, top), (0, top)]),
        polygon([
            (width - vertical, bottom),
            (width, bottom),
            (width, high_left + rise + half),
            (width - vertical, high_left + rise + half - slope * vertical),
        ]),
        bar(0, width, low_left, rise, thickness),
        bar(0, width, high_left, rise, thickness),
    ]
    return union(paths), width


def flat(stem, bottom, top):
    """An upright with a bowl on its lower half that swells to the right and comes to a point at its foot."""
    vertical = stem * 0.78
    thickness = stem * 1.05
    bowl_top = bottom + (top - bottom) * 0.56
    bowl_width = 330 + stem * 0.75
    x = vertical
    right = x + bowl_width
    bowl_height = bowl_top - bottom
    outer = pathops.Path()
    outer.moveTo(x, bottom)
    outer.cubicTo(x + bowl_width * 0.55, bottom + bowl_height * 0.22, right, bottom + bowl_height * 0.48, right, bottom + bowl_height * 0.72)
    outer.cubicTo(right, bowl_top - bowl_height * 0.06, x + bowl_width * 0.62, bowl_top + 30, x + bowl_width * 0.32, bowl_top + 20)
    outer.cubicTo(x + bowl_width * 0.1, bowl_top + 14, x, bowl_top - 50, x - 1, bowl_top - 130)
    outer.lineTo(x - 1, bottom)
    outer.close()
    inner_right = right - thickness
    inner_bottom = bottom + thickness * 0.75
    inner_top = bowl_top - thickness * 0.62
    inner_width = inner_right - x
    inner_height = inner_top - inner_bottom
    inner = pathops.Path()
    inner.moveTo(x - 1, inner_bottom)
    inner.cubicTo(x + inner_width * 0.55, inner_bottom + inner_height * 0.25, inner_right, inner_bottom + inner_height * 0.5, inner_right, inner_bottom + inner_height * 0.74)
    inner.cubicTo(inner_right, inner_top, x + inner_width * 0.55, inner_top + 10, x + inner_width * 0.25, inner_top - 15)
    inner.cubicTo(x + 10, inner_top - 25, x - 1, inner_top - 60, x - 1, inner_top - 100)
    inner.close()
    bowl = pathops.op(outer, inner, pathops.PathOp.DIFFERENCE)
    return union([polygon([(0, bottom), (vertical, bottom), (vertical, top), (0, top)]), bowl]), right


def circle(x, y, radius):
    """A circle of four cubic quarters."""
    k = radius * 0.5523
    path = pathops.Path()
    path.moveTo(x + radius, y)
    path.cubicTo(x + radius, y + k, x + k, y + radius, x, y + radius)
    path.cubicTo(x - k, y + radius, x - radius, y + k, x - radius, y)
    path.cubicTo(x - radius, y - k, x - k, y - radius, x, y - radius)
    path.cubicTo(x + k, y - radius, x + radius, y - k, x + radius, y)
    path.close()
    return path


def command(stem, size):
    """
    A square whose sides run on past its corners into a loop at each, three quarters of a circle as wide as the square,
    `size` across and tall, its strokes lighter than a letter's as Inter's arrows are.
    """
    thickness = stem * 0.62
    half = thickness / 2
    # The square's half side, which the loops' radius equals: the whole sign is six of them plus a stroke.
    side = (size - thickness) / 6
    reach = 2 * side
    paths = []
    for y in (-side, side):
        paths.append(polygon([(-reach, y - half), (reach, y - half), (reach, y + half), (-reach, y + half)]))
    for x in (-side, side):
        paths.append(polygon([(x - half, -reach), (x + half, -reach), (x + half, reach), (x - half, reach)]))
    for sx in (-1, 1):
        for sy in (-1, 1):
            cx, cy = sx * reach, sy * reach
            ring = pathops.op(circle(cx, cy, side + half), circle(cx, cy, side - half), pathops.PathOp.DIFFERENCE)
            # The quarter facing the square is where its sides cross instead.
            inner = side + thickness
            quarter = polygon([(cx, cy), (cx - sx * inner, cy), (cx - sx * inner, cy - sy * inner), (cx, cy - sy * inner)])
            paths.append(pathops.op(ring, quarter, pathops.PathOp.DIFFERENCE))
    sign = pathops.Path()
    union(paths).draw(TransformPen(sign.getPen(), (1, 0, 0, 1, size / 2, size / 2)))
    return sign, size


def add_glyph(font, codepoint, name, outline, width, side_bearing, scale=1):
    shifted = pathops.Path()
    outline.draw(TransformPen(shifted.getPen(), (scale, 0, 0, scale, side_bearing, 0)))
    shifted.simplify()
    pen = TTGlyphPen(None)
    # TrueType outlines run clockwise, the opposite of what Skia's path operations produce.
    shifted.draw(Cu2QuPen(pen, max_err=1.0, reverse_direction=True))
    glyph = pen.glyph()
    glyph.recalcBounds(font["glyf"])
    font["glyf"][name] = glyph
    if name not in font.getGlyphOrder():
        font.setGlyphOrder(font.getGlyphOrder() + [name])
    font["hmtx"][name] = (round(width * scale + 2 * side_bearing), glyph.xMin)
    for table in font["cmap"].tables:
        if table.isUnicode():
            table.cmap[codepoint] = name


def add_proportional(font):
    stem = stem_width(font, "l")
    cap = font["OS/2"].sCapHeight
    bottom = round(cap * 0.14)
    for codepoint, (outline, width), side_bearing in (
        (SHARP, sharp(stem, bottom, cap), 70),
        (FLAT, flat(stem, bottom, cap + 40), 90),
        (NATURAL, natural(stem, bottom, cap), 110),
        (COMMAND, command(stem, cap), 100),
    ):
        add_glyph(font, codepoint, "uni%04X" % codepoint, outline, width, side_bearing)


def add_monospaced(font):
    """The natural and command signs: JetBrains Mono draws its own flat and sharp, which stay."""
    scale = font["head"].unitsPerEm / DESIGN_UNITS_PER_EM
    advance = font["hmtx"][font.getBestCmap()[ord("l")]][0]
    stem = stem_width(font, "|") / scale
    cap = font["OS/2"].sCapHeight
    for codepoint, (outline, width) in (
        (NATURAL, natural(stem, 0, cap / scale)),
        (COMMAND, command(stem, min(cap, advance * 0.94) / scale)),
    ):
        add_glyph(font, codepoint, "uni%04X" % codepoint, outline, width, (advance - width * scale) / 2, scale)


def main(paths):
    for path in paths:
        font = TTFont(path)
        if font["post"].isFixedPitch:
            add_monospaced(font)
        else:
            add_proportional(font)
        font["maxp"].numGlyphs = len(font.getGlyphOrder())
        font.save(path)


if __name__ == "__main__":
    main(sys.argv[1:])
