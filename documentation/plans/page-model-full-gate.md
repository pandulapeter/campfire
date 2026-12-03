<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the full gate of the plain page model

**Status:** not started. The plain model (`page-model.bin`, which crops pastes and documents) ships as an ensemble of two
models since 2026-12-03. That was decided on one held-out fold of the gate. No full gate has scored the ensemble, so
the next retrain has no fair report to be compared against, and the right-to-left pages added on 2026-12-02 have no
held-out scores by language yet.

**What it gives:**
- the gate's five folds for the shipped recipe (`--no-marks`, two models a fold), confirming the one-fold result;
- held-out song scores by language;
- the report every later retrain of the plain model is compared against.

**Cost:** ten trainings of the "both" variant (five folds × two models), one at a time on the GPU: about ten hours at the
speed of the last runs, so start it in the evening.

## Prompt for a fresh session

Copy everything in the block below into a new Claude Code session in this repository:

```text
Run the full gate of Campfire's plain page model, the one that crops pastes and documents, as it now ships (two models
a fold, averaged), and keep its report as the baseline for later retrains. Read tools/page-model/CLAUDE.md and the
docstrings of gate.py and training.py first. Work in a worktree of your own (the commit-messages skill), and never
push.

Constraints, all standing rules of the owner's:
- One GPU training job at a time on this shared 24 GB Mac: before starting, check that no other training runs
  (pgrep -fl 'gate.py|export.py|exp.py'), and once it runs, check its memory with `footprint <pid>`.
- Every training saves a checkpoint after every epoch, so a stopped run loses at most one epoch. gate.py does not pass
  one yet: make it, before running anything. Give each fold's ensemble a checkpoint under the run's output folder
  (training.ensemble already keeps one per model and resumes the one that stopped), save each finished fold's
  predictions as they come, so a rerun skips finished folds, and delete them once the report is written. Test the
  resume on the CPU with a tiny --epochs 1 run into a scratch --out folder before the real run, then commit it.
- Don't run other heavy jobs beside it (Gradle builds, test runs, a second training), and stop anything of yours that
  is left over.

Before the run, check that the corpus is current: if the app's document reader or the page snapshot script changed
since documents/ and labels/ were last written (compare their dates with git log of data/formats, libs/chord-sheet,
and PageSnapshotScript.kt), dump the documents again and run align_documents.py (steps 4 and 5 of the CLAUDE.md), and
ask the owner before re-collecting or re-labelling any page.

The run, from the main checkout's .venv, at low priority:
  nice -n 5 .venv/bin/python -I tools/page-model/gate.py /Users/pandulapeter/Projects/CampfirePageCorpus \
    --synthetic /Users/pandulapeter/Projects/CampfireImportCorpus --no-marks --variants both \
    --out /Users/pandulapeter/Projects/CampfirePageCorpus/.runs/gate-plain-ensemble
Start it in the background, and wait for it with a background waiter rather than by polling.

When it finishes, report to the owner:
- the "both" variant's held-out scores for pages, unmarked pages, and documents: mean crop F1, keep-everything F1,
  pages and song lines lost, pages with no song told, and title and artist hits;
- the rows by language, Hebrew, Arabic, and Persian above all;
- Ultimate Guitar's pages on their own;
- a comparison with the last single-model plain gate (.runs/decide-nomarks-s7 and decide-nomarks-s11), noting that
  the corpus has grown since (67 right-to-left pages), so only the direction of the changes means anything.
Then name the report's folder in tools/page-model/CLAUDE.md as the plain model's baseline (within its 1,000-word
budget), delete this plan and its roadmap entry, and land that commit.
```
