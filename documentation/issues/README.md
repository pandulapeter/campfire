<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 67th review: the pictures and attachments found among loose files and beside songs, and the missing ones

Reviewed commit: `332427c3c` on `main` (2026-12-03). Angle: regression and correctness of the two features since the
66th sweep: imports finding pictures and attachments among loose files and beside the song on the disk (`e088ca48b`),
and missing attachments pointed out, added, or removed (`332427c3c`), with a live run of the desktop app. Agents: two
Opus reviewers, an Opus live run, a Sonnet docs check (no false claim found), and an Opus regression read of the fixes.

## Headlines

- No data loss, crash, or store blocker in the released app; everything below is in work not yet released.
- **01:** picking a few thousand songs that each name a picture beside them on the desktop runs out of memory (288 MB
  of live heap at 750 songs, `OutOfMemoryError` at 3,000 with a 512 MB heap): every file found beside a song opens its
  staging request, an open file, and 320 KiB of buffers at once.
- **02:** in two of ten live runs of 3,000 such files, one picture was dropped silently: its copy found its own live
  staging request "deleted", and the song was imported naming a picture the library lacks.
- Fixed at once: a picture or attachment named by a rooted path (`\\host\share\a.png`) was looked up on the disk, on
  Windows another computer, before being refused; and the About the song sheet offered Remove for attachments that were
  there, calling them missing before the library's files were listed.

## Fixed during the review (`f6c284bdb..c68b7e63c`, landed on `main`, not pushed)

| Commit | Message |
|---|---|
| `f6c284bdb` | Stop the About the song sheet from calling an attachment missing before the library's files are listed. |
| `08d9a30c2` | Keep the missing attachment mark of a song's title its own while another song pages in. |
| `c3926c198` | Refuse a picture or attachment named by a rooted path before looking for it beside the song on the desktop. |
| `c58c03bcc` | Leave a song deleted during an import's review deleted when the import only brought one of its missing files. |
| `c68b7e63c` | Document that a deleted song getting its files back is not written again by an import. |

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Bound how many files found beside songs are copied at once | high | A |
| 02 | Make the staging's live-request check safe while requests are added | medium | B |
| 03 | Match a loose picture or attachment to the song of its own folder | medium | A |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| A | the intake and the loose files' matching | 01 → 03 | `presentation/foundation/**/ui/platform/` (`ArchiveReceiver.kt`, `FilesBesideSong.kt`, `FilePicker.wasmJs.kt`, a new `DroppedFiles.wasmJs.kt` only if 03 needs it, `ArchiveCopyTest.kt`, its `CLAUDE.md`); `data/model/**/importing/` (`ImportedFile.kt`, `SongFileReference.kt`, the new `SongFileReferenceTest.kt`) and `data/model/CLAUDE.md`; `domain/implementation/**/importing/LooseSongFiles.kt`, the new `LooseSongFilesTest.kt`, and `domain/implementation/CLAUDE.md`; `presentation/state/**/ui/state/importing/ImportWork.kt` |
| B | the staging | 02 | `data/source/local/implementation/**/staging/ImportStaging.kt`, `**/source/StreamingArchiveUnpack.kt`, `**/staging/ImportStagingTest.kt` (desktopTest) |

**Merge order: B, then A.** B is one small change to one class; A is the larger one and rebases over it trivially. No
file is shared between the lanes (checked: B touches only `data/source/local/implementation`, which A only reads, for
`LooseFilesImportTest`, which must pass unchanged). Within A, 03 goes after 01: both edit `FilesBesideSong.kt` and
`FilePicker.wasmJs.kt`, and 03 uses 01's `ArchiveReceiver.receiveCompanion`. `FilePicker.wasmJs.kt` is 484 lines;
03 says where its code goes if the file would pass 500.

## The challenge

The challenge ran on all three plans and amended each; none was dropped. 01 now discards a batch's receptions last
first (a cancel otherwise hands each freed permit to a waiting companion, copying nearly all of them only to delete
them) and tests a discard while waiting; 02's stress test now probes requests the resize moves late, so it can fail
without the fix. 03's path key resolved `..` within the `src` alone, failing its own test and losing a web song's
`../A/cover.jpg`; it now resolves against the folder, and a song looks where `fileBeside` looks (bare name included).

## Decisions

- **Open, awaiting the user: may the desktop take any attachment-type file a song names from below the folder the song
  was opened from?** A song opened from `~/Downloads` naming `{meta: attachment invoice.pdf}` or `bank/statement.pdf`
  gets that file staged and, on Import, stored in the library (then synced to the user's own Dropbox, and published
  only if the user shares that song). **Recommended default: keep it as built**: the review lists the attachments
  before Import, nothing leaves the device unless the user shares the song, and narrowing it would break `images/…` and
  unzipped exports. Alternative: only when the user picked the folder, not a single song.

## Checked and found solid

From the live run of the desktop app:

- Path traversal (`../`, absolute paths, `~`, `file:///`, symlinks, and percent-encoding) never brought a file from
  outside the song's folder into the plan or the library.
- Names differing in case or in NFC / NFD form are found.
- A name colliding with a library file never overwrites it (library files are named by content).
- Directories, zero-byte files, FIFOs, unreadable files, and oversized files are skipped without a hang.
- Zip, loose, and beside-the-song imports give byte-identical libraries (seven layouts).
- Removing a missing picture or attachment removes exactly its lines with LF, CRLF, no final newline, a BOM, a name
  used twice, `{image-guitar:}`, and a continued directive.
- The new strings are complete in all 14 languages.
- Time is linear in the number of songs (measurements below).

## Dropped after verification / not to re-raise

- A restoring entry also counted as "already in your library": true, and what opens the song afterwards.
- `withoutImage` removing a whole line that names two files (`{image: src=a src=b}`): not valid ChordPro in practice.
- A picture's "Missing" also covering a file no platform can show: Remove is explicit and confirmed, and the file
  cannot be drawn anyway.
- A failed listing of the library's files showing attachments as missing: needs a local listing to fail; Remove still
  asks per file.
- The title's warning crossfading in once on a launch restored onto such a song.
- Every picked recording up to 50 MiB staged whether or not a song names it: the cost of files imported after their
  song.
- A picked song that is itself a symlink reading beside its target.
- A `{image}` inside an `abc` block counted and removable: the generous reading is the rule.
- 60 MB attachments skipped silently beside the song.

## Measurements

Desktop, 6 GB heap; intake / prepare / apply, in ms:

| Layout | N = 750 | N = 3,000 |
|---|---|---|
| Own pictures beside them, songs picked alone | 323 / 427 / 3,626 | 974 / 731 / 15,344 |
| The folder picked | 257 / 198 / 3,512 | 1,549 / 763 / 15,091 |
| Mixed with N unrelated files, every file picked | 247 / 87 / 6,337 | 1,538 / 288 / 29,005 |

Apply costs about 5 ms a song. Heap: as in plan 01 (288 MB live at N = 750 with the songs picked alone,
`OutOfMemoryError` at N = 3,000 with 512 MB; 10–16 MB for the same files as a zip, 12 MB with every file picked).
