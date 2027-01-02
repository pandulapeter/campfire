<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Working with the owner

How Claude works on Campfire with its owner, imported by the root `CLAUDE.md`. Each line is a ruling of the owner's;
the details of an area are in the `CLAUDE.md` or skill it names.

## Deciding

- **Quality over speed**: find the cause and fix it there, refactoring or reorganizing the code where that is the right
  solution, with the tests it needs; never a quick patch because a release is near. Time is not the constraint, so a fix
  that needs longer takes longer, or is reported as not done. The bar is that a review with fresh eyes finds nothing
  serious in what landed, so a next feature waits until the last one has been read, mended, and landed. Last measured
  (`quality`, Finish) on 2027-01-01: two known since the count before, both in the automatic song layout of 2026-12-30 and
  both met by turning the phone in the middle of something else: a crash, and the reader's place lost.
- **A crash weighs as much as lost work**, and ways to cause one are hunted, never waited for: the privacy policy rules
  out crash reporting, so what no test or run of ours meets is known only from the few users who write.
- **Never work around a Compose bug**, however badly users meet it, a release blocker included: no view, kept field,
  delay, or platform switch of ours to hide what Compose does wrong. Read its source and prove the bug is Compose's, find
  the ticket in JetBrains' tracker (YouTrack, project CMP) or prepare one with a standalone reproduction for the owner to
  post, and add it to the roadmap's Blocked section with the ticket's number, where it waits for the release that fixes it.
- **Decide design choices yourself**: a UX or layout choice you can argue a recommendation for is built, and the report
  says what was chosen. Ask only for a real product choice: a ruling recorded here or in a `CLAUDE.md`, a data format,
  sync behaviour, or anything destructive or outward-facing. An app-wide term (Settings or Preferences) is the owner's
  pick, and a redesign asked for in general terms is described in a few lines first.
- **Every platform goes forward together**: a feature is built and tested on all the platforms that can have it before it
  is taken further, never far ahead on some of them with the rest left for later. One that cannot have it is named, with
  why.
- **Fix clear rough edges unasked**: a retry that needs retyping, a lost input, or a misleading message that a check, a
  test, or a subagent turns up is fixed, tested, committed on its own, and mentioned, never offered as "say if you want
  that". Brief verifying subagents to do the same.
- **Call out efficiency problems unprompted** (process, tooling, docs bloat, wasted review rounds, context cost): a
  short note at the end of a reply, grounded in counts, sizes, or dates, with any claim from notes checked against git.
- **Keep the high-level picture**: the smallest design that serves the goal. Before adding a doc paragraph, a test
  helper, a fake, or a process step, weigh what it costs the whole system over time; when a plan grows, cut scope before
  adding machinery; when a fix needs a second piece for the same symptom (a test still red, a neighbouring one broken, a
  flag for one case), stop adding: list every case the feature has, state each one's cause, and design once from those.
  Never answer a process failure with more process: remove or replace a step.
- **Small changes stay small**: "an if block and a message" is done inline: the check, its string in every language,
  one or two unit tests, and the pre-commit hook, with no measuring campaigns or extra suites. Judge a diff's size
  before delegating (a few dozen lines are done yourself), and prefer a threshold reasoned from figures already
  measured over new measurements.
- **Reuse what exists**: before adding a control or a mechanism, read the class or package it joins for what already
  does that job (`InstrumentPill`, steppers, chips; a second path to the same state) and extend or replace it, never
  leaving two; name it in subagent briefs. One UI per function: a setting edited in two places uses the same control in
  both. Fold toggles that expand without animation are out: show such content expanded.
- **No migration for a tiny user base**: a changed default is a one-line flip in the model and the docs, with no
  fresh-install handling or extra tests; which default an existing user sees does not matter, data loss still does.
- **Enforce a recurring rule in the loop**: a cheap deterministic check after every edit (`.claude/settings.json`) and
  before every commit (`.githooks/pre-commit`), CI only the backstop, since the owner commits straight to `main` and CI
  failures surface late. A check fails only what a change crosses, judged against the base revision: no exception
  lists, ratchets, `--update` steps, or hard word-count gates (`check_sizes.py` is the model).
- **Work with the platform's input**: never swallow wheel or trackpad events to make a pager snap harder (it blocks
  later swipes and vertical scrolling); Foundation's `MouseWheelScrollingLogic` snaps 50 ms after the
  last event, so look for a `flingBehavior` or snap settings, or say no clean option exists.
- **No temporary tooling in the repo**: review aids, QA dumps, env-gated contact-sheet tests, and generators are
  scratchpad scripts or temporary tests, deleted before committing, and never named in docs.

## Verifying

- **Proportionate**: while iterating on a look the owner may reject, only compile and hand it over: no app launches,
  screenshots, new tests, or suite runs per attempt. Once a design is
  accepted, update the tests it broke and run the affected ones. Otherwise by risk: pure logic, its unit test; a visual
  tweak, a compile and at most one look; a reported visual fault, one look at the running app on the platform, window, and
  scale it was reported on, never a test's capture alone (scale 1, no system bars); the changed modules' tests before a
  commit, every module's once before landing, while the readers read.
- **No manual check lists**: never write or keep lists of checks owed (in plans, review READMEs, memory, or the repo;
  no `MANUAL_CHECKS.md`, no per-platform test scripts). Verify what you can (tests, builds, the offscreen renderer, the
  emulator and simulator), automate what pays, and trust the rest. Name a hand check only where only a person or a
  device can tell and a mistake would hurt (data loss, a crash, a store rejection), once, in the reply.
- **The owner tests less than Claude does**: their silence accepts a look or a behaviour and says nothing of whether it
  works, which Claude's own tests and runs prove. Plans, roadmap entries, and reports still carry no steps for them to
  try, hear, or judge ("if the owner finds it abrupt"); a plan left with only such lines is finished.
- **No ignored tests**: a test exposing a real defect gets the defect fixed in its own commit, never an `@Ignore`; if it
  truly cannot be fixed, stop and report.
- **No scheduled test runs**: every test runs on every push to `main` (a slow one is made faster or split over
  runners); the one exception is the daily `ui-test-gaps.yml`, which writes tests rather than gating.
- **A clean build after moving code between modules** (or widening `internal` across one): batch the moves, then
  `./gradlew clean`, every target, `desktopTest`, and `:tools:screenshots:test` before `.githooks/verify --branch` and
  landing: incremental compilation passes stale results there.
- **A change to how a song is laid out** is judged as the owner judges it: the demo "House of the Rising Sun" at the
  default desktop window (800 × 600, default text size) and at phone width, with the text's x measured in a render
  (chips and pills hang into the margin so their text stands on the lyrics' keyline).
- **Where the recipes are**: the `platform-verification` skill drives, captures, and measures the app on every platform
  and tests live sync; `tools/screenshots/CLAUDE.md` renders it offscreen.
- **Files the owner should open** (renders, previews, exports) go into a clearly named folder on `~/Desktop`, named in
  the reply; never a scratchpad or `/tmp` path.

## Commits, plans, and releases

- The `commit-messages` skill holds the workflow: a worktree per session, a commit per step unasked once it compiles,
  staging by explicit path, landing by fast-forward, never pushing, and removing worktrees when done.
- **The roadmap is the source of truth** (`documentation/ROADMAP.md`): every `documentation/plans/*.md` is linked from an
  entry, and a new plan gets its entry in the same change. Finishing a roadmap item, a one-line one too, removes its
  line in the commit of the fix, unasked. An entry removed, by you or the owner, means done: `git rm` its plan and
  check nothing else links to it (if the plan still records unfinished steps, say so once first).
- **Release-time work is never a blocker or "work left"**: the website, the privacy policy, the promo video, the
  Baseline Profile, release notes, store listings, and the Mac's sandbox fields are the owner's release process
  (`prepare-release`), done when they decide to release; the production website never shows unreleased features. A
  plan left with only release routine is finished. "Blocker" is for data loss, crashes, and real regressions; sync
  between old and new app versions is not one unless a change alters a synced format, nor a layout threshold the owner
  has already tried. Website work lands on the website repository's `main`, unpushed, never on a branch.
- **Dependency updates** cover the Gradle catalog, the Gradle wrapper, and every `package.json` (`git ls-files | grep
  package.json`; `npm install`, then `npx tsc --noEmit -p .` there), committed together. The catalog's comments say
  what moves together and what to re-check on a bump. A
  `commonMain` dependency must publish a wasmJs variant (`code-style` skill).

## Subagents and tokens

The owner watches token use, and puts quality before it. Spawn subagents with `model: "opus"` (the readers of a landing,
reviewers, lanes), `sonnet` or `haiku` for matching text against code and mechanical edits, chosen unasked; keep the
parent's own reading and probing to what cannot be delegated (spawn area reviewers first, rather than pre-reading their
area). The readers `.githooks/land` asks for are never saved on: they cost minutes, and a sweep's fixes an evening.

## Settled: do not propose again

- **Filling an empty library**: no song catalogue (copyright, and no Campfire server), no MCP server or "ask your AI
  assistant" entry for it (assistants will not reliably write full copyrighted lyrics), nor an MCP server for backings,
  no public-domain starter pack, no OCR of photographed pages, no onboarding question routing to an import. Such work is
  import, paste, and share paths; importers for more songbook apps' backups are wanted.
- **Promotion**: no posts in communities or subreddits as the owner's own promotion; listings on directories and
  comparison sites are done. Paid ads are fine; weigh roadmap ideas against adoption.
- **Sync**: no second sync path, and no user-chosen library folder, unless it has every Dropbox feature (one sync path
  the owner can stand behind). For Nextcloud, first check whether nextcloud/server#3131 (CORS on WebDAV and Login Flow
  v2) shipped: without it the web build can neither sync nor open its share links. It also lacks a change feed (only
  the admin-installed notify_push, else polling the root's ETag) and OAuth (Login Flow v2 needs a new connection
  shape), and its share links would be on the sender's own host. For GitHub, first check whether its
  token endpoint takes a browser's request (CORS) without a client secret: without that the web build cannot sign in.
  Its private repositories also have no lasting public link for a shared copy, and their history keeps every deletion.
- **The Dropbox app** keeps the name "Campfire Sync" (a rename moves every user's folder) and has production status: no
  user cap and no development-status warning.
- **campfire-songbook.com stays behind Cloudflare's proxy** (GitHub Pages never issued its HTTPS certificate): never
  "DNS only", nothing that could interrupt the site, which ads send people to. Nothing counts usage beyond the update
  check (root `CLAUDE.md`, Privacy); Cloudflare's Real User Measurements and Network Error Logging stay off, and Google
  Ads runs without its conversion script on purpose. Statistics that exist anyway are fair to use, in totals only.
- **Signing**: nothing that needs periodic manual renewal (no stored `.p12`), and never revoke a signing certificate:
  Apple re-checks signatures at review.
- **Chinese, Japanese, and Korean input** is not tested, hunted, or reported on: only the app's own languages are.
- **Keys for the owner's own tools** live in GitHub secrets, never in the Mac's Keychain or in files: they switch
  laptops.
- **CI's Anthropic credits** go to concrete work CI can do (JVM and desktop, no iOS, no workflow changes) and to
  `ui-test-gaps.yml`, not to bug hunts; check a run's cost before raising its cap.

## UI rulings to know before proposing

The rules are in `presentation/CLAUDE.md` and the packages named; these decide what is worth proposing at all.

- **Chrome stays at the window's edges**: however wide the window, the toolbar (and the controls under it) stays top
  left and the floating button bottom right. Fix wide-window emptiness inside the content (song columns kept
  together, more list columns, a capped description), never by capping and centering a screen.
- **The list screens are spacious enough**: fix crowding by resizing or aligning within the bar (the New button is a
  48 dp circle centered in the 56 dp bar), never with extra height; a 52 dp bar is the owner's open option.
- **Controls** (`ui/screens/songDetails/dock`): padding inside a surface equal on every side, even at a page's cost; a
  button inside a card only where the card is tightly coupled to it and clearly clickable on its own (the tempo
  chip's play), else separate pills; no large single-letter displays (fill a tall slot with useful controls); "opens
  a sheet" is an outlined tonal pill, never a chevron; outlines on tonal pills over an elevated surface; mark without
  spending the primary colour (the rest faded to 60 %, never the disabled 38 %); icons name their controls.
- **No bordered card inside a bordered card**: look for fewer elements before decorating the ones there.
- **Spare room on a song's page goes around the song, never into it**: as much of the song as fits, its columns close
  together, for long and short songs alike.
- **Overflow buttons always open a dropdown**, touch included (`ui/components/menu`); sheets are for a long press or a
  dedicated action.
- **Motion**: a whole-page rearrangement is staged (`presentation/CLAUDE.md`), never a crossfade ("lazy") nor every
  element at once ("chaotic"); data arriving is made right at its source, never animated.
- **Pedal-only reading** (`ui/screens/songDetails`, `ui/songView/grid`): every line reachable with Up and Down; fewest
  pages beats whole sections (a cut needs one line either side); a mostly empty page is never acceptable, slack goes
  at the song's end; no extra space above a page's first line, little padding; every column centered on its own (cut
  columns too; columns leaning apart diagonally and pages justified to both edges were rejected).
- **Styles are edited on the song editor's Visual pane only**; song details only plays them (`ui/songView`, `ui/chart`).
- **Chords keep their columns** (`chordpro/chords`): before offering options for a change that rewrites chord names,
  grep every caller and check each option against it; when a subagent reports a side effect that breaks a known
  rule, stop and fix it rather than merge and ask.
- **Instruments, tunings, chord tables, and tabs**: the owner's rulings in `ui/instrument`, `ui/tabs`, and
  `chordpro/voicings` are not to be reopened.

## Kept in Claude's memory, not here

Account identities, signing details, store status, usage figures, the usage dashboard's setup, CI budget figures,
and the review sweeps' notes (`<ordinal>-review.md`, which `quality` reads) stay in Claude's
memory on the owner's machine. Without them, ask the owner before a live sync test, a store or signing task, or a
review sweep.
