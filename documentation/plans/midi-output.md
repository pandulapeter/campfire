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

**Status:** researched on 2026-12-28, not started. Decided by the owner: a song's values for a device are kept in the
library's own data, never in the song file, and learning a message is wanted. The first version is meant to be ready to try
within weeks; learning, then the song's tempo, follow it.

## Goal

A keyboard, an effects unit, or lights follow the song on screen, whatever their make: the player opens a song, and the
right sound, effects, or scene is there. Nothing in the format, the code, or the interface may assume one brand. The test
case at hand is a user on Windows whose Korg PA1000 should open the matching SongBook entry, by typing its number alone.

## Proposed design

- **A MIDI device is set up once, in Settings**: a name, an output, a channel (shown as 1 to 16), and how it takes a song's
  number. None is set up by default.
- **Each song has a number per device**, kept in the library's per-song preferences by the device's generated ID, never in
  the song file. The number describes one player's gear, not the song: in the file it would reach bandmates with other
  gear, and a format in people's files cannot be taken back. A later "write into the song file" stays possible.
- **The setups and the numbers sync together; the output does not.** Each installation picks its own output, and a setup
  arriving by sync sends nothing until it is given one there: a band sharing one folder sees each other's devices, and
  each sends only its own.
- **What this costs**: an exported or shared song leaves the numbers behind, and without sync they stay on one computer.
  The interface says so; exporting and importing the list of numbers is the first follow-up.
- **How a device takes a number is data**, chosen from presets that can be adjusted: the number the device counts from (0
  or 1), a page size (128, 100, or 16), fixed messages sent first, and which message carries each part.

| Preset | Covers, by the makers' documents or users' reports |
|---|---|
| Program change | Simple devices, Gig Performer, QLC+ |
| Bank and program change: CC 0, CC 32, or both, either of them fixed | Nord Stage 4, Roland RD, Yamaha Montage and MODX, Kronos, Kemper, Helix, Quad Cortex, Fractal, Strymon, Boss |
| Two control changes after fixed ones | Korg Pa's SongBook |
| A note (with its note-off) or a control change | Ableton Live's scenes, lighting programs |

- **Korg's SongBook is values of the third preset**, no code of its own. Entry 511, on the channel the keyboard assigns to
  Control (usually 16), in this order: CC 99 = 2, CC 98 = 64, CC 6 = 5, CC 38 = 11. It works in Style Play and Song Play mode
  only.
- **The messages are shown beside the number**, since counting from 0 or 1 is what users of other apps get wrong most.

One number reaches a preset on every device confirmed but Yamaha's arrangers (below); a scene or snapshot inside it would be
a second value, for later.

- **A song's value for a device is a number or a message learned from it**, and the stored format has room for both from the
  first version, which only writes numbers.

## Yamaha's arrangers: learning a message

A Genos registration has no number. By users' reports, the keyboard sends a SysEx message naming the registration's file
when one is picked by hand, and recalls it on receiving the same message back: `F0 43 73 01 52 26 03 00 00 00`, the path as
text (`USB:/…/Name.RGT`), `00 F7`. So the player presses "Learn", picks the registration on the keyboard, and Campfire keeps
what it heard for that song. This is the step after the first version, since it needs input and SysEx.

- **It is not Yamaha's alone**: any device that sends a message when a sound is picked can be learned the same way, with no
  preset, numbering, or manual. It may become the easiest setup for everyone, beside typing numbers.
- **Known for the Genos only**, SysEx sending and receiving switched on in its MIDI settings. The PSR-SX models are said to
  work alike but the SX900 to lack one of the Genos' MIDI settings. A Tyros5 is reported to take bank and program change
  instead, for one folder of registrations: the second preset.
- **To check with an owner of each**: that the message sent back recalls the registration, whether the button inside its bank
  comes as a second message, and what a renamed or moved file does (the path is in the message, so it likely has to be learned
  again). Yamaha does not document these messages, by users' account, so an update of the keyboard may change them.

## First version

- Output only, on the desktop: Windows and Linux through `javax.sound.midi`, macOS through a small CoreMIDI helper of the
  app's own (below).
- The number edited beside the song's other playing values, never in the text editor, and carried through a file's rename.
- The recipes as pure common code with unit tests, the four Korg messages among them.
- `:libs:midi:api` / `:implementation`, as the metronome's: lists the outputs, opens one, and sends bytes. It knows nothing
  of songs or recipes.
- Sent once the pager settles on a song, and again on every return to it, with a "Send again" for a device changed by
  hand; never for a song swiped past, nor on a save, a resized window, or a return to the app.
- Nothing is sent from the editor or an import preview. Read only mode sends. A followed song can have a number, since its
  file is not written.
- Sent off the main thread. Outputs are looked up again before sending; one that is gone is waited for, and one that cannot
  be opened is explained in Settings. A failed send cannot be: Java discards it.
- A test button per device. A "MIDI" switch in Settings → Features hides all of it.

## The platforms

- **Java on macOS is not enough** (JetBrains Runtime 21, tried with a virtual output on 2026-12-28): notes and control
  changes arrive in order, but a device connected after launch is never listed (JDK-8139153, open since 2015). SysEx is
  broken too (JDK-8013365). CoreMidi4J (EPL-1.0) was last released in 2021 and has open notarizing issues. The desktop build
  compiles a native helper already.
- **The App Store sandbox** lets every app reach the MIDI server on current macOS; older versions are unchecked.
- **Windows**: Java lists devices plugged in later. Windows 11 from 24H2 on is getting a MIDI stack in which programs share
  an output; before it, one program holds it at a time. Korg says not to install its own USB driver there, and to remove an
  installed one: worth a line in the help.
- **An output's name is not an identity**: Windows may put "2- " before it or renumber it. Compare without that, never
  guess between two alike, and let the user pick again. macOS has a unique ID.
- **No library for all platforms**: ktmidi (MIT) only wraps `javax.sound.midi` on Java 21.
- **Android and iOS are the easier ones** (`android.media.midi`, CoreMIDI): plug notifications and messages scheduled ahead
  are built in. The web has Chrome, Edge, and Firefox on the desktop, never Safari.

## After learning: the song's tempo

MIDI clock is 24 pulses a beat; delays, amplifiers, and arpeggiators that follow it take the song's BPM from it. The devices
and the output above are its groundwork, the rest is its own work:

- **Tempo alone** (a delay's echoes in time) needs even pulses. **Beats in step** with the metronome or a backing also needs
  Start and the sound's latency, from the metronome's sample clock (`libs/metronome`).
- Devices differ once pulses stop: some keep the tempo, a Helix returns to its preset's. So per device, off by default:
  for a few seconds, or for as long as the song is open. Sent after the preset change.
- Java ignores send times, so a thread sends every pulse, and on macOS it cannot send them at all. CoreMIDI, Android, and
  Web MIDI schedule them ahead; `:libs:midi` gets send times then. Measure the jitter on Windows before promising anything:
  some devices do not smooth it.

## Later, not to be built yet

- Android, iOS, and the web.
- Input beyond learning: a device's message opening its song, or a MIDI pedal turning pages. A song opened that way must not send back to
  the device it came from.
- A number per setlist entry, a second value (scene or snapshot), messages per section or on leaving a song, and recipes
  written freely.
- Reading OnSong's `{midi: …}` on import. Its channels and programs count from zero.

## Not planned

- A link to a device's own song list, as Korg's SongBook has (the owner's ruling): Campfire is where the songs are, and a
  device only gets told which of its sounds belongs to one.

## Still open

- What the owner's AKAI synths respond to, and whether any device needs a gap between messages. The SongBook can only be
  tried by the user who asked.
- What happens to an output Java holds open while its device is unplugged and plugged back in, on Windows.
- Whether Linux lists Bluetooth and software outputs: Java reads ALSA's raw ports.
