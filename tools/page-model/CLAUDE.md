<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# tools/page-model

The trainer of the page model `:libs:page-song` runs: which lines of a web page or a document are the song, its title,
its artist, its details, or clutter. Python over a private corpus folder outside git, run by hand, never in CI, and
not a Gradle module. Only the shipped weights and the golden test fixtures reach the repository. Each script's
docstring says what it reads and writes; this file is the order they run in and how a model is judged.

## Setup

`requirements.txt` (numpy, Playwright, and PyTorch) in a virtual environment at the repository root, where the
docstrings' commands run from (`.venv/bin/python -I tools/page-model/…`), and Playwright's Chromium:

```
python3 -m venv .venv
.venv/bin/pip install -r tools/page-model/requirements.txt
.venv/bin/python -m playwright install chromium
```

Git does not ignore `.venv`: never stage it.

Two folders feed it, both named in `local.properties`:

- **The page corpus** (`campfire.pageCorpus`): `urls.tsv`, written by hand, and everything the steps below add to it
  (`pages/`, `printed/`, `teacher/`, `labels/`, `synthetic/`, `documents/`, and `.runs/`).
- **The import corpus** (`campfire.importCorpus`, `ImportCorpusTest`'s): its documents, each beside a hand-corrected
  `.cho`, become labelled documents, and its songs are set as made-up pages and documents.

## Steps, in order

1. **Collect** (`collect.py <corpus>`): every page of `urls.tsv` rendered in headless Chrome into `pages/<id>.json`
   (its text as the app's web views read it, by the app's own `PAGE_SNAPSHOT_SCRIPT`, and that script's structure marks,
   one per line) and `printed/<id>.pdf`; `collect.tsv` says what each came to.
2. **Label the pages** (`teacher.py prepare <corpus>`, then Claude, then `teacher.py merge <corpus>`): `prepare` writes
   each page as numbered lines and `teacher/INSTRUCTIONS.md`; Claude labels every page twice, independently, by those
   instructions, answering line numbers only (`teacher/<id>.run1.json` and `.run2.json`); `merge` keeps a page whose
   runs agree on 95% of its printed lines as `labels/<id>.json`, the lines they disagree on `IGNORE`. After collecting
   a page again, run `prepare` again: one whose text changed loses its answers, which name the old text's lines, and is
   labelled anew; `merge` refuses it until then.
3. **Make up documents** (`synthetic_documents.py <corpus> <import corpus> [--per-song N]`): each song of the import
   corpus laid out several ways, wrapped in clutter, and printed offline into `synthetic/`. Its clutter comes from the
   agreed pages' `JUNK` lines, so it runs after step 2.
4. **Dump the documents' lines** (`PageCorpusDocumentsDump`, a desktop test of `:data:source:local:implementation`):
   the import corpus's PDFs and Word files, `printed/`, and `synthetic/`, read by the app's own document reader and
   `ChordSheetPageLines` into `documents/<id>.json`, so training sees what the app hands the model. It runs with every
   `desktopTest` while `campfire.pageCorpus` is set, or alone:
   `./gradlew :data:source:local:implementation:desktopTest --tests '*PageCorpusDocumentsDump'`.
5. **Label the documents** (`align_documents.py <corpus>`) into `labels/<document id>.json`, each naming its song's
   group; one aligned too poorly is left out, never fixed by hand. Run it again after any dump that changed a document's
   lines: the gate and the export refuse to start until it has.
6. **Gate** (`gate.py <corpus> --synthetic <import corpus>`): five-fold cross-validation grouped by song, for pages
   only, documents only, and both, with each fold's training widened by `synthetic.py`'s made-up pages. A staff string
   after a song's first line labelled clutter trains as `IGNORE`, since the crop keeps it anyway (`tab_lines`). A
   variant takes the GPU about seven hours; run one at a time.
7. **Export**, twice: `export.py <corpus> --synthetic <import corpus> --weights
   presentation/resources/src/commonMain/composeResources/files/page-model.bin --no-marks`, the plain model, and the
   same with `--weights …/files/page-model-marked.bin` and no `--no-marks`, the marked one. The app crops a page read with marks by the marked model, and pastes and documents by the plain
   one, which crops those better. The plain model is gated with `--no-marks`.
8. **Check the shipped weights** (`./gradlew :domain:implementation:desktopTest --tests '*PageCorpusTest'`, also part of
   `desktopTest` while the property is set): the import's own crop (`PageTextCrop`), over the labelled pages, against
   keeping every line, a page with marks by the marked model and one without by the plain one, as the app chooses, and
   every page again by the plain model as a paste. `ImportCorpusTest` crops documents with the plain weights, which
   learned them all; `export.py --held-out <folder> --no-marks` trains two files that each never saw half of their
   songs, which it crops by with `-Pcampfire.pageModelHeldOut=<folder>`: its report is the documents' held-out score.

## How a model is judged

- **The gate decides** (`libs/page-song/CLAUDE.md`): a retrain ships only when its held-out scores on pages and on
  documents hold up against the last model's (the plain one's gated with `--no-marks`, the marked one's without): how
  many song pages the crop beats keeping everything on, mean line F1, pages and lines of the song lost, pages with no
  song told as such, and title and artist hits. Its `unsure` crop is the rule the app runs (`CropRule.kt`). The
  baselines in `.runs/` are the shipped models' gates scored on the labels as corrected on 2026-12-23,
  gate-plain-persian-relabelled-s7 and -s11 for the plain model and gate-marked-persian-relabelled-s7 and -s11 for the
  marked one, compared page by page on the pages both sides scored; give each run its own `--out`.
- **One training proves little**: seeds of one recipe differ by up to 0.02 F1 and tens of lost song lines; compare
  the mean of two seeds or more (`--seed`), the spread beside the difference. If that is too slow, make training faster
  first, and say before an overnight run what it can and cannot show.
- **Pages that print the song twice are not worth a retrain of their own**, though they are the commonest failure left (56
  of the 156 songs below 0.8): 6 of 298 Ultimate Guitar songs and one Hungarian one have a second copy, and closing half
  the gap would raise the mean by about 0.003. Try made-up pages with a copy in the next retrain made for another
  reason, over all five folds: on two, chance alone moves those songs by 0.025.
- **What matters, in order**: Ultimate Guitar (about nine in ten users; a change that regresses it never ships), then
  Hungarian (the owner's priority: more Hungarian pages across sites, never a rule for one site), then the overall
  held-out score, then unseen sites. A solution that works everywhere, never tuning for one site: a site a bug is
  reported on is an example of a general weakness, so fix the recipe, features, or labels, not per-site weights or
  rules.
- **One GPU job at a time** on the owner's Mac (24 GB, shared with their IDE and other sessions' Gradle daemons): check
  its memory (`footprint <pid>`) a minute in, cap a batch by its total lines rather than pages, and write a checkpoint
  or partial results after every epoch so a crash loses little.
- `PageCorpusTest` (`:domain:implementation`) shows what the shipped models do, held out only for pages added after
  it was trained, and fails only on loose sanity bounds.

## Changing the model

`lines.py` (`visible`, `features`, and their patterns) and `model.py` (`hashed`, `PageModel`) are the definition the app
ports. A change there is ported to `:libs:page-song` in the same change, the fixtures rewritten (`export.py --fixtures
<folder>`, its `tiny.bin` and `golden.json` copied into `libs/page-song/src/desktopTest/resources`), and the model
gated and exported again, since the shipped weights no longer match. A change to the weights' layout
also bumps `VERSION` in `export.py` and what `PageModelWeights` accepts.
