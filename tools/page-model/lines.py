# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
What the page model reads of a line besides its characters: the few things a chord sheet's converter would see in it on
its own (a chord row, a tab staff's string, a section heading, a labelled value), and the layout a document gives it.
The feasibility gate reads them from here; the app's library computes the same ones, and a golden file keeps the two
copies equal.
"""

import re
import unicodedata

LABELS = ["JUNK", "SONG", "TITLE", "ARTIST", "METADATA"]

CHORD = re.compile(
    r"^[(\[]?(?:[A-H]|Do|Re|Ré|Mi|Fa|Sol|La|Si)(?:#|b|♯|♭|is|es)?"
    r"(?:m|min|maj|M|dim|aug|sus|add|°|ø|\+|-|Δ|[0-9]|#|b|♯|♭|\(|\)|/[0-9])*"
    r"(?:/(?:[A-H]|Do|Re|Mi|Fa|Sol|La|Si)(?:#|b|♯|♭)?)?[)\]]?$"
)
FURNITURE = re.compile(r"^(?:\||\|\||/|-|x[0-9]+|[0-9]+x|\(x?[0-9]+x?\)|\.+|:\|\||\|\|:|%|N\.C\.?|NC)$", re.IGNORECASE)
TAB = re.compile(r"^\s*[a-gA-G]?[#b]?\s*[|:]?[-0-9hpbr/\\~x|*().^ ]{8,}\|?\s*$")
HEADING = re.compile(
    r"^\s*[\[(]?\s*(?:verse|chorus|bridge|intro|outro|pre-?chorus|refrain|coda|interlude|solo|instrumental|ending|tag|"
    r"strofa|refren|ritornello|estribillo|estrofa|puente|couplet|refrão|ponte|strophe|vers|refrén|sloka|zwrotka|"
    r"versszak|refrén|bridge|pont|verso|coro|ref\.?|r\.?|v\.?)\s*[0-9]*\s*[\])]?\s*:?\s*$",
    re.IGNORECASE,
)
LABELLED = re.compile(
    r"^\s*(?:key|capo|tempo|bpm|time|tuning|tonalidad|tom|tonalité|tonart|hangnem|tonalitate|tonacja|tónina|"
    r"cejilla|capotraste|kapodaszter|kapodastr|afinación|afinação|accordatura|stimmung|hangolás|words|music|lyrics|"
    r"composer|written by|letra|música|paroles|musique|text|musik|szöveg|zene|versuri|muzica|słowa|muzyka|hudba)\b"
    r"\s*[:=-]",
    re.IGNORECASE,
)


def visible(text):
    """The text without the invisible format characters (a word joiner, a zero-width space) some documents put in."""
    return "".join(character for character in text if unicodedata.category(character) != "Cf")


def is_letter(character):
    """
    A letter, or a mark written with one: Devanagari's, Tamil's, Bengali's vowel signs and viramas are marks, and a
    lyric in those scripts would otherwise read as half symbols. Only the BMP's marks, and no variation selector, which
    follows an emoji rather than a letter.
    """
    if character.isalpha():
        return True
    return unicodedata.category(character) in ("Mn", "Mc") and character < "\U00010000" and not "\ufe00" <= character <= "\ufe0f"


def normalized(text):
    """
    A line's words for matching across sources: NFC, lowercase, punctuation and spacing folded. A combining mark stays
    with its word: `\\w` has none of them, and splitting on them would cut a Devanagari, Tamil, or Bengali word at
    every vowel sign (`तुम` and `तम` both `त म`).
    """
    text = unicodedata.normalize("NFC", visible(text)).lower()
    text = "".join(c if c.isspace() or c == "_" or unicodedata.category(c)[0] in "LMN" else " " for c in text)
    return " ".join(text.split())


def chord_tokens(text):
    words = visible(text).split()
    if not words:
        return None
    chords = [word for word in words if CHORD.match(word)]
    if chords and all(CHORD.match(word) or FURNITURE.match(word) for word in words):
        return chords
    return None


DIAGRAM_PIECE = re.compile(r"^(?:[×xXoO○●]|[0-9]{1,2}\s*fr\.?|[0-9]{1,2})$")


def diagram_runs(texts):
    """
    The lines of chord diagrams a page draws as characters, one mark a line (`×`, `7fr`, a finger number), with the chord
    names among them: a run of at least six marks and two names (a run of numbers alone is a listing's line numbers or a
    hymn's verses). The app draws its own diagrams, so these are clutter to a crop.
    """
    found, run, marks = set(), [], 0
    for index, text in enumerate(list(texts) + [""]):
        stripped = visible(text).strip()
        if not stripped:
            continue
        if DIAGRAM_PIECE.match(stripped) or (CHORD.match(stripped) and run):
            run.append(index)
            marks += bool(DIAGRAM_PIECE.match(stripped))
            continue
        if marks >= 6 and len(run) - marks >= 2:
            found.update(run)
        run, marks = ([index], 0) if CHORD.match(stripped) else ([], 0)
    return found


def is_chord_row(text):
    return chord_tokens(text) is not None


def is_tab(text):
    return bool(TAB.match(text)) and text.count("-") >= 6


def is_heading(text):
    return bool(HEADING.match(text)) and len(text) < 40


def is_labelled(text):
    return bool(LABELLED.match(text))


def features(line, source):
    """
    The line's numbers beside its characters, all in about 0..1: what it reads as, its length, and how it is set. A
    document's layout comes from its reader; a page's from the structure marks the app's page read writes beside its
    text (`marks`, `PAGE_SNAPSHOT_SCRIPT`): the same inputs where the page says the same thing (its size over the body's,
    bold, italic, monospace, a heading; never a page, column, or indent), then whether it is all link or button, starts
    a new card, or sits in a landmark (a document's are zero). A page with no marks (a paste) or a line they could not be
    aligned to has every one zero, and the source flag tells pages and documents apart.
    """
    text = visible(line["text"])
    stripped = text.strip()
    letters = sum(1 for c in stripped if is_letter(c))
    values = [
        1.0 if source == "document" else 0.0,
        1.0 if not stripped else 0.0,
        1.0 if is_chord_row(stripped) else 0.0,
        1.0 if is_tab(stripped) else 0.0,
        1.0 if is_heading(stripped) else 0.0,
        1.0 if is_labelled(stripped) else 0.0,
        min(len(stripped), 200) / 200.0,
        letters / max(len(stripped), 1),
        (len(text) - len(text.lstrip())) / max(len(text), 1),
        1.0 if re.search(r"https?://|www\.|\.com\b", stripped) else 0.0,
        1.0 if re.search(r"[0-9]", stripped) else 0.0,
    ]
    if source == "document":
        values += [
            min(line.get("size", 1.0), 3.0) / 3.0,
            1.0 if line.get("bold") else 0.0,
            1.0 if line.get("italic") else 0.0,
            1.0 if line.get("monospace") else 0.0,
            max(0.0, min(line.get("indent", 0.0), 1.0)),
            (line.get("column", -1) + 1) / 4.0,
            min(line.get("page", 0), 20) / 20.0,
            1.0 if line.get("heading") else 0.0,
            0.0,
            0.0,
            0.0,
        ]
        return values
    marks = line.get("marks") or {}
    if "size" not in marks or marks.get("unaligned"):
        return values + [0.0] * 11
    return values + [
        min(marks["size"], 3.0) / 3.0,
        1.0 if marks.get("bold") else 0.0,
        1.0 if marks.get("italic") else 0.0,
        1.0 if marks.get("monospace") else 0.0,
        0.0,
        0.0,
        0.0,
        1.0 if marks.get("heading") else 0.0,
        1.0 if marks.get("link") else 0.0,
        1.0 if marks.get("newBlock") else 0.0,
        1.0 if marks.get("landmark") else 0.0,
    ]


FEATURES = 22
