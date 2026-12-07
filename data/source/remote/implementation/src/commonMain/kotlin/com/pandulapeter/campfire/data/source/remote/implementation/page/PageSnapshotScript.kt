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
 * The script both web views run to look at a page, answering [PageSnapshot] as a JSON text (a string rather than an
 * object, which each platform would hand over in a shape of its own). `innerText` is the text as it is drawn: what is
 * hidden is left out, and a table's or a `<pre>`'s lines keep their breaks, which is how a chord sheet's columns survive.
 * `app/ios/iosApp/ShareExtension/PageText.js` runs the same steps in Safari for a shared page; a change here is made there too.
 *
 * Only for the moment of the read, every element is drawn even where `content-visibility: auto` would skip it until it
 * scrolls into view: `innerText` leaves such an element out, and a page the web view never scrolls (Cifra Club sets its
 * song in blocks like that) would otherwise arrive without its song.
 *
 * A modal open as the page loads (`aria-modal`, or a dialog shown as one: a consent form, Cifra Club's onboarding with a
 * made-up song in five chord notations) is hidden for the read, which then leaves it out, unless its text is half the
 * page's or more: a page whose song is shown in a modal still arrives with it.
 *
 * A chord a page sets inline, in an element of its own drawn above the syllable it falls on (moved up by its style, as
 * Polish and Czech songbooks do), would reach `innerText` glued into the word (`potrzeDbuję`), losing the chord and the
 * word both. Such an element is told by what is drawn, never by a site's class name: it holds a chord's name alone,
 * and its middle sits above the top of the text on both sides of it, or of the text on one side that starts where it
 * does (or ends just before it), on the same line of the same block (a word ending a line the page wrapped is level with
 * the word before it, and not over the next line's first one; a `<br>` or a kept
 * line break between them is another line, which is how a chord row over its lyric in a `<pre>` or a block of its own
 * stays as it is). A chord in a box positioned absolutely inside an inline one (a zero-width anchor in the word, as
 * Tamil and Czech songbooks set it) stands in that inline box's line, is one chord whatever elements its name
 * is set in (a root and its quality apart), and is read set inline where the anchor is, since `innerText` would set
 * the box on a line of its own; a run of stacked chunks (below) it stands in, where written again, writes it instead. Where the page has two or more, each line holding them is written
 * as a chord row, every chord at the column of the character it was drawn over, above the line's words, which is the
 * shape the import reads a chord sheet in: columns counted as `:libs:chordpro`'s `Graphemes` counts a monospace
 * display's (`clusterWidth`, [PAGE_COLUMNS_SCRIPT]), so a chord after a vowel sign or a wide character stays over its syllable. A ruby's reading
 * and a `<pre>`'s text are never taken for one. Chords set side by side in boxes of their own with nothing between them
 * in the text (a row of chords over no lyric, as Czech songbooks set an intro) would reach `innerText` glued into one
 * word (`CCCG7`): where a gap is drawn between two on one line, a space is written between them. A chord drawn in the line
 * itself, its name capitalized, glued into a word and told from it only by its color (red letters inside the lyric, a
 * `<pre>`'s too), is written in a chord row as a raised one is, unless a chord's name is glued to it (it is then the
 * letter a chord is sung on, marked); one in brackets only where others are inlaid without them, since brackets alone are
 * ChordPro, which the import reads as it is.
 *
 * A page that sets each word or syllable as a block or a flex item of its own, a chord stacked over one in a box of its
 * own (lecarnetdenotes.com), reaches `innerText` a chunk a line. A chord's name whose middle sits above the top of the
 * first character drawn after it, in another block, which starts where it does (its right edge where that text reads
 * from the right; a space a chunk holds alone counts) or whose middle is that text's middle, is such a chord. The run it
 * stands in, its highest ancestor at most half as tall again as the chord and its chunk, or a row of flex items each that
 * short (which may wrap), is written again from its boxes: pieces drawn beside one another (to the left of one another
 * in a run read from the right) joined in their order, a space where a gap is drawn between two, a piece drawn under the
 * last starting another line, each chord before the piece under it, which the chord rows above then set over it, and a
 * chord's name drawn above the line after the piece it stands over before the character under its middle. A blank chunk
 * under a chord counts as a piece, so a row of chords alone is one too. A run with a piece drawn neither beside the last
 * one nor under it, or none of whose lines joins two blocks, is left as `innerText` reads it. The two or more chords the
 * rewriting needs are counted over both kinds. A run read from the right writes its chord rows as a right-to-left
 * display shows them ([PAGE_DRAWN_LINES_SCRIPT]'s `rightToLeftRows`).
 *
 * The parts of a page whose lines `innerText` reads in another order than they are drawn (a preformatted block set flush
 * right around right-to-left text, a grid of one character a box) are read again from their drawing
 * ([PAGE_DRAWN_LINES_SCRIPT]), whatever chords they hold. A character reference the page prints as text (`&#039;`,
 * `&quot;`: a site that escapes its text twice) is read as the character it names.
 *
 * Beside the text, `marks` holds one object per line of it, what the page model can learn of the line's structure that
 * `innerText` drops ([PAGE_LINE_MARKS_SCRIPT]).
 */
internal const val PAGE_SNAPSHOT_SCRIPT = """
(() => {
    // Built once for the read, before the functions at its end use them on every part of every chord line.
    const segmenter = typeof Intl !== 'undefined' && Intl.Segmenter ? new Intl.Segmenter(undefined, {granularity: 'grapheme'}) : null;
    const wideCharacter = /[\u1100-\u115F\u2E80-\u303E\u3041-\u33FF\u3400-\u4DBF\u4E00-\u9FFF\uA000-\uA4CF\uA960-\uA97F\uAC00-\uD7A3\uF900-\uFAFF\uFE10-\uFE19\uFE30-\uFE6F\uFF00-\uFF60\uFFE0-\uFFE6\u{16FE0}-\u{18CFF}\u{1B000}-\u{1B2FF}\u{20000}-\u{3FFFD}]/u;
    const noColumn = /[\p{Mn}\p{Me}\p{Cf}\p{Cc}\u1160-\u11FF\uD7B0-\uD7FB\uFF9E\uFF9F]/u;
    const shown = document.createElement('style');
    shown.textContent = '*, ::before, ::after { content-visibility: visible !important; }';
    (document.head || document.documentElement).appendChild(shown);
    // A modal open over the page as it loads (a consent form, a site's onboarding with a made-up song of its own) is no
    // part of it, so it is left out of the read, unless it holds most of what the page says.
    const modals = Array.prototype.filter.call(document.querySelectorAll('[aria-modal="true"]'), (element) => !element.parentElement || !element.parentElement.closest('[aria-modal="true"]'));
    try { document.querySelectorAll(':modal').forEach((element) => { if (modals.indexOf(element) < 0) modals.push(element); }); } catch (unsupported) {}
    if (modals.length && document.body) {
        let modalText = 0;
        // `innerText` of a closed modal, which is not rendered, is all its text.
        for (const element of modals) if (element.getClientRects().length) modalText += (element.innerText || '').trim().length;
        if (modalText * 2 < document.body.innerText.trim().length) shown.textContent += ' [aria-modal="true"] { display: none !important; } :modal { display: none !important; }';
    }
    const sentinels = [];
    const lifted = [];
    try {
        const chord = /^(?:[A-Ha-h]|Do|Re|Mi|Fa|Sol|La|Si)(?:#|b|\u266F|\u266D|is|es|s(?!us))?(?:maj|min|dim|aug|sus|add|m|M|\+|\u00B0|\u00F8|\d|\(|\)|\/|[A-H]|#|b|\u266F|\u266D)*/;
        const isInline = (element) => { const display = getComputedStyle(element).display; return display.startsWith('inline') || display === 'contents'; };
        const block = (element) => { let at = element; while (at.parentElement && isInline(at)) at = at.parentElement; return at; };
        // A box set apart from the flow inside an inline one (a chord in an absolutely positioned box over a zero-width
        // anchor in the word) stands where that inline box is, in its line.
        const isLifted = (element) => element.parentElement !== null && isInline(element.parentElement) && getComputedStyle(element).position === 'absolute';
        const flowBlock = (element) => { let at = element; while (at.parentElement && (isInline(at) || isLifted(at))) at = at.parentElement; return at; };
        const beside = (element, back, blockOf) => {
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
            walker.currentNode = back ? element : (element.lastChild || element);
            for (let node = back ? walker.previousNode() : walker.nextNode(); node; node = back ? walker.previousNode() : walker.nextNode()) {
                if (element.contains(node) || node.contains(element)) continue;
                if (node.nodeType !== 3) { if (node.nodeName === 'BR' || !isInline(node)) return null; continue; }
                const text = node.textContent;
                const at = back ? text.trimEnd().length - 1 : text.length - text.trimStart().length;
                if (at < 0 || at >= text.length) { if (text.includes('\n') && !/^(normal|nowrap)/.test(getComputedStyle(node.parentElement).whiteSpace)) return null; continue; }
                const between = back ? text.slice(at + 1) : text.slice(0, at);
                if (blockOf(node.parentElement) !== blockOf(element) || (between.includes('\n') && !/^(normal|nowrap)/.test(getComputedStyle(node.parentElement).whiteSpace))) return null;
                const range = document.createRange();
                range.setStart(node, at);
                range.setEnd(node, at + 1);
                const box = range.getBoundingClientRect();
                return box.height ? box : null;
            }
            return null;
        };
        // The first character drawn after an element, a space a chunk holds alone included, wherever it stands.
        const below = (element) => {
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
            walker.currentNode = element.lastChild || element;
            for (let node = walker.nextNode(); node; node = walker.nextNode()) {
                const text = node.textContent;
                if (element.contains(node) || !text.length) continue;
                const range = document.createRange();
                const at = text.trim() ? text.length - text.trimStart().length : 0;
                range.setStart(node, at);
                range.setEnd(node, at + 1);
                const box = range.getBoundingClientRect();
                if (box.height && (box.width || text.trim())) return {node: node, box: box};
            }
            return null;
        };
        // The run a stacked chord stands in: its highest ancestor no taller than the chord and its chunk (with room to
        // spare), or a row of flex items each that short, which may wrap into several visual lines.
        const rowOf = (element, height) => {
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
        };
        // A run's text, its visual lines one under the other, or null where it is not one: a piece drawn neither beside
        // the last one (further left in a run read from the right) nor under it, or no visual line made of more than one
        // block (innerText already reads those whole). A run read from the right marks its lines so for the chord rows.
        // A chord's name the run draws above its line after the chunk it stands over (so not found as stacked) goes before
        // the character drawn under its middle, marked apart so the page model's marks, which cannot find it where the
        // page has it, leave it out.
        const lateNodes = new Set();
        const rowText = (row) => {
            const rtl = getComputedStyle(row).direction === 'rtl';
            const walker = document.createTreeWalker(row, NodeFilter.SHOW_TEXT);
            let text = '';
            let pending = '';
            let line = null;
            let blocks = [];
            let joined = false;
            let pieces = [];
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
                if (stacked.has(parent)) { pending += '\uE000' + parent.textContent.trim() + '\uE001'; continue; }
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
        };
        const raised = [];
        const stacked = new Map();
        const names = [];
        // A lifted box is one chord whatever it holds, a name set in two elements (a root and its quality) included.
        const lifts = new Set();
        const chordBox = (element) => {
            if (!isChordName(element.textContent.trim())) return null;
            const glyphs = document.createRange();
            glyphs.selectNodeContents(element);
            const box = glyphs.getBoundingClientRect();
            return box.height ? box : null;
        };
        // The element a chord's whole name is set in (its root and quality set apart), kept for isChordRun's walks: asked
        // only once namesIn holds how many names each element holds, which the sentinels set later, text nodes, never change.
        const wholeChords = new Map();
        const namesIn = new Map();
        const wholeChord = (element) => {
            let at = wholeChords.get(element) || element;
            while (!wholeChords.has(element) && at.parentElement && isInline(at.parentElement) && chordBox(at.parentElement) && namesIn.get(at.parentElement) === 1) at = at.parentElement;
            wholeChords.set(element, at);
            return at;
        };
        // The text node beside an element, after it or before it, where nothing stands between them in the text (no
        // whitespace, no line break, no block): what innerText glues to it.
        const glued = (element, back) => {
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
            walker.currentNode = back ? element : (element.lastChild || element);
            for (let node = back ? walker.previousNode() : walker.nextNode(); node; node = back ? walker.previousNode() : walker.nextNode()) {
                if (element.contains(node) || node.contains(element)) continue;
                if (node.nodeType !== 3) { if (node.nodeName === 'BR' || !isInline(node)) return null; continue; }
                if (!node.textContent.length) continue;
                return /\s/.test(back ? node.textContent.slice(-1) : node.textContent[0]) || block(node.parentElement) !== block(element) ? null : node;
            }
            return null;
        };
        // Whether all the text glued to a chord on either side, and to that in turn, is chords' names: a row of links one
        // letter each (an index from A to Z) is not a row of chords.
        const isChordRun = (element) => {
            for (const back of [false, true]) {
                for (let at = element, count = 0; count < 64; count++) {
                    const node = glued(at, back);
                    if (!node) break;
                    at = wholeChord(node.parentElement);
                    if (!chordBox(at) || at.contains(element)) return false;
                }
            }
            return true;
        };
        // Whether a chord and the text glued after it are drawn on one line with a gap between them, in an inline flow (a
        // space between two flex or grid items would be an item of its own).
        const isDrawnApart = (element, node) => {
            let host = element.parentElement;
            while (host && getComputedStyle(host).display === 'contents') host = host.parentElement;
            if (!host || /flex|grid/.test(getComputedStyle(host).display)) return false;
            const glyphs = document.createRange();
            glyphs.selectNodeContents(element);
            const before = glyphs.getBoundingClientRect();
            const first = document.createRange();
            first.setStart(node, 0);
            first.setEnd(node, 1);
            const after = first.getBoundingClientRect();
            const style = getComputedStyle(element);
            const gap = style.direction === 'rtl' ? before.left - after.right : after.left - before.right;
            const level = Math.min(before.bottom, after.bottom) - Math.max(before.top, after.top) >= Math.min(before.height, after.height) / 2;
            return level && gap > (parseFloat(style.fontSize) || 16) * 0.2;
        };
        // A chord drawn in the line rather than over it, glued into a word and told from it only by its color (a page
        // setting its chords in red letters inside the lyric, some in brackets), would reach innerText glued into the word.
        // Its name starts with a capital, and nothing glued to it is a chord's name or a token as short in an element of
        // its own: a page marking the letter a raised chord falls on (Sol or Ré, then a highlighted g) draws the lyric's.
        const inlaid = [];
        const isChordName = (text) => { const match = text.length <= 12 && chord.exec(text); return Boolean(match) && match[0] === text; };
        const isInlaid = (element) => {
            const name = element.textContent.trim().replace(/^\[(.+)\]$/, '$1');
            if (!/^[A-Z]/.test(name) || !isChordName(name)) return false;
            const color = getComputedStyle(element).color;
            const sides = [glued(element, false), glued(element, true)];
            if (sides.some((node) => node && (isChordName(node.parentElement.textContent.trim()) || (isInline(node.parentElement) && /^\S{1,4}$/.test(node.parentElement.textContent.trim()))))) return false;
            return sides.some((node, back) => node !== null && /\p{L}/u.test(back ? node.textContent.slice(-1) : node.textContent[0]) && getComputedStyle(node.parentElement).color !== color);
        };
        const isOver = (box, line) => line !== null && (box.top + box.bottom) / 2 <= line.top && box.bottom >= line.top - line.height;
        const isAt = (box, line, back) => Math.abs((back ? line.right : line.left) - box.left) <= box.height;
        const isRaised = (element, box, blockOf) => {
            const after = beside(element, false, blockOf);
            const before = beside(element, true, blockOf);
            return (isOver(box, after) && isOver(box, before)) || (isOver(box, after) && isAt(box, after, false)) || (isOver(box, before) && isAt(box, before, true));
        };
        for (const element of document.body ? document.body.querySelectorAll('*') : []) {
            if (element.childElementCount || element.closest('ruby, script, style, noscript, textarea')) continue;
            // A <pre>'s chord row over its lyric is written as it is drawn already; only a chord inlaid in its words is not.
            if (element.closest('pre')) { if (isInlaid(element)) inlaid.push(element); continue; }
            for (let at = element; at.parentElement && (isInline(at) || isLifted(at)); at = at.parentElement) if (isLifted(at)) { lifts.add(at); break; }
            const box = chordBox(element);
            if (!box) { if (isInlaid(element)) inlaid.push(element); continue; }
            names.push(element);
            if (isRaised(element, box, block)) { raised.push(element); continue; }
            if (isInlaid(element)) { inlaid.push(element); continue; }
            const under = below(element);
            if (!under || block(under.node.parentElement) === block(element) || !isOver(box, under.box)) continue;
            // A chunk read from the right starts at its right edge; a chord centred over a chunk of one line stands over it
            // wherever the chunk starts.
            const chunk = document.createRange();
            chunk.selectNodeContents(under.node);
            const chunkBox = chunk.getClientRects().length === 1 ? chunk.getBoundingClientRect() : null;
            const starts = getComputedStyle(under.node.parentElement).direction === 'rtl' ? Math.abs(under.box.right - box.right) <= box.height : isAt(box, under.box, false);
            if (starts || (chunkBox && Math.abs(chunkBox.left + chunkBox.right - box.left - box.right) <= box.height)) stacked.set(element, under.box.bottom - box.top);
        }
        // A name in brackets is a chord set as ChordPro sets it, which the import reads as it is, unless the page inlays
        // its other chords without them.
        if (inlaid.some((element) => !element.textContent.trim().startsWith('['))) raised.push(...inlaid);
        for (const name of names) for (let at = name.parentElement; at; at = at.parentElement) namesIn.set(at, (namesIn.get(at) || 0) + 1);
        // A chord in a lifted box is raised in the line of its anchor, unless the run of stacked chunks it stands in is
        // written again below (which leaves out what it holds).
        lifts.forEach((element) => {
            for (const other of raised) if (element.contains(other)) return;
            const box = chordBox(element);
            if (box && isRaised(element, box, flowBlock)) raised.push(element);
        });
        // A chord stacked over a chunk that is a block or a flex item of its own reaches innerText a chunk a line. The run of
        // such chunks it stands in is written again from what is drawn: the chunks of one visual line joined in their order,
        // a space where a gap is drawn between two, each chord before the chunk under it. A part of the page read again from
        // where its characters are drawn (PAGE_DRAWN_LINES_SCRIPT) comes first and is always written so.
        const rows = document.body ? drawnRegions(document.body) : [];
        const drawnCount = rows.length;
        stacked.forEach((height, element) => {
            const row = rowOf(element, height);
            for (let i = 0; i < rows.length; i++) if (rows[i].element.contains(row) || row.contains(rows[i].element)) return;
            const text = rowText(row);
            if (text !== null) rows.push({element: row, text: text});
        });
        const inRow = (element) => { for (let i = 0; i < rows.length; i++) if (rows[i].element.contains(element)) return true; return false; };
        const inline = [];
        for (const element of raised) if (!inRow(element)) inline.push(element);
        // Chords set side by side, each in a box of its own drawn apart from the next with nothing between them in the text
        // (a row of chords over no lyric), would reach innerText glued into one word (CCCG7): for the read, a space stands
        // between each two, so the line is a chord row.
        // A name holding a placed chord or inside one is placed. The spaces are set once all are decided, as one set among
        // them would lay the page out again for the next name's reads; a later name's walk back then steps over chords found.
        const placed = new Set(raised.concat(Array.from(stacked.keys())));
        const holdsPlaced = new Set();
        placed.forEach((element) => { for (let at = element.parentElement; at; at = at.parentElement) holdsPlaced.add(at); });
        const isInPlaced = (element) => { for (let at = element; at; at = at.parentElement) if (placed.has(at)) return true; return false; };
        Array.from(new Set(names.map(wholeChord))).filter((name) => {
            if (inRow(name) || holdsPlaced.has(name) || isInPlaced(name)) return false;
            const next = glued(name, false);
            return next && isDrawnApart(name, next) && isChordRun(name);
        }).forEach((name) => { const space = document.createTextNode(' '); name.after(space); sentinels.push(space); });
        let chords = inline.length;
        stacked.forEach((height, element) => { for (let i = drawnCount; i < rows.length; i++) if (rows[i].element.contains(element)) { chords++; return; } });
        for (let i = 0; i < rows.length; i++) {
            if (i >= drawnCount && chords < 2) break;
            const open = document.createTextNode('\uE002' + i + '\uE002');
            const close = document.createTextNode('\uE003');
            rows[i].element.insertBefore(open, rows[i].element.firstChild);
            rows[i].element.appendChild(close);
            sentinels.push(open, close);
        }
        // innerText sets a box drawn out of the flow on a line of its own, cutting the word around a lifted chord: for the
        // read alone, that box is set inline where its anchor is.
        if (chords >= 2) {
            for (const element of inline) {
                for (let at = element, owner = flowBlock(element); at && at !== owner; at = at.parentElement) {
                    if (!isLifted(at)) continue;
                    lifted.push({element: at, style: at.getAttribute('style')});
                    at.style.setProperty('position', 'static', 'important');
                    at.style.setProperty('display', 'inline', 'important');
                }
                const open = document.createTextNode('\uE000');
                const close = document.createTextNode('\uE001');
                element.insertBefore(open, element.firstChild);
                element.appendChild(close);
                sentinels.push(open, close);
            }
        }
        // Only what the run's own markers enclose is written again: a page may draw its own private-use characters (a
        // music font's glyphs). A character reference the page prints as text (a site escaping its text twice) is read as
        // the character it names. Where each part read from its drawing ends up is kept for its marks.
        const inner = document.body ? document.body.innerText : '';
        restore(lifted);
        const spans = [];
        let read = '';
        let last = 0;
        inner.replace(/\uE002(\d+)\uE002[^\uE003]*\uE003/g, (whole, index, offset) => {
            read += decodeReferences(inner.slice(last, offset));
            const text = decodeReferences(rows[+index].text);
            if (+index < drawnCount) spans.push({from: read.length, to: read.length + text.length, element: rows[+index].element});
            read += text;
            last = offset + whole.length;
            return whole;
        });
        read += decodeReferences(inner.slice(last));
        for (const sentinel of sentinels) if (sentinel.data[0] === '\uE002' || sentinel.data === '\uE003') sentinel.remove();
        const lines = read.split('\n');
        const lineMarks = document.body ? marksOf(document.body, read, lateNodes, spans) : [{}];
        if (!sentinels.length) return JSON.stringify({text: read, title: document.title || '', address: location.href, marks: lineMarks});
        // A line split into a chord row and its words gives both its marks; the words follow their own chord row in the
        // same card, so they start no new block.
        const written = [];
        const marks = [];
        for (let i = 0; i < lines.length; i++) {
            const rtl = lines[i].includes('\uE004');
            const line = lines[i].replace(/\uE004/g, '');
            const mark = lineMarks[i];
            if (!/[\uE000\uE005]/.test(line)) { written.push(line); marks.push(mark); continue; }
            let words = '';
            let chords = '';
            const placed = [];
            // The words' columns as :libs:chordpro's Graphemes counts them, kept as they grow: their last cluster is segmented
            // again with each part, which may begin with a mark joining it (a chord set before a vowel sign); none before moves.
            let wordsColumn = 0;
            let lastCluster = '';
            const append = (part) => {
                const clusters = clustersOf(lastCluster + part);
                wordsColumn += clusters.reduce((sum, cluster) => sum + clusterWidth(cluster), lastCluster ? -clusterWidth(lastCluster) : 0);
                lastCluster = clusters.length ? clusters[clusters.length - 1] : '';
                words += part;
            };
            line.split(/[\uE000\uE005]([^\uE001]*)\uE001/).forEach((part, index) => {
                if (index % 2 === 0) { append(part); return; }
                const name = part.trim().replace(/^\[(.+)\]$/, '$1');
                if (!name) return;
                placed.push({at: words.length, name: name});
                chords = chords.padEnd(chords.length && chords.length >= wordsColumn ? chords.length + 1 : wordsColumn) + name;
            });
            if (rtl) {
                const rows = rightToLeftRows(words, placed);
                if (rows.length === 1) { written.push(rows[0]); marks.push(mark); continue; }
                chords = rows[0];
                words = rows[1];
            }
            if (!words.trim()) { written.push(chords); marks.push(mark); continue; }
            written.push(chords, rtl ? words : words.trimEnd());
            if (!chords) { marks.push({}, mark); continue; }
            const below = {};
            for (const key in mark) if (Object.prototype.hasOwnProperty.call(mark, key)) below[key] = mark[key];
            if (below.newBlock) below.newBlock = 0;
            marks.push(mark, below);
        }
        const text = written.join('\n').replace(/[\uE000\uE001\uE004\uE005]/g, '');
        return JSON.stringify({text: text, title: document.title || '', address: location.href, marks: marks});
    } finally {
        for (const sentinel of sentinels) sentinel.remove();
        restore(lifted);
        shown.remove();
    }

    function restore(lifted) {
        for (const at of lifted.splice(0)) if (at.style === null) at.element.removeAttribute('style'); else at.element.setAttribute('style', at.style);
    }

    function decodeReferences(text) {
        const named = {amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: '\u00A0'};
        return text.replace(/&(?:#(\d{1,7})|#[xX]([0-9a-fA-F]{1,6})|(amp|lt|gt|quot|apos|nbsp));/g, (whole, decimal, hex, name) => {
            if (name) return named[name];
            const code = decimal ? parseInt(decimal, 10) : parseInt(hex, 16);
            return code < 0x20 || (code >= 0x7F && code < 0xA0) || (code >= 0xD800 && code < 0xE000) || code > 0x10FFFF ? whole : String.fromCodePoint(code);
        });
    }
$PAGE_COLUMNS_SCRIPT
$PAGE_LINE_MARKS_SCRIPT
$PAGE_DRAWN_LINES_SCRIPT
})()
"""
