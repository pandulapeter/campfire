# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Renders each page `urls.tsv` names in headless Chrome and saves what a share or a copy of it would hand the app: its
text as the app's own web views read it (`PAGE_SNAPSHOT_SCRIPT`, taken from `PageSnapshotScript.kt` so the two never
differ, with the constants it writes in from the files beside it: `innerText` with every element drawn, a raised inline
chord set as a chord row, and a right-to-left sheet read as it is drawn), split into lines, the
structure marks that script gives each line (`marks`, one per line), its title, and its final address, as
`pages/<id>.json`, and the page
printed the way a browser prints it, as `printed/<id>.pdf` (Letter for English, A4 for the rest, the print stylesheet
applied). A page already saved is skipped, so a run picks up where the last one stopped.

    .venv/bin/python -I tools/page-model/collect.py <corpus folder> [--headed]

`urls.tsv` in the corpus folder holds one page a row: `kind` (`song`, or `none` for a page with no song), language, and
address, tab-separated. What each page came to is written to `collect.tsv`: `ok`, `blocked` (a bot challenge or a rate limit's refusal, or next
to no text), `robots` (the site's robots.txt disallows ClaudeBot there), or the error. The browser says it is headless
Chrome. A site that turns away every headless browser, but not people, is collected again with `--headed`: the
installed Google Chrome in a window of its own, as it is, one page at a time with a pause between, so the site sees an
ordinary visitor. A page that shows a challenge there waits for a person at the window to answer it (`HUMAN_WAIT_S`), and
stays `blocked` if nobody does; the script itself answers none.
"""

import asyncio
import hashlib
import json
import os
import re
import sys
import urllib.parse
import urllib.request
import urllib.robotparser

from playwright.async_api import async_playwright

PARALLEL = 4
TIMEOUT_MS = 30_000
SETTLE_MS = 2_500
HEADED_PAUSE_S = 4
HUMAN_WAIT_S = 90
ROBOTS_AGENT = "ClaudeBot"
SCRIPT_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "data", "source", "remote", "implementation", "src", "commonMain", "kotlin", "com", "pandulapeter", "campfire", "data", "source", "remote", "implementation", "page", "PageSnapshotScript.kt")
CHALLENGES = ("just a moment", "attention required", "access denied", "are you a robot", "verify you are human", "captcha", "403 error", "page forbidden", "too many requests", "access declined", "ob sie ein mensch sind", "serviço de segurança", "un instant…")


def snapshot_script():
    """The script as the app builds it: `PAGE_SNAPSHOT_SCRIPT` with each `$NAME` of another constant in its package (the
    functions it declares from files of their own) written in."""
    constants = {}
    folder = os.path.dirname(SCRIPT_FILE)
    for name in sorted(os.listdir(folder)):
        with open(os.path.join(folder, name), encoding="utf-8") as file:
            source = file.read()
        for match in re.finditer(r'(?:const )?val (\w+) = """(.*?)"""', source, re.S):
            constants[match.group(1)] = match.group(2)
    return re.sub(r"\$([A-Z_]+)\b", lambda match: constants[match.group(1)], constants["PAGE_SNAPSHOT_SCRIPT"])


SCRIPT = snapshot_script()


def page_id(url):
    return hashlib.sha1(url.encode("utf-8")).hexdigest()[:12]


def read_urls(corpus):
    rows = []
    with open(os.path.join(corpus, "urls.tsv"), encoding="utf-8") as file:
        for line in file:
            parts = line.rstrip("\n").split("\t")
            if len(parts) == 3 and parts[2].startswith("http"):
                rows.append({"kind": parts[0], "language": parts[1], "url": parts[2]})
    return rows


ROBOTS = {}


def robots_allow(url):
    """Whether the site's robots.txt lets ClaudeBot read the page; a site without one, or one that does not answer, does."""
    parts = urllib.parse.urlsplit(url)
    origin = f"{parts.scheme}://{parts.netloc}"
    if origin not in ROBOTS:
        parser = urllib.robotparser.RobotFileParser()
        try:
            # Python's own client name is turned away by many sites, robots.txt included.
            request = urllib.request.Request(origin + "/robots.txt", headers={"User-Agent": "Mozilla/5.0 (compatible; Campfire page corpus)"})
            with urllib.request.urlopen(request, timeout=10) as answer:
                parser.parse(answer.read().decode("utf-8", "replace").splitlines())
        except Exception:
            parser.parse([])
        ROBOTS[origin] = parser
    return ROBOTS[origin].can_fetch(ROBOTS_AGENT, url)


def is_blocked(title, lines):
    text = (title + "\n" + "\n".join(lines[:20])).lower()
    return any(challenge in text for challenge in CHALLENGES) or sum(len(line) for line in lines) < 200


async def read(page):
    """The page's title, its lines as the app's snapshot script reads them, and their structure marks."""
    title = await page.title()
    snapshot = json.loads(await page.evaluate(SCRIPT))
    lines = snapshot["text"].replace("\r\n", "\n").split("\n")
    marks = snapshot["marks"]
    if len(marks) != len(lines):
        raise ValueError(f"{len(marks)} marks for {len(lines)} lines")
    return title, lines, marks


async def collect(browser, corpus, row, statuses, headed):
    identity = page_id(row["url"])
    target = os.path.join(corpus, "pages", identity + ".json")
    if os.path.exists(target):
        statuses[identity] = "ok"
        return
    if not await asyncio.to_thread(robots_allow, row["url"]):
        statuses[identity] = "robots"
        return
    context = await browser.new_context(locale=row["language"] if row["language"] != "xx" else "en", viewport={"width": 1280, "height": 900})
    page = await context.new_page()
    try:
        await page.goto(row["url"], timeout=TIMEOUT_MS, wait_until="domcontentloaded")
        try:
            await page.wait_for_load_state("networkidle", timeout=10_000)
        except Exception:
            pass
        await page.wait_for_timeout(SETTLE_MS)
        title, lines, marks = await read(page)
        waited = 0
        while headed and is_blocked(title, lines) and waited < HUMAN_WAIT_S:
            if waited == 0:
                print("waiting for a person to answer the check in the window:", row["url"], flush=True)
            await page.wait_for_timeout(3_000)
            waited += 3
            try:
                title, lines, marks = await read(page)
            except Exception:
                pass  # the page is navigating away from the challenge
        if waited and not is_blocked(title, lines):
            await page.wait_for_timeout(SETTLE_MS)
            title, lines, marks = await read(page)
        if is_blocked(title, lines):
            statuses[identity] = "blocked"
            return
        os.makedirs(os.path.dirname(target), exist_ok=True)
        printed = os.path.join(corpus, "printed", identity + ".pdf")
        os.makedirs(os.path.dirname(printed), exist_ok=True)
        await page.emulate_media(media="print")
        await page.pdf(path=printed, format="Letter" if row["language"] == "en" else "A4", print_background=False)
        document = {"id": identity, "kind": row["kind"], "language": row["language"], "url": row["url"], "finalUrl": page.url, "title": title, "lines": lines, "marks": marks}
        with open(target, "w", encoding="utf-8") as file:
            json.dump(document, file, ensure_ascii=False, indent=0)
        statuses[identity] = "ok"
    except Exception as exception:
        statuses[identity] = "error: " + str(exception).splitlines()[0][:200]
    finally:
        await context.close()


async def main(corpus, headed):
    rows = read_urls(corpus)
    statuses = {}
    async with async_playwright() as playwright:
        browser = await (playwright.chromium.launch(headless=False, channel="chrome") if headed else playwright.chromium.launch(headless=True))
        queue = asyncio.Queue()
        for row in rows:
            queue.put_nowait(row)

        async def worker():
            while not queue.empty():
                row = queue.get_nowait()
                await collect(browser, corpus, row, statuses, headed)
                print(statuses.get(page_id(row["url"]), "?"), row["url"], flush=True)
                if headed:
                    await asyncio.sleep(HEADED_PAUSE_S)

        await asyncio.gather(*(worker() for _ in range(1 if headed else PARALLEL)))
        await browser.close()
    with open(os.path.join(corpus, "collect.tsv"), "w", encoding="utf-8") as file:
        for row in rows:
            file.write(f"{page_id(row['url'])}\t{statuses.get(page_id(row['url']), '?')}\t{row['url']}\n")
    counts = {}
    for status in statuses.values():
        key = status.split(":")[0]
        counts[key] = counts.get(key, 0) + 1
    print(counts)


if __name__ == "__main__":
    asyncio.run(main(sys.argv[1], "--headed" in sys.argv[2:]))
