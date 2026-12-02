/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Compose resources are fetched over HTTP in a browser, from composeResources/ beside the page, and the test bundle's
// copy of them sits in the package's kotlin/ folder, which Karma serves under /base/ only when told to. A module with no
// Compose resources has no such folder and gets nothing.
const composeResources = require("path").resolve(config.basePath, "kotlin/composeResources");
if (require("fs").existsSync(composeResources)) {
    config.files.push({ pattern: composeResources + "/**/*", included: false, served: true, watched: false, nocache: true });
    config.proxies = Object.assign({}, config.proxies, { "/composeResources/": "/base/kotlin/composeResources/" });
}
