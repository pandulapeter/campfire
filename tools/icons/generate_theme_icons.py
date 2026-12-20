# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Writes every app icon Campfire ships, in every theme color the app offers, out of the orange ones drawn by hand.

    python3 tools/icons/generate_theme_icons.py

Run from anywhere, with Pillow and NumPy installed (and on a Mac, for `iconutil`), after any of the sources in
`tools/icons/sources` (beside this script) has changed; the output is committed. The sources are the only icons that
are drawn: `ios/` is the iOS icon's light, dark and tinted appearance, `appIcon.icns` and `appIcon.ico` the packaged
macOS and Windows icons, `app_icon.png` the round one of the desktop windows and Linux, and `icon-192.png` the web's.
Every other icon is one of those with its orange moved to the seed of a palette (see MaterialColorSchemes.kt, whose
seeds SEEDS repeats), in Oklab so that the move keeps what the eye reads as the same lightness and saturation. A pixel
is moved in proportion to how much orange it has, so the white of the mark, the shadows and the dark icon's near-black
stay what they are while the fills, gradients and glows follow the color. No icon ends up more saturated than the
orange one, though, whatever its seed: the seeds are chosen for their palettes rather than their icons, and the
loudest of them would be louder than the rest of the set.

The app's own icon, and so every packaged one, is the promotional material's purple to orange gradient: its orange is
moved to the color the gradient has at that pixel's place along the diagonal, which is read off the background of
Android's launcher icon (see GRADIENT_SOURCE), so that every platform's icon is the same gradient to the pixel. The
orange is a theme color like the rest, whose icons are the sources as they are.

What is written, for every color:

- iOS: the `AppIcon` set for the app's own color, and an `AppIcon-<Color>` alternate icon set for the others, each
  with its light, dark and tinted appearance.
- The web: `icon-192-<color>.png`, the favicon and the loading screen's icon. The app's own is named like the others
  rather than after the page, because a browser keeps a favicon by its address and would go on showing an earlier icon
  that had the same one.
- The desktop: `app_icon.png` and `app_icon_<color>.png`, the window icon of Windows and Linux.
- Every platform: `media_logo/<color>.jpg`, the iOS icon's light appearance as the picture the media controls show for a
  song without a cover.

And, in the app's own colors alone, the packaged icons: `appIcon.icns` and `appIcon.ico`. Android's icons are not
written here: the app's own launcher icon and its Play listing icon (`app/android/appIcon.png`) are drawn as they are,
and the launcher icons of the theme colors are an adaptive icon over each seed - see `res/mipmap-anydpi` - so the seeds
below are repeated in `res/values/colors.xml` rather than written there, those this script brings down to the orange's
saturation already brought down.
"""

import os
import shutil
import subprocess
import tempfile

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SOURCES = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'sources')
IOS_ASSETS = os.path.join(ROOT, 'app/ios/iosApp/iosApp/AppIcons.xcassets')
WEB_RESOURCES = os.path.join(ROOT, 'app/web/src/wasmJsMain/resources')
DESKTOP_DRAWABLES = os.path.join(ROOT, 'app/desktop/src/main/composeResources/drawable')
DESKTOP_RESOURCES = os.path.join(ROOT, 'app/desktop/src/main/resources')
MEDIA_LOGOS = os.path.join(ROOT, 'presentation/resources/src/commonMain/composeResources/files/media_logo')

# The background of Android's launcher icon, which the gradient of the app's own icons everywhere else is read from.
GRADIENT_SOURCE = os.path.join(ROOT, 'app/android/src/main/res/mipmap-xxxhdpi/ic_launcher_background.webp')

SOURCE_SEED = '#F57C00'

# The seed of the app's own icons, which is not one color but the gradient read from GRADIENT_SOURCE. The orange is
# replaced by it outright rather than moved, since the sources shade their orange - lighter at the top, a long shadow
# under the mark - and that shading on top of a gradient that already runs from dark to light washes its purple out
# and makes it another icon than the flat one Android's is.
GRADIENT = 'gradient'

# The gradient for the dark iOS icon, whose orange is moved like any other seed's: that icon is a glow on near-black,
# and replacing the dim orange of the glow outright would light up its whole background.
GRADIENT_GLOW = 'gradient-glow'

# A gray as light as the orange, for the dark iOS icon: its mark is a glow on near-black, which any darker gray dims.
SAME_LIGHTNESS_GRAY = 'same-lightness-gray'

# UserPreferences.ThemeColor ids, in the order the preference declares them, with the light and the dark seed of each.
# SYSTEM has no icon of its own: where it is offered the operating system draws the icon, and everywhere else it falls
# back to the app's own.
SEEDS = {
    'campfire': (GRADIENT, GRADIENT_GLOW),
    'red': ('#D32F2F', '#D32F2F'),
    'orange': (SOURCE_SEED, SOURCE_SEED),
    'yellow': ('#FBC02D', '#FBC02D'),
    'green': ('#43A047', '#43A047'),
    'teal': ('#00796B', '#00796B'),
    'blue': ('#1976D2', '#1976D2'),
    'purple': ('#7B1FA2', '#7B1FA2'),
    'pink': ('#E91EAF', '#E91EAF'),
    'gray': ('#707070', SAME_LIGHTNESS_GRAY),
}

GAMUT_TOLERANCE = 1e-4
GAMUT_MAPPING_STEPS = 20

# The sizes Windows asks an icon file for, up to the largest one the format has room for.
ICO_SIZES = [(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)]


def srgb_to_linear(c):
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


def linear_to_srgb(c):
    c = np.clip(c, 0, 1)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055)


def to_oklab(rgb):
    r, g, b = (srgb_to_linear(rgb[..., i]) for i in range(3))
    l = np.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    m = np.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    s = np.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    return np.stack([
        0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
    ], -1)


def oklab_to_linear(lab):
    lightness, a, b = lab[..., 0], lab[..., 1], lab[..., 2]
    l = (lightness + 0.3963377774 * a + 0.2158037573 * b) ** 3
    m = (lightness - 0.1055613458 * a - 0.0638541728 * b) ** 3
    s = (lightness - 0.0894841775 * a - 1.2914855480 * b) ** 3
    return np.stack([
        4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s,
    ], -1)


def from_oklab(lab):
    return linear_to_srgb(oklab_to_linear(lab))


def oklch_to_linear(lightness, chroma, hue):
    return oklab_to_linear(np.stack([lightness, chroma * np.cos(hue), chroma * np.sin(hue)], -1))


def in_srgb_gamut(lightness, chroma, hue):
    linear = oklch_to_linear(lightness, chroma, hue)
    return ((linear >= -GAMUT_TOLERANCE) & (linear <= 1 + GAMUT_TOLERANCE)).all(-1)


def gamut_mapped_chroma(lightness, chroma, hue):
    """The chroma a color can keep with its lightness and hue unchanged and still be one sRGB can show, found by
    bisection. Clipping every channel on its own instead, which is what converting an out of gamut color does, moves
    the hue and saturates the color further, and a pixel pushed past the edge turns neon rather than as strong as the
    screen allows."""
    low, high = np.zeros_like(chroma), chroma
    for _ in range(GAMUT_MAPPING_STEPS):
        middle = (low + high) / 2
        fits = in_srgb_gamut(lightness, middle, hue)
        low, high = np.where(fits, middle, low), np.where(fits, high, middle)
    return np.where(in_srgb_gamut(lightness, chroma, hue), chroma, low)


def oklch(hex_color):
    rgb = np.array([int(hex_color[i:i + 2], 16) / 255 for i in (1, 3, 5)])
    lightness, a, b = to_oklab(rgb)
    return lightness, np.hypot(a, b), np.arctan2(b, a)


def gradient_oklch(width, height):
    """The lightness, chroma and hue GRADIENT_SOURCE has at every pixel of an image of this size, by the pixel's place
    along the diagonal from the top left corner to the bottom right one. The source is sampled along its own diagonal
    rather than interpolated between its two ends, because its middle is not the midpoint of either in any color
    space."""
    source = np.asarray(Image.open(GRADIENT_SOURCE).convert('RGB')).astype(float) / 255
    steps = min(source.shape[0], source.shape[1])
    lab = to_oklab(source[np.arange(steps), np.arange(steps)])
    y, x = np.mgrid[0:height, 0:width]
    position = (x / max(width - 1, 1) + y / max(height - 1, 1)) / 2
    lab = lab[np.rint(position * (steps - 1)).astype(int)]
    return lab[..., 0], np.hypot(lab[..., 1], lab[..., 2]), np.arctan2(lab[..., 2], lab[..., 1])


def recolor(image, seed):
    if seed == SOURCE_SEED:
        return image.convert('RGBA')
    pixels = np.asarray(image.convert('RGBA')).astype(float) / 255
    lab = to_oklab(pixels[..., :3])
    lightness, chroma, hue = lab[..., 0], np.hypot(lab[..., 1], lab[..., 2]), np.arctan2(lab[..., 2], lab[..., 1])
    source_lightness, source_chroma, source_hue = oklch(SOURCE_SEED)
    if seed == SAME_LIGHTNESS_GRAY:
        target_lightness, target_chroma, target_hue = source_lightness, 0, source_hue
    elif seed in (GRADIENT, GRADIENT_GLOW):
        target_lightness, target_chroma, target_hue = gradient_oklch(image.width, image.height)
    else:
        target_lightness, target_chroma, target_hue = oklch(seed)
        # A seed is chosen for the palette it spans, and some are far more saturated than the orange the icons were
        # drawn in (the pink by nearly half again). An icon moved to one of those in proportion would be louder than
        # the orange one, and mostly outside what sRGB can show, so no icon is let past the orange's saturation.
        target_chroma = min(target_chroma, source_chroma)
    # How much of the orange a pixel carries: the white mark and a gray shadow carry none and keep their lightness,
    # which moving every pixel by the same amount would turn into a tinted mark on a light color.
    weight = np.clip(chroma / source_chroma, 0, 1)
    if seed == GRADIENT:
        lightness = lightness + (target_lightness - lightness) * weight
        chroma = chroma + (target_chroma - chroma) * weight
        hue = target_hue
    else:
        lightness = lightness + (target_lightness - source_lightness) * weight
        chroma = chroma * target_chroma / source_chroma
        hue = hue + target_hue - source_hue
    chroma = gamut_mapped_chroma(lightness, chroma, hue)
    rgb = from_oklab(np.stack([lightness, chroma * np.cos(hue), chroma * np.sin(hue)], -1))
    result = np.concatenate([rgb, pixels[..., 3:]], -1)
    return Image.fromarray((result * 255 + 0.5).astype(np.uint8), 'RGBA')


def save(image, path, opaque=False):
    # The iOS icons have to be opaque: App Store Connect refuses an icon with an alpha channel.
    (image.convert('RGB') if opaque else image).save(path, optimize=True)


def iconset(icns, directory):
    """The images of an `.icns` file, as the `.iconset` folder `iconutil` makes of it."""
    path = os.path.join(directory, 'icon.iconset')
    subprocess.run(['iconutil', '-c', 'iconset', icns, '-o', path], check=True)
    return path


def write_ios_icon_set(name, light, dark, tinted):
    directory = os.path.join(IOS_ASSETS, f'{name}.appiconset')
    os.makedirs(directory, exist_ok=True)
    save(light, os.path.join(directory, 'icon.png'), opaque=True)
    save(dark, os.path.join(directory, 'icon-dark.png'), opaque=True)
    # The tinted appearance is a gray image the system colors itself, so it is the same for every color.
    save(tinted, os.path.join(directory, 'icon-tinted.png'), opaque=True)
    shutil.copyfile(os.path.join(SOURCES, 'ios/Contents.json'), os.path.join(directory, 'Contents.json'))


def write_media_logo(color, light):
    os.makedirs(MEDIA_LOGOS, exist_ok=True)
    light.convert('RGB').save(os.path.join(MEDIA_LOGOS, f'{color}.jpg'), quality=85, optimize=True)


def write_packaged_icons(seed):
    with tempfile.TemporaryDirectory() as directory:
        source = iconset(os.path.join(SOURCES, 'appIcon.icns'), directory)
        for name in os.listdir(source):
            save(recolor(Image.open(os.path.join(source, name)), seed), os.path.join(source, name))
        subprocess.run(['iconutil', '-c', 'icns', source, '-o', os.path.join(DESKTOP_RESOURCES, 'appIcon.icns')], check=True)
    ico = recolor(Image.open(os.path.join(SOURCES, 'appIcon.ico')), seed)
    ico.save(os.path.join(DESKTOP_RESOURCES, 'appIcon.ico'), format='ICO', sizes=ICO_SIZES)


def main():
    ios_light = Image.open(os.path.join(SOURCES, 'ios/icon.png'))
    ios_dark = Image.open(os.path.join(SOURCES, 'ios/icon-dark.png'))
    ios_tinted = Image.open(os.path.join(SOURCES, 'ios/icon-tinted.png'))
    web_icon = Image.open(os.path.join(SOURCES, 'icon-192.png'))
    window_icon = Image.open(os.path.join(SOURCES, 'app_icon.png'))
    for color, (seed, dark_seed) in SEEDS.items():
        is_own = color == 'campfire'
        light = recolor(ios_light, seed)
        write_media_logo(color, light)
        write_ios_icon_set(
            name='AppIcon' if is_own else f'AppIcon-{color.capitalize()}',
            light=light,
            dark=recolor(ios_dark, dark_seed),
            tinted=ios_tinted,
        )
        save(recolor(web_icon, seed), os.path.join(WEB_RESOURCES, f'favicon-{color}.png'))
        save(recolor(window_icon, seed), os.path.join(DESKTOP_DRAWABLES, 'app_icon.png' if is_own else f'app_icon_{color}.png'))
        if is_own:
            write_packaged_icons(seed)


if __name__ == '__main__':
    main()
