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
knows no kinds of device, no setups, and no songs. `DesktopMidiPorts` is the system's own MIDI on macOS and Windows.

- **A call to a driver is waited for from outside** (`DriverCalls`), never with a timeout around it, and is left behind
  after two seconds. The one left behind closes its own port as it returns, and nothing follows it: a newer sound may be
  on the device by then.
- **One more attempt while a call is left behind, never a third**, since each keeps a thread for good.
- **An output is listed, opened, and closed for every sound**, so a device plugged in again just works and other programs
  can use it in between. The next sound waits for the closing, or Windows would refuse us our own output.
- **A sound is sent from a scope of the sender's own**, so a caller that is cancelled never leaves half of one on a device.
- **Calls block on threads of their own** (`createDriverDispatcher`), never on a dispatcher the app shares, and daemons,
  or a hung driver would keep the app from quitting.
- **Tests run over `:libs:midi:testing` on virtual time** and end with `verify()`, every hang released first.

## The native helper (`NativeMidi`, `src/desktopMain/native/`)

- JNI over CoreMIDI and WinMM (`campfiremidi`), built by this module's `compileMidiHelper` and packaged by `:app:desktop`.
  Not `javax.sound.midi`, which on macOS never lists a device connected after launch and on Windows drops every error.
  Linux has no source in `native/`, and so no helper.
- **It keeps no state of its own** beyond macOS's client, gives errors as the system's numbers (`midiFailureOf` reads them,
  tested), and blocks as long as the system does. The function names are the C side's contract (`proguard-rules.pro`).
- **An output is opened only if it is still called what it was listed as**: a WinMM number is another device's once one is
  unplugged.
- **macOS**: the client is made on a thread that runs a `CFRunLoop` for good, or a device connected later is never listed.
  It is never attached to the JVM, whose exit waits for threads in native code. `MIDISend` accepts an endpoint whose device
  is gone, so each send checks it first.
- **Windows**: never `midiOutReset`, which silences held notes. x64 only, as the app is.
- `DesktopMidiPortsTest` runs on the real system, never sending to an output it did not make itself.
