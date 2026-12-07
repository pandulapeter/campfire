/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Headless Chrome keeps an AudioContext suspended, its clock at 0, until a user gesture that never comes, so the web
// metronome's output tests (:libs:metronome:implementation) run it without its autoplay policy. A launcher of its own
// name: Karma registers each custom launcher as launcher:<name> and finds its base by the same key, so one named
// ChromeHeadless would be its own base.
config.customLaunchers = Object.assign({}, config.customLaunchers, {
    ChromeHeadlessAudio: { base: "ChromeHeadless", flags: ["--autoplay-policy=no-user-gesture-required"] },
});
config.browsers = config.browsers.map((browser) => browser === "ChromeHeadless" ? "ChromeHeadlessAudio" : browser);
