/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The page's guard around Compose's own cache of the app's resources, run with
// `node --test app/web/tests/resource-cache.test.cjs` as it is shipped: index.html's campfire-resource-cache script over
// a stand-in for the browser's Cache Storage.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const page = fs.readFileSync(path.join(__dirname, '../src/wasmJsMain/resources/index.html'), 'utf8');
const script = page.match(/<script id="campfire-resource-cache"[^>]*>([\s\S]*?)<\/script>/)[1];

/** The page's caches once the script has run, each refusing every write as a full browser does where `isFull`. */
function guardedCaches(isFull) {
    const kept = [];
    const caches = {
        open(name) {
            assert.equal(this, caches);
            return Promise.resolve({
                put(key) {
                    if (isFull) return Promise.reject(Object.assign(new Error('full'), { name: 'QuotaExceededError' }));
                    kept.push(`${name}/${key}`);
                    return Promise.resolve();
                },
            });
        },
    };
    vm.runInContext(script, vm.createContext({ window: { caches }, console: { warn() {} } }));
    return { caches, kept };
}

test('a resource that finds no room to be kept is loaded all the same', async () => {
    const cache = await guardedCaches(true).caches.open('compose_web_resources_cache');
    await cache.put('strings');
});

test('a resource is kept where there is room', async () => {
    const { caches, kept } = guardedCaches(false);
    await (await caches.open('compose_web_resources_cache')).put('strings');
    assert.deepEqual(kept, ['compose_web_resources_cache/strings']);
});

test('the kept app hears of a file it could not keep', async () => {
    const cache = await guardedCaches(true).caches.open('campfire-web-app');
    await assert.rejects(cache.put('campfire.js'), { name: 'QuotaExceededError' });
});

test('a browser without Cache Storage is left as it is', () => {
    vm.runInContext(script, vm.createContext({ window: {} }));
});
