<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:midi:api

What is sent to a MIDI device (`model/`), how a device takes a sound's number (`selection/`), what sends it (`Midi`), and
the seam to the system's outputs below that (`MidiPorts`). The plan is `documentation/plans/midi-output.md`.

- **No brand**: a device is a general form of message with its options filled in, a named constant at most, and only where
  its manual documents the messages or someone has tried it.
- **Half a sound is never sent**: a number missing or out of range gives no messages at all.
- **`MidiPorts` is as low as it can be**, so that whatever decides when to send, and what to do about a device gone or
  stuck, runs over simulated devices. Nothing below it knows of sounds, and nothing above it of drivers.
- **An output is opened as it was listed, never by a number kept**: on Windows a number is another device's once one is
  unplugged.
- **An output picked by its identity is never replaced by one of the same name** (`MidiTarget`): of two devices alike with
  one unplugged, the other would get its sounds. Without identities (Windows, Linux, Android, the web, and another program's on
  macOS and iOS) the very name picked comes first, then the name without what changes at each plugging in ("2- " on
  Windows, "#417" on Android), and several left are refused, never guessed
  between. Android's, the web's, and Linux's listings number outputs of one name, or neither could ever be sent to; the number is
  their order alone, so two devices alike can change places once one is plugged in again.
