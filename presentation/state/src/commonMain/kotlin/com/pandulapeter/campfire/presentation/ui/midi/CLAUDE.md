<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/midi: the player's MIDI devices

What is sent and how is `:libs:midi`'s; the stored setups and numbers are `MidiDevice`'s and `UserPreferences.midiNumbers`'.
What is still to come is in `documentation/plans/midi-output.md`.

- **Campfire sends only as a song is opened or as the player asks** (a number typed, Send, Send again). Nothing the player
  did not do ever changes a sound on stage: not a sync, a save, a rename, a setup edited, an output coming back, or coming
  back to a song from the editor, Settings, or a sheet. What counts as opening is `SettledSongs`' (`ui/navigation`): the same
  song opened again sends again, since the device may have been changed by hand, and the web's Back and a closed song's
  screen open the song they lead to, but a stack restored, the song a start goes back to by itself, and the one the pager or
  the stack is left on as the song read is deleted do not. A web page loaded again is an address opened, and sends.
- **Opening a song never asks for the permission** a browser wants for MIDI: only a button saying so does, the MIDI page's and
  the one of the message a device not reached gives. That message never leads to Settings, which would close the song.
- **"Sent", never "received"**: MIDI has no answer.
- **A device not reached is told of once until it is reached**, in one message however many there are, taken back by the next
  song opened; told at every song it would only be in the way. Send again always answers. A sheet's or a page's own row says
  what came of a sound sent from there, with no message.
- **The outputs are asked for only while the page or the sheet is on screen**: the first question creates the system's client.
- **A device with no output here shows and sends nothing**: it is somebody else's in a shared folder, or switched off. So
  there is no switch in Features.
- **The numbers stay as typed** when a device's kind or first number changes, which is why that change asks first, naming how
  many songs it is about; one the kind does not have, or a place left empty, sends nothing and its field says so.
- **Followed songs, import previews, and the editor** have no entry and send nothing: a followed name must never enter the
  per-song maps. A setlist has no number of its own, as the number is about the player's gear, not an arrangement.
- **Read only mode sends**, being the one used on stage; its sheet changes nothing.
