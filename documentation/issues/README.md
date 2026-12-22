<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# The 90th review

Reviewed at `a79b714234` (`main`, 2026-12-22): the 98 commits since the 89th (`ea12b43f63`). Angle: what the new features
(followed links, preferences sync, MusicXML import, Undo of deletions) do to code that was right before them.

## Headlines

- **01, 02**: preferences now change under an open editor. A notation that arrives through sync makes Save write wrong
  chords, and a Features switch that arrives closes the editor and drops what was typed.
- **03**: a device updated later can overwrite a shared preference it could not read before. Preferences sync is
  unreleased, and what the first released version records decides this.

## Fixed during the review

| Commit | Message |
| --- | --- |
| `8ae4e919ec` | Open attachments over 24 MB of a followed song. |
| `fa6da9f041` | Read a followed link's copy that holds two files of one name without crashing the songs list. |
| `6f57059f50` | Notice a followed song changed by its sender to a text of the same length. |
| `e66b5dff43` | Download a followed link's version that cannot be read only once where no earlier copy is kept. |
| `304d342d92` | Leave a followed link still being downloaded to that download instead of starting another beside it. |
| `4f82a8d5f5` | Keep the songs list as it is when a followed song's key, tempo, or folds change. |
| `be39d39171` | Keep a song waiting to be imported when a link to a followed song is opened over it. |
| `b99d1a4ccc` | Name the chords a MusicXML score prints with symbols by their kind, so that a major seventh is no longer read as a seventh. |
| `c30dfab727` | Keep the staccato dot of a note a slur starts on when importing a MusicXML score. |
| `53be572d43` | Keep the parts of a MusicXML score with no time signature together over their silent bars. |
| `0c116ee464` | Offer to move a setlist song's key into its file while the chords are switched off. |
| `bb8770de75` | Take the export options another device synced into the open export screen instead of writing over them. |
| `b1a678b317` | Keep one bar width in the grid layout, since every bar of a run is as wide. |
| `62ce9be4c8` | Keep a song's transposition when its tempo is moved into the file with the chords switched off. |
| `d91e239687` | Check a followed link again as soon as a download that was cancelled left it unread. |
| `8157035327` | Read the text of a MusicXML chord symbol whose kind has no name of its own. |

The last three came from the break-read of the others.

## Index

| Plan | Title | Severity | Lane |
| --- | --- | --- | --- |
| [01](01-keep-the-notation-an-editor-was-opened-in.md) | Keep the notation an editor was opened in until it is left | high | A |
| [02](02-never-close-an-open-song-or-editor-for-a-switch-that-arrived.md) | Never close an open song or editor for a feature switch that arrived through sync | high | A |
| [03](03-do-not-own-a-shared-preference-this-version-cannot-read.md) | Do not own a shared preference value this version cannot read | medium | B |
| [04](04-settle-a-shared-copy-two-devices-uploaded-at-once.md) | Settle a shared copy two devices uploaded at once within the run | low | B |
| [05](05-read-a-deleted-song-under-the-lock-that-deletes-it.md) | Read a deleted song's text under the lock that deletes it | medium | C |
| [06](06-move-a-deleted-songs-files-aside-instead-of-copying-them.md) | Move a deleted song's files aside instead of copying them | low | C |
| [07](07-let-a-followed-link-wait-its-turn.md) | Let a followed link wait for the onboarding and unsaved text | low | A |
| [08](08-count-an-imported-tempo-in-the-meters-beats.md) | Count an imported score's tempo in its meter's beats | medium | D |
| [09](09-bound-an-imported-score-to-what-can-be-drawn.md) | Bound an imported score to what can be drawn | medium | D |

## Lanes

| Lane | Area | Plans, in order | Owns |
| --- | --- | --- | --- |
| A | the editor, navigation, and following | 01, 02, 07 | `:presentation:*`, `tools/screenshots` |
| B | sync | 03, 04 | `:data:sync:implementation`'s main sources and its tests but `FakeSyncCollaborators.kt` |
| C | songs' and files' repositories | 05, 06 | `:data:repository:*`, `:domain:*`, `:data:source:local:api`, `ImageLocalSourceImpl.kt`, `FakeSyncCollaborators.kt` |
| D | imported scores | 08, 09 | `:libs:chordpro`, `:data:formats`, `backup/MusicXmlFile.kt` and its tests in `:data:source:local:implementation`; for 09's step 8 also `ImportedFile`, the import's use case, plan entry, and review, and the strings |

**Merge order:** B, C, D, A. No lane builds on another; A has the UI tests, so it is verified over the rest. D's step 8
reaches into C's `:domain:implementation` (`importing/` only) and A's `:presentation:*` (`feature-import-report`, the
import's plan models, `strings.xml`), which those two lanes leave alone. No other file is shared, but a `SongRepository` or `ImageLocalSource` fake that C finds elsewhere is C's to change.

## Decisions

Taken by the user on 2026-12-22:

1. **08, ABC tunes too:** yes, both imports count the tempo in the meter's beats.
2. **09, a score with more parts than can be drawn:** keep the parts that fit (those that sing first), **and say in the
   import review that parts were left out**: 09's step 8 is part of the plan.
3. **09, an instrumental score too long to draw at all:** refuse it as a file that could not be read.

## Checked and found solid

Followed names never reach setlists, preferences, or synced data; the followed links' merge, reconnect, and backup; the
preferences' join and merge on one version; an Undo's interleavings (a double tap, several deletions, a sync in between,
a name taken); leaving the editor while it saves; column widths, the dock row, and links beside a title; MusicXML
pitches, lengths, lyrics escapes, and XML safety; the PDF sheet music advice; Android's handling of Facebook's links.

## Dropped after verification

- A stop noted offline can end another device's link to a song that an Undo brought back meanwhile
  (`SharedLinksRepositoryImpl.kt:264`): rare, and a stopped link is not brought back by rule.
- Per-song shared values (`capo`, `tempo`) have 03's hole too, but released versions already claim those fields: 03
  records the rule that a wider range needs a new field.

## The challenge

Two agents that did not write the plans tried to break each fix. 05 was sound; the others were amended: 03 would have asked
needless questions on one version, 04 shrank from a new outcome type to one more listing, 06 could have deleted the only
copy of a file, 09 bounds the reader too, and 01 releases the notation only after the editor's pictures are let go of.
None was dropped.
