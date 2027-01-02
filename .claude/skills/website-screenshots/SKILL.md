---
name: website-screenshots
description: Retake campfire-songbook.com's images — its screenshots in every language of the app and its link preview (og-image.jpg) — and the README banners. Renders them with the offscreen screenshot tool in tools/screenshots, checks them, composes the link preview and the banners with it, and writes the website's images to the sibling CampfireWebsite repository and the banners to documentation/screenshots. Invoke this skill WHENEVER the user asks to retake, regenerate, refresh, or update the website screenshots, the link preview / og-image, or the README banners / README screenshots, or to add, change, or reorder one of them. Not for the store listings and the stores' other images (that is store-screenshots), nor for screenshots taken to verify a change while developing (that is the run skill and the platform verification recipes).
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# Campfire website and README images

Made like the store images (the `store-screenshots` skill): the desktop build drawn offscreen as each platform by
`tools/screenshots` (see its `CLAUDE.md`). A release whose description says `<!-- screenshots: true -->` renders and
commits them itself, to the website and to main (`.github/CLAUDE.md`); this skill is for looking at a change locally. The website's screenshots go to the site as rendered; its link preview and
the README's images are composed from the same tool's renders (`Compositions.kt`).

## What a run needs

- **The library**, committed in `tools/screenshots/library/`, holding only what the images show of each song (its
  rules are in `tools/screenshots/CLAUDE.md`): a shot that comes to show more of a song's words needs them written
  back into its file first. Never write into the user's real data folder.
- **Nothing else building in the clone** while a render runs.
- **Pillow** for the scripts (`python3 -m pip install Pillow` where `import PIL` fails).

## Where everything goes

| What | Made from | Ends up in |
|---|---|---|
| Website screenshots | `Website.kt` | `../CampfireWebsite/assets/screenshots/*.webp` (or `../campfire-website/`) at each file's own size, the other languages in `assets/screenshots/<language>/` |
| Website link preview | `Compositions.kt` | `../CampfireWebsite/assets/og-image.jpg`, 1200×630 |
| README images | `Compositions.kt` | `documentation/screenshots/hero-*.webp`, 1660×980, and `features-*.webp`, 1660×760, each `dark` and `light` |

The images are not committed, in either repository, unless the user asks: a release renders and commits them itself
(above), so a local run is a preview, and CampfireWebsite is another repository this one's workflow does not govern.
An edit to the shots or the tools is code, committed as the `commit-messages` skill says.

## Steps

1. **Render.** `./gradlew :tools:screenshots:run --args="--only website,readme-banners" > <scratchpad>/render.log 2>&1`
   in the background, and beside it, under Monitor (30 minutes, re-armed while the render runs),
   `tools/screenshots/progress.sh <scratchpad>/render.log`: it prints the shots done and the time left every two
   minutes, relayed to the user as they come, and stops once the build ends.
2. **Check every image**: a contact sheet per folder (PIL), then anything that looks off at full size — the theme,
   nothing loading, no stray dialog or snackbar, the rules below, text fitting. Fix the shot or the tool and render
   again rather than using a bad image.
3. **Compose** the banners and the link preview: `./gradlew :tools:screenshots:run --args="--frame readme"` writes
   the README's images into `documentation/screenshots` and the link preview into
   `tools/screenshots/renders/link-preview.png`. Look at each.
4. **The website**: `python3 -I .claude/skills/website-screenshots/scripts/website_screenshots.py
   tools/screenshots/renders/Website --link-preview tools/screenshots/renders/link-preview.png` writes every website
   screenshot at the size the site draws its device at (the script's `SIZES`), as WebP, and the link preview as `og-image.jpg`.
   Each language's renders (`renders/Website/<language>/`) go to `assets/screenshots/<language>/`, where the
   site's pages in that language pick them up; one identical to the English render is left out, so those pages fall
   back to the English file. It finds the website's repository as a sibling folder named `CampfireWebsite` (the
   owner's) or `campfire-website` (a plain clone), or where `--website <path>` says; where there is none it stops and
   asks for `--website`.
5. **Report** what was written where and anything that looked off.

## The shots and their rules

The README's images are composed in `Compositions.kt`, each in the dark and the light theme, between which the page
switches, both on the link preview's gradient of the app's purple and orange. The hero is the website's own iPad and
iPhone in front of the Mac's `editor`, which is in full screen, with no menu bar (`Device.MAC_FULL_SCREEN`), and has
to show the side panel with the song's backing style: the devices in front cover the rest of it. The features are the
iPhone's `backing`, `setlists`, and `tuner`. These, and the link preview (the Mac's `song` and the iPhone's `songs`,
dark), are the store listing's shots, under its rules (the `store-screenshots` skill's "The shots and their rules").
The README describes both images in their `alt` texts: a changed shot changes those too.

The website's shots are in `Website.kt`, every one in every language of the app: the three devices of the home page's
hero (the setlists on the Mac, Amazing Grace on the iPad, the song list on the iPhone) and the PDF export its tour
shows, of Amazing Grace too, the song the tour follows. Of the export the site shows only the PDF's first page, in a
Share song screen it draws itself in its own colors: `page-export` is rendered once, in the dark theme, where the page
is the one white sheet, and the script cuts the page out of it, so nothing may come to cover the page in that shot.
Everything else on that page is drawn by the page itself, from what its `tour-extract.py` copies out of this repository. The song files page under the site's
`support/` shows the iPad's Amazing Grace again, for its sheet music. The iPad's Amazing Grace is set at 120%, the largest size at
which its intro's 16 bars, the sheet music, and the picking pattern all fit its first column (at 130% the pattern runs
into the second), with its first three verses in the second column and its fourth on the next page: chords over lyrics,
sheet music, and a picking pattern. If the song, the
device, or the layout changes, find the size again by rendering every one from 80% to 140%. **Never fold the Chords
section (or anything else) to make a song fit.** The laptop is a Mac window with no system chrome at 1.32×, a maximized
window on a 14" MacBook Pro (`Device.LAPTOP`).

Each guide of the site (`support/<guide>/`) has one picture, `guide-<guide>` in `GuideShots.kt`, on `Device.GUIDE`: a
small phone screen with no system chrome, the same size in every language. Its shot presses the buttons the guide's steps
name, by their string resources, and fails where one is gone or the screen it ends on is not the one it should be. A step
that changes in the app is changed in the shot and in the guide's text together. The song is the public domain Red River
Valley, written into the library for these shots alone.

A new website image also needs the page that shows it, in the website's repository, and a size in the script's `SIZES`
if it is a new kind of device.
