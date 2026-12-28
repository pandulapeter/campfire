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

**Status:** started on 2026-12-28: the messages, the kinds, and the simulator are built (`libs/midi`). Decided by the
owner: a song's values for a device are kept in the library's own data, never in the song file, and learning a message
is wanted. The first version is meant to be ready to try within weeks; learning, then the song's tempo, follow it.

## Goal

A keyboard, an effects unit, or lights follow the song on screen, whatever their make: the player opens a song, and the
right sound is there. The stored format and the code assume no brand. The test case at hand is a user on Windows whose
Korg Pa1000 should open the matching SongBook entry, by typing its number alone.

**The rule the design serves: Campfire sends only when a song is opened or the player asks for it.** Nothing the player
did not do ever changes a sound on stage.

## What the player does

1. **Settings → MIDI → Add device**: pick the output from the live list, then how the device picks its sound, in plain
   words (below). The device is named after its output.
2. **Test**, on the same page: type a number, and the device changes to it. This is where the channel and the first
   number are put right. "Nothing happened?" lists what is usually off on the device: its MIDI channel, receiving
   program changes, and MIDI over USB, and for a preset what its manual asks for (on a Korg Pa: the channel set to
   Control, and Style Play or Song Play mode).
3. **In a song, the menu's MIDI entry** opens a sheet with a row per device: type the number, and it is sent once the
   field has held still for half a second, so **the player hears whether it is right as they set it**. The bytes are
   never shown there.
4. From then on, opening the song sends it. With forty songs to set, the sheet opens with its field focused and Enter
   closes it.

## A device's setup

A name, a channel (shown as 1 to 16), and one of a few **kinds**, each a general form of message with options of its
own:

| Kind | What the player types | Options | First version |
|---|---|---|---|
| `program` | the program, and the bank where the device has them | the first program is 0 or 1; the bank as CC 0 or CC 32, and what the other is always sent as, if at all; the first bank's number | yes |
| `parameter` (NRPN) | one number | the parameter's two bytes; whether the value is split by 100 or by 128 | yes |
| `control`, `note` | nothing, or one number | which one | when someone needs lights or Ableton Live |
| learned | nothing: picked on the device | | the next step |

- **What is offered to the player are presets**, a kind with its options filled in: "Program number", "Bank and
  program", and "Korg Pa SongBook". The options of `parameter` are not shown until a second device needs them. A brand
  gets a preset only where its manual documents the messages or someone has tried it. Whatever has no preset takes one
  of the first two, then learning.
- **Korg's SongBook** (Pa1000 manual, "Choosing the SongBook Entries via MIDI") is `parameter` 2/64 split by 100. Entry
  511, on the channel set to Control (16 with the keyboard's "Tablet" MIDI preset): CC 99 = 2, CC 98 = 64, CC 6 = 5, CC
  38 = 11. In Style Play and Song Play mode only.
- **Two numbers, never "bank × 128 + program"**: nobody should do that sum. A Helix's `16B` still has to be typed as the
  program number its preset list shows beside it; formats copying each display are not planned.
- **A pause of 100 ms between a bank and its program**, for every device: older ones are reported to miss a program sent
  right after its bank, and nobody notices it as a song opens. No other pause (Korg wants its messages in fast
  succession), and no setting until a device needs one.

## What is stored

- **Setups**: `midiDevices`, by generated ID, `{ "name", "channel", "kind", … the kind's options }`. The kind and its
  options, never the messages: a mistake in a kind is then fixed for everybody by an update, and no message language
  gets into the format. An unknown kind is kept, sends nothing, and says that it needs a newer Campfire; an option that
  would change what a released version sends is a new kind. The kind is stored as text, so that an unknown one never
  fails the reading of the preferences.
- **A song's value**: `midi` in its per-song entry, `{ "<device ID>": [17, 2] }`, each place in the list having the
  meaning its kind gives it: for `program` the program, the bank, and later a scene or snapshot. It is merged as a
  whole, or two edits could mix one's program with the other's bank. From the first version on a place may be `null` (a
  Helix has snapshots but no banks: `[17, null, 3]`), and what is beyond the places this version uses is kept as it is.
- **Learned messages will be a field of their own**, not a second form of `midi`: a value a released version cannot read
  is taken for a removal once it can (`data/sync/implementation/preferences`). Older versions pass a new field through,
  so nothing has to be built for it now. A song has one of the two for a device: writing either clears the other in the
  same write.
- **The output is this installation's** (device ID → the output's name, and its ID on macOS), never synced: a band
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
- **Fullscreen mode** (landing before this) sends as the screen does without it. Its strip gets nothing of MIDI's and
  the menu is not there, so the sheet waits until the mode is left; the message about a device not reached is shown
  there too, with its "Send again".
- **Import previews and the editor** send nothing and have no entry.
- **Followed songs come later**: a followed name must never enter the per-song maps, so their number belongs in the
  link's own record, beside their key and tempo (`ui/state/following`).

## Sending

- **What opens a song**: song details opened on it, or the pager settling on it (`settledPage`, as the backing follows),
  never a page swiped past. Going to another song and back sends again, and so does the same number on the next song,
  since the player may have changed the device by hand.
- **What does not**: returning from the editor, Settings, or a sheet, fullscreen mode entered or left, a resized window,
  a file saved or renamed, a sync that changes a number, a device's setup edited, an output coming back, and a song
  shown again as the app starts. So the last song opened is remembered by a holder of the screen's, not by an effect.
- **A worker thread per output**, a daemon that quitting never waits for, so a driver that hangs (a native call cannot
  be cancelled) silences its own device alone, and never the list of outputs. It is waited for from outside, never with
  a timeout around the call, which would wait for the call to end. A song's messages to a device are sent whole, never
  cut off half-way; of the songs waiting behind them only the newest is sent. A worker stuck past the two seconds below
  is left behind, and "Send again" starts another, once.
- **The output is looked up and opened for each send, then closed**: a device plugged in again just works, and older
  versions of Windows, where one program holds an output at a time, stay free for others. Nothing is reset on closing,
  which would silence held notes.
- **An output that is gone, in use, or not answering for two seconds** gives a message over the song naming the device,
  with "Send again" on it, once until a send succeeds, and stays on its row in the sheet and in Settings. Nothing is
  sent later by itself: the next song does, or "Send again".
- **The log keeps what was sent**: the outputs found, a device's kind and options, each message's bytes, and each error.
  A user whose device does not react can then send a log that says whether Campfire, the setup, or the device is wrong.
- **An output's name is not an identity on Windows**, which may put "2- " before it. It is compared without that, never
  guessed between two alike; the user picks again.

## The platforms

- **A small native library of the app's own**, not `javax.sound.midi`, behind `:libs:midi:api` / `:implementation`:
  list, open, send, close, each with an error code. Neither it nor what decides when to send knows of songs or kinds:
  they are given messages. It is built and shipped as the web view helper is (JNI, `CompileWebViewHelper`,
  `collectNativeLibraries`). Java was ruled out by reading its source (21):
  - macOS never lists a device connected after launch (JDK-8139153), and its SysEx is broken (JDK-8013365); both open.
  - Windows discards every send error, notices a change of devices only by their count, so it can open the wrong one,
    and sends SysEx with the wrong length (JDK-8074211, fixed in 22), which learning needs.
  - RtMidi (MIT-style) is the fallback if our own code proves troublesome; ktmidi only wraps Java here, and CoreMidi4J
    is stale.
- **macOS**: CoreMIDI, its client created on a permanent thread running a `CFRunLoop`: without one, a device connected
  later was never listed (tried on 27.3). The App Store sandbox needs no entitlement there; older versions are
  unchecked.
- **Windows**: WinMM. The new MIDI stack (rolling out in Windows 11 since early 2026) keeps it working and lets programs
  share an output; its own API is still a preview. A send may block for seconds, hence the worker. Korg's old USB driver
  can hide devices, which is worth a line in the help. A Helix needs Line 6's driver there.
- **Linux follows the first version**: ALSA's sequencer, loaded with `dlopen`, which lists Bluetooth and software
  outputs too. GitHub's runners cannot test it, so it waits for a virtual machine. Until then the page is not there.
- Nothing native is loaded, and no MIDI client created, before the MIDI page is opened or a device has an output.
- **Privacy**: Campfire makes no request, but an output can be a network session the user set up in the system. The root
  `CLAUDE.md` says so with the feature.

## Proving it

Only the owner's hardware and the simulator below are counted on (the owner's): the user with the Korg gets the finished
first version, not a trial build, and answers with feedback on that.

### The simulator

`:libs:midi:testing`, as `FakeDrive` is for Google Drive: simulated devices behind the lowest seam, `:libs:midi:api`'s
`MidiPorts` (list, open, send, close), so that the real sending runs over them, for the tests of any module and never in
the app.

- **A device is a model of what its manual says**: it takes bytes and says which sound it is on. There are three: a Korg
  Pa (SongBook entries on its Control channel alone, the four messages in order), an HX Stomp XL (banks ignored), and a
  banked synth of no brand, which can listen on every channel, as the MPC does, or miss a program sent too soon after
  its bank. Picking a sound by hand, and what the device then sends, joins with learning.
- **Its faults are knobs**: unplugged and plugged in again, part way through a sound too, renamed ("2- "), in use,
  refusing, and hanging without regard to cancellation, as a native call does.
- **So a test reads as the feature does**: open the song, and the Korg shows entry 511. The UI tests
  (`tools/screenshots`) can drive the whole app this way, setup included.
- **By hand too, before the devices are here**: a Gradle task puts a model behind a virtual port, so the real app lists
  it and sends to it, and the terminal says what it did. On macOS that is a virtual destination, on Windows the far end
  of a loopMIDI cable, read through Java, so that our own code is not checked by itself.
- **What it cannot prove** is that a manual was read right, since the same reading writes both sides. So a model shares
  no code with the app's messages, both are tested against the bytes in the manuals, a message a model does not know
  fails the test, and what the two real devices take corrects theirs. The Korg's stays an assumption until its user
  answers.

### The owner's two devices

At hand a few days into the work. Neither has been tried yet; this is from their manuals:

- **Akai MPC Key 37**: a MIDI device over USB while standalone (USB MIDI Port 1 switched on in Preferences → MIDI /
  Sync), with a **MIDI Monitor** of what arrives. So it checks what any kind really puts on the wire, Korg's four
  messages included. A program change picks a track or a sequence of the open project, counting from 0.
- **Line 6 HX Stomp XL**: 128 presets by program change on channel 1 by default, snapshots by CC 69, and its preset list
  shows the program number to send. It ignores banks. It **sends** a program change when a preset is picked by hand, so
  it can prove learning, and it follows MIDI clock, so it can prove the tempo.

### In CI

- **Kinds** as pure common code: the exact bytes of every kind and option, at the ends of every range, against the
  manuals' own examples (Korg's entry 2563 is CC 6 = 25, CC 38 = 63).
- **Sending** against the simulator on virtual time: each line of "What does not" above, newest wins, a device's
  messages never cut, an output gone or in use, and one device stuck while the other is still sent to.
- **The stored format**: two devices editing, an unknown kind, a `null`, and a longer list surviving a round trip, a
  rename, a deletion undone, and an older version's base.
- **The native code on macOS**: a test creates a virtual destination and compares what it receives (worked locally from
  a plain JVM; GitHub's runners are untried).
- **The native code on Windows** matters most, since a fault in it ends the app, where Java would only fail to send:
  listing, opening, and closing on the x64 runner CI has, before a user's machine is the first to run it. What arrives
  needs a loopback: GitHub's ARM image is reported to run the new MIDI service, so a probe job tries it, with an x64 JDK
  under emulation (the helper is built for x64 only). The owner's Windows machine covers the rest by hand: loopMIDI for
  what arrives, and both devices for real drivers and unplugging.

What stays unproven at release: a Korg, and whichever of Windows' two MIDI stacks the owner's machine does not run. The
release notes name only what was tried, and call the Korg preset one made from the manual.

## A rig around an HX Stomp XL

What each step brings a guitarist whose sound is all in one unit (the owner's own rig), by its manual unless marked:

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

## Order of work

1. **Without hardware**: the simulator and the kinds (done), what decides when to send, the native library (macOS first;
   Windows on the owner's machine, as fullscreen mode's Windows step is), and the MIDI page with Test, tried against the
   simulator behind a virtual port. As soon as the owner's devices are at hand they are tried on both systems, and the
   models corrected.
2. **The song's number**: storage, sync, the sheet, and sending as a song opens. This completes the first version, the
   first the user with the Korg sees.
3. **Learning** (below), before the tempo (the owner's): it finishes this feature, and the tempo starts another.
4. The song's tempo, and Campfire controlled by MIDI (both below), in an order still to be picked, then Linux.

## Learning: the sound picked on the device

The player presses "Use the current sound", picks it on the device, and Campfire keeps what it heard for that song. It
needs input and SysEx in the native library, so it is the step after the first version.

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

- Android, iOS (`android.media.midi`, CoreMIDI; both have plug notifications and scheduled sends), and the web (Chrome,
  Edge, and Firefox on the desktop, never Safari).
- Followed songs, a number per setlist entry, a scene or snapshot, and messages per section or on leaving a song.
- **The backing's chords sent as notes**, after the tempo, whose timing they need: an arranger keyboard could play its own
  style over the song's chords, and a harmonizer or an arpeggiator follow them. To check in the manuals first (which
  channel a Korg Pa takes chords on). Every note has to end on a pause, a stop, and a quit, or it sounds on.
- One list of every song with its number, and exporting it, if setting many songs one at a time proves slow.
- Reading OnSong's `{midi: …}` on import. Its channels and programs count from zero.

## Not planned

- A link to a device's own song list, as Korg's SongBook has (the owner's ruling): Campfire is where the songs are, and
  a device only gets told which of its sounds belongs to one.
- Messages written freely by the user: learning covers what the kinds do not.

## Still open

- Whether opening and closing the output for each send is quick and safe with real Windows drivers. If not, it stays
  open while a song is shown and is opened again after an error.
