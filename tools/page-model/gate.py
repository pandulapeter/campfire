# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
The page model's gate (step 6 of `tools/page-model/CLAUDE.md`): trains the page model three ways
(pages only, documents only, both) with five-fold cross-validation, so every labelled page and document is scored once
by a model that never saw it, and compares each crop with the converter alone, which keeps every line of the page.

    .venv/bin/python -I tools/page-model/gate.py <corpus folder> [--synthetic <import corpus>] [--epochs N]
        [--variants both] [--seed N] [--models N] [--group-by site] [--no-marks] [--out <folder>] [--rescore]

Each fold trains `--models` models alike from consecutive seeds (2 by default) and scores a line by the mean of their
softmax, as the app crops by a weights file's models (`training.ensemble`, `model.probabilities`), so the gate judges
what ships.

The report goes to `<corpus>/.runs/gate.txt` (or `--out`'s folder, so two runs can go side by side) and the scores per page to `gate.tsv`: for each source and variant, how
many pages the crop beats keeping everything on (line F1 of the song's lines, its metadata included), how many lose a
song line (and how many lines), how pages with no song are told, and how often the title and artist lines are hit,
then the song pages' scores by language (a printed page's is its page's), so a language short of pages shows.
A page with no song (`holds` is `none`) has no F1 worth averaging: told rightly as none, it is kept whole and scores 0, so
`gate.tsv`'s F1 and extra lines are read over the rows holding a song alone, and the others by `told`.
Each variant's predictions are kept in `predictions.json`, so `--rescore` tries the crop rules again without training.
A page read with structure marks (`pages/<id>.json`'s `marks`) trains twice, with and without them, and is scored both
ways: as itself, and as an `unmarked page`, the way a paste of the same text reaches the model, which must hold up
against the last model there too. `--no-marks` leaves every mark out (the model before them); `--group-by site` holds
out a whole site a fold instead of a song, for how the model does on a site it never saw.
A song line shown as the title or artist is not counted lost, since the app shows those lines too.

Each fold's models save their run after every epoch in the report's folder, as `<variant>-<fold>.checkpoint.<k>`, and a
finished fold its predictions, as `<variant>-<fold>.json`, so the same command run again resumes the model it stopped in
and trains no finished fold. All of them are deleted once the report is written: where a run was stopped for good, or its
arguments or the corpus change before it is started again, delete them by hand.
"""

import argparse
import glob
import json
import os
import random
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

# Before torch: training sets how much memory the GPU may take, which torch reads once.
import training  # noqa: E402
import torch  # noqa: E402

from lines import LABELS, features  # noqa: E402
from model import hashed, probabilities  # noqa: E402
from synthetic import synthetic_pages  # noqa: E402

FOLDS = 5
MIN_SONG_LINES = 4
KEPT = {"SONG", "METADATA"}
SHOWN = {"SONG", "METADATA", "TITLE", "ARTIST"}
WEIGHTS = torch.tensor([1.0, 1.0, 4.0, 4.0, 2.0])


def host(address):
    from urllib.parse import urlparse
    name = urlparse(address).hostname or address
    return name[4:] if name.startswith("www.") else name


def load(corpus, use_marks=True):
    """Every labelled page and document; a page's lines carry its marks where it has one a line (and `use_marks`)."""
    examples = []
    sites, languages = {}, {}
    drifted = []
    for path in sorted(glob.glob(os.path.join(corpus, "labels", "*.json"))):
        with open(path, encoding="utf-8") as file:
            labelled = json.load(file)
        if labelled["source"] == "page":
            with open(os.path.join(corpus, "pages", labelled["id"] + ".json"), encoding="utf-8") as file:
                page = json.load(file)
            lines = [{"text": text} for text in page["lines"][: len(labelled["labels"])]]
            marks = page.get("marks")
            if use_marks and marks and len(marks) == len(page["lines"]):
                for line, mark in zip(lines, marks):
                    line["marks"] = mark
            sites[labelled["id"]] = host(page.get("finalUrl") or page["url"])
            languages[labelled["id"]] = page.get("language") or "?"
        else:
            with open(os.path.join(corpus, "documents", labelled["id"] + ".json"), encoding="utf-8") as file:
                lines = json.load(file)["lines"]
            if len(lines) != len(labelled["labels"]):
                drifted.append(labelled["id"])
                continue
        labels =staves_ignored(lines, labelled["labels"])
        examples.append({"id": labelled["id"], "source": labelled["source"], "lines": lines, "labels": labels, "noSong": labelled.get("noSong", False), "group": labelled.get("group", labelled["id"]), "isSynthetic": labelled["id"].startswith("synthetic__")})
    # Every desktopTest run with the corpus set dumps the documents again, so a change to the app's document reader moves
    # their lines under labels aligned to the old ones; training on them would fail hours in, or learn from shifted labels.
    if drifted:
        sys.exit(f"{len(drifted)} documents no longer match their labels ({', '.join(drifted[:5])}…): run align_documents.py first")
    for example in examples:
        group = example["group"]
        example["site"] = "site:" + sites[group[5:]] if group.startswith("page:") and group[5:] in sites else group
        # A printed page is in its page's language; the import corpus's documents name none.
        example["language"] = languages.get(group[5:], "?") if group.startswith("page:") else "import"
    return examples


def is_marked(example):
    return any("marks" in line for line in example["lines"])


def unmarked(example):
    """The page as a paste of its text hands it over: the same lines and labels with no marks."""
    return {**example, "id": example["id"] + "~unmarked", "source": "unmarked page", "lines": [{"text": line["text"]} for line in example["lines"]]}


def training_set(examples, synthetic, held_groups, seed):
    """
    What one model trains on: the examples, every marked page a second time without its marks (so a paste does not get
    worse), and, with `synthetic`, pages made up of the import corpus's songs around the unmarked pages' clutter.
    """
    training = examples + [unmarked(e) for e in examples if is_marked(e)]
    if synthetic and any(e["source"] == "page" for e in examples):
        training += synthetic_pages(synthetic, [e for e in examples if e["source"] == "page"], held_groups, seed=seed)
    return training


def staves_ignored(lines, labels):
    """
    The labels with each staff string after the song's first line that the teacher called clutter made `IGNORE`: the crop
    keeps such a line whatever the model says (`tab_lines`), and a page printing its tab twice, one copy labelled
    clutter, would otherwise teach the model that a staff deep in a page is clutter, which costs a long tab its second half.
    """
    first = next((index for index, label in enumerate(labels) if label == "SONG"), None)
    if first is None:
        return labels
    return [
        "IGNORE" if index > first and label == "JUNK" and index < len(lines) and is_staff(lines[index]["text"]) else label
        for index, label in enumerate(labels)
    ]


def tensors(example):
    characters = torch.tensor([hashed(line["text"]) for line in example["lines"]], dtype=torch.long)
    values = torch.tensor([features(line, example["source"]) for line in example["lines"]], dtype=torch.float32)
    targets = torch.tensor([LABELS.index(label) if label in LABELS else -100 for label in example["labels"]], dtype=torch.long)
    return characters, values, targets


def train(examples_of, models, epochs, seed, checkpoint=None):
    """`models` models trained alike (`training.ensemble`), the k-th on `examples_of(seed + k)`."""
    return training.ensemble(lambda each: [tensors(example) for example in examples_of(each)], models, epochs, seed, WEIGHTS, checkpoint)


def predict(models, example):
    """What the app answers for a line: the labels and kept chance of the models' averaged softmax."""
    for model in models:
        model.eval()
    characters, values, _ = tensors(example)
    with torch.no_grad():
        mean = probabilities(models, characters, values)
    kept = mean[:, [LABELS.index(label) for label in KEPT]].sum(dim=1)
    return {"labels": [LABELS[index] for index in mean.argmax(dim=1).tolist()], "kept": [round(value, 4) for value in kept.tolist()]}


RULES = ("line", "unsure")
UNSURE = 0.02


def cropped(prediction, printed, rule):
    """
    The lines a crop keeps: `line` keeps each line predicted as the song or its metadata, `unsure` also each line the
    model gives even a small chance of being either, so a song line it is not sure of stays at the cost of a little
    clutter.
    """
    found = {index for index in printed if prediction["labels"][index] in KEPT}
    if rule == "unsure":
        found |= {index for index in printed if prediction["kept"][index] >= UNSURE}
    return found


STAFF_GAP = 8
STAFF_START = re.compile(r"^[ \t]*[A-Ga-g][#b]?[ \t]*\|")


def is_staff(text):
    """A tab staff's string, whatever its playing marks: a string's name, a bar line, and a run of dashes or tildes."""
    return bool(STAFF_START.match(text)) and sum(text.count(mark) for mark in "-~") >= 8 and text.count("|") >= 2


def tab_lines(lines, printed, first_song_line, found):
    """
    What the `unsure` crop keeps of a tab whatever the model says (`CropRule.kt`): every staff string after the song's
    first line with at most `STAFF_GAP` printed lines left out since the last kept one (one farther on is a reader's), and
    the printed lines between two of them, as many at most (a part's name, a player's note). `found` are the lines kept already.
    """
    staves, left_out = [], 0
    for index in range(first_song_line + 1, len(lines)):
        staff = is_staff(lines[index]["text"]) and (left_out <= STAFF_GAP or index in found)
        if staff:
            staves.append(index)
        if staff or index in found:
            left_out = 0
        elif lines[index]["text"].strip():
            left_out += 1
    between = {index for a, b in zip(staves, staves[1:]) if b - a - 1 <= STAFF_GAP for index in range(a + 1, b)}
    return (set(staves) | between) & printed


def score(example, prediction, rule="line"):
    """The crop against the converter alone on one page; lines with no text and lines the teacher disagreed on are left out."""
    printed = [index for index, line in enumerate(example["lines"]) if line["text"].strip() and example["labels"][index] != "IGNORE"]
    truth = {index for index in printed if example["labels"][index] in KEPT}
    song = {index for index in printed if example["labels"][index] == "SONG"}
    predicted = prediction["labels"]
    found = cropped(prediction, printed, rule)
    is_song = sum(1 for index in found if predicted[index] == "SONG") >= MIN_SONG_LINES
    # Where the model does not see a song, nothing is cropped and the converter has the whole page, as today.
    kept = found if is_song else set(printed)
    if is_song and rule == "unsure":
        # Counted over every line with text, as the app counts them, the ones the teacher disagreed on included.
        text = [index for index, line in enumerate(example["lines"]) if line["text"].strip()]
        kept |= tab_lines(example["lines"], set(printed), min(index for index in found if predicted[index] == "SONG"), cropped(prediction, text, rule))

    def f1(chosen):
        if not truth:
            return 1.0 if not chosen else 0.0
        hits = len(chosen & truth)
        precision = hits / max(len(chosen), 1)
        recall = hits / len(truth)
        return 0.0 if hits == 0 else 2 * precision * recall / (precision + recall)

    title = [index for index in printed if example["labels"][index] == "TITLE"]
    artist = [index for index in printed if example["labels"][index] == "ARTIST"]
    return {
        "id": example["id"],
        "source": example["source"],
        "noSong": example["noSong"] or not truth,
        "saysSong": is_song,
        "baseline": f1(set(printed)),
        "crop": f1(kept),
        "lostSong": len(lost := {index for index in song - kept if predicted[index] not in SHOWN}),
        "lost": [(index, example["lines"][index]["text"], predicted[index]) for index in sorted(lost)],
        "songLines": len(song),
        "extra": len(kept - truth),
        "title": None if not title else any(predicted[index] == "TITLE" for index in title),
        "artist": None if not artist else any(predicted[index] == "ARTIST" for index in artist),
    }


def folds(examples, seed, key="group"):
    """Groups of held-out examples, a song's group (or a site) whole in one, so no fold trains on what it scores in another form."""
    groups = sorted({example[key] for example in examples})
    random.Random(seed).shuffle(groups)
    fold_of = {group: index % FOLDS for index, group in enumerate(groups)}
    return [[example for example in examples if fold_of[example[key]] == fold] for fold in range(FOLDS)]


def summary(name, scores):
    songs = [s for s in scores if not s["noSong"]]
    none = [s for s in scores if s["noSong"]]
    wins = sum(1 for s in songs if s["crop"] > s["baseline"] + 1e-9)
    ties = sum(1 for s in songs if abs(s["crop"] - s["baseline"]) <= 1e-9)
    losses = [s for s in songs if s["lostSong"] > 0]
    lost_lines = sum(s["lostSong"] for s in songs)
    all_song_lines = sum(s["songLines"] for s in songs)
    titles = [s["title"] for s in songs if s["title"] is not None]
    artists = [s["artist"] for s in songs if s["artist"] is not None]
    rows = [
        f"## {name}",
        f"song pages: {len(songs)}; crop beats keeping everything on {wins}, ties {ties}, worse on {len(songs) - wins - ties}",
        f"mean line F1: keep everything {mean(s['baseline'] for s in songs):.3f}, crop {mean(s['crop'] for s in songs):.3f}",
        f"pages losing a song line: {len(losses)} ({lost_lines} of {all_song_lines} song lines lost)",
        f"pages with no song: {len(none)}, told as none {sum(1 for s in none if not s['saysSong'])}",
        f"title line hit {sum(titles)}/{len(titles)}, artist line hit {sum(artists)}/{len(artists)}",
    ]
    worst = sorted(losses, key=lambda s: -s["lostSong"])[:8]
    if worst:
        rows.append("most song lines lost: " + ", ".join(f"{s['id']} ({s['lostSong']}/{s['songLines']})" for s in worst))
    return "\n".join(rows)


def by_language(scores, language_of):
    """One row a language, most pages first: how the crop does on its song pages, so a language with too few pages shows."""
    rows = ["by language (song pages, mean crop F1, keep everything F1, pages losing a song line, song lines lost):"]
    languages = {}
    for s in scores:
        if not s["noSong"]:
            languages.setdefault(language_of(s["id"]), []).append(s)
    for language, part in sorted(languages.items(), key=lambda item: (-len(item[1]), item[0])):
        rows.append(f"  {language}\t{len(part)}\t{mean(s['crop'] for s in part):.3f}\t{mean(s['baseline'] for s in part):.3f}\t"
                    f"{sum(1 for s in part if s['lostSong'])}\t{sum(s['lostSong'] for s in part)}")
    return "\n".join(rows)


def write_json(value, path):
    """Written whole or not at all, since a file that exists is taken as finished."""
    with open(path + ".tmp", "w", encoding="utf-8") as file:
        json.dump(value, file)
    os.replace(path + ".tmp", path)


def mean(values):
    values = list(values)
    return sum(values) / max(len(values), 1)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("corpus")
    parser.add_argument("--epochs", type=int, default=24)
    parser.add_argument("--synthetic", metavar="IMPORT_CORPUS", help="add pages made of the import corpus's songs to training")
    parser.add_argument("--seed", type=int, default=7)
    parser.add_argument("--models", type=int, default=2, help="models a fold, trained alike from consecutive seeds and averaged, as the app ships them")
    parser.add_argument("--variants", default="pages only,documents only,both", help="comma-separated variants to run")
    parser.add_argument("--rescore", action="store_true", help="score the predictions the last run saved instead of training")
    parser.add_argument("--group-by", default="group", choices=["group", "site"], help="hold out songs (default) or whole sites")
    parser.add_argument("--no-marks", action="store_true", help="leave the pages' structure marks out")
    parser.add_argument("--out", help="the folder the report and predictions go to, `<corpus>/.runs` by default")
    arguments = parser.parse_args()
    torch.set_num_threads(max(1, (os.cpu_count() or 2) - 2))
    examples = load(arguments.corpus, use_marks=not arguments.no_marks)
    scored = [e for e in examples if not e["isSynthetic"]]
    print(f"{sum(1 for e in scored if e['source'] == 'page')} pages, {sum(1 for e in scored if e['source'] == 'document')} documents, "
          f"{sum(1 for e in examples if e['isSynthetic'])} made-up documents")
    held_folds = folds(scored, arguments.seed, arguments.group_by)
    variants = {"pages only": {"page"}, "documents only": {"document"}, "both": {"page", "document"}}
    chosen = [name.strip() for name in arguments.variants.split(",")]
    runs = arguments.out or os.path.join(arguments.corpus, ".runs")
    os.makedirs(runs, exist_ok=True)
    saved_path = os.path.join(runs, "predictions.json")
    saved = {}
    if os.path.isfile(saved_path):
        with open(saved_path, encoding="utf-8") as file:
            saved = json.load(file)
    by_id = {e["id"]: e for e in scored}
    by_id.update({u["id"]: u for u in (unmarked(e) for e in scored if is_marked(e))})
    report, rows, lost, finished_folds = [], [], [], []
    for variant in chosen:
        sources = variants[variant]
        if not any(e["source"] in sources for e in scored):
            continue
        started = time.time()
        if not arguments.rescore:
            predictions = {}
            for fold in range(FOLDS):
                finished = os.path.join(runs, f"{variant.replace(' ', '-')}-{fold}.json")
                checkpoint = finished[:-len("json")] + "checkpoint"
                finished_folds.append(finished)
                if os.path.isfile(finished):
                    with open(finished, encoding="utf-8") as file:
                        predictions.update(json.load(file))
                    print(f"{variant}, fold {fold + 1}/{FOLDS}: scored already", flush=True)
                    continue
                print(f"{variant}, fold {fold + 1}/{FOLDS}", flush=True)
                held = held_folds[fold]
                held_groups = {e["group"] for e in held}
                held_keys = {e[arguments.group_by] for e in held}
                chosen_examples = [e for e in examples if e["source"] in sources and e["group"] not in held_groups and e[arguments.group_by] not in held_keys]
                models = train(lambda each: training_set(chosen_examples, arguments.synthetic, held_groups, each), arguments.models, arguments.epochs,
                               arguments.seed + fold, checkpoint)
                answers = {}
                for example in held:
                    answers[example["id"]] = predict(models, example)
                    if example["source"] == "page" and is_marked(example):
                        answers[example["id"] + "~unmarked"] = predict(models, unmarked(example))
                write_json(answers, finished)
                training.remove(checkpoint, arguments.models)
                predictions.update(answers)
            saved[variant] = predictions
            write_json(saved, saved_path)
        for rule in RULES:
            scores = [score(by_id[identity], predicted, rule) for identity, predicted in saved[variant].items() if identity in by_id]
            for source in ("page", "unmarked page", "document"):
                part = [s for s in scores if s["source"] == source]
                if not part:
                    continue
                name = f"{variant}, {rule} crop"
                report.append(summary(f"{name}, scored on {source}s", part) + "\n" + by_language(part, lambda identity: by_id[identity]["language"]))
                lost += [f"## {name}: {s['id']}\n" + "\n".join(f"{index}\t{label}\t{text}" for index, text, label in s["lost"]) for s in part if s["lost"]]
                rows += [f"{name}\t{s['source']}\t{s['id']}\t{s['baseline']:.3f}\t{s['crop']:.3f}\t{s['lostSong']}\t{s['songLines']}\t{s['extra']}\t{'none' if s['noSong'] else 'song'}\t{'song' if s['saysSong'] else 'none'}" for s in part]
        print(f"{variant}: {time.time() - started:.0f} s", flush=True)
    with open(os.path.join(runs, "gate.txt"), "w", encoding="utf-8") as file:
        file.write("\n\n".join(report) + "\n")
    with open(os.path.join(runs, "gate.tsv"), "w", encoding="utf-8") as file:
        file.write("variant\tsource\tid\tkeepAllF1\tcropF1\tlostSongLines\tsongLines\textraLines\tholds\ttold\n" + "\n".join(rows) + "\n")
    with open(os.path.join(runs, "lost.txt"), "w", encoding="utf-8") as file:
        file.write("\n\n".join(lost) + "\n")
    for finished in finished_folds:
        os.remove(finished)
    print("\n\n".join(report))


if __name__ == "__main__":
    main()
