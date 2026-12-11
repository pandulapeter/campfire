<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: retrain the page model with Indian songs

**Status (2026-12-11):** round 2's four gates are done and both models pass (read below). Both are exported by
`.runs/round2/export.sh` (started by `export-start.sh`, logging to `export.log`), which runs this worktree's code.
Round 1's runs are kept as `.runs/gate-{plain,marked}-indian-round1-s{7,11}`; the merge replaced what is in
`.runs/before-merge-2026-12-08`. `.runs/round2/compare.py` compares runs page by page (`--base`, `--new`, the mean of
each side's seeds).

## Why

India is one of Campfire's largest countries, but until December 2026 the page model had never seen an Indian page. The
corpus now has them, and the model's features have changed (below), so the shipped weights no longer match the code
that reads them. **The goal is a better model for everyone, not one that merely holds up:** the Indian pages are cropped
well, Ultimate Guitar (about 90% of imports) gets no worse, and nothing ships on the strength of one lucky seed.

## What changed since the last training (the Greek one, 2026-12-04)

- **Corpus:**
  - 113 Indian pages from 29 sites, of which 110 are labelled. They cover Hindi in Devanagari and in Latin letters, and
    Marathi, Bengali, Tamil, Telugu, and Malayalam in their own scripts and in Latin letters. Punjabi, Kannada, and
    Gujarati are in Latin letters only.
  - Their language codes (`hi`, `hi-Latn`, `ta`, …) in `urls.tsv` give the gate a row per language.
  - The import corpus has an `indian-web/` folder of 8 songs.
- **Features:** marks (vowel signs) count as letters in feature 7, in `lines.py` and in `LineText.kt` alike. **The
  shipped weights were trained without this, so exporting is required**, even though `PageCorpusTest` still passes on
  them.
- **Grouping:** an untitled import song is now held out together with the documents made up from it (`song_group`),
  so the scores of earlier gates were slightly flattering for those songs.
- **Import fixes landed on 2026-12-06, which change what training sees:**
  - The PDF reader keeps Indic letters that Chrome spells only in a PDF's actual text, and no longer puts spaces
    inside words.
  - The chord-sheet converter pairs widely spaced chord rows with their lyrics, no longer splits a song at every
    lyric line, places chords over wide syllables correctly, and reads chord rows padded with dots.
  - The web page reader keeps words whole where a site lifts each chord out of the word (tamilchristiansongs.in,
    akordy.kytary.cz, ukebuddy.com).
- **The corpus after the fixes:**
  - The 21 pages whose snapshot changed were collected and labelled again. All 21 were kept, at 0.988 to 1.0
    agreement.
  - The documents were dumped and aligned again: 1,600 labelled and 254 skipped, up from 1,567 and 287.
  - The Hindi song `koi_nahi_kar_sakega`'s refrain is now labelled a chorus in its expected `.cho`.

## More pages in every language (2026-12-07)

Hungarian fell in the plain gates (see "Results"), on sites with one to three pages each, where a retrain's result is a
coin toss. The owner wants every app language to work as well as possible, Hungarian first among them. So before the
deciding gates:

- **Every app language reaches about 100 song pages**, and Hungarian 150. English (388) and Greek (109) are there
  already. About 980 new pages, about 10% of them without a song, spread over each language's sites with none above a
  quarter of its new pages.
- **Staging:** each language is researched and collected in a staging corpus of its own,
  `CampfirePageCorpus-incoming-<code>` (Hungarian's is `CampfirePageCorpus-incoming`). Each is then labelled
  (`teacher.py prepare`, two independent runs by Claude in batches of about 30 pages, `teacher.py merge`) and merged
  into the live corpus once nothing trains. Then the documents are made up, dumped, and aligned again (steps 3 to 5 of
  `tools/page-model/CLAUDE.md`).
- **The web page reader** joins a chord the site lifts out of its word, as on gitarkotta.com ("DSzázéves Akút"),
  before the pages are collected for good.
- **Then the four gates run again**, about 3 days on the corpus 70% larger. Hungarian is reported per site, right after
  Ultimate Guitar. A small row is judged by the pages that flipped, not only by the 0.02 F1 bar, which fits big rows.

## Before training

1. **Re-dump and realign first if `main` changed the importer since 2026-12-06** (the PDF reader, `chord-sheet`, or
   `ChordSheetPageLines`). The gate refuses to start while they are stale.
   1. Run `./gradlew :data:source:local:implementation:desktopTest --tests '*PageCorpusDocumentsDump'`.
   2. Then run `.venv/bin/python -I tools/page-model/align_documents.py /Users/pandulapeter/Projects/CampfirePageCorpus`.
2. **Nothing else on the GPU:** one job at a time (24 GB Mac). Check the footprint at the first epoch.

## Training: about 43 hours, one run after another

Each run gets its own `--out` and its own seed. The times are the Greek retrain's, scaled up by the corpus's 10% growth.

| # | Run | Command (from the main checkout's root) | Time |
|---|---|---|---|
| 1 | Gate, plain, seed 7 | `.venv/bin/python -I tools/page-model/gate.py /Users/pandulapeter/Projects/CampfirePageCorpus --synthetic /Users/pandulapeter/Projects/CampfireImportCorpus --variants both --no-marks --seed 7 --out /Users/pandulapeter/Projects/CampfirePageCorpus/.runs/gate-plain-indian-s7` | ~8 h |
| 2 | Gate, plain, seed 11 | the same with `--seed 11` and `…/gate-plain-indian-s11` | ~8 h |
| 3 | Gate, marked, seed 7 | the same without `--no-marks`, with `--seed 7` and `…/gate-marked-indian-s7` | ~10 h |
| 4 | Gate, marked, seed 11 | the same with `--seed 11` and `…/gate-marked-indian-s11` | ~10 h |
| 5 | Export, plain | `.venv/bin/python -I tools/page-model/export.py /Users/pandulapeter/Projects/CampfirePageCorpus --synthetic /Users/pandulapeter/Projects/CampfireImportCorpus --weights presentation/resources/src/commonMain/composeResources/files/page-model.bin --no-marks` | ~2 h 20 min |
| 6 | Export, marked | the same with `--weights …/files/page-model-marked.bin` and without `--no-marks` | ~3 h 20 min |
| 7 | Documents held out | `export.py … --held-out <scratch folder> --no-marks`, then `ImportCorpusTest` with `-Pcampfire.pageModelHeldOut=<scratch folder>` | ~2 h |

The marked model reads every pasted link, Ultimate Guitar's and the Indian sites' included. Gating it (runs 3 and 4)
is not optional.

## How to judge it

**Compare page by page, not by totals.** The baselines were gated on a smaller corpus, so their totals are not
comparable. Compare the pages and documents both runs scored, from each run's `gate.tsv` (`--rescore` scores a run again
without training). Average each side over its two seeds.

| Model | Baseline |
|---|---|
| Plain | `.runs/gate-plain-greek` (a single seed) |
| Marked | `.runs/flex-marks-s7` and `.runs/flex-marks-s11` |

**The retrain ships when all of these hold:**

1. **Ultimate Guitar, for both models:** its pages' mean line F1, and the song lines they lost, are no worse than
   the baseline beyond seed noise. Seeds differ by up to 0.02 F1 and tens of lost song lines.
2. **Every other existing language row** holds up the same way, and so do the documents.
3. **Every Indian language row is cropped better than keeping every line.** Its F1 and lost lines are written down
   here as the next training's baseline.
4. **Song and no-song pages are still told apart**, and title and artist hits don't fall.

**When a check fails, find out why before exporting.**
- Read `lost.txt` and `predictions.json` for the pages that got worse.
- Fix the cause in the labels, the data, or the features, rather than lowering the bar.
- Then gate again: both seeds, of the model that failed.

An Indian row that is weak because it has few pages needs more pages of that kind, through steps 1 and 2.

## After the export

- **`./gradlew :domain:implementation:desktopTest --tests '*PageCorpusTest'`** checks the shipped weights, and
  `ImportCorpusTest` the documents. The `indian-web` songs should score well now that the PDF reader reads their text.
- **Update `tools/page-model/CLAUDE.md`:** the plain model's baseline becomes `gate-plain-indian-s7` and `-s11`, and
  the marked model's baseline becomes `gate-marked-indian-s7` and `-s11`.
- **Commit** both `.bin` files, the fixtures if the export rewrote them, and the documentation.
- **When it's done**, delete this plan and its roadmap entry.

## Results

*Each run's scores against its baseline go here as they finish.*

### Round 1, plain model: `gate-plain-indian-round1-s7` and `-s11` against `gate-plain-greek`

The pages and documents all three runs scored (1,914), with the `unsure` crop the app runs. Each new figure is the mean
of the two seeds.

| Group | Pages | F1, baseline → new | Song lines lost, baseline → new |
|---|---|---|---|
| Ultimate Guitar | 149 | 0.982 → 0.981 | 80 → 56 |
| Documents | 894 | 0.944 → 0.944 | 281 → 218 |
| English | 387 | 0.954 → 0.952 | 112 → 139 |
| Hungarian | 48 | 0.948 → 0.910 | 8 → 14 |
| Czech | 21 | 0.987 → 0.956 | 3 → 2.5 |
| Polish | 22 | 0.841 → 0.880 | 10 → 13.5 |

- **Ultimate Guitar and the documents hold up**, and lose fewer song lines. Every other row is within 0.02 F1 but
  Hungarian and Czech, which fell by more, and Polish, which rose.
- **Why Hungarian fell:** two pages account for most of it. Neither has a systemic cause. The pages where the model
  sees no song at all, and so keeps everything, are 20 in the baseline and 16 and 23 on the new seeds.
  - chordu.com's `bb06382f2ecb` is a grid of single chords, one per line. Both seeds call all of it clutter: 0.991 →
    0.258.
  - gitarkotta.com's `1e148544c6d7` has its chords glued into the words and its ő and ű garbled by the site's own font
    (`viGzq`): 0.842 → 0.25.
- **Why Czech fell:** one page, on one seed only (`0a736d9d5bd5`, a GitHub file, 0.973 and 0.096), and
  kytaristka.cz's `ad470bed805a`, whose labels changed since the baseline (keeping everything: 0.524 → 0.385), so its
  two scores do not compare.

### Round 1, marked model: `gate-marked-indian-round1-s7` and `-s11` against `flex-marks-s7` and `-s11`

The baseline was gated on a much smaller corpus, so only 1,646 pages and documents are common to all four runs. Each
figure is the mean of two seeds.

| Group | Pages | F1, baseline → new | Song lines lost, baseline → new |
|---|---|---|---|
| Ultimate Guitar | 86 | 0.973 → 0.987 | 9.5 → 47 |
| Documents | 627 | 0.905 → 0.939 | 321.5 → 204.5 |
| English | 383 | 0.925 → 0.960 | 50.5 → 105 |
| Hungarian | 48 | 0.906 → 0.906 | 7 → 7 |

- **Ultimate Guitar's lost lines** are one page's seed noise: `19f1aa3e8397` (321 song lines) loses 19 and 35 here,
  and 1 and 37 on the plain model's two seeds.
- **Every other common row holds or rises.** Hungarian holds on every site but dalszoveg.hu's one page
  (`baf084455202`, 0.718 → 0.235); gitarkotta.com rises (0.615 → 0.702).
- **Indian rows,** keeping everything → the crop: Hindi in Latin letters (31 pages) 0.398 → 0.923, Hindi (7) 0.395 →
  0.878, Telugu (4) 0.371 → 0.783, Malayalam (2) 0.391 → 0.822, and every other one 0.93 or better.
- **Song and no-song pages:** 220 and 226 of 232 told as none (baseline 172 and 173 of 185); titles 933 and 913 of
  1,074, artists 415 and 428 of 548.


### Round 2, plain model: `gate-plain-indian-s7` and `-s11` against `gate-plain-greek`

On the merged corpus, the 2,290 pages and documents all three runs scored. Each new figure is the mean of two seeds.

| Group | Pages | F1, baseline → new | Song lines lost, baseline → new |
|---|---|---|---|
| Ultimate Guitar | 149 | 0.982 → 0.982 | 80 → 58.5 |
| Documents | 895 | 0.944 → 0.951 | 281 → 152 |
| English | 387 | 0.954 → 0.958 | 112 → 107 |
| Hungarian | 48 | 0.948 → 0.968 | 8 → 8.5 |

- **It passes.** Every Hungarian site holds or rises (magyargitartab.eu 0.386 → 1.0), and so does every row within
  0.02 F1 but Russian's single page; Polish rises 0.841 → 0.931.
- **New pages:** every app language crops at 0.95 to 0.99 against 0.44 to 0.64 for keeping everything. The Indian rows
  are this model's baseline: Hindi in Latin letters (31) 0.908 with 22.5 lines lost, Hindi (7) 0.887, Kannada in Latin
  letters (6) 0.865, Gujarati in Latin letters (3) 0.882, Telugu (4) 0.754, Malayalam (2) 0.818, every other one 0.91
  or better with at most one line lost.
- **Song and no-song pages:** 339 and 331 of 357 told as none; titles 1,898 and 1,911 of 2,153, artists 949 and 943
  of 1,129.

### Round 2, marked model: `gate-marked-indian-s7` and `-s11` against `flex-marks-s7` and `-s11`

The 1,647 pages and documents all four runs scored. Each figure is the mean of two seeds.

| Group | Pages | F1, baseline → new | Song lines lost, baseline → new |
|---|---|---|---|
| Ultimate Guitar | 86 | 0.973 → 0.987 | 9.5 → 27 |
| Documents | 627 | 0.906 → 0.945 | 321.5 → 151 |
| English | 383 | 0.925 → 0.964 | 50.5 → 66 |
| Hungarian | 48 | 0.906 → 0.971 | 7 → 1 |
| Spanish | 34 | 0.914 → 0.920 | 30 → 89.5 |

- **It passes.** Every Hungarian site holds or rises: gitarkotta.com 0.615 → 0.968, and the single pages of chordu.com,
  dalszoveg.hu, and magyargitartab.eu reach 0.99 to 1.0. Every other row rises but Russian's single page.
- **Ultimate Guitar's lost lines** are one to seven lines on a few long tab pages, within seed noise; the one lost on
  both seeds (`adad1a8ee523`, 5 lines) is a legend of tab symbols.
- **Spanish's lost lines:** 25 are on acordesweb.com pages whose labels are shifted (below), which the new model crops
  correctly; of acordes.lacuerda.net's 31 pages, 29 hold or rise. `5e53687d45f4` is lyrics alone, which the baseline
  lost on one seed too, and `71ba422cf1e7` (0.95 → 0.59) prints a short chord version and then the whole lyrics, which
  the model leaves out.
- **New pages:** every app language crops at 0.97 to 0.99; the Indian rows, this model's baseline: Hindi in Latin
  letters (31) 0.908 with 35 lines lost, Hindi (7) 0.895, Bengali (6) 0.930, Kannada in Latin letters (6) 0.933,
  Telugu (4) 0.784, Malayalam (2) 0.820, every other one 0.98 or better.
- **Song and no-song pages:** 339 and 333 of 357 told as none (baseline 173 and 168 of 185); titles 2,004 and 1,931 of
  2,153, artists 1,004 and 982 of 1,129.

### Shifted labels, found reading the drops

Most of the "biggest page drops" are pages whose plain labels (`labels/`) no longer fit their text: the page was
collected again after its labelling runs (`teacher/<id>.run1.json` older than `pages/<id>.json`), and a later `merge`
put the old answers on the new lines. On acordesweb.com, accordiespartiti.it, azchords.com, and
classic-country-song-lyrics.com, TITLE sits on "♪" or "Scopri di più" and the song span on the site's toolbar and
related songs. 809 pages were collected after their runs, most with their text unchanged. The baselines trained on the
same labels, so the gate's verdict stands; scoring, they count against the model that crops.
