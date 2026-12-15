# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
The teacher's side of the page labels: Claude labels each saved page's lines twice, independently, answering only line
numbers and labels, never text.

    .venv/bin/python -I tools/page-model/teacher.py prepare <corpus folder>
    .venv/bin/python -I tools/page-model/teacher.py merge <corpus folder>

`prepare` writes each page as numbered lines into `teacher/<id>.txt` (long lines cut, so a page stays small), and the
instructions the labeller follows into `teacher/INSTRUCTIONS.md`; where a page collected again reads differently, its
old answers, whose line numbers no longer fit, are moved to `teacher/outdated/`, so it counts as unlabelled. The labeller writes `teacher/<id>.run1.json` and
`teacher/<id>.run2.json`, each `{"TITLE": [n], "ARTIST": [n], "METADATA": [ranges], "SONG": [ranges], "noSong": bool}`,
a range being `n` or `[first, last]`, every other line `JUNK`. `merge` keeps a page whose two runs agree on nearly every
line (`labels/<id>.json`), the lines they disagree on left out of training (`IGNORE`), and drops the rest; a chord
diagram drawn as characters is `JUNK` whatever the runs said. A page that changed since its last `prepare` is refused,
and a page not kept loses the labels an earlier merge gave it, so that no training reads them.
"""

import glob
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from lines import diagram_runs  # noqa: E402

MAX_LINES = 1500
MAX_WIDTH = 160
MIN_AGREEMENT = 0.95

INSTRUCTIONS = """# Labelling a page's lines

Each `teacher/<id>.txt` is one web page's text as a browser renders it, one numbered line a row (`123| text`), long
lines cut. Its first rows give the page's title and address. Label every line with one of:

- `SONG`: the song itself, from its first section to its last: lyrics, chord rows, inline chords, section labels
  (Verse, Chorus, [Intro], Pallavi, Antara…), tab staves, chord grids, ABC notation, repeat marks, and the blank lines inside it.
  A chord diagram's name list or a "Chords used" block that sits right above or below the song and only names the
  song's chords is `SONG` too, but a chord diagram drawn as characters, one mark a line (`×`, `7fr`), is `JUNK`. Anything the site put inside the song that is not the song (an ad, "Report this",
  a "Transpose" control, a video placeholder, "continue reading", a print button) is not.
- `TITLE`: the one line that best holds the song's title (it may also carry the artist, "X chords by Y": still TITLE).
- `ARTIST`: the one line that best holds the artist's or performer's name on its own, where there is one apart from
  the title line.
- `METADATA`: lines giving the song's own details: key, capo, tempo/BPM, time signature, tuning, difficulty is NOT
  metadata (JUNK); credits (words/music/composer/lyricist), and its album or year where stated beside the title.
- everything else is `JUNK`: menus, cookie banners, login, search, ratings, comments, related songs, footers, the
  site's calls to action, advertising, share buttons, other songs' lists, the site's own transposer or font controls.

Lyrics may be in any script, or in one written in Latin letters (Hindi or Tamil spelled out): judge them by where they
sit, not by whether you can read them. Where a page prints the song twice, once with chords and once as lyrics alone
(often in another script or a transliteration), the copy with the chords is `SONG` and the other copy is `JUNK`.
A translation is `JUNK` too, also where its lines alternate with the song's own, and so is a list naming a chord row's
chords again beside the row itself ("Chords: Em, Am" above `Em   Am`).

Where a page holds no song at all (an index, a news article, search results) or only a fragment of one behind a
paywall, write `"noSong": true` and nothing else. A page with several complete songs: label only the first.

Answer in JSON only, as `{"TITLE": [n], "ARTIST": [n], "METADATA": [ranges], "SONG": [ranges]}`, a range being a
line number `n` or `[first, last]` inclusive; leave out lines that are JUNK. Use the line numbers as printed. Never
copy any of the page's text into the answer.
"""


def expand(ranges):
    numbers = set()
    for item in ranges or []:
        if isinstance(item, list):
            numbers.update(range(item[0], item[1] + 1))
        else:
            numbers.add(int(item))
    return numbers


def labels_of(answer, count):
    labels = ["JUNK"] * count
    if answer.get("noSong"):
        return labels
    for name in ("SONG", "METADATA", "ARTIST", "TITLE"):
        for number in expand(answer.get(name)):
            if 0 <= number < count:
                labels[number] = name
    return labels


def numbered_lines(page):
    """The page's lines as the labeller reads them, whose numbers its answers name."""
    rows = []
    for number, line in enumerate(page["lines"][:MAX_LINES]):
        text = line if len(line) <= MAX_WIDTH else line[:MAX_WIDTH] + " …"
        rows.append(f"{number}| {text}")
    return "\n".join(rows) + "\n"


def prepared_lines(corpus, identity):
    """The numbered lines the last `prepare` wrote for the page, without the title and address above them, or None."""
    path = os.path.join(corpus, "teacher", identity + ".txt")
    if not os.path.isfile(path):
        return None
    with open(path, encoding="utf-8", newline="") as file:
        return file.read().split("\n", 2)[2]


def set_aside_answers(corpus, identity):
    """Moves the page's answers to `teacher/outdated/`, returning whether it had any."""
    outdated = os.path.join(corpus, "teacher", "outdated")
    moved = False
    for run in ("run1", "run2"):
        name = f"{identity}.{run}.json"
        path = os.path.join(corpus, "teacher", name)
        if os.path.isfile(path):
            os.makedirs(outdated, exist_ok=True)
            os.replace(path, os.path.join(outdated, name))
            moved = True
    return moved


def prepare(corpus):
    folder = os.path.join(corpus, "teacher")
    os.makedirs(folder, exist_ok=True)
    with open(os.path.join(folder, "INSTRUCTIONS.md"), "w", encoding="utf-8") as file:
        file.write(INSTRUCTIONS)
    count, outdated = 0, 0
    for path in sorted(glob.glob(os.path.join(corpus, "pages", "*.json"))):
        with open(path, encoding="utf-8") as file:
            page = json.load(file)
        lines = numbered_lines(page)
        if prepared_lines(corpus, page["id"]) not in (None, lines) and set_aside_answers(corpus, page["id"]):
            print(f"changed {page['id']}: label it again")
            outdated += 1
        title = " ".join(page["title"].split())
        with open(os.path.join(folder, page["id"] + ".txt"), "w", encoding="utf-8", newline="") as file:
            file.write(f"# title: {title}\n# address: {page['finalUrl']}\n{lines}")
        count += 1
    print(f"prepared {count} pages, {outdated} of them to label again")


def remove_labels(path):
    if os.path.isfile(path):
        os.remove(path)


def merge(corpus):
    kept, dropped, missing, changed = 0, [], 0, []
    os.makedirs(os.path.join(corpus, "labels"), exist_ok=True)
    for path in sorted(glob.glob(os.path.join(corpus, "pages", "*.json"))):
        with open(path, encoding="utf-8") as file:
            page = json.load(file)
        labels_path = os.path.join(corpus, "labels", page["id"] + ".json")
        if prepared_lines(corpus, page["id"]) not in (None, numbered_lines(page)):
            changed.append(page["id"])
            remove_labels(labels_path)
            continue
        runs = []
        for run in ("run1", "run2"):
            answer_path = os.path.join(corpus, "teacher", f"{page['id']}.{run}.json")
            if os.path.isfile(answer_path):
                with open(answer_path, encoding="utf-8") as file:
                    runs.append(json.load(file))
        if len(runs) < 2:
            missing += 1
            remove_labels(labels_path)
            continue
        count = min(len(page["lines"]), MAX_LINES)
        first, second = (labels_of(run, count) for run in runs)
        printed = [index for index in range(count) if page["lines"][index].strip()]
        agreed = sum(1 for index in printed if first[index] == second[index])
        agreement = agreed / max(len(printed), 1)
        if agreement < MIN_AGREEMENT or bool(runs[0].get("noSong")) != bool(runs[1].get("noSong")):
            dropped.append((page["id"], round(agreement, 3)))
            remove_labels(labels_path)
            continue
        diagrams = diagram_runs(page["lines"][:count])
        labels = []
        for index in range(count):
            if not page["lines"][index].strip():
                labels.append("BLANK")
            elif index in diagrams:
                labels.append("JUNK")
            elif first[index] == second[index]:
                labels.append(first[index])
            else:
                labels.append("IGNORE")
        with open(labels_path, "w", encoding="utf-8") as file:
            json.dump({"id": page["id"], "source": "page", "group": "page:" + page["id"], "labels": labels, "agreement": round(agreement, 3), "noSong": bool(runs[0].get("noSong"))}, file)
        kept += 1
    for identity, agreement in dropped:
        print(f"dropped {identity}: agreement {agreement}")
    for identity in changed:
        print(f"refused {identity}: its text changed since it was prepared, so prepare and label it again")
    print(f"kept {kept} pages, dropped {len(dropped)}, unlabelled {missing}, refused {len(changed)}")


if __name__ == "__main__":
    {"prepare": prepare, "merge": merge}[sys.argv[1]](sys.argv[2])
