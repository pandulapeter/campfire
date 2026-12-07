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
 * The functions [PAGE_SNAPSHOT_SCRIPT] writes a run of stacked chunks again with (its KDoc says when), declared inside it
 * (so hoisted) and kept apart only for the size of the file; `stackedRunText` takes what it shares with the script's
 * other steps as `run`.
 */
internal const val PAGE_STACKED_RUNS_SCRIPT = """
    // The run a stacked chord stands in: its highest ancestor no taller than the chord and its chunk (with room to
    // spare), or a row of flex items each that short, which may wrap into several visual lines.
    function rowOf(element, height) {
        const fits = (at) => at.getBoundingClientRect().height <= height * 1.5;
        const isRun = (at) => {
            const style = getComputedStyle(at);
            if (!/flex/.test(style.display) || style.flexDirection.slice(0, 3) !== 'row') return false;
            for (let i = 0; i < at.children.length; i++) if (!fits(at.children[i])) return false;
            return true;
        };
        let row = element;
        for (let at = element.parentElement; at && at !== document.body && (fits(at) || isRun(at)); at = at.parentElement) row = at;
        return row;
    }

    // A run's text, its visual lines one under the other, or null where it is not one: a piece drawn neither beside
    // the last one (further left in a run read from the right) nor under it, or no visual line made of more than one
    // block (innerText already reads those whole). A run read from the right marks its lines so for the chord rows.
    // A chord's name the run draws above its line after the chunk it stands over (so not found as stacked) goes before
    // the character drawn under its middle, marked apart so the page model's marks, which cannot find it where the
    // page has it, leave it out.
    function stackedRunText(row, run) {
        const {block, chord, lateNodes, stackedChord, wholeBox, compact, stackedIn} = run;
        const rtl = getComputedStyle(row).direction === 'rtl';
        const walker = document.createTreeWalker(row, NodeFilter.SHOW_TEXT);
        let text = '';
        let pending = '';
        let line = null;
        let blocks = [];
        let joined = false;
        let pieces = [];
        let lastChord = null;
        const late = (name, middle) => {
            const range = document.createRange();
            for (let p = pieces.length - 1; p >= 0; p--) {
                const data = pieces[p].node.data;
                for (let at = 0; at < data.length; at++) {
                    range.setStart(pieces[p].node, at);
                    range.setEnd(pieces[p].node, at + 1);
                    const box = range.getBoundingClientRect();
                    if (!box.width || middle < box.left || middle > box.right) continue;
                    const index = pieces[p].start + data.slice(0, at).replace(/\s+/g, ' ').trimStart().length;
                    const marker = '\uE005' + name + '\uE001';
                    text = text.slice(0, index) + marker + text.slice(index);
                    for (let q = p + 1; q < pieces.length; q++) pieces[q].start += marker.length;
                    return true;
                }
            }
            return false;
        };
        for (let node = walker.nextNode(); node; node = walker.nextNode()) {
            const parent = node.parentElement;
            if (!parent || parent.closest('script, style, noscript, template')) continue;
            const chordOver = stackedIn(parent, row);
            if (chordOver) {
                // A chord's name set in items of its own innerText reads an item a line, whatever the chunks.
                if (chordOver !== lastChord) pending += '\uE000' + compact(chordOver.textContent) + '\uE001';
                if (chordOver.childElementCount) joined = true;
                lastChord = chordOver;
                continue;
            }
            const range = document.createRange();
            range.selectNodeContents(node);
            const box = range.getBoundingClientRect();
            if (!box.height || !box.width) continue;
            const style = getComputedStyle(parent);
            let piece = node.textContent.replace(/\s+/g, ' ');
            if (style.textTransform === 'uppercase') piece = piece.toUpperCase();
            if (style.textTransform === 'lowercase') piece = piece.toLowerCase();
            const blank = !piece.trim();
            if (!blank && range.getClientRects().length !== 1) return null;
            const name = piece.trim();
            const match = line && box.bottom <= line.top + 2 && name.length <= 12 && chord.exec(name);
            // A chord whose name is set in items of its own, drawn above the line after the chunk it stands over, or over no
            // chunk (a chord at the end of the line), goes there whole.
            const whole = line ? stackedChord(parent) : parent;
            if (whole !== parent && whole === lastChord) { lateNodes.add(node); continue; }
            const over = whole !== parent && wholeBox(whole);
            if (over && (over.top + over.bottom) / 2 <= line.top) {
                if (!late(compact(whole.textContent), (over.left + over.right) / 2)) pending += '\uE005' + compact(whole.textContent) + '\uE001';
                lateNodes.add(node);
                lastChord = whole;
                joined = true;
                continue;
            }
            if (match && match[0] === name) {
                if (!late(name, (box.left + box.right) / 2)) pending += '\uE005' + name + '\uE001';
                lateNodes.add(node);
                continue;
            }
            let gap = false;
            const ahead = line && (rtl ? box.right <= line.left + 2 : box.left >= line.right - 2);
            if (ahead && Math.min(line.bottom, box.bottom) - Math.max(line.top, box.top) >= Math.min(line.bottom - line.top, box.height) / 2) {
                gap = (rtl ? line.left - box.right : box.left - line.right) > (parseFloat(style.fontSize) || 16) * 0.2;
                line.left = box.left;
                line.right = box.right;
            } else if (!line || box.top >= line.bottom - 2) {
                // A blank piece starting a line draws nothing there, and the piece after it may be drawn to its left.
                if (blank && !pending) continue;
                if (text.length && text.slice(-1) !== '\n') text += '\n';
                line = {top: box.top, bottom: box.bottom, left: box.left, right: box.right};
                blocks = [];
                pieces = [];
            } else if (blank) continue; else return null;
            // Inside a visual line, a space a gap or the piece's own whitespace draws, never two, and the chords standing
            // over the piece just before its first character.
            const open = text.length && text.slice(-1) !== '\n' && text.slice(-1) !== ' ';
            const owner = block(parent);
            if (blank) {
                // A blank chunk under a chord is a place in a row of chords alone.
                if (pending && blocks.indexOf(owner) < 0) blocks.push(owner);
                if (blocks.length > 1) joined = true;
                text += (open ? ' ' : '') + (pending ? pending + ' ' : '');
                pending = '';
                continue;
            }
            text += (open && (gap || piece[0] === ' ') ? ' ' : '') + pending;
            pieces.push({node: node, start: text.length});
            text += piece.trimStart();
            pending = '';
            if (blocks.indexOf(owner) < 0) blocks.push(owner);
            if (blocks.length > 1) joined = true;
        }
        if (!joined) return null;
        const written = (text + pending).replace(/ +(?=\n|$)/g, '');
        return rtl ? written.split('\n').map((line) => line + '\uE004').join('\n') : written;
    }
"""
