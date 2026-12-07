/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.page

/**
 * The functions [PAGE_SNAPSHOT_SCRIPT] makes the page's builtins the browser's own again with for the moment of the read,
 * declared inside it (so hoisted) and kept apart only for the size of the file.
 *
 * A page may still load a library that replaces them (Prototype.js: its `Array.prototype.filter` throws on a `NodeList`,
 * its `Array.from` drops the map function and reads a `Set` as empty, its `reduce` does not reduce, and the `toJSON` it
 * gives arrays and strings has `JSON.stringify` encode each twice), and the read runs in the page, on its builtins. Each
 * method of the builtins the script uses that is not the browser's is set to the one of a blank frame for the read
 * (a `toJSON` the browser has none of taken away) and put back after it; a page that replaces none makes no frame.
 */
internal const val PAGE_BUILTINS_SCRIPT = """
    function nativeBuiltins() {
        const replaced = [];
        const names = ['Array', 'Object', 'String', 'Number', 'Function', 'Set', 'Map', 'RegExp', 'Math', 'JSON'];
        const toText = Function.prototype.toString;
        const isNative = (value) => { try { return /\{\s*\[native code\]\s*\}\s*$/.test(toText.call(value)); } catch (unreadable) { return false; } };
        // Plain loops only until the builtins are the browser's again.
        const touched = [];
        for (let n = 0; n < names.length; n++) {
            for (const prototype of [false, true]) {
                const target = window[names[n]] && (prototype ? window[names[n]].prototype : window[names[n]]);
                if (!target) continue;
                const keys = Object.getOwnPropertyNames(target);
                for (let k = 0; k < keys.length; k++) {
                    const descriptor = Object.getOwnPropertyDescriptor(target, keys[k]);
                    if (descriptor && typeof descriptor.value === 'function' && !isNative(descriptor.value)) { touched.push({name: names[n], prototype: prototype}); break; }
                }
            }
        }
        if (!touched.length) return replaced;
        const frame = document.createElement('iframe');
        frame.style.setProperty('display', 'none', 'important');
        (document.body || document.documentElement).appendChild(frame);
        try {
            const own = frame.contentWindow;
            if (!own) return replaced;
            // The frame's own functions from here on: the page's are what is being replaced.
            const ownNames = own.Object.getOwnPropertyNames;
            const ownDescriptor = own.Object.getOwnPropertyDescriptor;
            const define = own.Object.defineProperty;
            for (let t = 0; t < touched.length; t++) {
                const name = touched[t].name;
                const target = touched[t].prototype ? window[name].prototype : window[name];
                const source = own[name] && (touched[t].prototype ? own[name].prototype : own[name]);
                if (!source) continue;
                for (const key of ownNames(target)) {
                    const descriptor = ownDescriptor(target, key);
                    if (!descriptor || typeof descriptor.value !== 'function' || isNative(descriptor.value) || !descriptor.configurable) continue;
                    const native = ownDescriptor(source, key);
                    if (native && typeof native.value !== 'function') continue;
                    if (!native && key !== 'toJSON') continue;
                    replaced.push({target: target, key: key, descriptor: descriptor});
                    if (native) define(target, key, native); else delete target[key];
                }
            }
        } catch (refused) {
            // A frame the page's policy keeps empty leaves the builtins as they are, those set already put back after the
            // read too.
        } finally {
            // Not remove(), which a library may replace on the page's elements (Prototype.js's, which throws).
            if (frame.parentNode) frame.parentNode.removeChild(frame);
        }
        return replaced;
    }

    function restoreBuiltins(replaced) {
        for (let i = replaced.length - 1; i >= 0; i--) Object.defineProperty(replaced[i].target, replaced[i].key, replaced[i].descriptor);
    }
"""
