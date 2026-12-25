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
 * The function [PAGE_SNAPSHOT_SCRIPT] works out its `marks` with, declared inside it (so hoisted) and kept apart only for
 * the size of the file.
 *
 * Beside the text, `marks` holds one object per line of it (split at `\n`), what the page model can learn of the line's
 * structure that `innerText` drops (`tools/page-model`, `lines.py`'s `features`): `{}` for a line with nothing
 * printed, `{unaligned: 1, covered}` for one under 90% of whose printed characters were found, else `link` (every
 * character inside a link, a button, or a form control), `newBlock` (its card differs from the previous printed line's),
 * `landmark` (inside `nav`, `header`, `footer`, `aside`, or `form`), `size` (its font size over the body's), `bold`,
 * `italic`, `monospace`, and `heading`. They are found by aligning, never by rebuilding the text: the visible text nodes
 * are walked in order and each one's words found, one after another, in `innerText` near where the last node ended,
 * and a line takes the marks of most of its characters. They are worked out on the text as read, a raised chord's
 * sentinels in it and counted as nothing, and a line written as a chord row over its words gives both its marks.
 *
 * A part of the page read again from where its characters are drawn ([PAGE_DRAWN_LINES_SCRIPT]) holds them in another
 * order than its nodes, so it is not aligned: every line of it takes the marks of its last text. A chord a run sets
 * before the character drawn under it, which the page has after its chunk (`\uE005`…`\uE001`), counts as nothing, and a
 * word it was set inside of is found around it.
 *
 * `rtl` says which side the import is to count the line's columns from, 1 for the right and 0 for the left. The page model
 * reads no direction, so it is no feature of `lines.py`'s. It is the way the script itself wrote the line, where it did:
 * `writtenDirections`' for a part read from its drawing, the right for a stacked run read from there (`\uE004`), and the
 * left for a line whose raised chords are written over words read from the left. Over words read from the right those
 * chords' columns are counted along the words from the row's left end, which neither display shows, so such a line has
 * no `rtl`. Any other line has the computed direction of its block, the closest one around all of its texts (a row of
 * chords each in an inline block of its own is the row's), and no `rtl` where its lines do not line up on the edge that
 * direction starts from: set against the other edge, centered, or in a direction taken from its own letters
 * (`dir="auto"`).
 */
internal const val PAGE_LINE_MARKS_SCRIPT = """
    function marksOf(body, text, skipped, regions, writtenDirections) {
        const CARD_TAGS = new Set(['ARTICLE', 'SECTION', 'ASIDE', 'NAV', 'HEADER', 'FOOTER', 'FORM', 'LI', 'MAIN', 'TABLE', 'DIALOG']);
        const LANDMARK = 'nav,header,footer,aside,form,[role=navigation],[role=banner],[role=contentinfo],[role=complementary],[role=search]';
        const LINK = 'a[href],button,[role=button],[role=link],summary,label';
        const MONO = 'pre,code,kbd,samp,tt';
        // A raised chord's sentinels are no character the reader sees: they neither count toward a line nor stand between
        // two words.
        const isGap = (character) => /[\s\uE000\uE001\uE004\uE006]/.test(character);
        const styles = new Map();
        const style = (element) => {
            let found = styles.get(element);
            if (!found) { found = getComputedStyle(element); styles.set(element, found); }
            return found;
        };
        const cards = new Map();
        let cardCount = 0;
        const isCard = (element) => {
            if (CARD_TAGS.has(element.tagName)) return true;
            const s = style(element);
            if (s.display.slice(0, 6) === 'inline' || s.display === 'contents') return false;
            const border = ['Top', 'Right', 'Bottom', 'Left'].some((side) => parseFloat(s['border' + side + 'Width']) > 0 && s['border' + side + 'Style'] !== 'none');
            const background = s.backgroundImage !== 'none' || !/rgba\(.*,\s*0\)$|transparent/.test(s.backgroundColor);
            return border || background || s.boxShadow !== 'none';
        };
        const cardOf = (element) => {
            element = element.closest('select') || element;
            const path = [];
            let card = 0;
            for (let at = element; at && at !== body && at !== document.documentElement; at = at.parentElement) {
                if (cards.has(at)) { card = cards.get(at); break; }
                path.push(at);
                if (isCard(at)) { card = ++cardCount; cards.set(at, card); path.pop(); break; }
            }
            path.forEach((at) => cards.set(at, card));
            return card;
        };
        const baseSize = parseFloat(style(body).fontSize) || 16;
        // Lowercased one character at a time, a character whose lowercase is longer (Turkish İ) kept as it is, so every
        // position in it is the same position in the text. Plain loops and slice() only: pages still load libraries that
        // replace builtins (Prototype.js's Array.from drops its map function, its startsWith ignores the position).
        const fold = (value) => {
            let folded = '';
            for (let i = 0; i < value.length; i++) {
                const l = value[i].toLowerCase();
                folded += l.length === 1 ? l : value[i];
            }
            return folded;
        };
        const lower = fold(text);
        const n = text.length;
        // How many printed characters come before each position, so the search window ignores whitespace.
        const printed = new Int32Array(n + 1);
        const late = new Uint8Array(n);
        for (let i = 0, inside = false; i < n; i++) {
            if (text[i] === '\uE005') inside = true;
            late[i] = inside ? 1 : 0;
            if (text[i] === '\uE001') inside = false;
        }
        for (let i = 0; i < n; i++) printed[i + 1] = printed[i] + (isGap(text[i]) || late[i] ? 0 : 1);
        // A word a late chord was set inside of is found around it.
        const hasLate = late.indexOf(1) >= 0;
        const find = (word, from) => (hasLate ? lower.indexOf(word[0], from) : lower.indexOf(word, from));
        const ends = (at, word) => {
            let i = at;
            for (let j = 0; j < word.length; j++, i++) {
                while (j && i < n && late[i]) i++;
                if (lower[i] !== word[j]) return -1;
            }
            return i;
        };
        // Per character of the text: -1 where no text node was aligned, else the index of the run of marks covering it.
        const owner = new Int32Array(n).fill(-1);
        const runs = [];
        const runOf = (element, control) => {
            const s = style(element);
            runs.push({
                element: element,
                link: control || element.closest(LINK) ? 1 : 0,
                landmark: element.closest(LANDMARK) ? 1 : 0,
                card: cardOf(element),
                size: (parseFloat(s.fontSize) || baseSize) / baseSize,
                bold: (parseInt(s.fontWeight, 10) || 400) >= 600 || element.closest('b,strong,th') ? 1 : 0,
                italic: s.fontStyle !== 'normal' || element.closest('i,em') ? 1 : 0,
                monospace: element.closest(MONO) || /mono|courier|consol|menlo/i.test(s.fontFamily) ? 1 : 0,
                heading: element.closest('h1,h2,h3,h4,h5,h6,[role=heading]') ? 1 : 0,
            });
            return runs.length - 1;
        };
        // The side a line's columns are counted from, 1 for the right, or null where the page does not say. The element is
        // the closest one around all of the line's texts.
        const directionOf = (element, line) => {
            if (line.includes('\uE004')) return 1;
            // A raised chord's column is counted along the words as they are read, whatever paragraph draws them: from the
            // left where they are read from there, and in neither display's columns where they are not.
            const letter = /[\uE000\uE005]/.test(line) && /\p{L}/u.exec(line.replace(/[\uE000\uE005][^\uE001]*\uE001/g, ''));
            if (letter) return isRightToLeftLetter(letter[0]) ? null : 0;
            for (let at = element; at; at = at.parentElement) if (writtenDirections.has(at)) return writtenDirections.get(at);
            let block = element;
            while (block !== body && /^(inline|contents)$/.test(style(block).display)) block = block.parentElement;
            const s = style(block);
            const rtl = s.direction === 'rtl';
            const named = block.closest('[dir]');
            // Lines set against the other edge or centered, or each in a direction of its own, line up on no edge the
            // direction names.
            if (/center|end/.test(s.textAlign) || s.textAlign.includes(rtl ? 'left' : 'right') || s.unicodeBidi === 'plaintext' || (named && named.getAttribute('dir').trim().toLowerCase() === 'auto')) return null;
            return rtl ? 1 : 0;
        };
        const walker = document.createTreeWalker(body, NodeFilter.SHOW_TEXT);
        let cursor = 0;
        const WINDOW = 400;
        const BACK = 2000;
        for (let node = walker.nextNode(); node; node = walker.nextNode()) {
            const element = node.parentElement;
            const words = fold(decodeReferences(node.data)).split(/[\s\uE000\uE001]+/).filter((word) => word);
            if (!element || !words.length || skipped.has(node)) continue;
            if (element.closest('script,style,noscript,template,head')) continue;
            // A part read from its drawing holds its characters in another order than its nodes: its last one's marks are
            // its own, below.
            const region = regions.find((candidate) => candidate.element.contains(node));
            if (region) { region.last = node; cursor = Math.max(cursor, region.to); continue; }
            // A select's options print in innerText although the browser calls them invisible.
            const control = element.closest('select,datalist');
            const drawn = control || element;
            if (drawn.checkVisibility && !drawn.checkVisibility({checkVisibilityCSS: true, contentVisibilityAuto: true})) continue;
            const run = runOf(element, control);
            // The node's words found one after another, only whitespace between them, from where the last node ended (or a
            // little before it, so one node matched too far ahead cannot throw the rest of the page off). A node not found
            // that way is left unmarked and does not move the cursor.
            const place = (from) => {
                for (let at = find(words[0], from); at >= 0 && printed[at] - printed[from] <= WINDOW; at = find(words[0], at + 1)) {
                    let end = ends(at, words[0]);
                    if (end < 0) continue;
                    const spans = [[at, end]];
                    for (let w = 1; w < words.length; w++) {
                        let next = end;
                        while (next < n && isGap(lower[next])) next++;
                        const after = ends(next, words[w]);
                        if (after < 0) break;
                        spans.push([next, after]);
                        end = after;
                    }
                    if (spans.length === words.length) return spans;
                }
                return null;
            };
            const spans = place(cursor) || place(Math.max(0, cursor - BACK));
            if (!spans) continue;
            for (const [from, to] of spans) owner.fill(run, from, to);
            cursor = spans[spans.length - 1][1];
        }
        for (const region of regions) if (region.last) owner.fill(runOf(region.last.parentElement, null), region.from, region.to);
        const marks = [];
        let start = 0;
        let previousCard = -1;
        for (const line of text.split('\n')) {
            const end = start + line.length;
            let visible = 0, covered = 0, link = 0, landmark = 0, bold = 0, italic = 0, monospace = 0, heading = 0, size = 0;
            let card = -1;
            let around = null;
            let lastRun = -1;
            for (let i = start; i < end; i++) {
                if (isGap(text[i]) || late[i]) continue;
                visible++;
                const run = owner[i];
                if (run < 0) continue;
                const r = runs[run];
                covered++;
                if (card < 0) card = r.card;
                if (run !== lastRun) {
                    lastRun = run;
                    if (!around) around = r.element;
                    while (around !== body && !around.contains(r.element)) around = around.parentElement || body;
                }
                link += r.link; landmark += r.landmark; bold += r.bold; italic += r.italic;
                monospace += r.monospace; heading += r.heading; size += r.size;
            }
            const most = (count) => (covered && count * 2 > covered ? 1 : 0);
            const aligned = visible > 0 && covered * 10 >= visible * 9;
            const mark = visible === 0 ? {} : aligned ? {
                link: covered === visible && link === covered ? 1 : 0,
                newBlock: card !== previousCard ? 1 : 0,
                landmark: most(landmark),
                size: Math.round((size / covered) * 100) / 100,
                bold: most(bold),
                italic: most(italic),
                monospace: most(monospace),
                heading: most(heading),
            } : {unaligned: 1, covered: Math.round((covered / visible) * 100) / 100};
            if (aligned) {
                previousCard = card;
                const rtl = directionOf(around, line);
                if (rtl !== null) mark.rtl = rtl;
            }
            marks.push(mark);
            start = end + 1;
        }
        return marks;
    }
"""
