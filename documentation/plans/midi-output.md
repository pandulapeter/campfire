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

**Status:** started on 2026-12-28. The first pieces are in `libs/midi`, used by nothing yet; **the next step is 3
below** (the other platforms), and 2 has what is left to prove of the native library. This is written to be picked up by
a session that has read nothing else: what is built is described where it is, and only what is still to do is here, with
what a review should look at first ("Open to challenge").

## Goal

A keyboard, an effects unit, or lights follow the song on screen, whatever their make: the player opens a song, and the
right sound is there. The stored format and the code assume no brand. The case at hand is a user on Windows whose Korg
Pa1000 should open the matching SongBook entry, by typing its number alone.

**The rule the design serves: Campfire sends only when a song is opened or the player asks for it.** Nothing the player
did not do ever changes a sound on stage.

**Decided by the owner**, everything else being open to a better argument: a song's values for a device are kept in the
library's own data, never in the song file; learning a message is wanted, and comes before the tempo; no link to a
device's own song list; every platform goes forward together, none left behind while a screen or a later feature is
built; the user with the Korg is not asked for anything before he gets the finished first version, so the work rests on
manuals, the simulator, and the owner's two devices.

## What is built

Read the `CLAUDE.md` of `libs/midi/api`, `libs/midi/implementation`, and `libs/midi/testing` first.

- **`:libs:midi:api`**: `MidiMessage` and `MidiStep` (a message and the pause before it); `SoundSelection`, the kinds,
  which turn the numbers typed into messages (`Program` with an optional `Bank`, and `Parameter`, whose
  `KORG_PA_SONG_BOOK` is the preset for the Korg); and `MidiPorts` / `MidiPort`, the seam a platform implements: list,
  open, send, close. Above it is `Midi`, what the app calls: `outputs()`, and `send(sender, target, steps)`, answered
  with a `MidiSending`. `MidiTarget` is an output as it was picked (what "What is stored" keeps on this installation), and
  its `findIn` tells the sheet and Settings whether it is connected.
  `Midi.isSupported` says whether the platform can send (the desktop on macOS and Windows), and so whether the page is
  there.
- **`:libs:midi:implementation`**: `MidiSender`, which is `Midi` over any `MidiPorts`, and `DesktopMidiPorts` over the
  native helper. Koin has both `Midi` and `MidiPorts` (`MidiModule`, in the app's graph): a UI test overrides `MidiPorts`
  with the simulator, and `offlineDefinitions` (`app/di`) with none.
- **`./gradlew :libs:midi:implementation:simulateMidiDevice --args="korg"`** (or `stomp`, `synth`) stands a simulated
  device behind an output of the system, so that the real app can be tried with no hardware.
- **`:libs:midi:testing`**: `SimulatedMidiPorts`, a system with simulated devices (`KorgPa`, `HxStompXl`, `BankedSynth`)
  and everything that can go wrong with one.

## Open to challenge

Choices of the sessions that built this, not the owner's, and what each costs:

- **An output with an ID is found by it alone; one without by its exact name, then without "2- "** (`MidiTarget`). So on
  Windows, of two alike with the one picked unplugged, the other gets its sounds: names alone cannot tell them apart.
- **The newest waiting sound is per `sender`, not per output** (`OutputQueue`). A song without a number for a device does
  not take back the one before it that still waits for that device.
- **Two seconds are counted for each call to a driver, not for a whole sound**, and two calls left behind stop further
  tries on that output until one returns (`DriverCalls`).
- **A message in a call left behind may still arrive**, after a newer sound even. Nothing can take it back; only what
  would have followed it is dropped.
- **An output Campfire itself holds in a stuck call reads as not answering**, not as in use by another program.
- **A failed closing is not reported**: the sound counts as sent once its last message is handed over.
- **`MidiSender` logs every sound's bytes**, which is fine for numbers. A learned message can hold a file's path (Yamaha's,
  below), so the log's rules (`ui/platform`) have to be looked at again then.

## Order of work

### 2. The native library: Windows is still to be proven

Built for both systems. macOS is tested end to end (a virtual output in another process gets the Korg's four messages, and
is noticed as it comes and goes). The Windows code has only been compiled against WinMM's headers with another compiler, so
until these are done nothing says that it works. Step 3 can go on meanwhile:

- **CI's Windows runner**, on the next push: `desktopTest` there builds the helper with MSVC and runs
  `DesktopMidiPortsTest`, which lists the outputs, asks each to open, and closes it. It shows no arriving byte.
- **CI's macOS runner** has never made a virtual output for us either: `DesktopMidiPortsTest` there is the first try.
- **What arrives on Windows** needs a loopback: by hand on the owner's machine with loopMIDI and `simulateMidiDevice` (its
  KDoc says how), or a probe job on GitHub's ARM image, reported to run Windows' new MIDI service, with an x64 JDK under
  emulation (the helper is built for x64 only).
- **To check on macOS with a device**: whether it keeps its unique ID on another USB port. `MidiTarget` finds an output by
  its ID alone (a choice of the session that built it, not the owner's), so if it does not, the device has to be picked
  again after each move, and that choice is worth another look.

- **Not run yet**: a packaged, sandboxed Mac build that loads the helper (that the library is collected for the package and
  that ProGuard keeps its binding were checked), and the Windows build of the web view helper, whose compile task now
  shares its code with this one (`CompileNativeHelper`). CI builds both.
- **To check the Windows source without Windows**: `zig cc -target x86_64-windows-gnu -shared -Wall -lwinmm`, with a JDK's
  `jni.h` and a `jni_md.h` written for Windows. It finds what does not compile, not what does not work.

### 3. iOS, Android, the web, and Linux

Each platform's own `MidiPorts` in place of `UnsupportedMidiPorts` (`createMidiPorts`), before any screen is built. All
that decides when to send is shared and done. In this order:

- **iOS**: CoreMIDI, called from Kotlin, with the errors `midiFailureOf` reads already (it moves to where both see it).
  What the macOS helper found holds until shown otherwise: a client made on a thread with a run loop, an endpoint checked
  before each send, and -50 for one that is gone. Test: a virtual destination on the simulator, if it allows one.
- **Android**: `android.media.midi`, there only where the device has `FEATURE_MIDI`. What the app sends to is a device's
  *input* port. Opening answers through a callback, and there is no identity that lasts, so an output is found by name.
  Test: a `MidiDeviceService` of the test app's own, on the emulator, if it lists one.
- **The web**: Web MIDI, in Chrome, Edge, and Firefox, never Safari, where `isSupported` is false (asked by whether the
  browser has the function, never by its name). The browser asks the user for permission, so it is asked for as the MIDI
  page opens and a refusal is told from having no outputs. Its IDs are text, which `uniqueId` (an `Int`) cannot hold yet:
  settle that before anything is stored. **`DriverCalls` gives up on a call after two seconds**, so a permission prompt
  waited for inside `outputs()` would read as a system that hangs: ask for it outside, as a step of its own.
- **Linux**: as "The platforms" says, in a virtual machine.
- **Each is done** once a sound sent through `Midi` is read back on the platform itself, by a test where a runner can and
  otherwise by hand, and a device that goes and comes back is noticed. Whether Bluetooth outputs need pairing or a
  permission in the app is found out here for each, and not built before it is known.

### 4. The MIDI page, with Test

Storage and sync of the setups, Settings → MIDI, and Test. The owner's devices are then tried on every platform they can
be connected to, and what they do corrects the models. The page and Test are built and tried on every platform at once,
a phone's width included.

### 5. The song's number

Storage and sync of the numbers, the sheet, and sending as a song opens. **This completes the first version**, on every
platform, the first the user with the Korg sees.

- Tests: each line of "What does not" open a song, through the simulator; the stored format (two devices editing, an
  unknown kind, a `null`, and a longer list surviving a round trip, a rename, a deletion undone, and an older version's
  base); and a UI test that opens a song and finds the simulated Korg on its entry (`tools/screenshots`).
- The release notes name only what was tried, and call the Korg preset one made from the manual. A Korg stays unproven
  until its user answers, and so does whichever of Windows' two MIDI stacks the owner's machine does not run.

### 6. After the first version

Learning; then the song's tempo and Campfire controlled by MIDI, in an order still to be picked (the control is the
smaller one, and would be used on every song). Each has its section below, and comes to every platform before the next.

## What the player does

1. **Settings → MIDI → Add device**: pick the output from the live list, then how the device picks its sound, in plain
   words. The device is named after its output.
2. **Test**, on the same page: type a number, and the device changes to it. This is where the channel (shown as 1 to 16)
   and the first number (0 or 1) are put right. "Nothing happened?" lists what is usually off on the device: its MIDI
   channel, receiving program changes, and MIDI over USB, and for a preset what its manual asks for (on a Korg Pa: the
   channel set to Control, and Style Play or Song Play mode).
3. **In a song, the menu's MIDI entry** opens a sheet with a row per device: type the number, and it is sent once the
   field has held still for half a second, so **the player hears whether it is right as they set it**. The bytes are
   never shown there.
4. From then on, opening the song sends it. With forty songs to set, the sheet opens with its field focused and Enter
   closes it.

**How a device picks its sound is offered as presets**, a kind with its options filled in: "Program number", "Bank and
program", and "Korg Pa SongBook".

- The options of `Parameter` are not shown until a second device needs them. A brand gets a preset only where its manual
  documents the messages or someone has tried it. Whatever has no preset takes one of the first two, then learning.
- **Two numbers, never "bank × 128 + program"**: nobody should do that sum. A Helix's `16B` still has to be typed as the
  program number its preset list shows beside it; formats copying each display are not planned.
- **More kinds** (a control change, a note) come when someone needs lights or Ableton Live.

## What is stored

- **Setups**: `midiDevices`, by generated ID, `{ "name", "channel", "kind", … the kind's options }`. The kind and its
  options, never the messages: a mistake in a kind is then fixed for everybody by an update, and no message language
  gets into the format. An unknown kind is kept, sends nothing, and says that it needs a newer Campfire; an option that
  would change what a released version sends is a new kind (`SoundSelection` in `:libs:midi:api` is what a stored kind
  is turned into; the stored form and its reading are the data layer's). The kind is stored as text, so that an unknown
  one never fails the reading of the preferences.
- **A song's value**: `midi` in its per-song entry, `{ "<device ID>": [17, 2] }`, each place in the list having the
  meaning its kind gives it: for `program` the program, the bank, and later a scene or snapshot. It is merged as a
  whole, or two edits could mix one's program with the other's bank. From the first version on a place may be `null` (a
  Helix has snapshots but no banks: `[17, null, 3]`), and what is beyond the places this version uses is kept as it is.
- **Learned messages will be a field of their own**, not a second form of `midi`: a value a released version cannot read
  is taken for a removal once it can (`data/sync/implementation/preferences`). Older versions pass a new field through,
  so nothing has to be built for it now. A song has one of the two for a device: writing either clears the other in the
  same write.
- **The output is this installation's** (device ID → the output's name, and its ID where the system has one), never synced: a band
  sharing one folder sees each other's devices, and each sends only to its own. A setup arriving by sync sends nothing
  until it is given an output there.
- **Synced as the chord shapes and tag colors are**, always and at the top level of `preferences.json`, never under
  `settings`, whose categories are off by default. Both names join `OWNED_FIELDS` and the sets in
  `withoutFieldsNotOwnedBy`; a setup is written field by field over the base, keeping what this version does not know.
- **Per-song maps**: `midi` joins every function of `UserPreferencesSongMaps.kt` and `SongOverrides`, or a rename, or a
  deletion undone, loses the number.
- **Removing a device keeps its songs' numbers**, unseen, as a chord's shape and a tag's color outlive their songs.
  Removed with it, they would be gone for good where another computer's edit brings the device back, and in a shared
  folder one player could wipe another's forty songs.
- **Accepted**: an exported or shared song leaves its numbers behind (the page says so); a song renamed on an older
  version loses its number; a device removed here comes back if another device edited it meanwhile.

## Where it is in the app

- **Settings → MIDI**, in the App group beside Sync, since it is about a connection made once: not a page of the
  Preferences sheet, whose six buttons already fill a phone's width. Only where the platform can send.
- **No switch in Features**: with no device set up nothing shows anywhere else, and a device whose output is "None" is
  off.
- **The MIDI sheet** (`ui/dialogs/playing`), from song details' menu, there once a device has an output here. A row per
  such device: its number or two, whether it is connected, and "Send again" as an outlined tonal pill. Not a row of the
  Playing sheet, which goes with the chords and opens nothing in read only mode, and nothing in the dock.
- **"Sent", never "received"**: MIDI has no answer.
- **Read only mode** sends, and its sheet offers only "Send again", since that mode is the one used on stage.
- **Setlists** use the library's number, unlike key, tempo, and capo: it describes the player's gear, not an
  arrangement. A number of a setlist's own can follow if asked for.
- **Fullscreen mode** (`screens/songDetails/fullscreen`) sends as the screen does without it. Its strip gets nothing of
  MIDI's and the menu is not there, so the sheet waits until the mode is left; the message about a device not reached is
  shown there too, with its "Send again".
- **Import previews and the editor** send nothing and have no entry.
- **Followed songs come later**: a followed name must never enter the per-song maps, so their number belongs in the
  link's own record, beside their key and tempo (`ui/state/following`).

## Sending

- **What opens a song**: song details opened on it, or the pager settling on it (`settledPage`, as the backing follows:
  `SongDetailsPagerEffects.kt`, `RememberSongBackingControls.kt`), never a page swiped past. Going to another song and
  back sends again, and so does the same number on the next song, since the player may have changed the device by hand.
- **What does not**: returning from the editor, Settings, or a sheet, fullscreen mode entered or left, a resized window,
  a file saved or renamed, a sync that changes a number, a device's setup edited, an output coming back, and a song
  shown again as the app starts. So the last song opened is remembered by a holder of the screen's, not by an effect.
- **How it goes out is built** (`libs/midi/implementation`): whole, one sound at a time for an output, only the newest of
  those waiting, given up on after two seconds, and never sent later by itself. The caller passes the device's ID as the
  `sender`, so that two devices set up on one output do not take each other's place, and calls `send` as a song opens, on
  "Send again", and in Test alike.
- **An output that is gone, in use, or not answering** (every `MidiSending` but `Sent` and `Superseded`) gives a message
  over the song naming the device, with "Send again" on it, once until a send succeeds, and stays on its row in the sheet
  and in Settings. `Ambiguous` asks for the output to be picked again.
- **The log keeps what was sent**: `MidiSender` logs each sound's output, bytes, and outcome. Still to be logged are the
  outputs found (as Settings lists them) and a device's kind and options. A user whose device does not react can then
  send a log that says whether Campfire, the setup, or the device is wrong.

## The platforms

- **A small native library of the app's own** (`NativeMidi`), not `javax.sound.midi`, which was ruled out by reading its
  source (21):
  - macOS never lists a device connected after launch (JDK-8139153), and its SysEx is broken (JDK-8013365); both open.
  - Windows discards every send error, notices a change of devices only by their count, so it can open the wrong one,
    and sends SysEx with the wrong length (JDK-8074211, fixed in 22), which learning needs.
  - RtMidi (MIT-style) is the fallback if our own code proves troublesome; ktmidi only wraps Java here, and CoreMidi4J
    is stale.
- **macOS**: the App Store sandbox needs no entitlement (tried on 27.3; older versions are unchecked).
- **Windows**: WinMM, whose helper sends no SysEx yet (`midiOutLongMsg`), which learning needs. The new MIDI stack
  (rolling out in Windows 11 since early 2026) keeps WinMM working and lets programs share an output; its own API is still
  a preview. Its known faults: a send to a removed device waiting five seconds (fixed in February 2026), and a "2- " that
  climbs at each reconnect of identical devices. Korg's old USB driver can hide devices, which is worth a line in the
  help. A Helix needs Line 6's driver.
- **Linux**: ALSA's sequencer, loaded with `dlopen`, which lists Bluetooth and software outputs too. GitHub's
  runners cannot test it, so it is tried in a virtual machine.
- Nothing native is loaded, and no MIDI client created, before `Midi` is first asked for its outputs or to send: so the
  app does neither before the MIDI page is opened or a device has an output.
- **Privacy**: Campfire makes no request, but an output can be a network session the user set up in the system. The root
  `CLAUDE.md` says so with the feature.
- **Still open**: whether opening and closing the output for each send is quick and safe with real Windows drivers. If
  not, it stays open while a song is shown and is opened again after an error.

## The owner's two devices

At hand from about the new year. Neither has been tried yet; this is from their manuals:

- **Akai MPC Key 37**: a MIDI device over USB while standalone (USB MIDI Port 1 switched on in Preferences → MIDI /
  Sync), with a **MIDI Monitor** of what arrives. So it checks what any kind really puts on the wire, Korg's four
  messages included. A program change picks a track or a sequence of the open project, counting from 0.
- **Line 6 HX Stomp XL**: 128 presets by program change on channel 1 by default, snapshots by CC 69, and its preset list
  shows the program number to send. It ignores banks. It **sends** a program change when a preset is picked by hand, so
  it can prove learning, and it follows MIDI clock, so it can prove the tempo.

## A rig around an HX Stomp XL

The owner's own rig, and so what the feature is judged on: what each step brings a guitarist whose sound is all in one
unit, by its manual unless marked.

- **The first version**: a preset per song. The unit goes silent for a moment as a preset loads and cuts its delay
  tails (users' reports), so it belongs between songs, where opening one puts it.
- **The song's tempo** may bring more than learning: the unit follows MIDI clock by default, so delays set to note
  values take each song's BPM with no tapping. What it does as the clock stops differs between reports: the first thing
  to try on it.
- **Snapshots** (four, CC 69 = 0 to 3) change with no gap, so they mark a song's sections rather than songs: "messages
  per section" below, best while a backing plays, which knows the section heard. A preset already opens on the snapshot
  it was saved with.
- **Turning pages may already work**: its footswitches can send computer keys over USB, which song details takes from
  any pedal. Whether its list has the arrows or Page Up and Down is to be checked in HX Edit. MIDI does it better
  ("Campfire controlled by MIDI" below).
- **Pedals behind it** may not hear what comes over USB: its Thru is documented for the MIDI jack only.

## Learning: the sound picked on the device

The player presses "Use the current sound", picks it on the device, and Campfire keeps what it heard for that song. It
needs input and SysEx in the native library and in `MidiPorts`, and the simulator's devices to have a sound picked by
hand and answer with what they would send.

- **A shortcut beside typing, never the only way**, since devices differ (manuals, unless marked):

| Picking a sound by hand | |
|---|---|
| sends what recalls it | HX Stomp XL, Nord Stage 4 (with banks), Korg Pa SongBook once a MIDI output channel is set to Control |
| sends a message for *other* gear | Boss GT-1000, Quad Cortex |
| sends nothing | Yamaha Montage and MODX (users' reports) |

- **So what was heard is sent back at once, and the player says whether the right sound came up** before it is kept.
- **What the device's kind can read becomes its number**, so the four Korg messages show as entry 511; anything else is
  kept as it was heard. Messages arriving together are one value; notes, clock, and active sensing are not listened to.
- **Listening only while the sheet waits for it** (until Campfire can be controlled, below), and nothing heard is ever
  passed on, so no loop can form.
- **Yamaha's arrangers** are why messages are kept as heard: a Genos registration has no number. By users' reports it
  sends a SysEx message naming the registration's file, `F0 43 73 01 52 26 03 00 00 00`, the path as text
  (`USB:/…/Name.RGT`), `00 F7`, and recalls it on receiving the same back. Known for the Genos only, with SysEx switched
  on in its MIDI settings; undocumented by Yamaha, so an update may change it. To check with an owner: that it works,
  whether the button inside the bank is a second message, and what a renamed file does. A Tyros5 is reported to take
  bank and program change.

## After learning: the song's tempo

MIDI clock is 24 pulses a beat; delays, amplifiers, and arpeggiators that follow it take the song's BPM from it.

- **Tempo alone** (a delay's echoes in time) needs even pulses. **Beats in step** with the metronome or a backing also
  needs Start and the sound's latency, from the metronome's sample clock (`libs/metronome`).
- Devices differ once pulses stop: some keep the tempo, a Helix is reported to go back to its preset's or its global
  one. So per device, off by default: for a few seconds, or for as long as the song is open. Sent after the program
  change.
- CoreMIDI, Android, and Web MIDI schedule pulses ahead; WinMM cannot, so a thread sends each. A pulse there is reported
  to come up to 84 ms late as another device is plugged in: measure before promising anything.

## After learning: Campfire controlled by MIDI

The same cable the other way: a footswitch turns the page, so an HX Stomp XL on the floor is the paging pedal too.
Learning brings the input it needs, and it is smaller than the tempo, since nothing has to be timed.

- **What it adds to a pedal sending keys**: it works while another app has the focus, an iPad keeps its on-screen
  keyboard (reported to hide while a unit poses as one), and more than the arrows can be reached.
- **The actions are those the keyboard has in song details**, and go through the same code: a step on or back, the next
  or previous song, the backing, and the metronome. A step keeps every rule of the pedal's (the question before the next
  song included), and nothing can be reached by MIDI alone. Nothing that writes to the library is offered.
- **Set up by learning**: on the device's page in Settings, pick an action, press the footswitch. No message numbers,
  and no action assigned by default.
- **One press is one step**: a switch may send a second value as it is let go, or another on every other press. Only the
  learned message acts, value included, and pressing twice while learning shows which kind of switch it is.
- **Listening only while a song is on screen**, and only to devices with an action assigned.
- **No loops**: only learned messages act. "Next song" from a footswitch sends that song's sound as any other way there
  does, even to the device it came from, which is the point: one press turns the song and changes the preset. The
  program change the device may answer with is ignored.
- **A device's sound opening its song** is a step further (pick preset 12, and its song opens). It must not send back to
  the device it came from, and is ambiguous once two songs share a preset, so it waits until someone asks.
- **To check on the Stomp**: whether a switch's command is kept per preset, so that paging has to be set up in each one,
  and whether the switch can still do anything else.

## Later, not to be built yet

- Followed songs, a number per setlist entry, a scene or snapshot, and messages per section or on leaving a song.
- **The backing's chords sent as notes**, after the tempo, whose timing they need: an arranger keyboard could play its
  own style over the song's chords, and a harmonizer or an arpeggiator follow them. To check in the manuals first (which
  channel a Korg Pa takes chords on). Every note has to end on a pause, a stop, and a quit, or it sounds on.
- One list of every song with its number, and exporting it, if setting many songs one at a time proves slow.
- Reading OnSong's `{midi: …}` on import. Its channels and programs count from zero.

## Not planned

- A link to a device's own song list, as Korg's SongBook has (the owner's ruling): Campfire is where the songs are, and
  a device only gets told which of its sounds belongs to one.
- Messages written freely by the user: learning covers what the kinds do not.
