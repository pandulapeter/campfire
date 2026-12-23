/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Which of a pen's moves the app hears of, run with `node --test app/web/tests/pen-hover.test.cjs` as it is shipped:
// index.html's campfire-pen-hover script over a stand-in for the browser's window.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const page = fs.readFileSync(path.join(__dirname, '../src/wasmJsMain/resources/index.html'), 'utf8');
const script = page.match(/<script id="campfire-pen-hover"[^>]*>([\s\S]*?)<\/script>/)[1];

/** Whether the app hears of a move of the pointer with the buttons pressed. */
function isHeard(pointerType, buttons) {
    let move;
    const window = { addEventListener: (type, listener, isCapturing) => { if (type === 'pointermove' && isCapturing) move = listener; } };
    vm.runInContext(script, vm.createContext({ window }));
    let isStopped = false;
    move({ pointerType, buttons, stopImmediatePropagation: () => { isStopped = true; } });
    return !isStopped;
}

test('a pen in the air is not heard, and one on the screen is', () => {
    assert.equal(isHeard('pen', 0), false);
    assert.equal(isHeard('pen', 1), true);
    assert.equal(isHeard('pen', 32), true);
});

test('a mouse is heard with no button pressed, and a finger always', () => {
    assert.equal(isHeard('mouse', 0), true);
    assert.equal(isHeard('touch', 1), true);
});
