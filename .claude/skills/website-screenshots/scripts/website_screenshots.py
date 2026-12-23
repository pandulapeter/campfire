# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Copies the website's screenshots from a render of the tool's `website` set into campfire-songbook.com's repository:
every `<name>.png` of the render's Website folder as `assets/screenshots/<name>.webp`, scaled to the size the site
draws that device at (SIZES, which the pages' width and height attributes and the stylesheet's aspect ratios repeat),
and, when one is given, the link preview the screenshot tool composed as `assets/og-image.jpg`, at the size of the one it
replaces.
The one render that is not a screenshot of a device, `page-export.png`, is the Share song screen in the dark theme,
of which the site shows the PDF's page alone, in a Share song screen it draws itself: the page is cut out of it, without
its border, and saved PAGE_WIDTH wide as `page-export.webp`.
The renders of the app's other languages, in a folder per language (`hu/<name>.png`), go to the same folder under
`assets/screenshots` (`hu/<name>.webp`), where the site's pages in that language find them; one that comes out the
same as the English one (nothing in it is translated) is left out, and an earlier copy of it removed, so those pages
show the English file, which the visitor's browser may already have.
The repository is the one passed with --website, or else a sibling of this one named as the owner's checkout
is (CampfireWebsite) or as a plain clone is (campfire-website); where none is there, it stops and says so. A --website
folder that is empty or not there yet gets the website's tree of these images alone, which is how the release's
screenshots.yml lays them out for its website-screenshots job to copy into a checkout. A file the site no longer links stays where it is: remove it there.

Usage: python3 -I website_screenshots.py <render folder>/Website [--link-preview <png>] [--website <repo>]
"""

import argparse
import pathlib
import sys

from PIL import Image, ImageChops

SIBLINGS = ("CampfireWebsite", "campfire-website")
# The page draws each device no wider than it ever needs: at its widest a laptop or a tablet screen is about 600 CSS
# pixels across, so 1200 device pixels on a 2x screen, and a phone 170, so 340. Each is saved at about that, in its own
# proportions, which keeps the text sharp at the fewest bytes. The picture of a
# guide is shown up to 300 CSS pixels wide and is there to be read, so it is saved a little larger than twice that.
SIZES = {"phone": (450, 978), "tablet": (1200, 900), "laptop": (1200, 753), "guide": (720, 1080)}
# The page of the PDF export, which the site's own Share song screen shows about 530 CSS pixels wide at its largest.
PAGE = "page"
PAGE_WIDTH = 800
# The page's border, a device pixel or two wide, and the pixel it is blended into the page by, left out of the cut.
PAGE_BORDER = 4
OG_SIZE = (1200, 630)
QUALITY = 86


def website_assets(website):
    """The website repository's assets folder: the one asked for, which has to exist, or the first sibling found."""
    if website is not None:
        assets = website / "assets"
        if not website.exists() or not any(website.iterdir()):
            assets.mkdir(parents=True)
        elif not assets.is_dir():
            sys.exit(f"{website} is not the website's repository: it has no assets folder.")
        return assets
    projects = pathlib.Path(__file__).resolve().parents[5]
    return next((projects / name / "assets" for name in SIBLINGS if (projects / name / "assets").is_dir()), None)


def scaled(path, size):
    return Image.open(path).convert("RGB").resize(size, Image.Resampling.LANCZOS)


def mostly_white(image, vertical):
    """From the first to past the last of the image's columns (or rows, if vertical) that are white for more than half their length."""
    white = image.convert("L").point(lambda value: 255 if value >= 250 else 0)
    means = white.resize((1, image.height) if vertical else (image.width, 1), Image.Resampling.BOX).tobytes()
    found = [index for index, mean in enumerate(means) if mean > 127]
    return (found[0], found[-1] + 1) if found else (0, 0)


def page(path):
    """The PDF's page in a dark render of the Share song screen, where it is the one white sheet, scaled to PAGE_WIDTH."""
    image = Image.open(path).convert("RGB")
    left, right = mostly_white(image, vertical=False)
    top, bottom = mostly_white(image.crop((left, 0, right, image.height)), vertical=True)
    if right - left < image.width / 4 or bottom - top < image.height / 4:
        sys.exit(f"{path} shows no page to cut out: it has to be the Share song screen's PDF preview in the dark theme.")
    sheet = image.crop((left + PAGE_BORDER, top + PAGE_BORDER, right - PAGE_BORDER, bottom - PAGE_BORDER))
    return sheet.resize((PAGE_WIDTH, round(PAGE_WIDTH * sheet.height / sheet.width)), Image.Resampling.LANCZOS)


def sized(path):
    """A render as the site shows it: the page cut out of the export's, any other scaled to its device's size."""
    kind = path.stem.split("-")[0]
    return page(path) if kind == PAGE else scaled(path, SIZES[kind])


def same(image, english):
    """Whether image is the English one, so that a language's pages can show the English file instead."""
    return english is not None and image.mode == english.mode and image.size == english.size and ImageChops.difference(image, english).getbbox() is None


def write(image, output, english, **options):
    """Saves image as output, unless it is the same as the English image, in which case any earlier copy is removed."""
    if same(image, english):
        if output.exists():
            output.unlink()
        print(f"{output} left out: the same as the English one")
        return
    output.parent.mkdir(parents=True, exist_ok=True)
    image.save(output, "WEBP", method=6, **options)
    print(f"{output} {image.size} {output.stat().st_size // 1024} KB")


def copy_screenshots(renders, screenshots, english_renders=None):
    """Every render in the folder renders as a screenshot in screenshots, compared with the English renders if given."""
    for source in sorted(renders.glob("*.png")):
        english = sized(english_renders / source.name) if english_renders and (english_renders / source.name).exists() else None
        write(sized(source), screenshots / f"{source.stem}.webp", english, quality=QUALITY)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("renders", type=pathlib.Path)
    parser.add_argument("--link-preview", type=pathlib.Path)
    parser.add_argument("--website", type=pathlib.Path)
    arguments = parser.parse_args()
    if not any(arguments.renders.glob("*.png")):
        sys.exit(f"There are no renders in {arguments.renders}: render the website set first (--only website).")
    target = website_assets(arguments.website)
    if target is None:
        sys.exit(f"The website's repository is not next to this one ({' or '.join(SIBLINGS)}): pass its path with --website.")
    screenshots = target / "screenshots"
    copy_screenshots(arguments.renders, screenshots)
    for language in sorted(path for path in arguments.renders.iterdir() if path.is_dir()):
        copy_screenshots(language, screenshots / language.name, english_renders=arguments.renders)
    if arguments.link_preview is None:
        print("No link preview given (the screenshot tool composes it with --frame readme), so og-image.jpg is left as it was.")
        return
    og = target / "og-image.jpg"
    size = Image.open(og).size if og.exists() else OG_SIZE
    Image.open(arguments.link_preview).convert("RGB").resize(size, Image.Resampling.LANCZOS).save(og, "JPEG", quality=90, optimize=True)
    print(f"{og} {size} {og.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
