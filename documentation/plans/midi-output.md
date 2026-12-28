<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: MIDI messages sent as a song opens

**Status:** draft, not started. The design below is a proposal to be researched and expanded; the song file's format needs
the owner's approval before anything is built. The first version is meant to be ready to try within weeks.

## Goal

A keyboard, an effects unit, or lights follow the song on screen, whatever their make. Nothing in the format, the code, or
the interface may assume one brand; a device's peculiarity is data. The test case at hand is a user on Windows whose Korg
PA1000 should open the matching SongBook entry, by typing its number alone.

## Proposed design: a number in the song, the device's setup in the app

- **The song file says what the song is on a device**, by the name of a target and a number, such as
  `{x_campfire_midi: Keys 511}` (spelling open), one line per target. It never holds raw messages: those are one device's
  own, so a shared song would send them to a bandmate's different gear, and a new keyboard would mean editing every song.
- **The app's settings say how to reach a target**: its name, MIDI output, channel (shown as 1 to 16), and a recipe turning
  the number into messages. No target is set up by default, and a number whose target a device lacks sends nothing.
- **A recipe is data, a list of messages with places for the number or its parts**, filled in by presets:
  - program change, the device counting from 0 or from 1;
  - bank select and program change, for numbers past 128;
  - an NRPN or a pair of control changes, the number split by 100 or by 128.
- **Korg's SongBook is a preset of the last**, no code of its own. For entry 511, on the keyboard's control channel (16 in
  the user's working setup), in this order: CC 99 = 2, CC 98 = 64, CC 6 = 5, CC 38 = 11.

## First version

- Output only, on the desktop. `javax.sound.midi` needs no new dependency.
- The directive read, kept, and written by `:libs:chordpro`, with a number per target in the editor's song info.
- The recipes as pure common code with unit tests, the four messages above among them.
- `:libs:midi:api` / `:implementation`, as the metronome's: lists the outputs, opens one, and sends bytes. It knows nothing
  of songs or recipes, which leaves room for input and other platforms.
- Sent once the pager settles on a song, and again on every return to it, since the device may have been changed by hand;
  never for a song swiped past, nor on a save, a resized window, or a return to the app.
- Nothing is sent from the editor, an import preview, or a followed song. Read only mode sends.
- An output is remembered by name and used again when it is back. A failed send never holds up the page, and Settings says
  why an output cannot be opened (another program may hold it).
- A test button per target. A "MIDI" switch in Settings → Features hides all of it.

## Later, not to be built yet

- Android, iOS, and the web (no Web MIDI in Safari).
- Input: a device's message opening its song, the same number and recipe read backwards. A song opened that way must not
  send back to the device it came from. MIDI pedals turning pages.
- A number per setlist entry or per library (`ui/playing`'s overrides), which followed songs would need too.
- Recipes written freely by the user, messages per section, on leaving a song, start and stop, clock (on the metronome's
  sample clock), and SysEx. Importing a device's own song list.
- Other apps' MIDI lines read on import, such as OnSong's `MIDI:`, whose channels count from zero.

## To research

- **Names in a band**: two keyboardists both calling their target "Keys" would send each other's numbers. Compare a
  number per device (the overrides above) with one in the file, and say which should come first.
- **Free recipes**: whether presets alone cover common gear (Nord, Yamaha, Roland, Kemper, Helix, lighting programs), read
  from the devices' own MIDI documentation, or whether the first version needs free ones.
- **macOS**: Java is reported to list only the devices present at launch, and to break SysEx; CoreMidi4J (EPL-1.0, a native
  library) is said to fix both. Weigh it against a helper of the app's own, and check what the App Store sandbox asks for.
- **Windows and Linux**: whether Java sees a device plugged in later, and whether Korg's USB driver lets two programs share
  its port, since the keyboard's own Windows program may hold it.
- **One library for every platform**: ktmidi's targets, license, and upkeep, against a small implementation per platform.
- **Pacing**: whether devices need a gap between messages. Program changes can be tried on the owner's AKAI synths; the
  SongBook only by the user who asked.
- **Sync**: whether target definitions join the synced preferences, the output itself staying each device's own.
- **Other apps**: BandHelper is the closest precedent (devices hold the channel, port, and numbering, and presets refer to
  them). MobileSheets' users complain that returning to a song sends nothing. Read both manuals before the interface is
  drawn.
