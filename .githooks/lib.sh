# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2027.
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

# The checks tests.yml runs that take seconds, and three that only a staged change can be judged by: an edited file
# whose copyright header ends in an earlier year, a name a CLAUDE.md newly gives that the code lacks, and a deleted iOS
# run configuration.
fast_checks() {
    python3 .github/scripts/check_license_headers.py --staged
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

# The Gradle step, once it is its turn among every worktree's builds (build_queue.py), holding no git lock meanwhile.
gradle_queued() {
    queue=.github/scripts/build_queue.py
    # The hook of the main checkout runs in worktrees branched before the script was there.
    [ -f "$queue" ] || queue="$(dirname "$(git rev-parse --path-format=absolute --git-common-dir)")/$queue"
    python3 "$queue" build ./gradlew "$@"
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

# What a commit runs of the unit tests: those of the modules the given files are in, with the desktop app compiled, so that
# a caller the change broke in another module is found. The other modules' tests run once, before the branch lands
# (verify --branch): one line in :data:model reaches nearly every module, minutes of simulations and PDF reading that it
# seldom breaks. A file in no module (the version catalog, the build logic) can change any of them, so it runs them all.
unit_test_tasks() {
    tasks=":app:desktop:compileKotlin"
    for folder in $(echo "$1" | sed -E 's#/src/.*#/src#; s#^[^/]*$#./&#; s#/[^/]*$##' | sort -u); do
        while [ "$folder" != . ] && [ ! -f "$folder/build.gradle.kts" ]; do folder=$(dirname "$folder"); done
        case "$folder" in .|gradle/*) echo desktopTest; return ;; esac
        # The single-platform modules (the apps, the tools) have no such task.
        if [ -d "$folder/src/commonMain" ] || [ -d "$folder/src/commonTest" ]; then
            tasks="$tasks :$(echo "$folder" | tr / :):desktopTest"
        fi
    done
    echo "$tasks"
}

# Spotless, the given unit test tasks, the UI tests of the packages the given files change, and the web compilation of the
# common tests they change, in one queued Gradle run.
gradle_checks() {
    tests=$(ui_test_args "$1")
    if [ -n "$tests" ]; then
        echo "Running the UI tests of the changed packages:$(echo "$tests" | sed 's/ --tests [^ ]*\./ /g')"
    fi
    wasm=$(wasm_test_tasks "$1")
    # shellcheck disable=SC2086 # the test filters and tasks are one word each, split on purpose
    gradle_queued spotlessCheck $2 ${tests:+:tools:screenshots:test} $tests $wasm --quiet
}
