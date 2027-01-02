<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:midi:implementation

`MidiSender`, which is `Midi` over any `MidiPorts`: when a sound goes out, and what happens to a device gone or stuck. It
knows no kinds of device, no setups, and no songs. Below it is one `MidiPorts` a platform, over the system's own MIDI.

- **A call to a driver is waited for from outside** (`DriverCalls`), never with a timeout around it, and is left behind
  after two seconds. The one left behind closes its own port as it returns, and nothing follows it: a newer sound may be
  on the device by then.
- **One more attempt while a call is left behind, never a third**, since each keeps a thread for good.
- **An output is listed, opened, and closed for every sound**, so a device plugged in again just works and other programs
  can use it in between. The next sound waits for the closing, or Windows would refuse us our own output.
- **A sound is sent from a scope of the sender's own**, so a caller that is cancelled never leaves half of one on a device.
- **Calls block on threads of their own** (`createDriverDispatcher`), never on a dispatcher the app shares, and daemons,
  or a hung driver would keep the app from quitting.
- **A platform's `MidiPorts` is an annotated class of its source set**, there on every platform: one that cannot send
  says so with `isSupported`, and is never left out of the graph.
- **Tests run over `:libs:midi:testing` on virtual time** and end with `verify()`, every hang released first.

## The platforms' own MIDI

- **iOS** goes by what the desktop's CoreMIDI helper found (below): the client on a thread whose run loop never ends, the
  endpoint checked before each send. A change to one is made to the other.
- **Android** keeps no identity for a device, so an output has only its name. **Closing waits first**: the system drops
  whatever it has not passed on yet, over USB above all, which the loopback test cannot show.
- **The web** has only names too: Chrome numbers its outputs by their place on Windows and Android, so an ID kept would be
  another device's later. It never calls `requestMIDIAccess()` on its own unless the browser says it was granted: the call is what
  prompts. A refusal is `NotAllowed`, any other error a system without MIDI.
- **Each is tested against the real system** where a runner can: `IosMidiPortsTest` needs a booted simulator (the MIDI
  server is not there without one) and the audio background mode in the test program's own `Info.plist`, without which iOS
  refuses a virtual output; `AndroidMidiPortsTest` a device service of its own. Headless Chrome refuses every page, so
  `WebMidiPortsTest` runs over a stand-in for the browser.

## The native helper (`NativeMidi`, `src/desktopMain/native/`)

- JNI over CoreMIDI, WinMM, and ALSA (`campfiremidi`), built by this module's `compileMidiHelper` and packaged by `:app:desktop`.
  Not `javax.sound.midi`, which on macOS never lists a device connected after launch and on Windows drops every error.
- **It keeps no state of its own** beyond macOS's client, gives errors as the system's numbers (`midiFailureOf` reads them,
  tested), and blocks as long as the system does. The function names are the C side's contract (`proguard-rules.pro`).
- **An output is opened only if it is still called what it was listed as**: a WinMM number is another device's once one is
  unplugged.
- **macOS**: the client is made on a thread that runs a `CFRunLoop` for good, or a device connected later is never listed.
  It is never attached to the JVM, whose exit waits for threads in native code. `MIDISend` accepts an endpoint whose device
  is gone, so each send checks it first.
- **Windows**: never `midiOutReset`, which silences held notes. x64 only, as the app is.
- **Linux**: ALSA's sequencer, loaded with `dlopen`, so that a system without it only cannot send. A client is made for each
  listing and each sound. The output is connected to first, or a device's port is not open, and the message is then
  sent to the port itself: sent to whoever is connected, it would be lost without an error once the device is gone. Two
  devices alike get one name, so they are numbered as on Android.
- `DesktopMidiPortsTest` runs on the real system, skipped on a Linux whose kernel has no sequencer, as GitHub's runners,, never sending to an output it did not make itself.
