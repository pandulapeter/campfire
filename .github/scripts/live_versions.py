# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
The version every distribution channel serves right now, written into the website's latest/ folder:

- versions.json, {"android": {"version": "5.8.1"}, "ios": {...}, "macos": {...}, "windows": {...}, "linux": {...},
  "web": {...}}, which only the website's download buttons request;
- <platform>/<versionName>.json for every platform but the web (whose own build.json check is its update check) and
  every released version since FIRST_ANSWERED (the repository's tags), {"version": "6.4.0", "minimumOs": "16.0"}, which
  only the apps' update check requests: an app asks under its own version, so the stats dashboard counts launches by
  platform and version from the paths alone. minimumOs is the oldest operating system the version installs on, which an
  app compares with its own (since 6.3.0) before offering the version. Apps before that offer whatever version they are
  given, so a version whose operating systems the live one has left behind is given the last release that still installs
  on all of them instead (`offered_version`): the store installs that one on an old system, and the live one on a newer.

    live_versions.py ask <answers.json> <versions.json> <bundle identifier> <package name> <package identity name>
        <repository>
    live_versions.py minimums <minimums.json> <file of tags, one a line> <git repository with the tags>
    live_versions.py apply <answers.json> <latest folder> <file of tags, one a line> <minimums.json>

`ask` asks each channel what it serves (only GitHub while versions.json, which may be missing, already names the latest
release everywhere) and writes the answers, a version or null where the channel could not be read, with an error for
each null; it exits 1 when any is null, after writing them all. `minimums` reads the oldest operating system every
released version installs on out of its own tag's build files, {"6.3.0": {"android": "28", "ios": "15.3", ...}}, where one
that cannot be read is left out with a warning, which puts no limit on the version. `apply` writes the answers into the
folder, keeping the entry of every channel that was not read (never removed, never guessed), and touches no file whose
content stays the same.

- iOS and macOS: App Store Connect's version of the platform that is READY_FOR_SALE (app_store_signing.py's key and
  environment). Not the public iTunes lookup, which answers one version for both.
- Android: the release of Play's production track that is both `completed`, in an edit deleted afterwards and never
  committed (play_store_release.py's service account), and published, in the track's list of releases. Neither says
  enough alone: a release is `completed` from the moment it is sent for review, and a staged rollout's `inProgress` one,
  which is not yet every user's, is published. While Play reviews a release the entry is kept. Not asked
  while a job publishing to Play runs (GitHub's API, GITHUB_TOKEN): Play keeps one edit of an app open, so opening this
  one deletes the release's, which then fails mid-upload.
- Windows: the package of the Microsoft Store's last published submission (microsoft_store_submission.py's OIDC
  sign-in, hence the microsoft-store environment), its 4-part version written as the app's versionName (5.8.1.0 is
  5.8.1).
- Linux and the web: the tag of GitHub's latest release (GITHUB_TOKEN); every release carries the Linux packages and
  publishes the web app.
"""

import json
import os
import re
import subprocess
import sys
from pathlib import Path

from store_http import request_json

PLATFORMS = ["android", "ios", "macos", "windows", "linux", "web"]
# The channels `ask` reads: all of them.
ASKED = PLATFORMS
# The job of each workflow that holds a Play edit open: publish-android.yml's, alone or called by publish-all.yml (whose
# web job has the same name of its own).
PLAY_PUBLISHING_JOBS = {"publish-android.yml": "Build and Publish", "publish-all.yml": "Android / Build and Publish"}
# How many of a workflow's newest runs are asked for a job publishing to Play: far more than are ever unfinished at once.
RUNS_ASKED = 30
# The .deb of each architecture publish-linux.yml attaches, which the one Linux entry tells every installation of.
LINUX_PACKAGES = ("-linux-amd64.deb", "-linux-arm64.deb")
# The platforms whose apps request an answer file; the web app checks its own build.json instead.
ANSWERED = [platform for platform in PLATFORMS if platform != "web"]
# What the summary of a Play release says once it is through its review and handed out, to everyone or to some.
PLAY_PUBLISHED = "RELEASE_LIFECYCLE_STATE_PUBLISHED"
VERSION = re.compile(r"\d+(?:\.\d+)+")
# The oldest release whose version gets an answer file.
FIRST_ANSWERED = (5, 0, 0)
# The build file that names each platform's oldest operating system, and where in it. Linux's packages name none. The
# Xcode project names one for every target, of which only the app's own decides (the widgets' is newer): the one whose
# bundle identifier is the bare $(BUNDLE_ID), in the same build configuration.
MINIMUM_OS = {
    "android": ("gradle/libs.versions.toml", re.compile(r'^android-minSdk\s*=\s*"(\d+)"', re.MULTILINE)),
    "ios": (
        "app/ios/iosApp/iosApp.xcodeproj/project.pbxproj",
        re.compile(r'IPHONEOS_DEPLOYMENT_TARGET = ([\d.]+);(?:(?!isa = ).)*?PRODUCT_BUNDLE_IDENTIFIER = "\$\(BUNDLE_ID\)";', re.DOTALL),
    ),
    "macos": ("app/desktop/build.gradle.kts", re.compile(r'minimumSystemVersion\s*=\s*"([\d.]+)"')),
    "windows": ("app/desktop/AppxManifest.xml", re.compile(r'<TargetDeviceFamily [^>]*MinVersion="([\d.]+)"')),
}


def version_key(version):
    return tuple(int(part) for part in version.split("."))


def app_store_live_version(versions):
    """The versionString of the version on sale among App Store Connect's appStoreVersions of one platform, or None."""
    on_sale = [item["attributes"]["versionString"] for item in versions
               if item["attributes"].get("appStoreState") == "READY_FOR_SALE"]
    return max(on_sale, key=version_key, default=None)


def play_release_version(name):
    """
    The versionName in the name of a Play release: play_store_release.py's "5.8.1 (67)", or Play's own "67 (5.8.1)" for
    one made in the console, so the first dotted number in it is taken. None where it holds none.
    """
    match = VERSION.search(name or "")
    return match.group() if match else None


def play_live_versions(track, summaries):
    """
    The Android entry the production track (an edit's, which knows how far a release is rolled out) and the summaries of
    its releases (which know how far its review is) give: the highest version completed in the one and published in the
    other. Android is left out of the answers while the completed release is not published, which keeps its previous
    entry without an error, and None where the track has no completed release.
    """
    completed = {play_release_version(release.get("name")) for release in track.get("releases", [])
                 if release.get("status") == "completed"} - {None}
    published = {play_release_version(summary.get("releaseName")) for summary in summaries.get("releases", [])
                 if summary.get("releaseLifecycleState") == PLAY_PUBLISHED}
    live = max(completed & published, key=version_key, default=None)
    return {} if completed and live is None else {"android": live}


def version_name(package_version):
    """A Windows package's 4-part version as the app's versionName: the fourth part is always 0 (msixPackageVersion)."""
    return ".".join(package_version.split(".")[:3])


def windows_live_version(submission):
    """The versionName of the highest package in a Microsoft Store submission, or None."""
    versions = [package["version"] for package in submission.get("applicationPackages", [])
                if package.get("version") and package.get("fileStatus") != "PendingDelete"]
    return version_name(max(versions, key=version_key)) if versions else None


def linux_live_version(release):
    """The version a GitHub release's tag names (5.8.1, or v5.8.1), or None."""
    match = VERSION.fullmatch(release.get("tag_name", "").removeprefix("v"))
    return match.group() if match else None


def github_live_versions(release):
    """
    The Linux and web entries a GitHub release gives. A release is the latest from the moment it is published, which is
    what starts its builds, so Linux is told of it only once the .deb of every architecture is attached: until then, or
    for good if a build of it fails, Linux is left out of the answers, which keeps its previous entry without an error.
    """
    version = linux_live_version(release)
    names = [asset.get("name", "") for asset in release.get("assets", [])]
    is_packaged = all(any(name.endswith(suffix) for name in names) for suffix in LINUX_PACKAGES)
    return {"linux": version, "web": version} if is_packaged else {"web": version}


def merged(previous, answers):
    """
    versions.json's content with the answers in it: a channel answered None, or not asked, keeps its previous entry, and
    an entry's other fields stay as they were. The platforms come in PLATFORMS' order, any other key after them.
    """
    result = {key: dict(value) for key, value in previous.items()}
    for platform, version in answers.items():
        if version is not None:
            result.setdefault(platform, {})["version"] = version
    ordered = {platform: result[platform] for platform in PLATFORMS if platform in result}
    ordered.update({key: value for key, value in result.items() if key not in ordered})
    return ordered


def serialized(content):
    """One platform a line, tab-indented as the website's own files are."""
    lines = [f"\t{json.dumps(key)}: {json.dumps(value, ensure_ascii=False)}" for key, value in content.items()]
    return "{\n" + ",\n".join(lines) + "\n}\n" if lines else "{}\n"


def released_versions(tags):
    """The versions the tags name, from FIRST_ANSWERED on, oldest first."""
    versions = {tag.strip().removeprefix("v") for tag in tags}
    return sorted(
        (version for version in versions if VERSION.fullmatch(version) and version_key(version) >= FIRST_ANSWERED),
        key=version_key,
    )


def minimum_os(platform, text):
    """The oldest operating system a platform's build file names, or None where it names none or more than one."""
    found = set(MINIMUM_OS[platform][1].findall(text))
    return found.pop() if len(found) == 1 else None


def read_minimums(tags, read):
    """
    Every released version's oldest operating systems by platform, from its own tag: read(tag, path) is the text of a file
    there, or None. One that cannot be read is left out, with a warning.
    """
    tag_of = {tag.strip().removeprefix("v"): tag.strip() for tag in tags}
    result = {}
    for version in released_versions(tags):
        result[version] = {}
        for platform, (path, _) in MINIMUM_OS.items():
            text = read(tag_of[version], path)
            minimum = None if text is None else minimum_os(platform, text)
            if minimum is None:
                print(f"::warning::No oldest operating system of {version} for {platform} in {path}.", file=sys.stderr)
            else:
                result[version][platform] = minimum
    return result


def os_key(minimum):
    """An operating system's version for comparing, 16 and 16.0 being the same."""
    parts = [int(part) for part in minimum.split(".")]
    while parts and parts[-1] == 0:
        parts.pop()
    return parts


def offered_version(platform, running, live, released, minimums):
    """
    The version an app running `running` is told of: the live one, unless that needs a newer operating system than
    `running` does. Then it is the newest release from `running` on that does not, or the live one again where that is
    `running` itself, whose app is the last one for its system and compares the live one's minimum with it.
    """
    def minimum(version):
        return minimums.get(version, {}).get(platform)

    own, needed = minimum(running), minimum(live)
    if own is None or needed is None or os_key(needed) <= os_key(own):
        return live
    last = max(
        (version for version in released if version_key(running) <= version_key(version) <= version_key(live)
         and minimum(version) is not None and os_key(minimum(version)) <= os_key(own)),
        key=version_key, default=running,
    )
    return live if version_key(last) == version_key(running) else last


def answer_files(content, released, minimums):
    """Each per-version answer file's path under latest/ and its text, for every asked platform under every version."""
    files = {}
    for platform, entry in content.items():
        if platform not in ANSWERED:
            continue
        for running in released:
            version = offered_version(platform, running, entry["version"], released, minimums)
            minimum = minimums.get(version, {}).get(platform)
            answer = {**entry, "version": version, **({"minimumOs": minimum} if minimum else {})}
            files[f"{platform}/{running}.json"] = json.dumps(answer, ensure_ascii=False) + "\n"
    return files


def write_text_if_changed(path, text):
    if path.exists() and path.read_text(encoding="utf-8") == text:
        return False
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    return True


def write_if_changed(folder, answers, released=(), minimums=None):
    """
    Writes the answers into versions.json in folder (a missing file counts as empty) and, for the released versions, the
    answer files; returns the paths it changed, relative to folder.
    """
    path = Path(folder) / "versions.json"
    content = merged(json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}, answers)
    files = {"versions.json": serialized(content), **answer_files(content, released, minimums or {})}
    return [name for name, text in files.items() if write_text_if_changed(Path(folder) / name, text)]


def report(changed):
    print(f"Wrote {', '.join(changed)}." if changed else "Every file is already up to date.")


def read_at_tag(repository):
    """Reads files as they were at a tag of the git repository in the folder; None for one the tag does not have."""
    def read(tag, path):
        shown = subprocess.run(["git", "-C", repository, "show", f"refs/tags/{tag}:{path}"], capture_output=True, check=False)
        return shown.stdout.decode("utf-8") if shown.returncode == 0 else None
    return read


def ask_app_store(bundle_identifier):
    # Imported here so that the other channels' failures to sign in never stop this one, and the tests need no keys.
    import app_store_signing
    apps = app_store_signing.request("GET", f"/apps?filter[bundleId]={bundle_identifier}")["data"]
    app = next(item for item in apps if item["attributes"]["bundleId"] == bundle_identifier)
    return {
        platform: app_store_live_version(app_store_signing.request(
            "GET", f"/apps/{app['id']}/appStoreVersions?filter[platform]={store_platform}&limit=50"
            "&fields[appStoreVersions]=versionString,appStoreState",
        )["data"])
        for platform, store_platform in [("ios", "IOS"), ("macos", "MAC_OS")]
    }


def ask_play(package_name):
    import play_store_release
    summaries = play_store_release.request("GET", f"/{package_name}/tracks/production/releases") or {}
    # The only trace of why an entry is kept, for a review that ended in a refusal too.
    for summary in summaries.get("releases", []):
        print(f"Play: {summary.get('releaseName')} is {summary.get('releaseLifecycleState')}")
    edit = play_store_release.request("POST", f"/{package_name}/edits", {})["id"]
    try:
        track = play_store_release.request("GET", f"/{package_name}/edits/{edit}/tracks/production") or {}
        return play_live_versions(track, summaries)
    finally:
        # An edit that is never committed expires by itself, and another edit's commit (a release) invalidates it, so a
        # failed deletion costs nothing and must not cost the answer.
        try:
            play_store_release.request("DELETE", f"/{package_name}/edits/{edit}")
        except SystemExit:
            print(f"::warning::Could not delete Play edit {edit}; it expires by itself.", file=sys.stderr)


def holds_play_edit(workflow, jobs):
    """Whether one of a run's jobs (the API's) is publishing to Play now, its edit open."""
    return any(job["name"] == PLAY_PUBLISHING_JOBS[workflow] and job["status"] == "in_progress" for job in jobs)


def is_publishing_to_play(repository):
    token = os.environ["GITHUB_TOKEN"]
    api = f"https://api.github.com/repos/{repository}/actions"
    for workflow in PLAY_PUBLISHING_JOBS:
        # The newest runs, whatever GitHub calls them: a run with a job still waiting for a runner is "queued" or
        # "waiting", not "in_progress", while its Android job publishes (which once cost a release its Play edit).
        runs = request_json("GET", f"{api}/workflows/{workflow}/runs?per_page={RUNS_ASKED}", lambda: token)
        for run in runs["workflow_runs"]:
            if run["status"] == "completed":
                continue
            page = 1
            while True:
                jobs = request_json("GET", f"{api}/runs/{run['id']}/jobs?per_page=100&page={page}", lambda: token)["jobs"]
                if holds_play_edit(workflow, jobs):
                    return True
                if len(jobs) < 100:
                    break
                page += 1
    return False


def ask_microsoft_store(identity_name):
    import microsoft_store_submission
    app = microsoft_store_submission.find_app(identity_name)
    published = app.get("lastPublishedApplicationSubmission")
    if not published:
        return None
    return windows_live_version(microsoft_store_submission.request(
        "GET", f"/applications/{app['id']}/submissions/{published['id']}"))


def ask_github(repository):
    token = os.environ["GITHUB_TOKEN"]
    return github_live_versions(request_json("GET", f"https://api.github.com/repos/{repository}/releases/latest", lambda: token))


def is_caught_up(previous, release_answers):
    """
    Whether every channel's entry in versions.json already names the latest release's version, which no store can be
    ahead of: then the stores have nothing new to tell until the next release, and are not asked.
    """
    latest = release_answers.get("web")
    return latest is not None and all(previous.get(platform, {}).get("version") == latest for platform in PLATFORMS)


def ask(previous, bundle_identifier, package_name, identity_name, repository):
    """
    Every asked channel's version, None where it could not be read (the reasons are printed as errors), and left out
    where the channel has nothing new to tell yet. GitHub is asked first: while versions.json (previous) is caught up
    with its latest release, the stores are not asked at all.
    """
    questions = [
        # The web app is published with every GitHub release, as the Linux packages are.
        (["linux", "web"], lambda: ask_github(repository)),
        (["ios", "macos"], lambda: ask_app_store(bundle_identifier)),
        (["android"], lambda: {} if is_publishing_to_play(repository) else ask_play(package_name)),
        (["windows"], lambda: {"windows": ask_microsoft_store(identity_name)}),
    ]
    answers = {}
    for platforms, question in questions:
        try:
            answers.update(question())
        # store_http.fail() exits, which here ends only this channel's question.
        except (SystemExit, Exception) as error:
            print(f"::error::Could not ask {' and '.join(platforms)}: {type(error).__name__} {error}", file=sys.stderr)
            answers.update({platform: None for platform in platforms})
        if platforms == ["linux", "web"] and is_caught_up(previous, answers):
            print(f"Every channel already serves {answers['web']}, the latest release; no store is asked.")
            return {platform: answers["web"] for platform in ASKED}
    for platform in ASKED:
        if platform not in answers:
            reason = "a release is being published to Play or reviewed by it" if platform == "android" else "waiting for its packages"
            print(f"{platform}: {reason}; its previous entry is kept.")
        elif answers[platform] is None:
            print(f"::error::No live version of {platform}; its previous entry is kept.", file=sys.stderr)
        else:
            print(f"{platform}: {answers[platform]}")
    return answers


def main(arguments):
    command, rest = (arguments[0], arguments[1:]) if arguments else (None, [])
    if command == "ask" and len(rest) == 6:
        previous_path = Path(rest[1])
        previous = json.loads(previous_path.read_text(encoding="utf-8")) if previous_path.exists() else {}
        answers = ask(previous, *rest[2:])
        Path(rest[0]).write_text(json.dumps(answers, indent=2) + "\n", encoding="utf-8")
        return 1 if any(platform in answers and answers[platform] is None for platform in ASKED) else 0
    if command == "minimums" and len(rest) == 3:
        minimums = read_minimums(Path(rest[1]).read_text(encoding="utf-8").split(), read_at_tag(rest[2]))
        Path(rest[0]).write_text(json.dumps(minimums, indent=2) + "\n", encoding="utf-8")
        return 0
    if command == "apply" and len(rest) == 4:
        answers = json.loads(Path(rest[0]).read_text(encoding="utf-8"))
        released = released_versions(Path(rest[2]).read_text(encoding="utf-8").split())
        minimums = json.loads(Path(rest[3]).read_text(encoding="utf-8"))
        report(write_if_changed(rest[1], answers, released, minimums))
        return 0
    sys.exit(__doc__.strip().split("\n\n")[1].strip())


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
