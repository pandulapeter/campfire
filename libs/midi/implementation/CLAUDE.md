<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:midi:implementation

`MidiSender`, which is `Midi` over any `MidiPorts`: when a sound goes out, and what happens to a device gone or stuck. It
knows no kinds of device, no setups, and no songs.

- **A call to a driver is waited for from outside** (`DriverCalls`), never with a timeout around it, and is left behind
  after two seconds. The one left behind closes its own port as it returns, and nothing follows it: a newer sound may be
  on the device by then.
- **One more attempt while a call is left behind, never a third**, since each keeps a thread for good.
- **An output is listed, opened, and closed for every sound**, so a device plugged in again just works and other programs
  can use it in between. The next sound waits for the closing, or Windows would refuse us our own output.
- **A sound is sent from a scope of the sender's own**, so a caller that is cancelled never leaves half of one on a device.
- **Tests run over `:libs:midi:testing` on virtual time** and end with `verify()`, every hang released first.
