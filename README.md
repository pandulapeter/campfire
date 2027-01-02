<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
<h1><img src="documentation/images/icon.svg" width="36" height="36" align="top" alt=""> Campfire</h1>

### A free songbook for your lyrics and chords.

Campfire keeps your repertoire ready for rehearsal and the stage, on whatever screen you play from, and makes backing tracks from your songs' own chords.

**[Open in your browser](https://campfire-songbook.com/app/)** · [Download](#get-campfire) · [Guides](https://campfire-songbook.com/support/) · [Website](https://campfire-songbook.com/)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="documentation/screenshots/hero-dark.webp">
  <img src="documentation/screenshots/hero-light.webp" width="100%" alt="Campfire on three devices: Amazing Grace on a tablet, with its chord grid, sheet music, and picking pattern beside the verses and the chord diagrams, a song and its backing style in the editor on a laptop behind it, and the song list on a phone.">
</picture>

- **Every platform.** Android, iOS, iPadOS, Windows, macOS, Linux, and the browser, in 16 languages.
- **Works offline.** Songs are stored on your device, so a venue without signal is no problem.
- **No ads, no account.** No tracking, subscription, in-app purchases, or song limits either.
- **Plain files.** Every song is a [ChordPro](https://www.chordpro.org/chordpro/chordpro-introduction/) text file, so your library is never locked in.

## What it does

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="documentation/screenshots/features-dark.webp">
  <img src="documentation/screenshots/features-light.webp" width="100%" alt="Three phones: a backing track playing from its step grid, a setlist with its countdown and running time, and the tuner over the sheet music of a song.">
</picture>

- **Bring your songs in.** Campfire has no song catalogue: the library is yours. Open a PDF, a Word document, a ChordPro file, or a MusicXML score, paste a chord sheet or the address of a web page, or move a whole library over from another songbook app's backup. Everything is converted on your device.
- **While you play.** Songs are laid out in as many columns as fit at your text size. Turn pages with a tap, a key, or a pedal, or let the song scroll by itself. A second screen shows the lyrics to the audience.
- **The visual editor.** Fix a song where it stands on the page: drag a chord onto the letter it belongs on, and type the lyrics around it.
- **A musician's toolbox.** Change the key or set a capo, and see chord diagrams and scales for guitar, ukulele, mandolin, banjo, or keyboard, in your tuning. A metronome and a tuner are built in.
- **Backing tracks.** Drums, bass, guitar, keys, and more follow a song's chords, synthesized on your device. Pick a built-in style, or write your own on a step grid.
- **Setlists and sharing.** Put songs in order for a gig, each with its own key, capo, and tempo, then print the set as a PDF, or share it as a link or a QR code.

Step-by-step [guides](https://campfire-songbook.com/support/) cover the most common tasks.

## Your songs stay yours

Your library stays on your device, and no account is needed to use it. Sync is optional, through your own Dropbox or Google Drive: Campfire has no server, so your files go straight to your own storage. Shared links are kept there too.

The only thing counted is how many copies of the app are in use. The installed apps ask the website for a newer version at most once a day, sending only their platform and version, which you can turn off in Settings → Features. The web app has to check for updates whenever it starts, and is counted once a day. The [Privacy Policy](https://campfire-songbook.com/privacy/) has the details.

## Get Campfire

The same app on every platform, and in the browser with nothing to install.

<a href="https://campfire-songbook.com/app/"><img src="documentation/images/badge_web.png" alt="Campfire in the browser" height="40" /></a>
<a href="https://play.google.com/store/apps/details?id=com.pandulapeter.campfire"><img src="documentation/images/badge_android.png" alt="Campfire for Android" height="40" /></a>
<a href="https://apps.apple.com/app/id6815160850"><img src="documentation/images/badge_ios.png" alt="Campfire for iOS and iPadOS" height="40" /></a>
<a href="https://apps.apple.com/app/id6815160850"><img src="documentation/images/badge_macos.png" alt="Campfire for macOS" height="40" /></a>
<a href="https://apps.microsoft.com/detail/9MSR62F288M1"><img src="documentation/images/badge_windows.png" alt="Campfire for Windows" height="40" /></a>
<a href="https://github.com/pandulapeter/campfire/releases/latest"><img src="documentation/images/badge_linux.png" alt="Campfire for Linux" height="40" /></a>

## Under the hood

Campfire is a [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) project targeting Android, iOS, desktop (JVM), and the web (Kotlin/Wasm).
The whole interface is written once with [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/) and [Material 3 Expressive](https://m3.material.io/blog/building-with-m3-expressive), with navigation handled by [Jetpack Navigation 3](https://developer.android.com/guide/navigation/navigation-3) and dependencies wired together at compile time using [Koin Annotations](https://insert-koin.io/).
Platform-specific code is limited to thin shells: file pickers, system bars, share and "open with" intents, and the storage behind the library, which is a plain folder on Android, iOS, and desktop, and the Origin Private File System in the browser.

The code is split into small modules with a strict `api` / `implementation` boundary at every layer: `presentation` modules for the screens, one per screen or feature, around a single ViewModel, a `domain` layer of single-method use cases, repositories on top of local and remote data sources, and the `app` modules that hold each platform's entry point.
The ChordPro parser, transposer, and serializer live in a dependency-free `chordpro` module, so the format logic can be tested and reused independently of any UI or storage.
The metronome is a self-contained `metronome` module of its own: every click is placed by sample count rather than by a timer, so it never drifts, and its sounds are synthesized in Kotlin behind one audio output per platform. The `tuner` module beside it reads the microphone with the McLeod pitch method and plays its reference tones the same way.

Everything the app owns is a plain file: songs are `.cho` files and setlists are small JSON documents, so nothing is locked inside a database.
The backing a song plays is written into its own file as ChordPro directives that other ChordPro apps ignore, specified in [documentation/BACKING_FORMAT.md](documentation/BACKING_FORMAT.md).
So is what is drawn on it, specified in [documentation/DRAWING_FORMAT.md](documentation/DRAWING_FORMAT.md).
Syncing is a pure planning step over file hashes and a remote listing, run against a provider interface that Dropbox and Google Drive implement through OAuth in the user's own account, which is why no backend of Campfire's own is needed.
Real-time sync between devices is achieved by lifecycle-aware HTTP long polling on Dropbox and by polling Google Drive's change feed.

A fresh clone builds every target without keys or accounts (sync is then not configured): `./gradlew :app:desktop:run` starts the desktop app, and `./gradlew desktopTest` runs the tests. [CONTRIBUTING.md](CONTRIBUTING.md) has the rest.

## Roadmap

What's currently being worked on and what's planned next, without specific dates, is in [documentation/ROADMAP.md](documentation/ROADMAP.md).

## Contributing

Bug reports and ideas are welcome as [issues](https://github.com/pandulapeter/campfire/issues). If you would like to send code, please read [CONTRIBUTING.md](CONTRIBUTING.md) first.

## License

Copyright (c) Péter Pandula 2017-2026. This software is licensed under the
[Mozilla Public License 2.0](LICENSE).

The MPL is a file-level copyleft license, which means you are welcome to reuse any part of Campfire — the ChordPro
parser, the sync engine, a single screen — in your own project, open source or not. If you modify one of the files in
this repository, that file has to stay under the MPL and its source has to be available; anything new you write
alongside it is yours, under whatever license you choose.

The name *Campfire*, the app icon, and the other branding assets are **not** covered by the license and remain the
author's. The MPL grants no trademark rights (section 2.3), so a fork has to ship under a name and an icon of its own.

### Third-party software

Campfire is built with the work of others, which keeps its own license. The full list, with each component's copyright
and license, is in [documentation/THIRD_PARTY_SOFTWARE.md](documentation/THIRD_PARTY_SOFTWARE.md).
