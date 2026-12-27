# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Reads what a release's description tells the stores, for publish-all.yml.

The instructions are HTML comments the rendered release page hides (the format is in publish-all.yml's header), and
every one of them but screenshots has a default that is the stronger action: a store is submitted to and its listing written, the notes
are the visible description. So a comment this script cannot read is never taken as absent - a store name it does not
know, a submit or listings value other than true or false, a priority outside 0-5, a whats-new block in a language the
app does not have stop the release, and so does a comment that looks like one of them but is not written the way one is
read, since reading any of them as the default would submit what was meant to wait, or leave to Play's schedule what
was meant to block the old version. The notes of every language are held against every store's limit here too,
whatever that store's submit value is, because the store scripts check them before they look at whether they were
asked to submit, and they run after the builds: an over-long note found there fails the release at the very end, with
a build already uploaded.

The screenshots switch is the one whose default is the weaker action: rendering costs an hour of macOS runners and
replaces what every store shows, so it is asked for, and absent it is false. It is still read as strictly as the
others. A language the app gained since the previous release (PREVIOUS_LANGUAGES, the app's languages at that
release's tag, comma separated) turns it on where it is absent, since a store may need a new listing's images; an
explicit "screenshots: false" or any store's "listings: false" beside a new language stops the release, since either
would leave a listing that cannot be created whole.

Run with the description in RELEASE_BODY; writes the outputs publish-all.yml hands to the six workflows into the file
GITHUB_OUTPUT names.
"""

import json
import os
import re
import sys

from store_listings import app_languages

STORES = ["play-store", "app-store", "mac-app-store", "microsoft-store"]

# The stores' own limits on the notes: App Store Connect and Partner Center refuse more, Play only has them cut to the
# lines that fit by publish-android.yml, so over its limit is a warning rather than an error.
APP_STORE_CONNECT_LIMIT = 4000
PARTNER_CENTER_LIMIT = 1500
PLAY_LIMIT = 500

# What every store gets where the release says nothing: App Store Connect and Partner Center refuse an update without
# notes, and Play would otherwise be given the commit log meant for a hand dispatch.
DEFAULT_NOTES = "Bug fixes and improvements."

# The three shapes an instruction is read in. The two single-line ones also take a closing on the next line, the shape
# the whats-new block has.
WHATS_NEW = re.compile(r"<!--[ \t]*whats-new[ \t]+(\S+)[ \t]*\n.*-->", re.S | re.I)
PRIORITY = re.compile(r"<!--[ \t]*([^\n]*?)[ \t]+update-priority:[ \t]*([^\n]*?)\s*-->")
SWITCH = re.compile(r"<!--[ \t]*([^\n]*?)[ \t]+(submit|listings):[ \t]*([^\n]*?)\s*-->")
SWITCHES = ["submit", "listings"]
SCREENSHOTS = re.compile(r"<!--[ \t]*screenshots:[ \t]*([^\n]*?)\s*-->")


class ReleaseDescriptionError(Exception):
    """Every reason the description cannot be carried out as it is written, one message per problem."""

    def __init__(self, messages):
        super().__init__("\n".join(messages))
        self.messages = messages


def unreadable_instructions(body):
    """Every comment that looks like one of the instructions but is not written the way one is read."""
    messages = []
    for comment in re.finditer(r"<!--.*?-->", body, re.S):
        text = comment.group(0)
        whats_new = WHATS_NEW.fullmatch(text)
        if whats_new:
            tag = whats_new.group(1)
            # A block is named by the app's language alone: each store's script writes it into every locale of that
            # language the store has (fr-FR and fr-CA alike), so a country in the tag would be read as nothing.
            if not re.fullmatch(r"[a-z]{2,3}", tag, re.I):
                language = re.split(r"[-_]", tag)[0]
                messages.append(f"The release has a \"whats-new {tag}\" block; it is named by the language alone, \"whats-new {language}\".")
            continue
        if PRIORITY.fullmatch(text) or SWITCH.fullmatch(text) or SCREENSHOTS.fullmatch(text):
            continue
        inner = text[4:-3].strip().lower().replace("_", "-")
        first = inner.split()[0].rstrip(":") if inner.split() else ""
        if first in STORES or first in {"whats-new", "whatsnew"} or "submit" in inner or "listings" in inner \
                or "priority" in inner or "screenshot" in inner:
            messages.append(f"The release has a comment I cannot read: \"{text}\". The format is in publish-all.yml's header.")
    return messages


def store_switches(body):
    """What each switch of the description says for each store, true where it says nothing, and every problem in them."""
    errors = []
    # Listings off writes only the notes into that store, for a release made while a listing is reworked in its console.
    switches = {switch: {store: "true" for store in STORES} for switch in SWITCHES}
    seen = set()
    for store, switch, value in SWITCH.findall(body):
        if store not in STORES:
            errors.append(f"The release names a store I do not know: \"{store} {switch}: {value}\". It knows {', '.join(STORES)}.")
        elif store == "microsoft-store" and switch == "submit":
            # Partner Center applies nothing in a draft made through the API before the API commits it, and a draft
            # finished in Partner Center by hand is one Microsoft says the API may never commit again.
            errors.append(f"The release says \"microsoft-store submit: {value}\"; the Microsoft Store is always "
                          "submitted, since Partner Center applies a draft only when the run commits it. Take it out.")
        elif value.lower() not in {"true", "false"}:
            errors.append(f"The release says \"{store} {switch}: {value}\"; it takes true or false.")
        elif (store, switch) not in seen:
            switches[switch][store] = value.lower()
            seen.add((store, switch))
    return switches, errors


def read(body, languages=None, previous_languages=None):
    """
    The notes, in English and per language of the app (`languages`, the app's own by default), the update priority,
    each store's submit and listings values, and the screenshots switch the description asks for, with the warnings and
    notices about it. previous_languages are the app's languages at the previous release, None where there is none.

    Raises ReleaseDescriptionError naming every problem at once, so that one edit of the release fixes all of them.
    """
    body = body.replace("\r\n", "\n")
    languages = app_languages() if languages is None else languages
    errors = []
    warnings = []

    # A case slip in the header still reads: whats-new is a word nobody means anything else by. The first block of a
    # language wins, and one in a language the app lacks would be written into no listing at all.
    blocks = {}
    for match in re.finditer(r"<!--[ \t]*whats-new[ \t]+([a-z]{2,3})[ \t]*\n(.*?)-->", body, re.S | re.I):
        code = match.group(1).lower()
        if code not in languages:
            errors.append(f"The release has a \"whats-new {code}\" block, and the app has no such language ({', '.join(languages)}).")
        blocks.setdefault(code, match.group(2).strip())
    notes = blocks.get("en", "")
    if not notes:
        visible = re.sub(r"<!--.*?-->", "", body, flags=re.S)
        visible = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", visible)
        # The store badges closing every release are HTML no store shows as text.
        visible = re.sub(r"<[^>]+>", "", visible)
        notes = re.sub(r"\*\*|`", "", visible).strip()
    if not notes:
        notes = DEFAULT_NOTES

    errors += unreadable_instructions(body)

    priority = "0"
    priority_found = False
    for words, value in PRIORITY.findall(body):
        if words != "play-store":
            errors.append(f"The release names a store I do not know: \"{words} update-priority: {value}\". Only play-store takes a priority.")
        elif not re.fullmatch(r"[0-5]", value):
            errors.append(f"The release says \"play-store update-priority: {value}\"; it takes a single digit from 0 to 5.")
        elif not priority_found:
            priority, priority_found = value, True

    # A language without a block, or with an empty one, gets the English notes.
    by_language = {code: blocks.get(code) or notes for code in languages}

    switches, switch_errors = store_switches(body)
    errors += switch_errors

    screenshots = None
    for value in SCREENSHOTS.findall(body):
        if value.lower() not in {"true", "false"}:
            errors.append(f"The release says \"screenshots: {value}\"; it takes true or false.")
        elif screenshots is None:
            screenshots = value.lower()
    notices = []
    new_languages = [code for code in languages if previous_languages is not None and code not in previous_languages]
    if new_languages:
        named = ", ".join(new_languages)
        if screenshots == "false":
            errors.append(f"The app has gained {named} since the previous release, and its listings are created with "
                          "their images: take out \"screenshots: false\".")
        off = [store for store in STORES if switches["listings"][store] == "false"]
        if off:
            errors.append(f"The app has gained {named} since the previous release, and its listings are created by the "
                          f"release: take out \"listings: false\" ({', '.join(off)}).")
        if screenshots is None:
            notices.append(f"The app has gained {named} since the previous release, so the screenshots are rendered and "
                           "published with it, as every store's new listing needs them.")
            screenshots = "true"

    # Characters, not bytes, which is how every one of the stores counts.
    for code in ["en"] + [code for code in languages if code != "en"]:
        text = notes if code == "en" else by_language[code]
        if code != "en" and text == notes:
            continue
        name = "The release notes" if code == "en" else f"The {code} release notes"
        length = len(text)
        for store in ["app-store", "mac-app-store"]:
            if length > APP_STORE_CONNECT_LIMIT:
                errors.append(f"{name} are {length} characters long, and App Store Connect takes {APP_STORE_CONNECT_LIMIT} ({store}).")
        if length > PARTNER_CENTER_LIMIT:
            errors.append(f"{name} are {length} characters long, and Partner Center takes {PARTNER_CENTER_LIMIT} (microsoft-store).")
        if length > PLAY_LIMIT:
            warnings.append(f"{name} are {length} characters long; Play takes {PLAY_LIMIT}, and gets the lines that fit (play-store).")

    if errors:
        raise ReleaseDescriptionError(errors)
    outputs = {
        "release_notes": notes,
        "release_notes_by_language": json.dumps(by_language, ensure_ascii=False),
        "update_priority": priority,
        "screenshots": screenshots or "false",
        "new_languages": ",".join(new_languages),
    }
    for switch in SWITCHES:
        for store in STORES:
            if not (store == "microsoft-store" and switch == "submit"):
                outputs[f"{store.replace('-', '_')}_{switch}"] = switches[switch][store]
    return {"outputs": outputs, "warnings": warnings, "notices": notices}


def main():
    try:
        previous = os.environ.get("PREVIOUS_LANGUAGES")
        result = read(os.environ["RELEASE_BODY"], previous_languages=previous.split(",") if previous else None)
    except ReleaseDescriptionError as error:
        for message in error.messages:
            print(f"::error::{message}", file=sys.stderr)
        sys.exit(1)
    for message in result["warnings"]:
        print(f"::warning::{message}")
    for message in result["notices"]:
        print(f"::notice::{message}")
    outputs = result["outputs"]
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write(f"release_notes<<END_OF_RELEASE_NOTES\n{outputs['release_notes']}\nEND_OF_RELEASE_NOTES\n")
        for name, value in outputs.items():
            if name != "release_notes":
                output.write(f"{name}={value}\n")


if __name__ == "__main__":
    main()
