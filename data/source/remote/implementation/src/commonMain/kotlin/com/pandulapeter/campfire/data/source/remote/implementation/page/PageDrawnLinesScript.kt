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
 * The functions [PAGE_SNAPSHOT_SCRIPT] reads a page's right-to-left chord sheets with, declared inside it (so hoisted)
 * and kept apart only for the size of the file. They write a sheet the way `:libs:chord-sheet` reads a right-to-left
 * plain text (`ChordSheetPlainText`): every line as a right-to-left display shows it, flush right, a chord row one
 * left-to-right run whose spaces before it stand at its right, and a chord row over a lyric as `ChordSheetHtmlRightToLeft`
 * writes one, each chord hanging from the right edge of the right-to-left letter it is sung on.
 *
 * `drawnRegions` finds the parts of a page whose lines `innerText` cannot give as they are drawn, and reads them again
 * from where each character is drawn:
 * - **A preformatted block (`white-space: pre`) set flush right in a left-to-right paragraph, inside a right-to-left one
 *   or holding right-to-left letters** (a chord row of a line of its own has none). Each of its lines is drawn left to
 *   right from the right edge, so its spaces at the end stand at the right and a colon after a Hebrew label at its left:
 *   a right-to-left display shows the same characters elsewhere. A block that wraps its lines (`pre-wrap`) hangs the
 *   spaces at their ends past its edge, so it is not one.
 *
 *   Where its font is proportional, a chord row right over a right-to-left lyric (the block's next line, or the next
 *   block) is spaced again by where its chords are drawn, or by the ticks the lyric draws, one at each chord change
 *   (`chordRowOver`); only its spaces change, so the page model reads the same characters on the same lines. A row of chords' names is written from the left, the rest as drawn.
 * - **A grid of characters, one in a box, a chord's letter stacked over the lyric's** (the highest element all of whose
 *   texts are one character each, any invisible direction marks around it aside, `innerText` reading it a character a
 *   line, at least a third of its characters drawn straight under the one before, and some row holding two), or one row
 *   of characters drawn touching, as chords with no lyric under them are. Its rows are read as drawn, in whichever order
 *   the boxes are laid out (a row-reversed flex row draws them against the order they are read in), and a row of no
 *   character is left out. A chord's name or quality set in a box of its own counts as one character, and a text not
 *   drawn (a fingering shown on hover) as none.
 * - **The same grid whose chords stand only over the letters they are sung on** (pisnicky.cz; read from the left only):
 *   two or more chords' names drawn over a row holding a word that is no chord's name (a lyric, not a fretboard's notes).
 *   Its rows are written with a space where a gap is drawn (a word's space being no character), each chord row with its
 *   chords at the columns of the letters drawn under their starts.
 *
 * A part that comes out as `innerText` reads it (its lines' ends aside) is left to it, and keeps the marks its nodes give.
 *
 * A region holding right-to-left letters is written as a right-to-left display would draw it the same: its characters
 * from the right, each left-to-right run (a chord's name, a number) turned back to its own order, and a bracket
 * mirrored where one display draws it mirrored and the other not. Any other region is written from the left. `directions`
 * takes which of the two each is, one left to `innerText` for reading the same included, since the import has to lay its
 * lines out in the same display (a flush right `pre`'s own direction says the other).
 */
internal const val PAGE_DRAWN_LINES_SCRIPT = """
    function isRightToLeftLetter(character) {
        return /[\u0590-\u08FF\uFB1D-\uFDFF\uFE70-\uFEFC]/.test(character) && /\p{L}/u.test(character);
    }

    // BidiOrder's classes and levels (:libs:chordpro), which the import draws a right-to-left sheet by.
    function bidiClass(unit) {
        let digit = false;
        for (const character of unit) {
            if (isRightToLeftLetter(character)) return 2;
            if (/\p{L}/u.test(character)) return 1;
            if (/\p{Nd}/u.test(character)) digit = true;
        }
        return digit ? 3 : 0;
    }

    function bidiLevels(units, rtl) {
        const classes = units.map(bidiClass);
        const nearest = (index, step, fallback, wanted) => {
            for (let at = index + step; at >= 0 && at < classes.length; at += step) if (wanted(classes[at])) return classes[at];
            return fallback;
        };
        if (!rtl) for (let index = 0; index < classes.length; index++) {
            if (classes[index] !== 3) continue;
            const strong = (k) => k === 1 || k === 2;
            classes[index] = nearest(index, -1, 1, strong) === 2 && nearest(index, 1, 1, strong) === 2 ? 4 : 1;
        }
        const base = rtl ? 2 : 1;
        return classes.map((k, index) => {
            if (k === 2) return 1;
            if (k === 1 || k === 3) return rtl ? 2 : 0;
            if (k === 4) return 2;
            const before = nearest(index, -1, base, (other) => other !== 0);
            const after = nearest(index, 1, base, (other) => other !== 0);
            if (rtl) return before !== 2 && after !== 2 && !(before === 3 && after === 3 && /\s/.test(units[index])) ? 2 : 1;
            return (before === 2 || before === 4) && (after === 2 || after === 4) ? 1 : 0;
        });
    }

    function drawnOrder(levels) {
        const order = levels.map((level, index) => index);
        for (let level = Math.max(0, ...levels); level >= 1; level--) {
            for (let index = 0; index < order.length;) {
                if (levels[order[index]] < level) { index++; continue; }
                let end = index;
                while (end < order.length && levels[order[end]] >= level) end++;
                const run = order.slice(index, end).reverse();
                for (let at = 0; at < run.length; at++) order[index + at] = run[at];
                index = end;
            }
        }
        return order;
    }

    function mirrored(character) {
        const pairs = {'(': ')', ')': '(', '[': ']', ']': '[', '{': '}', '}': '{', '<': '>', '>': '<', '\u00AB': '\u00BB', '\u00BB': '\u00AB'};
        return pairs[character[0]] ? pairs[character[0]] + character.slice(1) : character;
    }

    // A line drawn from the right, as the characters a right-to-left display draws the same: read from the right, each run it
    // would draw left to right turned back, a bracket mirrored where only one of the two draws it so.
    function rightToLeftLine(drawn) {
        const levels = bidiLevels(drawn.map((unit) => unit.text), true);
        const order = [];
        for (let index = 0; index < drawn.length;) {
            let end = index + 1;
            if (levels[index] >= 2) while (end < drawn.length && levels[end] >= 2) end++;
            for (let at = end - 1; at >= index; at--) order.push(levels[index] >= 2 ? at : index + end - 1 - at);
            index = end;
        }
        // Each character's place in the line written, past the invisible marks set before it.
        let line = '';
        for (const index of order) {
            const unit = drawn[index];
            unit.at = line.length + unit.text.search(/\P{Cf}|$/u);
            line += unit.odd !== (levels[index] % 2 === 1) ? mirrored(unit.text) : unit.text;
        }
        return line;
    }

    function drawnRegions(body, directions) {
        const isInline = (element) => { const display = getComputedStyle(element).display; return display.startsWith('inline') || display === 'contents'; };
        const blockOf = (element) => { while (element.parentElement && isInline(element)) element = element.parentElement; return element; };
        const characters = (text) => text.match(/\p{Cf}*[^\p{Cf}][\p{M}\p{Cf}]*|\p{Cf}+/gu) || [];
        // A chord's name, or the quality set apart from its root (Emi as E, then mi), is one box over a letter: such a
        // text is no line of a text of its own.
        const isChordPiece = (text) => /^(?:[A-H](?:#|b|\u266F|\u266D|is|es)?|(?=maj|min|mi|dim|aug|sus|add|m))(?:maj|min|mi|dim|aug|sus|add|m|M|\+|\u00B0|\u00F8|\d|\(|\)|\/|[A-H]|#|b|\u266F|\u266D)*$/.test(text) && text.length <= 12;
        const regions = [];
        const multi = new Set();
        const single = [];
        const looked = new Set();
        const walker = document.createTreeWalker(body, NodeFilter.SHOW_TEXT);
        for (let node = walker.nextNode(); node; node = walker.nextNode()) {
            if (!node.parentElement || node.parentElement.closest('script, style, noscript, template, textarea') || /^[ \t\n\r\f]*$/.test(node.data)) continue;
            // A text not drawn (a chord's fingering shown only on hover) says nothing of how the rest is drawn.
            if (characters(node.data).length === 1 || isChordPiece(node.data.trim())) single.push(node);
            else if (!multi.has(node.parentElement) && node.parentElement.getClientRects().length) for (let at = node.parentElement; at && at !== body && !multi.has(at); at = at.parentElement) multi.add(at);
            const block = blockOf(node.parentElement);
            if (looked.has(block)) continue;
            looked.add(block);
            const style = getComputedStyle(block);
            if (style.whiteSpace !== 'pre' || style.direction !== 'ltr' || !/^(right|end|-webkit-right)$/.test(style.textAlign)) continue;
            const inside = block.parentElement && getComputedStyle(block.parentElement).direction === 'rtl';
            if (!inside && !/[\u0590-\u08FF\uFB1D-\uFDFF\uFE70-\uFEFC]/.test(block.textContent)) continue;
            if (Array.prototype.some.call(block.querySelectorAll('*'), (element) => !isInline(element))) continue;
            regions.push({element: block, preformatted: true, rtl: true});
        }
        const tops = new Map();
        for (const node of single) {
            let top = node.parentElement;
            while (top.parentElement && top.parentElement !== body && !multi.has(top.parentElement)) top = top.parentElement;
            if (top !== body && !multi.has(top)) tops.set(top, (tops.get(top) || 0) + 1);
        }
        tops.forEach((count, top) => {
            if (count < 4 || regions.some((region) => region.element.contains(top) || top.contains(region.element))) return;
            if (typeof top.innerText !== 'string' || top.innerText.split('\n').some((line) => characters(line.trim()).length > 1 && !isChordPiece(line.trim()))) return;
            regions.push({element: top, preformatted: false});
        });
        // A chord row and its lyric may each be a block of their own, so every row is read before any is written.
        const rows = [];
        for (const region of regions) {
            region.text = drawnText(region, blockOf, characters, isChordPiece);
            for (const row of region.rows || []) rows.push(row);
        }
        rows.forEach((row, index) => { if (index + 1 < rows.length) row.text = chordRowOver(row, rows[index + 1], isChordPiece); });
        const written = [];
        for (const region of regions) {
            const text = region.rows ? region.rows.map((row) => row.text).join('\n') : region.text;
            if (region.rtl !== undefined || text !== null) directions.set(region.element, region.rtl ? 1 : 0);
            if (text !== null && !(region.rows && text === trimmedInnerText(region.element))) written.push({element: region.element, text: text});
        }
        return written;
    }

    function trimmedInnerText(element) {
        return element.innerText.replace(/[ \t\u00A0]+(?=\n|$)/g, '');
    }

    // A chord row drawn right over a right-to-left lyric, written as a right-to-left display shows it with each chord at the
    // column of the letter drawn under its right edge (a Latin one's under its left), since a proportional font's spaces are
    // no letter wide and its columns say nothing of where a chord stands. A row whose letters and spaces, and the lyric's
    // spaces, all share one advance was typed in columns and keeps them, whatever font draws the lyric's letters.
    function chordRowOver(row, lyric, isChordPiece) {
        if (!row.drawn || !lyric.drawn || !lyric.drawn.some((unit) => isRightToLeftLetter(unit.text))) return row.text;
        const chords = [];
        row.drawn.forEach((unit, index) => {
            if (!unit.text.trim()) return;
            if (!index || !row.drawn[index - 1].text.trim()) chords.push({name: '', left: unit.left, right: unit.right});
            const chord = chords[chords.length - 1];
            chord.name = unit.text + chord.name;
            chord.left = unit.left;
        });
        // Placing a chord looks at every one placed before it; a row past any song's keeps its spaces.
        if (!chords.length || chords.length > 200 || !chords.every((chord) => isChordPiece(chord.name) && /^[A-H]/.test(chord.name))) return row.text;
        const first = row.drawn[0];
        const start = lyric.drawn[0];
        const height = first.bottom - first.top;
        if ((first.top + first.bottom) / 2 >= start.top || start.top - first.bottom >= height || first.right - start.right >= height) return row.text;
        // A lyric drawing a tick at every chord change says where each chord stands better than its name's edge, which a
        // page sets a letter or so early: the ticks and the chords are paired by where they are drawn, both from the right,
        // and each chord is sung on the letter read after its tick. Ticks of another count say nothing of which is whose.
        if (lyric.ticks.length === chords.length) {
            lyric.ticks.slice().sort((a, b) => b.x - a.x).forEach((tick, index) => { chords[index].at = tick.unit ? tick.unit.at : lyric.text.length; });
            return flushRightChordRow(rightToLeftRows(lyric.text, chords)[0]);
        }
        const advances = row.drawn.concat(lyric.drawn.filter((unit) => !unit.text.trim())).map((unit) => unit.right - unit.left);
        const widest = advances.reduce((most, advance) => Math.max(most, advance), 0);
        if (advances.every((advance) => widest - advance <= widest * 0.05)) return row.text;
        const isLatin = (unit) => /[\p{L}\p{Nd}]/u.test(unit.text) && !isRightToLeftLetter(unit.text);
        // Both rows are walked from the right, so a long one is read once. A chord ending over the space before a word it
        // reaches over is that word's, and an edge a pixel past a letter's is rounding.
        let under = 0;
        for (const chord of chords) {
            while (under < lyric.drawn.length && lyric.drawn[under].left > chord.right - 1) under++;
            let index = under;
            while (index < lyric.drawn.length && !lyric.drawn[index].text.trim() && lyric.drawn[index].left > chord.left) index++;
            if (index < lyric.drawn.length && isLatin(lyric.drawn[index])) {
                for (let at = index; at < lyric.drawn.length && isLatin(lyric.drawn[at]) && lyric.drawn[at].right > chord.left + 1; at++) index = at;
            }
            chord.at = index < lyric.drawn.length ? lyric.drawn[index].at : lyric.text.length;
        }
        return flushRightChordRow(rightToLeftRows(lyric.text, chords)[0]);
    }

    // A chord row drawn as [row] shows from the left, written as ChordSheetPlainText reads one: a single left-to-right run,
    // whatever signs it ends in (a right-to-left line would draw the last sharp of `C   F#` apart, before the C), the
    // spaces and tabs at its right before it.
    function flushRightChordRow(row) {
        return Array.from(row.slice(row.trimEnd().length)).reverse().join('') + row.trim();
    }

    function drawnText(region, blockOf, characters, isChordPiece) {
        const units = [];
        // An empty element drawing something of its own (a line between two letters) is a tick, kept with the index of the
        // character read after it.
        const ticks = [];
        const isTick = (element) => !element.firstChild && element.getClientRects().length && ['::before', '::after'].some((pseudo) => !/^(none|normal)$/.test(getComputedStyle(element, pseudo).content));
        const walker = document.createTreeWalker(region.element, region.preformatted ? NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT : NodeFilter.SHOW_TEXT);
        for (let node = walker.nextNode(); node; node = walker.nextNode()) {
            if (node.nodeType === Node.ELEMENT_NODE) {
                if (isTick(node)) { const box = node.getBoundingClientRect(); ticks.push({x: (box.left + box.right) / 2, index: units.length}); }
                continue;
            }
            if (!node.parentElement || node.parentElement.closest('script, style, noscript, template, textarea')) continue;
            const block = blockOf(node.parentElement);
            let offset = 0;
            for (const character of characters(node.data)) {
                const start = offset;
                offset += character.length;
                if (character === '\n') { if (region.preformatted) units.push(null); continue; }
                measured.setStart(node, start);
                measured.setEnd(node, offset);
                const box = measured.getClientRects().length ? measured.getBoundingClientRect() : null;
                if (!box || !box.height || !box.width) continue;
                // A character held in an embedding or override of its own is drawn by that one's direction, and written without it.
                const held = /^[\u202A-\u202E\u2066-\u2068][\s\S]*[\u202C\u2069]$/.test(character);
                units.push({text: held ? character.replace(/[\u202A-\u202E\u2066-\u2069]/g, '') : character, held: held ? /^[\u202B\u202E\u2067]/.test(character) : null, left: box.left, right: box.right, top: box.top, bottom: box.bottom, block: block});
            }
        }
        // Each character's level in the paragraph it is drawn in (a line of the block, or a box of its own), which says
        // whether it was drawn mirrored.
        for (let index = 0; index < units.length;) {
            if (!units[index]) { index++; continue; }
            let end = index + 1;
            while (end < units.length && units[end] && units[end].block === units[index].block) end++;
            const paragraph = units.slice(index, end);
            const levels = bidiLevels(paragraph.map((unit) => unit.text), getComputedStyle(units[index].block).direction === 'rtl');
            paragraph.forEach((unit, at) => { unit.odd = unit.held === null ? levels[at] % 2 === 1 : unit.held; });
            index = end;
        }
        const rtl = region.rtl || units.some((unit) => unit && bidiClass(unit.text) === 2);
        const lines = [];
        if (region.preformatted) {
            // A tick stands on the next letter of its line, past any spaces; at the line's end, on none.
            const all = units.concat([null]);
            let line = [];
            line.ticks = [];
            let tick = 0;
            for (let index = 0; index < all.length; index++) {
                for (; tick < ticks.length && ticks[tick].index === index; tick++) {
                    let at = index;
                    while (all[at] && !all[at].text.trim()) at++;
                    line.ticks.push({x: ticks[tick].x, unit: all[at]});
                }
                if (all[index]) { line.push(all[index]); continue; }
                lines.push(line);
                line = [];
                line.ticks = [];
            }
        } else {
            let stacked = 0;
            for (let index = 1; index < units.length; index++) {
                const above = units[index - 1];
                const unit = units[index];
                if (unit.top >= above.bottom - 2 && Math.min(unit.right, above.right) - Math.max(unit.left, above.left) >= Math.min(unit.right - unit.left, above.right - above.left) / 2) stacked++;
            }
            // A row of chords with no lyric under it stacks nothing, but draws its characters touching.
            const isRow = units.every((unit, index) => !index || (Math.abs(unit.top - units[index - 1].top) <= 1 && Math.min(Math.abs(unit.left - units[index - 1].right), Math.abs(unit.right - units[index - 1].left)) <= 1));
            if (stacked * 3 < units.length && !isRow) return rtl ? null : sparseGridText(units, isChordPiece);
            const sorted = units.slice().sort((a, b) => a.top + a.bottom - b.top - b.bottom);
            for (const unit of sorted) {
                const last = lines.length ? lines[lines.length - 1] : null;
                const middle = (unit.top + unit.bottom) / 2;
                if (last && middle >= last.top && middle <= last.bottom) last.push(unit);
                else { const line = [unit]; line.top = unit.top; line.bottom = unit.bottom; lines.push(line); }
            }
        }
        const written = lines.map((line) => {
            if (!line.length) return '';
            const wrapped = line.some((unit) => unit.top >= line[0].bottom - 2 || unit.bottom <= line[0].top + 2);
            if (wrapped) return line.map((unit) => unit.text).join('').trimEnd();
            const drawn = line.drawn = line.slice().sort((a, b) => (rtl ? b.left + b.right - a.left - a.right : a.left + a.right - b.left - b.right));
            if (region.preformatted) {
                const row = drawn.map((unit) => unit.text).reverse().join('');
                const words = row.trim().split(/\s+/);
                if (words.every((word) => isChordPiece(word) && /^[A-H]/.test(word))) return flushRightChordRow(row);
            }
            return (rtl ? rightToLeftLine(drawn) : drawn.map((unit) => unit.text).join('')).trimEnd();
        });
        if (region.preformatted) {
            region.rows = written.map((text, index) => ({text: text, drawn: lines[index].drawn, ticks: lines[index].ticks}));
            return null;
        }
        if (!lines.some((line) => line.length > 1)) return null;
        region.rtl = rtl;
        const text = written.filter((line) => line.trim()).join('\n');
        return text === trimmedInnerText(region.element) ? null : text;
    }

    // A grid of characters, one in a box, whose chords stand only over the letters they are sung on: its rows apart, a
    // space where a gap is drawn between two boxes (a word's space is drawn as no character), and a row of chords' names
    // drawn over the next row, a lyric (a word in it no chord's name), written as a chord row over it, each chord at the
    // column of the letter under its start. None where fewer than two chords stand over a lyric, so a grid of anything
    // else (a fretboard's notes, a chord's diagram) is left as it was.
    function sparseGridText(units, isChordPiece) {
        const lines = [];
        for (const unit of units.slice().sort((a, b) => a.top + a.bottom - b.top - b.bottom)) {
            const last = lines.length ? lines[lines.length - 1] : null;
            const middle = (unit.top + unit.bottom) / 2;
            if (last && middle >= last.top && middle <= last.bottom) last.units.push(unit);
            else lines.push({top: unit.top, bottom: unit.bottom, units: [unit]});
        }
        // A word is a run of boxes drawn touching in the order they are read, so a chord's name drawn over the next one's
        // stays whole; the words are then written from the left.
        units.forEach((unit, index) => { unit.index = index; });
        for (const line of lines) {
            line.units = line.units.filter((unit) => unit.text.trim()).sort((a, b) => a.index - b.index);
            line.words = [];
            line.units.forEach((unit, index) => {
                const before = line.units[index - 1];
                if (!before || unit.left < before.left || unit.left - before.right > (unit.bottom - unit.top) * 0.25) line.words.push({units: [], left: unit.left});
                line.words[line.words.length - 1].units.push(unit);
            });
            line.words.sort((a, b) => a.left - b.left);
            line.text = '';
            let column = 0;
            line.words.forEach((word, index) => {
                if (index) { line.text += ' '; column++; }
                word.text = word.units.map((unit) => unit.text).join('');
                for (const unit of word.units) { unit.column = column; column += clusterWidth(unit.text); }
                line.text += word.text;
            });
        }
        let chords = 0;
        const written = [];
        lines.forEach((line, index) => {
            const next = lines[index + 1];
            const isChordRow = next && line.bottom - line.top > 0 && (line.top + line.bottom) / 2 < next.top && next.top - line.bottom < line.bottom - line.top &&
                line.words.every((word) => isChordPiece(word.text) && /^[A-H]/.test(word.text)) && next.words.some((word) => /\p{L}/u.test(word.text) && !isChordPiece(word.text));
            if (!isChordRow) { written.push(line.text); return; }
            let row = '';
            for (const word of line.words) {
                let under = null;
                for (const unit of next.units) if (unit.left <= word.left + 1) under = unit;
                const column = under ? under.column + (word.left > under.right ? 1 : 0) : 0;
                row = row.padEnd(row.length && row.length >= column ? row.length + 1 : column) + word.text;
                chords++;
            }
            written.push(row);
        });
        return chords < 2 ? null : written.filter((line) => line).join('\n');
    }

    // A lyric read from the right and the chords standing over it, each at the index of the character it is sung on, as
    // ChordSheetHtmlRightToLeft writes them: a chord row as wide as the lyric, which is padded to one column more than
    // either needs, each chord ending at the right edge of its right-to-left letter (starting at a Latin one's left),
    // moved left past a chord it would touch, and the chords after the lyric's end standing further left.
    function rightToLeftRows(text, chords) {
        const lyric = text.replace(/\u00A0/g, ' ').trimEnd();
        if (!chords.length) return [lyric];
        if (!lyric.trim()) return [chords.map((chord) => chord.name).join(' ')];
        // A unit is a grapheme cluster, its columns as the other readers count them (clusterWidth), or one whitespace character.
        // ChordSheetPlainText gives a joiner set before any letter a column too.
        const units = [];
        const unitOf = [];
        let offset = 0;
        for (const cluster of clustersOf(lyric)) {
            if (/^\s+$/.test(cluster)) for (let at = 0; at < cluster.length; at++) { unitOf[offset++] = units.length; units.push(' '); }
            else { for (let at = 0; at < cluster.length; at++) unitOf[offset++] = units.length; units.push(cluster); }
        }
        const widths = units.map((unit) => (unit === ' ' ? 1 : clusterWidth(unit) || 1));
        const total = widths.reduce((sum, width) => sum + width, 0);
        const column = [];
        let drawnColumn = -total;
        for (const unit of drawnOrder(bidiLevels(units, true))) { column[unit] = drawnColumn; drawnColumn += widths[unit]; }
        const placed = [];
        const past = [];
        for (const chord of chords) {
            if (chord.at >= lyric.length) { past.push(chord.name); continue; }
            const unit = unitOf[chord.at];
            const latin = /[\p{L}\p{Nd}]/u.test(units[unit][0]) && !isRightToLeftLetter(units[unit][0]);
            let start = latin ? column[unit] : column[unit] + widths[unit] - chord.name.length;
            for (;;) {
                const overlapped = placed.filter((other) => start < other.start + other.name.length + 1 && other.start < start + chord.name.length + 1);
                if (!overlapped.length) break;
                start = Math.min(...overlapped.map((other) => other.start)) - 1 - chord.name.length;
            }
            placed.push({start: start, name: chord.name});
        }
        let end = Math.min(-total, ...placed.map((chord) => chord.start)) - 3 + 1;
        for (const name of past) {
            placed.push({start: end - name.length, name: name});
            end -= name.length + 1;
        }
        const width = Math.max(total, ...placed.map((chord) => -chord.start)) + 1;
        const row = new Array(width).fill(' ');
        for (const chord of placed) for (let index = 0; index < chord.name.length; index++) row[width + chord.start + index] = chord.name[index];
        return [row.join(''), lyric + ' '.repeat(width - total)];
    }
"""
