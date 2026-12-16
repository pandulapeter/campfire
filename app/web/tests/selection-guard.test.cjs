/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */


// The page's guard around Selection.setBaseAndExtent, run with `node --test app/web/tests/selection-guard.test.cjs` as
// it is shipped: index.html's campfire-selection-guard script over a stand-in for the browser's selection.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const page = fs.readFileSync(path.join(__dirname, '../src/wasmJsMain/resources/index.html'), 'utf8');
const guardScript = page.match(/<script id="campfire-selection-guard"[^>]*>([\s\S]*?)<\/script>/)[1];

const TEXT_NODE = 3;
const ELEMENT_NODE = 1;

/** A Selection whose setBaseAndExtent throws as the browser's does, past a node's end, and keeps what it was given. */
function guardedSelection() {
    function Selection() {}
    Selection.prototype.setBaseAndExtent = function (anchorNode, anchorOffset, focusNode, focusOffset) {
        [[anchorNode, anchorOffset], [focusNode, focusOffset]].forEach(([node, offset]) => {
            const length = node.nodeType === TEXT_NODE ? node.length : node.childNodes.length;
            if (offset > length) throw new Error(`The offset ${offset} is larger than the node's length (${length}).`);
        });
        this.set = [anchorOffset, focusOffset];
    };
    vm.runInContext(guardScript, vm.createContext({ window: { Selection, Node: { TEXT_NODE } }, Math }));
    return new Selection();
}

const text = length => ({ nodeType: TEXT_NODE, length });

test('a selection within the node is set as it is', () => {
    const selection = guardedSelection();
    selection.setBaseAndExtent(text(73), 12, text(73), 73);
    assert.deepEqual(selection.set, [12, 73]);
});

test('a selection past the end of a node split by the browser ends at its end instead of throwing', () => {
    const selection = guardedSelection();
    const node = text(73);
    selection.setBaseAndExtent(node, 108, node, 16908);
    assert.deepEqual(selection.set, [73, 73]);
});

test('an element is measured by its children', () => {
    const selection = guardedSelection();
    const element = { nodeType: ELEMENT_NODE, childNodes: [] };
    selection.setBaseAndExtent(element, 0, element, 3);
    assert.deepEqual(selection.set, [0, 0]);
});
