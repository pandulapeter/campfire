# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Merges the letters of the scripts Inter and JetBrains Mono lack into the bundled files of both, so that they are drawn
alike on every platform and no text engine falls back to a face of the system's for them. Each script is a row of
`SCRIPTS` below: the upstream face its letters come from and the code points taken. Each bundled file takes them in its
own weight, scaled to its em:

    pip install fonttools
    python3 tools/fonts/script_faces.py <folder>

<folder> holds every row's `<face>-Regular.ttf`, `-Medium.ttf`, and `-Bold.ttf`: the unhinted static instances of the
notofonts GitHub releases, and `fonts/ttf` of Vazirmatn's.

A file keeps its own line metrics, names, and fixed pitch, so a line of Latin is as tall as it was and the editor's
columns stay: a script's tallest marks reach past the line instead. The layout features of each script come along (joined
letters, the placing of marks), and its copyright notice is added to the file's. Rerunning it replaces what it merged, so
another script is a row here, a run, and the face's license credited. `symbols.py` is run before it on a new subset.

A face whose license reserves its font name (the OFL's "Reserved Font Name") cannot be merged under another name's file
without a look at what that asks; none of those here does.
"""

import copy
import pathlib
import sys
import tempfile

from fontTools import subset
from fontTools.merge import Merger
from fontTools.ttLib import TTFont
from fontTools.ttLib.scaleUpem import scale_upem

ROOT = pathlib.Path(__file__).resolve().parents[2]
FONTS = ROOT / "presentation/resources/src/commonMain/composeResources/font"

SCRIPTS = {
    "Hebrew": ("NotoSansHebrew", [(0x0590, 0x05FF), (0xFB1D, 0xFB4F)]),
    # The letters of Arabic and Persian, their older presentation forms included, which some pages still spell words with,
    # and the joiners Persian spells words with, which a text engine choosing a font per character has to find here too.
    "Arabic": ("Vazirmatn", [(0x0600, 0x06FF), (0x200C, 0x200D), (0xFB50, 0xFDFF), (0xFE70, 0xFEFC)]),
}

# What a bundled file keeps of its own, which a merge would widen to the largest of its sources.
KEPT = {
    "hhea": ["ascent", "descent", "lineGap"],
    "OS/2": ["sTypoAscender", "sTypoDescender", "sTypoLineGap", "usWinAscent", "usWinDescent", "xAvgCharWidth", "panose", "fsSelection",
             "sxHeight", "sCapHeight"],
    "post": ["isFixedPitch", "underlinePosition", "underlineThickness", "italicAngle"],
}


def subsetted(font, unicodes):
    options = subset.Options()
    options.layout_features = ["*"]
    options.name_IDs = ["*"]
    options.name_languages = ["*"]
    options.notdef_outline = True
    options.glyph_names = True
    options.hinting = False
    options.drop_tables += ["FFTM"]
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=unicodes)
    subsetter.subset(font)
    return font


def code_points(ranges):
    return {code_point for start, end in ranges for code_point in range(start, end + 1)}


def merged(path, upstream):
    weight = path.stem.rpartition("_")[2].capitalize()
    base = TTFont(path)
    scripts = set().union(*(code_points(ranges) for _, ranges in SCRIPTS.values()))
    notices = [str(base["name"].getName(0, 3, 1, 0x409)).split("\n")[0]]
    subsetted(base, set(base.getBestCmap()) - scripts)
    kept = {table: {field: copy.deepcopy(getattr(base[table], field)) for field in fields} for table, fields in KEPT.items()}
    names = copy.deepcopy(base["name"])
    with tempfile.TemporaryDirectory() as folder:
        sources = [pathlib.Path(folder) / "base.ttf"]
        base.save(sources[0])
        for face, ranges in SCRIPTS.values():
            font = TTFont(upstream / f"{face}-{weight}.ttf")
            notices.append(str(font["name"].getName(0, 3, 1, 0x409)))
            subsetted(font, code_points(ranges))
            scale_upem(font, base["head"].unitsPerEm)
            sources.append(pathlib.Path(folder) / f"{face}.ttf")
            font.save(sources[-1])
        result = Merger().merge([str(source) for source in sources])
    for table, fields in kept.items():
        for field, value in fields.items():
            setattr(result[table], field, value)
    result["name"] = names
    for record in names.names:
        if record.nameID == 0:
            record.string = "\n".join(notices)
    return result


def main(upstream):
    for path in sorted(FONTS.glob("*.ttf")):
        merged(path, pathlib.Path(upstream)).save(path)
        print(f"{path.name}: {len(TTFont(path).getBestCmap())} characters, {path.stat().st_size} bytes")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
