<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Mac App Store

Store rules: the App Store's (`../app-store/en.md`), on the same app record: the name, subtitle, support URL, marketing URL,
and copyright are shared with iOS and are kept there; the description, promotional text, keywords, and review notes
are the Mac version's own. Every entitlement is justified under App Sandbox Information. The app is the desktop build,
so the text names a click, the keyboard, right-clicking, the Dock, and dragging onto the window, never touch, the share
sheet, or the wallpaper's colors.

## Promotional text (170 characters max)

```
New in 6.3: draw on your songs, show lyrics on a second screen, follow shared setlists, restore deleted songs, and import MusicXML scores.
```

## Description (4,000 characters max)

```
Campfire is a songbook app for lyrics and chords. Keep your chord sheets in one place, transpose them to a key you can sing, and read them while your hands are busy with an instrument. A metronome, a tuner, and a band to play along with come with every song.

A song flows into as many columns as the screen has room for.

You bring the songs: paste a chord sheet, import your files, or write your own. Campfire has no song catalog.

Bring your songs
• Paste a chord sheet, a web page, or just its link, or drag it onto the window: the clutter is left out, and the chords can be transposed
• Import ChordPro, text, PDF, Word, ABC, and MusicXML files, zip archives, and other songbook apps' backups

Read hands-free
• Turn a page or a column with a click, the arrow keys, or a Bluetooth page-turner pedal
• Or auto-scroll at each song's own speed
• Draw on a song with a pen and a highlighter, and your drawings appear in its PDF too
• An audience screen: the lyrics on your page in large text, on a second screen or in a window
• ABC tunes drawn as sheet music
• Pictures on a song's pages, and PDFs, recordings, or videos attached to it
• Adjustable text size, foldable sections, cover art, and links to recordings
• Chords above the lyrics, inside them, or hidden for singers
• Read only mode keeps a stray click from changing a song mid-set

Transpose, chords, and scales
• Transpose a song and set the capo: Campfire names the key the band hears, or moves only the shapes and keeps the key
• Chord diagrams for guitar, ukulele, mandolin, banjo, or keyboard, in alternate tunings too, and tabs moved to your instrument
• Every key's common chords, every scale drawn and played, and the scales that fit each song
• Chords in standard, German (H), Latin (Do Re Mi), Nashville, Roman, or Sargam notation

Setlists
• Play through the whole set, the tempo changing on the next bar or beat
• Every setlist keeps its own key, capo, and tempo for each song
• A gig date with a countdown, and the set's total running time
• Archive a setlist after the gig, or restore a deleted song or setlist within 30 days

Print, share, and sync
• Save a chord sheet or a setlist as a print-ready PDF, with your paper size and columns
• Share a song or setlist as a link or QR code: others can import it, or follow it to get your later changes
• Optional automatic sync of songs and settings through your own Dropbox or Google Drive

Tuner
• Tune a guitar, bass, ukulele, violin, mandolin, or banjo string by string, in many tunings, or any instrument chromatically
• It listens only while on screen and keeps nothing it hears

Metronome and backing tracks
• Every song keeps its own tempo, time signature, and accents, tempo changes included
• Tap tempo, subdivisions, and five sounds
• A flash on every beat, and it keeps going while you use other apps
• Backing tracks: a band plays a song's chords and tabs, or a progression, in styles you edit

Organizing and editing
• Search by title, artist, tag, or lyrics
• Select several songs to add to setlists, tag, or export
• Find a song's cover art and details online
• Right-click any song or setlist to open its menu
• Edit a song as it is drawn, or as ChordPro text

Make it yours
• Light and dark themes, a sepia slider, and ten color schemes
• The Dock icon follows the color you choose
• Switch off any feature you never use
• English, Hungarian, Romanian, German, Spanish, French, Italian, Hebrew, Portuguese, Polish, Czech, Slovak, Ukrainian, Dutch, Greek, and Persian, switchable inside the app

Your songs are yours
Your library is a folder of ChordPro text files on your device. Campfire works offline, needs no account, and collects nothing personal: no ads and no tracking. It goes online only when you ask, for your songs' pictures, for links you follow, and for an anonymous daily update check. You can export everything.

Campfire is open source under the Mozilla Public License 2.0.
```

## Keywords (100 bytes max)

```
metronome,chordpro,guitar,ukulele,mandolin,banjo,bass,piano,capo,transpose,tabs,scales,worship,sheet
```

## App Review Information: Notes (4,000 characters max)

```
Campfire has no account and nothing to sign in to. Two public-domain demo songs and a setlist are loaded on first launch, so every feature can be reviewed without adding content. The first launch also opens a short onboarding, which can be skipped.

New in 6.3.0:
• Draw on the song, in the menu of a song's page: a pen, a highlighter, and an eraser take the toolbar's place; Save writes the drawing into the song's file.
• Audience screen, in the same menu: pick a connected display, or New window on a Mac with one screen, to show the page's lyrics large there, following the page. Settings → Features → Audience screen turns it off.
• Follow, in the review a shared Dropbox or Google Drive link opens: the song or setlist stays read only and gets its sender's later changes. It needs a link somebody else shared.
• Delete song, in a song's menu on the Songs screen: the message that follows offers Undo, and Settings → Library → Recently deleted restores it for 30 days.
• Import files, in the New button's menu on the Songs screen, reads MusicXML scores too.
• Settings → Song: Show chords inline, Background behind chords, and Chord distance.

Files are only read and written where the user picks them in the system's open and save panels (Import files in the New button's menu on the Songs screen or in Settings → Library; Share or export in a song's or setlist's menu; Save QR code for a shared link; Files in the song editor's Image menu and Attachment), or dropped onto the window; the library itself stays inside the app's sandbox container.

The microphone is used only by the Tuner tab (and the tuner sheet opened from a song), and is asked for only when the user clicks the button on that page. It is listened to only while that page is on screen; nothing it hears is recorded, kept, or sent anywhere.

The one request the app makes on its own is the update check: at most once a day it downloads a small file from campfire-songbook.com (the app's own website) whose address names only the platform and the app's version, and, if a newer version is out, says so and offers to open the Mac App Store page. Nothing else is sent but the app's name and version in the request's User-Agent: no identifier and nothing of the user, the Mac, the settings, or the library. Settings → Features → Update check turns it off.

Every other network use is a feature the user starts: optional sync with the user's own Dropbox or Google Drive account (Settings → Library, not needed to review anything else); sharing a song or setlist as a public link in that same Dropbox or Google Drive; opening a shared link, which downloads it from dl.dropboxusercontent.com, www.googleapis.com, or, for a setlist the app's own website offers, campfire-songbook.com, with no account; following a shared Dropbox or Google Drive link instead, which asks the same service for its changes, at most once a minute and only with the app in front, until Unfollow; cover art for songs, an image downloaded from the address a song names and a search of MusicBrainz and the iTunes Search API, opened by clicking the cover in the "About the song" sheet; the song details lookup, which searches the same two services; pictures named by an https address, downloaded once into the library when the user enters one with From a link in the editor's Image menu, clicks Download on a missing picture, or opens the review of an import whose songs name one (Settings → Features → Pictures from links turns that off); and a web page pasted as its address alone, read once on the device, offscreen in the system's own WebKit web view, keeping only its text for the import (public https hosts only, never the local network; Settings → Features → Pages from links turns that off). Everything else works offline.
```

## App Sandbox Information

```
[com.apple.security.files.user-selected.read-write] Importing songs (ChordPro, text, PDF, Word, ABC, MusicXML, and zip files, and other songbook apps' backups), adding pictures and attached files to a song, and exporting songs, setlists, the whole library, or a shared link's QR code, always through the system's open and save panels or files the user drops onto the window.
```

```
[com.apple.security.network.client] Features the user starts: optional sync and shared links through the user's own Dropbox or Google Drive account (Settings → Library), off until the user connects one; opening a shared link from dl.dropboxusercontent.com, www.googleapis.com, or campfire-songbook.com, the app's own website; following a shared Dropbox or Google Drive link, asked for its sender's changes only while the app is in front, until the user unfollows it; cover images a song names; pictures a song names by their https address, downloaded once into the library; searches of MusicBrainz and the iTunes Search API for cover art and song details; and a web page the user pastes as its https address alone, read once offscreen in the system's WebKit web view for its text (Settings → Features → Pages from links turns that off). On its own, only the update check: at most once a day, a small file from campfire-songbook.com, the app's own website, whose address names only the platform and the app's version (Settings → Features → Update check turns it off). Campfire has no other server of its own.
```

```
[com.apple.security.network.server] Loopback-only (127.0.0.1) sockets: one receives the OAuth redirect while the user signs in to sync (RFC 8252), Dropbox's on 127.0.0.1:53682 and Google Drive's consent redirect on a loopback port the system picks, open only for that one sign-in; the other passes files and links from a second launch of the app to the window that is already open. Nothing outside the Mac can connect to them.
```

```
[com.apple.security.device.audio-input] The tuner, which listens to the microphone only while its page is on screen, after the user clicks to start it, and keeps nothing it hears.
```
