<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: retrain the page model with Persian songs

**Status (2026-12-15):** the corpus is ready and nothing is trained. The owner starts the training. The interface in
Persian (the font, the plural rule, the translation) is the `add-language` skill's run, not this plan's.

## Why

The shipped models had seen 6 Persian pages from two sites. On the 122 new ones, which they have never seen
(`PageCorpusTest` over the staging corpus), they keep the lyrics but leave clutter in and miss the titles:

| | Marked model (a shared link) | Plain model (a paste) |
|---|---|---|
| Mean line F1, keeping everything → the crop | 0.510 → 0.874 | 0.510 → 0.882 |
| Song lines lost | 34 of 5,698 | 23 of 5,698 |
| Titles kept or read | 86 of 107 | 46 of 107 |
| Artists kept or read | 34 of 73 | 24 of 73 |
| Pages without a song told as such | 11 of 12 | 10 of 12 |

Every other app language's pages crop at about 0.95 to 0.99 held out.

## What changed since the last training (the Indian one, 2026-12-11)

- **122 Persian pages from 18 sites**, all labelled: 97 songs in Persian script, 13 in Latin letters (`fa-Latn`), and 12
  pages without a song. They are in the live corpus, with their printed PDFs dumped and aligned; what `urls.tsv` and
  `collect.tsv` were before is in `.runs/before-merge-fa-2026-12-15`, and the staging copy is
  `CampfirePageCorpus-incoming-fa`.
- **35 older pages labelled again**, whose labels no longer fitted their text, and the PDFs printed from them aligned
  again. Their old labels are in `.runs/before-relabel-2026-12-15`.
- **The page reader** leaves out a screen reader's wording beside the drawn text it stands for. Only the Persian pages
  were collected again with it: elsewhere the older pages may still hold such a line, as clutter.
- **The features are unchanged**, so the shipped weights still match the code. No Persian words go into `lines.py`'s
  patterns: no Persian page named its sections in Persian, and Hebrew and Greek score well without theirs.

## Before training

1. If `main` changed the PDF reader, `chord-sheet`, or `ChordSheetPageLines` since 2026-12-15, dump and align the
   documents again (steps 4 and 5 of `tools/page-model/CLAUDE.md`).
2. Nothing else on the GPU. Check the first epoch's footprint.

## Training: about two and a half days, one run after another

The times are the last round's, on a corpus about 4% smaller. Every command runs from the repository's root, with
`C=/Users/pandulapeter/Projects/CampfirePageCorpus` and `I=/Users/pandulapeter/Projects/CampfireImportCorpus`. A gate stopped halfway
resumes from its last epoch when run again.

| # | Run | Command | Time |
|---|---|---|---|
| 1 | Gate, plain, seed 7 | `.venv/bin/python -I tools/page-model/gate.py $C --synthetic $I --variants both --no-marks --seed 7 --out $C/.runs/gate-plain-persian-s7` | 12–15 h |
| 2 | Gate, plain, seed 11 | the same with `--seed 11` and `gate-plain-persian-s11` | 12–15 h |
| 3 | Gate, marked, seed 7 | the same without `--no-marks`, with `--seed 7` and `gate-marked-persian-s7` | ~15 h |
| 4 | Gate, marked, seed 11 | the same with `--seed 11` and `gate-marked-persian-s11` | ~15 h |
| 5 | Export, both models | step 7 of `tools/page-model/CLAUDE.md`, only once the gates pass | 3 h and 5 h |

## When it ships

Compare page by page with `.runs/round2/compare.py`, the mean of two seeds on each side, against
`gate-{plain,marked}-indian-s7` and `-s11`. The 35 relabelled pages were scored by other labels there: leave them out, or
score those runs again first (`--rescore`). All of these hold:

1. Ultimate Guitar is no worse on either model beyond seed noise (0.02 F1, tens of song lines).
2. Hungarian, then every other language and the documents, hold the same way.
3. Persian crops at 0.95 or better on both models, with its titles and artists found more often than in the table above.
4. Pages with and without a song are still told apart.

A check that fails is explained from `lost.txt` and `predictions.json` before anything is exported, and fixed in the
labels, the data, or the features.

## After the export

Run `PageCorpusTest` and `ImportCorpusTest`, make the new gates the baselines in `tools/page-model/CLAUDE.md`, commit both
`.bin` files with it, and remove this plan and its link from the roadmap.

## Import work that needs no training

Seen while labelling, for the `add-language` run's import step:

- A heading such as «آکورد آهنگ … از …» ("chords of the song … by …") should give the title and the artist, as the Hebrew
  one does (`ChordSheetTitles.kindFirst`).
- The labels «گام» (key), «ریتم» and «میزان» (meter), «تمپو» (tempo), «ترانه‌سرا» (lyricist), and «آهنگساز» (composer), the
  value often on the next line, and keys named in Persian («لا مینور»).
- A sharp in front of its letter inside brackets (`[#F]`), on one page; chord rows are read right already.
