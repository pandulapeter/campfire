---
name: app-review
description: The Campfire pre-release review — the whole app as a user meets it, old code as suspect as new, built for real and driven on Android, iOS, desktop, and the web at extreme sizes, on slow devices, and through interruptions, with everything proved fixed on the spot (complex problems and performance included) rather than planned. Invoke this skill WHENEVER the user asks to review, test, or bug hunt the app before a release, asks for an "app review", or asks to look at the app as a whole for bugs or performance. Not for reading the code of a feature, an area, or a refactor (that is codebase-review), one platform check of a change (platform-verification), or the release itself (prepare-release).
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# App review

**When to run:** once before a minor or major release, when its features are in, and when the owner asks. It takes most
of a day. A patch release does not need one.

It starts from what a user does, not from what changed. Reviews that follow the diff, at the sizes of the demo library,
keep passing the same old code: that is what this one is for.

## What makes it different from `codebase-review`

- **Nothing is settled because it is old or was once found solid.** Earlier notes are read only for decisions taken and
  findings disproven, never to skip an area.
- **Every proved finding is fixed by design, corner cases included**: at its cause, in the class whose responsibility it
  is, with a test. A fix that needs special cases, flags, or a second path beside the old one says the design is wrong:
  step back and find the structure in which the bug, and those fixed there before, cannot happen; their tests stay and
  pass. Several findings in one area are one design question, not several patches. Only a case shown to be unreachable
  is left. Only a product decision, a stored or synced format, or something destructive waits for the owner, as one
  question with a recommendation; there is no plans folder.
- **Nothing is left out silently**: the report names every finding not fixed, with the reason, and every area not read.
- **Performance is measured, never argued from reading**: a number before and one after, on the platform that is slow.

The rest is that skill's: agents' models, verifying a finding before fixing it, tests, commits, and memory notes.

## 1. Prepare

- Freeze the commit in a worktree of its own and build the real thing there: the Android release APK (keep its
  mapping), the desktop release app, the web's production build, and the iOS app. Debug builds hide what shrinking
  breaks and exaggerate what is slow. Fixes go on a second worktree's branch, lanes on branches off it.
- Fix a red CI run first; read why each recent one was red.
- Look up the open issues of the versions we ship of Compose Multiplatform and its Skiko (JetBrains' YouTrack, project
  CMP), above all for text input on the web: a regression there reaches users however good our code is.
- Give agents one shared brief: the commit, the rules of `platform-verification`, the sizes below, and that each finding
  is traced from a user's action to the wrong outcome, or dropped.

## 2. Find

**Live runs**, one platform after another, never two iOS simulators at once (the Mac cannot carry them), a build
running beside an app only while nothing is being timed, each following `platform-verification`:

| Axis | At least |
|---|---|
| Size | a library of 3,000 songs; songs of 200, 500, 1,000, and 2,000 lines; a setlist of 500; a large zip |
| Slowness | the web at 4x and 6x CPU throttling; Android's release build on the emulator; frames and ms per letter |
| Typing | at ordinary speed and fast, at the text's end and middle, Enter and Backspace, a composing keyboard, undo |
| Interruption | killed during an import, a save, and a download; sent to the background; storage full; two web tabs |
| Presses | twice fast on every play, save, and import; the random walk with several new seeds of 10,000 steps |
| Space | the smallest phone with the keyboard up, font scale 2.0, every language at the narrowest width |
| Broken input | damaged, cut-off, and password-protected files; files written by a newer version |

**Code reading** runs beside them, by area over the whole code (chordpro; storage and sync; domain and import; editor;
playing and audio; the platform shells), looking for what a run cannot show: a write that may lose data, two presses
racing, work repeated per song, per line, or per letter.

## 3. Fix

- Data loss first, then crashes, then what is slow enough to feel, then the rest.
- **Group the findings by the class that causes them before any fix is written**, code readers' and live runs' together:
  one lane an owner, whose design is agreed first and replaces what it improves, never standing beside it. A slow path
  is timed on the longest real song before a fix for it is designed.
- Each lane ends in tests seen failing without the fix, the most for what could do the most harm. **What was slow gets
  a test that its cost stays in proportion** (`EditorTypingCostTest` is the model), so that the next review does not
  find it again.
- A fix that redesigns something goes to a fresh agent that did not write it, told to break it on the platforms its
  author did not run.
- A bug of a dependency is searched for in its tracker and prepared as a comment or an issue with a standalone
  reproduction, which the owner posts. One of Compose's is never worked around: it goes to the roadmap's Blocked section
  with its ticket (`.claude/working-style.md`, Deciding).

## 4. Land

- One fresh agent reads the whole range for regressions and one for code quality; fix what they find.
- Rebase, `.githooks/verify --branch`, every platform built, every suite run, then land as `commit-messages` says.
- The memory note records what was not reached, and why each serious find was missed before. A cause seen twice changes a
  check or a test, not this list.
