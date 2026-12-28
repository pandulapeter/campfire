<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:midi:testing

A system with simulated MIDI devices behind `:libs:midi:api`'s `MidiPorts`, for the tests of any module (never main code).
A test ends with `SimulatedMidiPorts.verify()`.

- **A model reads bytes and never the app's own messages**, and both are tested against the bytes written in the manuals:
  a mistake in one is otherwise read back as right by the other. What a model does not know goes into `unexpected`, never
  into `ignored`, which is for what a manual says the device takes no notice of.
- **A model holds what a manual or the device itself says**, and its KDoc names what is only assumed. What the real device
  turns out to do corrects it here, in the change that fixes the app.
- **A model knows nothing of ports**, so that it can stand behind a virtual port of the system too.
- **A hang ignores cancellation**, as a call into native code does, and is released before its test ends.
