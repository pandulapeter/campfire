/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Where the page stands under a phone's keyboard, run with `node --test app/web/tests/keyboard-scroll.test.cjs` as it is
// shipped: index.html's campfire-keyboard-scroll script over a stand-in for the browser's window.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const page = fs.readFileSync(path.join(__dirname, '../src/wasmJsMain/resources/index.html'), 'utf8');
const script = page.match(/<script id="campfire-keyboard-scroll"[^>]*>([\s\S]*?)<\/script>/)[1];

/** A phone's page, upright and without its keyboard, running the script. */
function phone() {
    const listeners = {};
    const documentElement = { clientWidth: 375, clientHeight: 549 };
    const window = {
        document: { documentElement },
        scrollY: 0,
        scrollTo: (x, y) => { window.scrollY = y; },
        visualViewport: { scale: 1, addEventListener: (type, listener) => { listeners[type] = listener; } },
        addEventListener: (type, listener) => { listeners[type] = listener; },
    };
    vm.runInContext(script, vm.createContext({ window }));
    return {
        scrollBy: distance => { window.scrollY += distance; listeners.scroll(); },
        resize: (clientWidth, clientHeight) => { Object.assign(documentElement, { clientWidth, clientHeight }); listeners.resize(); },
        magnify: scale => { window.visualViewport.scale = scale; },
        scrolled: () => window.scrollY,
    };
}

test('a page scrolled to a field goes back to its top once the keyboard has shrunk it', () => {
    const page = phone();
    page.scrollBy(146);
    page.resize(375, 287);
    assert.equal(page.scrolled(), 0);
    page.scrollBy(98);
    assert.equal(page.scrolled(), 0);
});

test('a page the keyboard lies over stays scrolled to its field', () => {
    const page = phone();
    page.scrollBy(146);
    page.resize(375, 549);
    assert.equal(page.scrolled(), 146);
});

test('a page shrunk by the browser’s own bars stays where it is', () => {
    const page = phone();
    page.resize(375, 480);
    page.scrollBy(20);
    assert.equal(page.scrolled(), 20);
});

test('a page turned sideways is not taken for one the keyboard shrank', () => {
    const page = phone();
    page.resize(667, 280);
    page.scrollBy(20);
    assert.equal(page.scrolled(), 20);
    page.resize(667, 110);
    assert.equal(page.scrolled(), 0);
});

test('a magnified page stays where it was moved', () => {
    const page = phone();
    page.magnify(2);
    page.resize(375, 287);
    page.scrollBy(40);
    assert.equal(page.scrolled(), 40);
});
