/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */


// What the page tells Compose about an edit in its hidden text input, run with `node --test
// app/web/tests/text-input.test.cjs` as it is shipped: index.html's campfire-text-input script over stand-ins for the
// browser's window, events, and selection.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');

const page = fs.readFileSync(path.join(__dirname, '../src/wasmJsMain/resources/index.html'), 'utf8');
const script = page.match(/<script id="campfire-text-input"[^>]*>([\s\S]*?)<\/script>/)[1];

const TEXT_NODE = 3;
/** What the page's clock says, past every time a test stamps an event with. */
const NOW = 5000;
const composeInput = { classList: { contains: name => name === 'compose-backing-field' } };
const otherInput = { classList: { contains: () => false } };
const shadowHost = { classList: { contains: () => false } };

/** Compose's hidden element, or [input], with [text] and the caret at its end, and a page running the script over it. */
function browser(text, input = composeInput) {
    const listeners = {};
    const frameCallbacks = [];
    const textNode = data => ({ nodeType: TEXT_NODE, data, parentNode: input, appendData(more) { this.data += more; } });
    let node;
    let caret = null;
    function StaticRange(init) {
        Object.assign(this, init);
        this.collapsed = init.startOffset === init.endOffset;
    }
    function Selection() {}
    Selection.prototype.setBaseAndExtent = function (anchorNode, anchorOffset, focusNode, focusOffset) {
        caret = focusOffset;
    };
    const window = {
        Node: { TEXT_NODE },
        Selection,
        StaticRange,
        getSelection: () => new Selection(),
        performance: { now: () => NOW },
        requestAnimationFrame: callback => frameCallbacks.push(callback),
        addEventListener: (type, listener, capture) => {
            assert.equal(capture, true);
            listeners[type] = listener;
        },
    };
    vm.runInContext(script, vm.createContext({ window }));
    const select = (start, end) => new Selection().setBaseAndExtent(node, start, node, end);
    // Compose writes each text as a new node and then puts its caret into it.
    const write = value => {
        node = textNode(value);
        select(value.length, value.length);
    };
    write(text);
    // An event as the browser builds it: what it says comes from its prototype, as an InputEvent's and a KeyboardEvent's
    // do, and the window sees it as coming from the shadow root's host, with none of its ranges, which lie in the
    // shadow root.
    function dispatch(type, fields, range) {
        const { target = composeInput, ...own } = fields;
        let atWindow = false;
        const prototype = {
            ...own,
            getTargetRanges: () => range && !atWindow ? [new StaticRange({ startContainer: node, startOffset: range[0], endContainer: node, endOffset: range[1] })] : [],
        };
        const event = Object.create(prototype);
        Object.assign(event, {
            target: shadowHost,
            composedPath: () => [target, shadowHost],
            preventDefault: () => { event.prevented = true; },
        });
        atWindow = true;
        listeners[type](event);
        atWindow = false;
        return event;
    }
    const press = (key, fields) => dispatch('keydown', { key, code: '', isComposing: false, timeStamp: 1000, ...fields });
    return {
        select,
        write,
        /** The text the browser has in the element. */
        text: () => node.data,
        caret: () => caret,
        /** An edit made by the browser itself, which leaves [value] in the element and, where asked, a <br> after it. */
        edited: (value, hasBreak) => {
            node.data = value;
            const lineBreak = { nodeName: 'BR', previousSibling: node, remove: () => { input.lastChild = node; } };
            input.lastChild = hasBreak ? lineBreak : node;
            listeners.input({ composedPath: () => [input, shadowHost] });
            return input.lastChild === node;
        },
        /** A key pressed, and what Compose reads as its name. */
        key: (key, fields = {}) => press(key, fields).key,
        /** A key pressed, and the time Compose reads it was pressed at. */
        keyTime: (key, fields = {}) => press(key, fields).timeStamp,
        compositionEnd: timeStamp => listeners.compositionend({ timeStamp }),
        /** The frame Compose runs what it has collected in. */
        frame: () => frameCallbacks.splice(0).forEach(callback => callback()),
        keyUp: () => listeners.keyup({ target: shadowHost, composedPath: () => [composeInput, shadowHost] }),
        /** An edit the browser is about to make, and what Compose reads of it. */
        input: (inputType, range, fields = {}) => {
            const event = dispatch('beforeinput', { inputType, data: null, isComposing: false, ...fields }, range);
            const ranges = event.getTargetRanges();
            return {
                type: event.inputType,
                range: ranges.length ? [ranges[0].startOffset, ranges[0].endOffset] : null,
                ...(event.prevented ? { prevented: true } : {}),
            };
        },
    };
}

test('a letter typed is applied at Compose’s own caret', () => {
    const page = browser('one\n');
    assert.equal(page.key('t', { code: 'KeyT' }), 't');
    assert.deepEqual(page.input('insertText', [3, 3], { data: 't' }), { type: 'insertText', range: null });
});

test('a letter typed on an on-screen keyboard is applied at Compose’s own caret too', () => {
    const page = browser('one two');
    page.key('t');
    assert.deepEqual(page.input('insertText', [4, 4], { data: 't' }), { type: 'insertText', range: null });
});

test('a letter typed over a selection keeps the browser’s range', () => {
    const page = browser('ㅎ');
    page.key('호');
    assert.deepEqual(page.input('insertText', [0, 1], { data: '호' }), { type: 'insertText', range: [0, 1] });
});

test('Backspace of a keyboard goes to Compose as a key and its beforeinput carries no edit', () => {
    for (const [inputType, modifier] of [['deleteContentBackward', {}], ['deleteWordBackward', { altKey: true }], ['deleteSoftLineBackward', { metaKey: true }], ['deleteHardLineBackward', { metaKey: true }]]) {
        const page = browser('one\ntwo');
        assert.notEqual(page.key('Backspace', { code: 'Backspace', ...modifier }), 'Backspace');
        assert.deepEqual(page.input(inputType, [4, 7]), { type: inputType, range: null });
    }
});

test('Backspace of an on-screen keyboard is left to its beforeinput', () => {
    const page = browser('one two');
    assert.equal(page.key('Backspace'), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [6, 7]), { type: 'deleteContentBackward', range: [6, 7] });
});

test('a key being composed is left as it comes', () => {
    const page = browser('one');
    assert.equal(page.key('Backspace', { code: 'Backspace', isComposing: true }), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [2, 3], { isComposing: true }), { type: 'deleteContentBackward', range: [2, 3] });
    page.key('e', { code: 'KeyE', isComposing: true });
    assert.deepEqual(page.input('insertText', [1, 3], { data: 'e', isComposing: true }), { type: 'insertText', range: [1, 3] });
});

test('Backspace in the frame a composition ended in is left to its beforeinput', () => {
    const page = browser('日本');
    page.compositionEnd(1000);
    assert.equal(page.key('Backspace', { code: 'Backspace', timeStamp: 1010 }), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [1, 2]), { type: 'deleteContentBackward', range: [1, 2] });
    page.frame();
    assert.notEqual(page.key('Backspace', { code: 'Backspace', timeStamp: 1100 }), 'Backspace');
    assert.notEqual(page.key('Backspace', { code: 'Backspace', timeStamp: 0 }), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [0, 1]), { type: 'deleteContentBackward', range: null });
});

test('Backspace late in a long frame a composition ended in is left to its beforeinput', () => {
    const page = browser('日本');
    page.compositionEnd(1000);
    assert.equal(page.key('Backspace', { code: 'Backspace', timeStamp: 1150 }), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [1, 2]), { type: 'deleteContentBackward', range: [1, 2] });
});

test('Backspace pressed before a composition ended is left to its beforeinput in a later frame too', () => {
    const page = browser('日本');
    page.compositionEnd(1000);
    page.frame();
    assert.equal(page.key('Backspace', { code: 'Backspace', timeStamp: 850 }), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [1, 2]), { type: 'deleteContentBackward', range: [1, 2] });
});

test('a key is stamped with the time it is dispatched, after the letter typed before it', () => {
    const page = browser('one');
    assert.equal(page.keyTime('Enter', { code: 'Enter', timeStamp: 1100 }), NOW);
    assert.equal(page.keyTime('Enter', { code: 'Enter', timeStamp: 0 }), NOW);
    assert.equal(page.keyTime('Backspace', { code: 'Backspace', timeStamp: 1100 }), NOW);
});

test('a key that ended a composition keeps its own time', () => {
    const page = browser('日本');
    page.compositionEnd(1000);
    assert.equal(page.keyTime('Enter', { code: 'Enter', timeStamp: 900 }), 900);
    assert.equal(page.keyTime('Enter', { code: 'Enter', timeStamp: 1100 }), NOW);
});

test('a key of any other element keeps its own time', () => {
    const page = browser('one');
    assert.equal(page.keyTime('Enter', { code: 'Enter', timeStamp: 1100, target: otherInput }), 1100);
});

test('a suggestion with no key of its own keeps the browser’s range', () => {
    const page = browser('teh day');
    assert.deepEqual(page.input('insertText', [0, 3], { data: 'the' }), { type: 'insertText', range: [0, 3] });
});

test('a key released before its text arrives leaves that text the browser’s range', () => {
    const page = browser('one two');
    page.key('t', { code: 'KeyT' });
    page.keyUp();
    assert.deepEqual(page.input('insertText', [4, 4], { data: 't' }), { type: 'insertText', range: [4, 4] });
});

test('a key with other text than it typed keeps the browser’s range', () => {
    const page = browser('one ');
    page.key(' ', { code: 'Space' });
    assert.deepEqual(page.input('insertText', [3, 4], { data: '. ' }), { type: 'insertText', range: [3, 4] });
});

test('an edit in any other element is left alone', () => {
    const page = browser('one\n');
    assert.equal(page.key('Backspace', { code: 'Backspace', target: otherInput }), 'Backspace');
    assert.deepEqual(page.input('deleteContentBackward', [2, 3], { target: otherInput }), { type: 'deleteContentBackward', range: [2, 3] });
    page.key('t', { code: 'KeyT', target: otherInput });
    assert.deepEqual(page.input('insertText', [3, 3], { data: 't', target: otherInput }), { type: 'insertText', range: [3, 3] });
});

test('a text ending in a line break is given one more, so that its last line takes the browser’s caret', () => {
    const page = browser('one\n');
    assert.equal(page.text(), 'one\n\n');
    page.select(0, 4);
    page.select(4, 4);
    assert.equal(page.text(), 'one\n\n');
    page.write('one\n\n');
    assert.equal(page.text(), 'one\n\n\n');
    page.write('one\n\ntwo');
    assert.equal(page.text(), 'one\n\ntwo');
});

test('a last line emptied by the browser gets its line break back in place of the browser’s own', () => {
    const page = browser('one\n');
    assert.equal(page.edited('one\nか', false), true);
    assert.equal(page.text(), 'one\nか');
    assert.equal(page.edited('one\n', true), true);
    assert.equal(page.text(), 'one\n\n');
    assert.equal(page.caret(), 4);
    page.select(4, 4);
    assert.equal(page.text(), 'one\n\n');
});

test('a text in any other element is given no line break', () => {
    assert.equal(browser('one\n', { classList: { contains: () => false } }).text(), 'one\n');
});

test('text composed keeps the browser’s range', () => {
    const page = browser('one\n');
    assert.deepEqual(page.input('insertCompositionText', [4, 4], { data: 'に', isComposing: true }), { type: 'insertCompositionText', range: [4, 4] });
    assert.deepEqual(page.input('insertCompositionText', [4, 5], { data: 'にほ', isComposing: true }), { type: 'insertCompositionText', range: [4, 5] });
});
