---
name: store-screenshots
description: Retake Campfire's store images for every platform and form factor — the store listings (Play Store, App Store, Mac App Store, Microsoft Store) in every language of the app, the Play Store feature graphic, and Apple's product page header and search results images. Renders them with the offscreen screenshot tool in tools/screenshots, checks them, frames the listings with their translated headlines and feature chips and composes the multi-device images, into a folder on the Desktop named after the version. Invoke this skill WHENEVER the user asks to retake, regenerate, refresh, or update the store screenshots / store images / listing screenshots, or to add, change, or reorder one of them. Not for the README banners or campfire-songbook.com's screenshots and link preview (that is website-screenshots), nor for screenshots taken to verify a change while developing (that is the run skill and the platform verification recipes).
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# Campfire store images

Every image is made from the desktop build drawn offscreen as each platform (the platforms share every line of the
interface and its bundled fonts), with that platform's scale and system bars. Nothing here touches the production apps:
the tool is `tools/screenshots`, which no app module depends on, and the only seam in the app is `PlatformImpersonation`
in `:presentation:foundation`'s desktop source set, which the desktop app never sets. See `tools/screenshots/CLAUDE.md` for how the
tool works.

**Publishing is the release's**: a release whose description says `<!-- screenshots: true -->` renders these same
images on CI and replaces them in every store (`.github/CLAUDE.md`). This skill is for looking at a change locally;
nothing here uploads anything. A new device or image also needs its entry in `.github/scripts/store_images.py`.

## What a run needs

- **The library**, committed in `tools/screenshots/library/`, holding only what the images show of each song (its
  rules are in `tools/screenshots/CLAUDE.md`): a shot that comes to show more of a song's words needs them written
  back into its file first. Never write into the user's real data folder. Its setlists are invented gigs
  with a film joke in each note; keep real people's events out of them.
- **Nothing else building in the clone** while a render runs: a jar rebuilt under it fails later shots with a
  `ClassNotFoundException` while the run still reports them written.
- **Pillow** for the contact sheets (`python3 -m pip install Pillow` where `import PIL` fails).

## Where everything goes

Everything lands in `~/Desktop/Campfire store images <version>/` (`campfire.versionName`), replaced by every run, as
PNG with no alpha channel (Apple refuses screenshots that have one, Play a feature graphic) but for Play's icon:

| What | Made from | File |
|---|---|---|
| Store listings (10 rows of 8 shots × every language; Play's foldable row is three devices' images, `ListingCanvas.kt`) | `Listing.kt`, `ListingShots.kt`, the texts in `documentation/store-listings/screenshot-texts/<language>.md`, `ListingChipIcons.kt` | `<store>/<language>/<device>-<n>.png` |
| Play Store feature graphic (every language) and icon | `Compositions.kt` | `google-play/<language>/feature-graphic.png`, `google-play/icon.png` |
| Apple's product page header and search results image (every language; the caption is `search-results` in the texts) | `Compositions.kt` | `app-store/<language>/header.png`, `app-store/<language>/search-results.png` |
| Microsoft's poster and box art (the same in every language) | `Compositions.kt` | `microsoft-store/<language>/poster-art.png`, `microsoft-store/<language>/box-art.png` |

The README's banners and the website's link preview show the same shots: say so when a shot changed, since they are
the `website-screenshots` skill's to remake. Raw renders go to the gitignored `tools/screenshots/renders/`, replaced on
every run. The images themselves live outside the repository (the stores take them from the Desktop folder), so
nothing of them is committed; an edit to the shots, texts, or tools is committed as the `commit-messages` skill says.

## Steps

1. **Render.** `./gradlew :tools:screenshots:run --args="--only listing,store-banners" > <scratchpad>/render.log 2>&1` in the
   background, and beside it, under Monitor (30 minutes, re-armed while the render runs),
   `tools/screenshots/progress.sh <scratchpad>/render.log`: it prints the shots done and the time left every two
   minutes, relayed to the user as they come, and stops once the build ends (a render without
   `--out` empties `renders/` first, so nothing else may render in the clone until the framing is done) (one app start
   per image, a few seconds each; the listing is 10 rows × 8 shots × 16 languages, about 1,300 images, about an hour): every screen of `listing` on every
   listing `Device` in every language, into `renders/<row label>/<language>/`, and the stores' shots of `Banners.kt`.
   `--only` also takes device enum names and shot ids. `--languages el` renders, and with `--frame` frames, only those
   languages (a new one's check; give its framing an `--out` of its own, since framing replaces the folder). A failed render is reported and the run goes on; grep the log
   for `Exception` as well, since a broken class fails a shot that still counts as written.
2. **Check the renders**: a contact sheet per device and language (PIL), then anything that looks off at full size —
   the theme, nothing loading, no stray dialog or snackbar, the shot's rules (below), text fitting in every language.
   Fix the shot or the tool and render again rather than framing a bad image.
3. **Frame**: `./gradlew :tools:screenshots:run --args="--frame store"` (a few minutes, told to the user when it
   starts and ends; it reports any render or text missing). Look at a contact sheet per store and language and at every composed image: the headline and the
   chips about as large as on the images beside it. The framing sets a text too long for its image smaller and warns of
   one under 80%, which gets shorter words in its `screenshot-texts` file (`check_store_listings.py` holds them to their
   limits); then frame again, no render needed.
4. **Report** the Desktop folder, what was rendered and framed, and anything that looked off.

## The shots and their rules

The listing alternates two dark, two light: 1–2 dark, 3–4 light, 5–6 dark, 7–8 light. Shared rules: the store
screenshots are shown at 9:41 on Wednesday, October 7, 2026 (setlist dates are moved with the run's day, so their
countdowns always read the same); the iPhone Duo is always part of the listing, shown unfolded and on its side
(its inner display, 2853×2007 at 3x, as the iOS 27.1 simulator lays it out: no status bar across the top, but an 84pt
strip along the right edge that the app is inset from and draws under, with the time and the status ring at its top,
insets of 16pt at the top and 34pt at the bottom, and no home indicator drawn); Google Play's foldable row shows a
square and a 4:3 foldable unfolded and the 4:3 one folded, at the sizes Google asks for; the app icon anywhere in the
system chrome is the default gradient one; Share is shown on Android and iOS only; sync is a fake connected
account, "Connected as Péter Pandula"; only public domain songs are opened full screen in the listing.

An image shows one or two screens (`listing` in `Listing.kt`), two of them the same device twice but for the last. **A
computer's images show nothing but computers of its own kind**: Microsoft takes no screenshot with another platform's
device in it. Each image's headline and chips are in `documentation/store-listings/screenshot-texts`, by its id.

| # | Image | Screens (`ListingShots.kt`) |
|---|---|---|
| 1 | `song` | House of the Rising Sun at the largest text that breaks no line before its last word (`songFontScale`), with its picking pattern folded; a phone reads it in one column, the intro folded too, so that two verses show |
| 2 | `backing` | The Backing screen playing, its third beat lit: eighths on an upright screen, sixteenths on a wide one |
| 3 | `setlists` | Setlists by date: Frey-Tully Nuptials "In 2 days", open, Friday Night by the Lake "Tomorrow" |
| 4 | `chords-scales` | The chords of C on a ukulele, and in front the sheet of A minor pentatonic on a guitar |
| 5 | `editor` | House of the Rising Sun on the editor's Visual pane, a chord held on its way to the next syllable |
| 6 | `metronome-tuner` | The metronome on its first beat, and in front the tuner sheet over Home on the Range, the A string 4 cents flat; never the song of images 1 and 5 |
| 7 | `import-export` | The review of sixteen of the library's own songs, and in front Amazing Grace exported: PDF, A4, portrait, two columns, every option on |
| 8 | `library` | Songs, English only, by artist: a tablet with a phone in front; a computer has Amazing Grace on a second computer in front |

The Play Store feature graphic is the Android phone's `songs` and `song`; Apple's header the iPad's `setlists`, the
Mac's `song`, and the iPhone's `songs`, and its search results image the iPad's `song` and the iPhone's `tuner`, all dark. The README banners and the
link preview show these shots too, so a changed shot changes them: say so, and that the `website-screenshots` skill
publishes them.

## Changing a shot

The listing is `listing` in `Listing.kt`, in store order, its screens are `shots` in `ListingShots.kt`, and the other
multi-device images are in `Banners.kt`. A shot sets the preferences it needs (`preferences`, per device), prepares state a screen only reads as
it is first composed (`prepare`, e.g. a list's scroll position), then drives `CampfireViewModel` or taps what is
labelled with a string resource (`drive`, `tap`, `tapIfPresent`) — so it works in every language — and can catch a
metronome beat (`beat`). Keep each shot's rules in its comment and in the table above. A store takes at most eight shots, so a
new one replaces another: its headline and chips go into every language's `screenshot-texts` file and its chips' icons
into `ListingChipIcons.kt`. The composed images' layouts are `Compositions.kt`, each device a box in the
image's pixels with its tilt, the screen's slot an index into its banner in `Banners.kt`.

The system chrome is `SystemChrome.kt`, measured against the real systems (Android emulators, iOS simulators, the
desktop app's own window).
