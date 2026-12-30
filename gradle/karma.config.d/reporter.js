/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The Kotlin reporter writes its TeamCity messages and what the tests printed with no line break between them, and
// Gradle reads that output a line at a time, at most a megabyte of it: a suite whose code logs as it goes (the sync
// engine's) runs past that, and Gradle fails the test it was reading with the rest of the run's events lost. The same
// reporter, each of its writes a line of its own.
const kotlinReporter = require("kotlin-web-helpers/dist/karma-kotlin-reporter")["reporter:karma-kotlin-reporter"][1];

function KotlinLineReporter(baseReporterDecorator, config, emitter) {
    kotlinReporter.call(this, baseReporterDecorator, config, emitter);
    const write = this.write;
    this.write = function (message, ...rest) {
        write.call(this, message + "\n", ...rest);
    };
    // Node writes to a pipe asynchronously on macOS and Windows, and Karma exits once the reporters are done, which
    // would cut off the last megabytes of a suite that printed many and leave Gradle with a test that never finished.
    // Waited for with a write of nothing, called back once all before it are written: "drain" comes only after more was
    // waiting than the stream's buffer holds, so Karma would wait for ever on a smaller remainder.
    this.onExit = function (done) {
        process.stdout.write("", () => done());
    };
}

KotlinLineReporter.$inject = kotlinReporter.$inject;
config.plugins.push({ "reporter:karma-kotlin-line-reporter": ["type", KotlinLineReporter] });
config.reporters = config.reporters.map((reporter) => reporter === "karma-kotlin-reporter" ? "karma-kotlin-line-reporter" : reporter);
