/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Merged into the karma.conf.js Gradle writes for every module's wasmJsBrowserTest (the build logic names this folder).
// Some suites take far longer in the browser than mocha's two seconds a test and print nothing meanwhile:
// OpfsStagedUnpackTimeTest unpacks a staged archive of 70,000 entries and compares itself with a smaller one, so these only
// keep the runner from ending a test first. A test that computes without yielding holds the page's only thread, which
// also answers Karma's pings, so the browser is not taken for gone while it does.
config.client = config.client || {};
config.client.mocha = Object.assign({}, config.client.mocha, { timeout: 15 * 60 * 1000 });
config.browserNoActivityTimeout = 15 * 60 * 1000;
config.browserDisconnectTimeout = 15 * 60 * 1000;
config.pingTimeout = 15 * 60 * 1000;
