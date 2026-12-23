<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
<a href="https://youtu.be/xYM8IPJQj94"><img src="documentation/images/promo_video.jpg" alt="Watch the Campfire promo video on YouTube" width="100%" /></a>

[Campfire](https://campfire-songbook.com/) is a songbook app for people who play music. It keeps your lyrics and chords in one place, lays them out to be read while your hands are busy with an instrument, and can play synthesized backing tracks that follow the chords. It runs on Android, iOS, macOS, Windows, Linux, and the web.

The app doesn't come with a song catalogue: you fill it with your own songs, written in the built-in editor or imported from the files, websites, and apps you already use. Every song is saved as a plain-text [ChordPro](https://www.chordpro.org/chordpro/chordpro-introduction/) file, so your library is never locked in.

<img src="documentation/screenshots/01.webp" width="32%" /> <img src="documentation/screenshots/02.webp" width="32%" /> <img src="documentation/screenshots/03.webp" width="32%" />

- **Import:** paste or share a chord sheet, or open PDF, Word, and ChordPro files and other songbook apps' backups. Everything is converted on your device.
- **Read:** songs fill the screen in as many columns as fit. Turn pages with a tap, a key, or a pedal, or let the song scroll by itself. Singers can hide the chords.
- **Play:** change the key or set a capo, and see chord diagrams for guitar, ukulele, mandolin, banjo, or keyboard, in alternate tunings too.
- **Backing:** drums, bass, guitar, keys, and more follow a song's chords. Pick a built-in style, or draw your own step by step on a grid.
- **Practice:** a metronome, a tuner, and a library of scales drawn on your instrument.
- **Setlists:** put songs in order for a gig, each with its own key, capo, and tempo.
- **Share:** send songs and setlists as printable PDFs, ChordPro files, or links.

<img src="documentation/screenshots/04.webp" width="32%" /> <img src="documentation/screenshots/05.webp" width="32%" /> <img src="documentation/screenshots/06.webp" width="32%" />

Campfire is **Free and open source**, with no ads and no tracking. **No account** is needed to use it. Your library stays on your device and works offline (on the web, after the first visit).
**Optional sync** is possible through your own Dropbox or Google Drive. Connecting either allows sharing songs or setlists as a link or QR code that anyone can open in Campfire without an account.

The only form or analytics is counting the anonymous calls for the [update check](https://campfire-songbook.com/privacy/#update-check), at most once a day, which you can turn off in Settings → Features.
The [Privacy Policy](https://campfire-songbook.com/privacy/) has the details.

## Get Campfire

The app is currently available for the following platforms:

<a href="https://play.google.com/store/apps/details?id=com.pandulapeter.campfire"><img src="documentation/images/badge_android.png" alt="Campfire for Android" height="32px" /></a>
<a href="https://apps.apple.com/app/id6815160850"><img src="documentation/images/badge_ios.png" alt="Campfire for iOS and iPadOS" height="32px" /></a>
<a href="https://apps.apple.com/app/id6815160850"><img src="documentation/images/badge_macos.png" alt="Campfire for macOS" height="32px" /></a>
<a href="https://apps.microsoft.com/detail/9MSR62F288M1"><img src="documentation/images/badge_windows.png" alt="Campfire for Windows" height="32px" /></a>
<a href="https://github.com/pandulapeter/campfire/releases/latest"><img src="documentation/images/badge_linux.png" alt="Campfire for Linux" height="32px" /></a>
<a href="https://campfire-songbook.com/app/"><img src="documentation/images/badge_web.png" alt="Campfire in the browser" height="32px" /></a>

## Under the hood

Campfire is a [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) project targeting Android, iOS, desktop (JVM) and the web (Kotlin/Wasm).
The whole interface is written once with [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/) and [Material 3 Expressive](https://m3.material.io/blog/building-with-m3-expressive), with navigation handled by [Jetpack Navigation 3](https://developer.android.com/guide/navigation/navigation-3) and dependencies wired together at compile time using [Koin Annotations](https://insert-koin.io/).
Platform-specific code is limited to thin shells: file pickers, system bars, share and "open with" intents, and the storage behind the library, which is a plain folder on Android, iOS and desktop and the Origin Private File System in the browser.

The code is split into small modules with a strict `api` / `implementation` boundary at every layer: a `presentation` module with the screens and the ViewModel, a `domain` layer of single-method use cases, repositories on top of local and remote data sources, and the `app` modules that hold each platform's entry point.
The ChordPro parser, transposer, and serializer live in a dependency-free `chordpro` module, so the format logic can be tested and reused independently of any UI or storage.
The metronome is a self-contained `metronome` module of its own: every click is placed by sample count rather than by a timer, so it never drifts, and its sounds are synthesized in Kotlin behind one audio output per platform. The `tuner` module beside it reads the microphone with the McLeod pitch method and plays its reference tones the same way.

Everything the app owns is a plain file: songs are `.cho` files and setlists are small JSON documents, so nothing is locked inside a database.
The backing a song plays is written into its own file as ChordPro directives that other ChordPro apps ignore, specified in [documentation/BACKING_FORMAT.md](documentation/BACKING_FORMAT.md).
So is what is drawn on it, specified in [documentation/DRAWING_FORMAT.md](documentation/DRAWING_FORMAT.md).
Syncing is a pure planning step over file hashes and a remote listing, run against a provider interface that Dropbox and Google Drive implement through OAuth in the user's own account, which is why no backend of Campfire's own is needed.
Real-time sync between devices is achieved by lifecycle-aware HTTP long polling on Dropbox and by polling Google Drive's change feed.

## Roadmap

What's currently being worked on and what's planned next, without specific dates is in [documentation/ROADMAP.md](documentation/ROADMAP.md).

## Contributing

Bug reports and ideas are welcome as [issues](https://github.com/pandulapeter/campfire/issues). If you would like to send code, please read [CONTRIBUTING.md](CONTRIBUTING.md) first.

## License

Copyright (c) Péter Pandula 2017-2026. This software is licensed under the
[Mozilla Public License 2.0](LICENSE).

The MPL is a file-level copyleft license, which means you are welcome to reuse any part of Campfire — the ChordPro
parser, the sync engine, a single screen — in your own project, open source or not. If you modify one of the files in
this repository, that file has to stay under the MPL and its source has to be available; anything new you write
alongside it is yours, under whatever license you choose.

The name *Campfire*, the app icon and the other branding assets are **not** covered by the license and remain the
author's. The MPL grants no trademark rights (section 2.3), so a fork has to ship under a name and an icon of its own.

### Third-party software

Campfire is built with the work of others, which keeps its own license. The full list, with each component's copyright
and license, is in [documentation/THIRD_PARTY_SOFTWARE.md](documentation/THIRD_PARTY_SOFTWARE.md).
