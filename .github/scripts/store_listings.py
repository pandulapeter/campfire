# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Reads the store listings in documentation/store-listings for the store scripts, which write them with every release.

    store_listings.py --check

Each store has a folder holding a file per language of the app (`app-store/en.md`, `app-store/de.md`), and a field is
a `## <name> (<limit>)` heading over its fenced blocks, the way check_store_listings.py reads it. What a store's API
calls each heading is FIELDS; a heading written by hand in the console instead is MANUAL. Everything here is keyed by
the app's language (`fr`), never by a store's code for it: each store script asks the store which locales the listing
has and writes a language's text into every one whose language part is that language (match_locales), so Play's
`fr-FR` and `fr-CA` both get `fr`, and a regional copy added in a console is filled on the next release with no change
here. A language the store has no locale for yet gets one (new_listing_locales), its listing created by the store
script from the same file, in the store's code from LOCALES.

With --check (run by tests.yml): every store folder and the screenshots' texts hold exactly the app's languages, LOCALES
names a locale for every one of them in every store, every heading of every file is a field this knows, and every field
a store writes is in `en.md` and, unless it is English only, in every language's file. Prints one line per failure and
exits 1, or prints nothing and exits 0.
"""

import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LISTINGS = ROOT / "documentation/store-listings"
RESOURCES = ROOT / "presentation/resources/src/commonMain/composeResources"

STORES = ["google-play", "app-store", "mac-app-store", "microsoft-store"]

HEADING = re.compile(r"^## (.+?)\s*(?:\(([^)]*)\))?\s*$")
BLOCK = re.compile(r"^```[^\n]*\n(.*?)\n?^```", re.M | re.S)

# Heading -> the store API's name for the field. App Store Connect keeps them on four resources, which
# app_store_submission.py tells apart by the name.
FIELDS = {
    "google-play": {
        "App title": "title",
        "Short description": "shortDescription",
        "Full description": "fullDescription",
    },
    "app-store": {
        "Name": "name",
        "Subtitle": "subtitle",
        "Promotional text": "promotionalText",
        "Description": "description",
        "Keywords": "keywords",
        "Support URL": "supportUrl",
        "Marketing URL": "marketingUrl",
        "Copyright": "copyright",
        "App Review Information: Notes": "notes",
    },
    "mac-app-store": {
        "Promotional text": "promotionalText",
        "Description": "description",
        "Keywords": "keywords",
        "App Review Information: Notes": "notes",
    },
    "microsoft-store": {
        "Title": "title",
        "Short description": "shortDescription",
        "Description": "description",
        "Product features": "features",
        "Search terms": "keywords",
        "Copyright and trademark info": "copyrightAndTrademarkInfo",
        "Developed by": "devStudio",
    },
}
# Headings pasted by hand: the Mac's sandbox information is not in App Store Connect's public API. The Microsoft title
# has to be a name reserved for the product in Partner Center, so a language's name is reserved there before its
# listing is first written.
MANUAL = {
    "google-play": set(),
    "app-store": set(),
    "mac-app-store": {"App Sandbox Information"},
    "microsoft-store": set(),
}
# Read from en.md and written into every locale.
ENGLISH_ONLY = {"Support URL", "Marketing URL", "Copyright", "App Review Information: Notes", "Developed by"}
# A field of several blocks, one per item.
ITEMS = {"Product features"}
# A field of one block of comma-separated items.
TERMS = {"Search terms"}

# A store's code for a language that is not the language's ISO 639-1 code: Play still says iw for Hebrew.
ALIASES = {"iw": "he"}

# The locale a store's listing of each language is created in, where the store has none of that language yet: the
# store's main locale of it, as its console offers it (Play names a country for most, App Store Connect for some,
# Partner Center none). A regional copy beside it (fr-CA) is still added in a console, then filled in by every release.
LOCALES = {
    "google-play": {
        "de": "de-DE", "en": "en-US", "es": "es-ES", "fr": "fr-FR", "he": "iw-IL", "hu": "hu-HU", "it": "it-IT", "pl": "pl-PL", "cs": "cs-CZ", "pt": "pt-BR", "ro": "ro",
        "sk": "sk", "uk": "uk", "nl": "nl-NL", "el": "el-GR", "fa": "fa",
    },
    "app-store": {
        "de": "de-DE", "en": "en-US", "es": "es-ES", "fr": "fr-FR", "he": "he", "hu": "hu", "it": "it", "pl": "pl", "cs": "cs", "pt": "pt-BR", "ro": "ro",
        "sk": "sk", "uk": "uk", "nl": "nl-NL", "el": "el",
    },
    # Partner Center keys a listing by the language the package declares (app/desktop/AppxManifest.xml), which is bare.
    "microsoft-store": {
        "de": "de", "en": "en", "es": "es", "fr": "fr", "he": "he", "hu": "hu", "it": "it", "pl": "pl", "cs": "cs", "pt": "pt", "ro": "ro",
        "sk": "sk", "uk": "uk", "nl": "nl", "el": "el", "fa": "fa",
    },
}
LOCALES["mac-app-store"] = LOCALES["app-store"]
# The app's languages a store takes no listing in, which it shows in its main language instead: App Store Connect has no
# Persian among its localizations.
UNLISTED = {"app-store": {"fa"}, "mac-app-store": {"fa"}}
SCREENSHOT_TEXTS = "screenshot-texts"


def sections(text):
    """Every `## ` heading of the text with what lies between it and the next one."""
    parts = re.split(r"^(?=## )", text, flags=re.M)
    for part in parts:
        if part.startswith("## "):
            heading, _, body = part.partition("\n")
            yield heading, body


def field_name(heading):
    """The field a heading names, without its limit: `## Description (4,000 characters max)` is `Description`."""
    return HEADING.match(heading).group(1)


def parse(text):
    """{field: [block, …]} of one listing file."""
    return {field_name(heading): BLOCK.findall(body) for heading, body in sections(text)}


def value(field, blocks):
    if field in ITEMS:
        return list(blocks)
    if field in TERMS:
        return [term.strip() for term in blocks[0].split(",") if term.strip()] if blocks else []
    return blocks[0] if blocks else ""


def read(store, folder=LISTINGS):
    """
    {language: {API field: text, or a list for a field of items}} of the store's listing files, the fields the store
    writes only, the English-only ones copied into every language.
    """
    files = {path.stem: parse(path.read_text(encoding="utf-8")) for path in sorted((folder / store).glob("*.md"))}
    english = files["en"]
    listings = {}
    for language, fields in files.items():
        listings[language] = {
            api: value(heading, (english if heading in ENGLISH_ONLY else fields).get(heading, []))
            for heading, api in FIELDS[store].items()
        }
    return listings


def app_languages(resources=RESOURCES):
    """The app's languages, from its `values-*` folders; `values` is English."""
    languages = []
    for path in resources.iterdir():
        if path.is_dir() and path.name == "values":
            languages.append("en")
        elif path.is_dir() and path.name.startswith("values-"):
            languages.append(path.name[len("values-"):])
    return sorted(languages)


def listed_languages(store, languages=None):
    """The app's languages, or those of [languages], that [store] takes a listing in."""
    return [code for code in (app_languages() if languages is None else languages) if code not in UNLISTED.get(store, ())]


def language(locale):
    """The app's language of a store's locale: `fr-CA`, `ro_RO`, and `FR` are all `fr`."""
    code = re.split(r"[-_]", locale)[0].lower()
    return ALIASES.get(code, code)


def match_locales(locales, languages):
    """
    ({locale: language} for every store locale of a language of the app, [the app's languages the store has no locale
    for], [the store's locales of a language the app lacks]).
    """
    matched = {locale: language(locale) for locale in locales if language(locale) in languages}
    missing = [code for code in languages if code not in matched.values()]
    unknown = [locale for locale in locales if locale not in matched]
    return matched, missing, unknown


def new_listing_locales(store, missing):
    """{the store's locale: language} to create a listing in, for each of the app's languages the store has none of."""
    return {LOCALES[store][code]: code for code in missing}


def size(text):
    return sum(len(item) for item in text) if isinstance(text, list) else len(text or "")


def changes(locale, old, new):
    """One line naming the fields of a locale that change, with their old and new lengths rather than the text."""
    changed = [f"{field} {size(old.get(field))} -> {size(text)}" for field, text in new.items() if old.get(field) != text]
    return f"{locale}: {', '.join(changed) if changed else 'nothing changed'}."


def notes_by_language(english):
    """
    The release notes per language from RELEASE_NOTES_BY_LANGUAGE (release_description.py's JSON), English for any
    language it does not name, and for a hand dispatch, which passes none.
    """
    by_language = json.loads(os.environ.get("RELEASE_NOTES_BY_LANGUAGE") or "{}")
    return lambda code: by_language.get(code) or english


def check(folder=LISTINGS, resources=RESOURCES):
    errors = []
    languages = app_languages(resources)
    texts = sorted(path.stem for path in (folder / SCREENSHOT_TEXTS).glob("*.md"))
    if texts != languages:
        errors.append(f"{SCREENSHOT_TEXTS}: has {', '.join(texts)}, and the app has {', '.join(languages)}")
    for store in STORES:
        files = {path.stem: path for path in (folder / store).glob("*.md")}
        listed = listed_languages(store, languages)
        if sorted(files) != listed:
            errors.append(f"{store}: has {', '.join(sorted(files))}, and the app's languages it lists are {', '.join(listed)}")
        unnamed = [code for code in listed if code not in LOCALES[store]]
        if unnamed:
            errors.append(f"{store}: store_listings.py's LOCALES names no locale for {', '.join(unnamed)}")
        for locale, code in ((locale, code) for code, locale in LOCALES[store].items()):
            if language(locale) != code:
                errors.append(f"{store}: LOCALES' {locale} is read as {language(locale)}, not {code}")
        known = set(FIELDS[store]) | MANUAL[store]
        for code, path in sorted(files.items()):
            fields = parse(path.read_text(encoding="utf-8"))
            name = f"{store}/{code}.md"
            for field in fields:
                if field not in known:
                    errors.append(f"{name}: \"{field}\" is neither written by store_listings.py's FIELDS nor listed as MANUAL")
            for field in FIELDS[store]:
                if code != "en" and field in ENGLISH_ONLY:
                    continue
                if not fields.get(field):
                    errors.append(f"{name}: has no \"{field}\", which the release writes")
    return errors


def main():
    if sys.argv[1:] != ["--check"]:
        print(__doc__.strip().split("\n\n")[1].strip(), file=sys.stderr)
        return 2
    errors = check()
    for error in errors:
        print(error)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
