<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The 79th review: plans

Reviewed commit `0f0287092b` on `main`, 2026-12-14. Angle: a regression read of the 281 commits since the 78th sweep
(`a5fee2cc5..0f0287092b`, 6.0.0 tagged inside it), by five area reviewers, a docs check of the 140 `CLAUDE.md` files
over the changed paths, and one offscreen desktop run of the backed demo songs. The failing CI run of the reviewed
commit was looked at as well.

## Headlines

- **A crash, fixed**: the metronome's feed thread threw when a backing whose bar is a pickup took over in the middle
  of a bar, as a song's ABC tune arriving after Play does (`d62874e929`).
- **Unwanted files on every device, planned (01)**: a first sync cut short uploads the untouched demo library into a
  folder whose owner had deleted it.
- **The roadmap workflow, planned (02)**: anybody's issue comment reaches an unattended agent whose commits are pushed
  to `main`.
- **CI, fixed**: the ABC performance tests failed in headless Chrome on every push since they were added
  (`078ab7a77e`); the app itself was not affected.

## Fixed during the review

`0f0287092b..078ab7a77e` on `main`, not pushed.

| Commit | Message |
|---|---|
| `7f0adee8c4` | Return to the line edited after a new song’s first save too. |
| `2377f602b0` | Name the style part’s Start from… pill as the app does in the song backing notes. |
| `7dc3710688` | Name the style sheet’s Start from… as the app does in the song editor’s notes. |
| `dcd73b405c` | Leave a square bracket typed inside an ABC tune without a closing one, which its endings and bar lines never take. |
| `6069334ad4` | Number and link the parts a style plays in as the Visual pane counts them, past a grid with no bars. |
| `d62874e929` | Fix a crash when a backing with a pickup takes over in the middle of a bar, as a song’s tune arriving after Play does. |
| `fc02f872b9` | Read a very wide tab’s bars in time in proportion to its width. |
| `b1dbb9a861` | Find a long ABC tune’s heard bars without reading every bar line for each of its repeats. |
| `e4c938da35` | Stop performing a song’s ABC tunes for a backing that is switched off, and forget the tunes of a text that no longer holds any. |
| `5448db5c86` | Play a hidden grid from its own first bar on the editor’s Visual pane in a song that opens with an ABC tune. |
| `a6f9df7854` | Put the tab playback test’s staff helper back under its own description. |
| `078ab7a77e` | Read abc2svg’s playback generator into each engine a web page starts, which fixes the ABC performance tests in headless Chrome. |

A regression read of the first ten found them sound; its one remark is `a6f9df7854`.

## Index

| No. | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Leave the untouched demo library behind on a first sync that was cut short, too | medium | S |
| 02 | Keep strangers' comments out of the roadmap run's brief, and push its commits from a job the agent never ran in | medium | G |
| 03 | Number a song's ABC tunes by `{start_of_abc}` run, so a tune inside a section plays and styles as itself | medium | T |
| 04 | Name each drawn piece of an ABC tune as the backing names the tune | low | T |
| 05 | End a left-out tab, grid, or tune that has no end line at the next environment's start | low | T |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| S | Sync | 01 | `data/sync/implementation` |
| G | The roadmap workflow | 02 | `.github/` |
| T | Tunes and conditionals | 03, 04, 05 | `libs/chordpro`, `presentation/music`, `presentation/song-view`, and what 04 names in `presentation/feature-*` |

**Merge order: S, G, T.** No lane builds on another; T touches the most shared UI files and lands last. 04 builds on
03 (it is dropped if 03 is), and 05 edits `ChordProConditionals` in the module 03 changes, so the three share a lane.

**Shared files:** none between lanes. Every `CLAUDE.md` the plans touch is past its word budget, so their edits reword
and never add (plan 03 says so).

## The challenge

Two challengers that wrote none of the plans read all five; all five were amended, none dropped.

- **01**: the check also requires the stored index to be this account's (an index unreadable at connect time is not
  reset); where a connection's index starts was traced and recorded, so the plan no longer has a drop condition.
- **02**: the push moves to a job of its own on a fresh runner with the work job's token read-only (a fresh clone in
  the agent's own job protects nothing); the paths are read from the commits; build files are held to a branch too.
- **03**: the parser already cuts a tune's section at a `{comment}`, `{tempo}`, `{transpose}`, or `{chorus}` inside
  it, which the first draft miscounted; the number now survives the cut, and a section is "its tune's own" by its type.
- **04**: the tune numbers are read from the text as written, not from the page's song as its reader sees it.
- **05**: the left-out environment also ends at any end line, and the guard that never fired after a tune is gone.

## Decisions

| Plan | Question | Recommended | Answer |
|---|---|---|---|
| 02 | Does an issue's body written by somebody outside the repository stay in the roadmap run's brief? | Yes | awaiting the owner |
| 02 | Do commits touching `gradle/`, `*.gradle.kts`, `gradle.properties`, or the wrapper land on a branch, as those touching `.github/` and `.githooks/` do? | Yes | awaiting the owner |

## Found by the challenge, not planned

A song with a tune written for another instrument (`{start_of_abc-piano}`) is numbered two ways for a guitarist: the
loop parses the text as written, while `songBackingPlaysOf` and `ChordProPlays.playsOf` run over the page's resolved
song and look its tunes up in the map keyed by the text as written, so the wrong tune plays at a place. Traced by the
challenger of 03 and 04, not proven with a probe, and no plan was written: the proposed direction is to perform the
tunes from the reader's text in both `rememberPlayableTunes` callers and hand the loop that same text. Awaiting the
owner's word on planning it.

`fix-issues.yml` and `ui-test-gaps.yml` push from the agent's own checkout as `roadmap-item.yml` does; they read no
outsider's text, so plan 02 leaves them alone.

## Checked and found solid

- **Strings**: all 139 keys added or changed in the range exist in every language with matching placeholders and
  plural categories.
- **Docs**: no false claim in the 48 `CLAUDE.md` files outside `presentation/`; two in `presentation/`, fixed.
- **Backing**: `BackingSession`, `BackingPlayer`, `SongBackingPlayback`, the tune and tab arrangers, `BackingFollower`,
  the tab and tune lighting, the floating backing button, the dock's backing Stop, the timing picks, the strum rows.
- **Editor**: bracket pairing otherwise, Find, Close and back with the backing playing, Who it's for, the Visual
  pane's writes, line moves, splits, and pastes, the part jumps, the side panel.
- **Data and CI**: the grooves-to-styles rename (before 6.0.0, so no migration), the instrument readings in the song
  mappers, the demo styles, the release scripts and the live versions check, no new network endpoint.
- **Setlists**: the folding and its staging.
- **Live**: play, stop, and stepping while playing on both demo songs at 800 × 600 and phone width; nothing sounding
  after leaving song details or the editor; the floating button in English and Hebrew; the PDF's line spacing kept.

## Dropped after verification

- **The open setlist folding shut when sync renames or deletes it**: `ListedSetlists.openSetlistFileName` leaves none
  open "rather than a guess among the rest" by its own KDoc; a renamed file is a new file to this device.
- **An ABC block with a blank line after its header never lit**: abc2svg hears no tune in it, so it is neither played
  nor lit, consistently (plan 04 keeps the two-tunes-in-one-block half).
- **A second Visual pane chip on "Home on the Range" starting a section early**: the live run's own labelling of the
  chips was ambiguous, and `5448db5c86` fixes the one cause found; not seen again in its test.

## Measurements

Offscreen desktop, on the test clock (not comparable with earlier wall-clock figures): "House of the Rising Sun" (173
bars, 14 tracks) opens in 106–118 ms first and 89–96 ms after at 800 × 600, 70–81 ms at phone width; "Home on the
Range" in 203 ms first at 800 × 600 and 108 ms at phone width. The Rising Sun PDF is 3 pages at the default and the
smallest line spacing and 4 at the largest.

The Hebrew phone render of song details cuts the title "House of the Rising Sun" with its ellipsis at the left
(`~/Desktop/Campfire Review 79 Renders/hebrew-title-ellipsis-at-start.png`); not traced, and probably older than the
range.

CI: the macOS UI tests hit `:tools:screenshots:test`'s 20-minute timeout once on 2026-12-14 (`76cc954190`); the same
job took 14 minutes on `0f0287092b` and 31 on `3104a0b617`, so the limit is close to a slow runner's time.
