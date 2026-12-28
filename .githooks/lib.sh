# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# What pre-commit and verify share, sourced by both from the folder they run from (core.hooksPath names the main
# checkout's .githooks, so a worktree branched before a change here still runs this copy). Each function runs at the top
# of the checkout being committed in, whose own scripts and Gradle wrapper it uses.

# Deletes the folders under .claude/worktrees that are no worktree any more and hold no file, so they never pile up: a
# watcher of a removed worktree's included build (gradle/build-logic) makes its empty gradle/ again after the removal.
# Anything holding a file is left alone, whatever it is.
sweep_dead_worktrees() {
    common=$(git rev-parse --path-format=absolute --git-common-dir) || return 0
    folder="$(dirname "$common")/.claude/worktrees"
    [ -d "$folder" ] || return 0
    live=$(git worktree list --porcelain | sed -n 's/^worktree //p')
    for directory in "$folder"/*/; do
        directory=${directory%/}
        [ -d "$directory" ] || continue
        printf '%s\n' "$live" | grep -qxF "$directory" && continue
        # On Windows a folder a running process still stands in (a session's shell) cannot be removed yet; a later run
        # sweeps it, rather than this one failing the commit.
        [ -z "$(find "$directory" -type f -print -quit)" ] && { rm -rf "$directory" 2>/dev/null || :; }
    done
    return 0
}

# The checks tests.yml runs that take seconds, and two that only a staged change can be judged by: a name a CLAUDE.md
# newly gives that the code lacks, and a deleted iOS run configuration.
fast_checks() {
    python3 .github/scripts/check_license_headers.py
    python3 .github/scripts/check_sizes.py
    python3 .github/scripts/check_layers.py
    python3 .github/scripts/check_sync_seams.py
    python3 .github/scripts/check_store_listings.py
    python3 .github/scripts/store_listings.py --check
    python3 .github/scripts/check_doc_names.py --staged
    python3 .github/scripts/check_regexes.py
    python3 .github/scripts/check_page_scripts.py
    python3 .github/scripts/check_list_removals.py
    python3 .github/scripts/check_test_names.py
    python3 .github/scripts/check_constructor_properties.py --staged
    # The IDE drops the shared iOS run configurations now and then, and a commit staging everything has carried that
    # deletion along several times.
    for configuration in '.run/iOS Debug.run.xml' '.run/iOS Release.run.xml'; do
        if git diff --cached --name-only --diff-filter=D | grep -qxF "$configuration"; then
            echo "The commit deletes $configuration; restore it with git restore --staged --worktree '$configuration'." >&2
            return 1
        fi
    done
}

# Of the files named on standard input, those a build or a test of Gradle's can depend on.
built_files() {
    grep -vE '\.md$|^(\.claude|\.githooks|\.github)/' || true
}

# The staged files Gradle has to check (built_files), and nothing for a version bump alone, which changes no
# code or test, yet invalidates the configuration cache and the generated version constants, which reran every test
# downstream of them.
staged_code() {
    code=$(git diff --cached --name-only --diff-filter=ACMRD | built_files)
    if [ "$code" = "gradle.properties" ] && ! git diff --cached -U0 -- gradle.properties |
        grep -E '^[+-]' | grep -vE '^(\+\+\+|---) ' | grep -qvE '^[+-]campfire\.(versionName|buildNumber)='; then
        code=""
    fi
    echo "$code"
}

# Where verify records the staged trees it checked, shared by every worktree of the clone.
verified_trees() {
    echo "$(git rev-parse --path-format=absolute --git-common-dir)/verified-trees"
}

# Takes the lock a folder is, for as long as this process lives; false while another holds it. One whose owner died is
# cleared for the next try.
take_lock() {
    if mkdir "$1" 2>/dev/null; then
        echo $$ > "$1/pid"
        return 0
    fi
    owner=$(cat "$1/pid" 2>/dev/null || true)
    if [ -n "$owner" ] && ! kill -0 "$owner" 2>/dev/null; then rm -rf "$1"; fi
    return 1
}

# Held by the one landing under way (land), so that no branch is checked against a main that another is about to move.
landing_lock() {
    echo "$(git rev-parse --path-format=absolute --git-common-dir)/landing-lock"
}

# The Gradle step, run once one of GRADLE_SLOTS slots is free, shared by every worktree of the clone. Each build of a
# checkout of its own starts a daemon of its own (6 GB, gradle.properties), so a session per worktree would otherwise run
# as many at once as there are sessions committing; the rest wait here, holding no git lock. While a branch lands, the
# last slot is the landing's alone (CAMPFIRE_LANDING), so that it waits for one build at most, whoever else is in line.
GRADLE_SLOTS=2
gradle_queued() {
    slots="$(git rev-parse --path-format=absolute --git-common-dir)/gradle-slots"
    mkdir -p "$slots"
    announced=""
    while :; do
        n=1
        last=$GRADLE_SLOTS
        if [ -n "${CAMPFIRE_LANDING:-}" ]; then
            n=$GRADLE_SLOTS
        elif kill -0 "$(cat "$(landing_lock)/pid" 2>/dev/null || echo none)" 2>/dev/null; then
            last=$((GRADLE_SLOTS - 1))
        fi
        while [ "$n" -le "$last" ]; do
            slot="$slots/$n"
            if take_lock "$slot"; then
                trap 'rm -rf "$slot"' EXIT
                trap 'rm -rf "$slot"; exit 130' INT TERM
                if ./gradlew "$@"; then status=0; else status=$?; fi
                rm -rf "$slot"
                trap - EXIT INT TERM
                return $status
            fi
            n=$((n + 1))
        done
        if [ -z "$announced" ]; then
            echo "Waiting for a Gradle slot: $GRADLE_SLOTS builds of this clone are running, or one and a landing." >&2
            announced=1
        fi
        sleep "${CAMPFIRE_QUEUE_POLL:-3}"
    done
}

# The UI tests (tools/screenshots) of the packages the given files are in, as `--tests` arguments for
# :tools:screenshots:test: a UI test sits in the package of the screen it drives, so a change to a screen's package runs
# the tests of that package (not of the packages under it), and a change to a UI test or its helpers runs its package's.
# The whole suite takes minutes and stays in CI; these few are what a change to a screen most often breaks unnoticed.
ui_test_args() {
    root=tools/screenshots/src/test/kotlin
    dirs=$(echo "$1" | sed -nE "s#^presentation/([^/]+/)*src/[^/]+/kotlin/(.+)/[^/]+\.kt\$#\2#p; s#^$root/(.+)/[^/]+\.kt\$#\1#p" | sort -u)
    for dir in $dirs; do
        for test in "$root/$dir"/*Test.kt; do
            # A helper named like a test (AppTest.kt) holds none, and a filter matching no test fails the run.
            [ -e "$test" ] && grep -q '@Test' "$test" || continue
            class=${test#"$root/"}
            printf ' --tests %s' "$(echo "${class%.kt}" | tr / .)"
        done
    done
    # A preference added without its class there fails it whichever screen the preference is on.
    if echo "$1" | grep -q '/data/model/preferences/UserPreferences\.kt$'; then
        printf ' --tests com.pandulapeter.campfire.screenshots.PreferencesClassedTest'
    fi
}

# The web build's compilation of the common tests of the modules whose commonTest the given files change. desktopTest
# compiles a common test for the JVM alone, where a call the web and iOS lack (`String(CharArray)`) still compiles, and
# such a test failed only in CI; the web's compiler, which every machine has, refuses it as the iOS one does. A change
# to no common test compiles nothing more, and a module's own code is left to CI, since compiling it for the web would
# cost every commit.
wasm_test_tasks() {
    for module in $(echo "$1" | sed -nE 's#^(.+)/src/commonTest/.+$#\1#p' | sort -u); do
        if [ -f "$module/build.gradle.kts" ]; then
            printf ' :%s:compileTestKotlinWasmJs' "$(echo "$module" | tr / :)"
        fi
    done
}

# Spotless, the unit tests, the UI tests of the packages the given files change, and the web compilation of the common
# tests they change, in one queued Gradle run.
gradle_checks() {
    tests=$(ui_test_args "$1")
    if [ -n "$tests" ]; then
        echo "Running the UI tests of the changed packages:$(echo "$tests" | sed 's/ --tests [^ ]*\./ /g')"
    fi
    wasm=$(wasm_test_tasks "$1")
    # shellcheck disable=SC2086 # the test filters and tasks are one word each, split on purpose
    gradle_queued spotlessCheck desktopTest ${tests:+:tools:screenshots:test} $tests $wasm --quiet
}
