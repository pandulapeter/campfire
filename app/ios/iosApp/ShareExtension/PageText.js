/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Safari runs this in the page being shared (NSExtensionJavaScriptPreprocessingFile) and hands what it completes with to
// the extension, so a page shared from Safari arrives as the text the reader sees, with nothing loaded again. The same
// steps as PAGE_SNAPSHOT_SCRIPT in :data:source:remote:implementation (PageSnapshotScript.kt, which says why each is
// there), answering the same fields: innerText, read with every element drawn even where content-visibility: auto
// would skip it, and with a chord drawn above its syllable (inline, as Polish and Czech songbooks do, or stacked over a
// chunk of its own) written as a chord row over its line instead of glued into the word or left a chunk a line, a
// right-to-left sheet innerText reads out of its drawn order read again from where its characters are drawn
// (PageDrawnLinesScript.kt), its title and address, and per line of it the structure marks the page model reads
// and the side its columns are counted from (PageLineMarksScript.kt), and the songs the page states for
// search engines (PageStatedSongsScript.kt), all on the browser's own builtins whatever library
// the page loads (PageBuiltinsScript.kt). The constants those files hold are written in here as one.
// .github/scripts/check_page_scripts.py holds the two equal but for this wrapper, the returned object, and document.location.
function readPage() {
    // Built once for the read, before the functions at its end use them on every part of every chord line.
    const segmenter = typeof Intl !== 'undefined' && Intl.Segmenter ? new Intl.Segmenter(undefined, {granularity: 'grapheme'}) : null;
    const wideCharacter = /[\u1100-\u115F\u2E80-\u303E\u3041-\u33FF\u3400-\u4DBF\u4E00-\u9FFF\uA000-\uA4CF\uA960-\uA97F\uAC00-\uD7A3\uF900-\uFAFF\uFE10-\uFE19\uFE30-\uFE6F\uFF00-\uFF60\uFFE0-\uFFE6\u{16FE0}-\u{18CFF}\u{1B000}-\u{1B2FF}\u{20000}-\u{3FFFD}]/u;
    const noColumn = /[\p{Mn}\p{Me}\p{Cf}\p{Cc}\u1160-\u11FF\uD7B0-\uD7FB\uFF9E\uFF9F]/u;
    // The one range every box is measured with: a document keeps each range made in it up to date on every change of its
    // nodes until the collector takes the range, so one made for each chord would make each sentinel set later cost their number.
    const measured = document.createRange();
    const shown = document.createElement('style');
    shown.textContent = '*, ::before, ::after { content-visibility: visible !important; }';
    (document.head || document.documentElement).appendChild(shown);
    const sentinels = [];
    const lifted = [];
    let silenced = [];
    const builtins = nativeBuiltins();
    try {
        hideModals(shown);
        silenced = hideSpokenTwins();
        const chord = /^(?:[A-Ha-h]|Do|Re|Mi|Fa|Sol|La|Si)(?:#|b|\u266F|\u266D|is|es|s(?!us))?(?:maj|min|mi|dim|aug|sus|add|m|M|\+|\u00B0|\u00F8|\d|\(|\)|\/|[A-H]|#|b|\u266F|\u266D)*/;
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
                measured.setStart(node, at);
                measured.setEnd(node, at + 1);
                const box = measured.getBoundingClientRect();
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
                const at = text.trim() ? text.length - text.trimStart().length : 0;
                measured.setStart(node, at);
                measured.setEnd(node, at + 1);
                const box = measured.getBoundingClientRect();
                if (box.height && (box.width || text.trim())) return {node: node, box: box};
            }
            return null;
        };
        const lateNodes = new Set();
        const rowText = (row) => stackedRunText(row, {block: block, chord: chord, lateNodes: lateNodes, stackedChord: stackedChord, wholeBox: wholeBox, compact: compact, stackedIn: stackedIn});
        const raised = [];
        const stacked = new Map();
        const names = [];
        // A lifted box is one chord whatever it holds, a name set in two elements (a root and its quality) included.
        const lifts = new Set();
        const chordBox = (element) => {
            if (!isChordName(element.textContent.trim())) return null;
            measured.selectNodeContents(element);
            const box = measured.getBoundingClientRect();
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
        // Where spaced, the text node beside it past the spaces of its line.
        const glued = (element, back, spaced) => {
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
            walker.currentNode = back ? element : (element.lastChild || element);
            for (let node = back ? walker.previousNode() : walker.nextNode(); node; node = back ? walker.previousNode() : walker.nextNode()) {
                if (element.contains(node) || node.contains(element)) continue;
                if (node.nodeType !== 3) { if (node.nodeName === 'BR' || !isInline(node)) return null; continue; }
                const text = node.textContent;
                if (!text.length) continue;
                if (spaced) {
                    const between = back ? text.slice(text.trimEnd().length) : text.slice(0, text.length - text.trimStart().length);
                    if (between.includes('\n') && !/^(normal|nowrap)/.test(getComputedStyle(node.parentElement).whiteSpace)) return null;
                    if (!text.trim()) continue;
                    return block(node.parentElement) !== block(element) ? null : node;
                }
                return /\s/.test(back ? text.slice(-1) : text[0]) || block(node.parentElement) !== block(element) ? null : node;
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
            measured.selectNodeContents(element);
            const before = measured.getBoundingClientRect();
            measured.setStart(node, 0);
            measured.setEnd(node, 1);
            const after = measured.getBoundingClientRect();
            const style = getComputedStyle(element);
            const gap = style.direction === 'rtl' ? before.left - after.right : after.left - before.right;
            const level = Math.min(before.bottom, after.bottom) - Math.max(before.top, after.top) >= Math.min(before.height, after.height) / 2;
            return level && gap > (parseFloat(style.fontSize) || 16) * 0.2;
        };
        // A chord drawn in the line rather than over it, glued into a word and told from it only by its color (a page
        // setting its chords in red letters inside the lyric, some in brackets), would reach innerText glued into the word.
        // Its name starts with a capital, and nothing glued to it is a chord's name or a token as short in an element of
        // its own: a page marking the letter a raised chord falls on (Sol or Ré, then a highlighted g) draws the lyric's.
        // A raised one set apart from the words by spaces on both sides too (a chord dropped between two words, or into one
        // with a space each side), one of which is then left out of the words.
        const inlaid = [];
        const spaced = new Set();
        const generated = [];
        const isChordName = (text) => { const match = text.length <= 12 && chord.exec(text); return Boolean(match) && match[0] === text; };
        const isSuper = (at) => /^(super|text-top)$/.test(getComputedStyle(at).verticalAlign);
        const isInlaid = (element) => {
            const name = element.textContent.trim().replace(/^\[(.+)\]$/, '$1');
            if (!/^[A-Z]/.test(name) || !isChordName(name)) return false;
            const color = getComputedStyle(element).color;
            const raised = isSuper(element);
            const sides = [glued(element, false, raised), glued(element, true, raised)];
            // One raised between spaced words may stand beside another raised one (two chords over one gap).
            if (sides.some((node) => node && !(raised && isSuper(node.parentElement)) && (isChordName(node.parentElement.textContent.trim()) || (isInline(node.parentElement) && /^\S{1,4}$/.test(node.parentElement.textContent.trim()))))) return false;
            const letter = (node, back) => (back ? node.textContent.trimEnd().slice(-1) : node.textContent.trimStart()[0]);
            if (!sides.some((node, back) => node !== null && /\p{L}/u.test(letter(node, back)) && getComputedStyle(node.parentElement).color !== color)) return false;
            if (raised && !glued(element, false) && !glued(element, true)) spaced.add(element);
            return true;
        };
        // A chord's name set in flex items of their own laid out in a row (a root, then its quality, beside invisible marks),
        // which innerText reads an item a line, stands whole over its chunk in the box holding them. One root, then its
        // quality and bass: a row of chords' names (a table's, a diagram's notes) is none.
        const compact = (text) => text.replace(/[\s\p{Cf}]+/gu, '');
        const single = (text) => isChordName(text) && /^[A-Ha-h][^A-Ha-h]*(?:\/[A-Ha-h][^A-Ha-h]*)?$/.test(text.replace(/maj|min|mi|dim|aug|sus|add|is|es/g, ''));
        const stackedChord = (element) => {
            let whole = element;
            for (let at = element.parentElement; at && !isInline(whole); at = at.parentElement) {
                const style = getComputedStyle(at);
                const name = compact(at.textContent);
                if (style.display !== 'flex' || style.flexDirection.slice(0, 3) !== 'row' || !single(name)) break;
                whole = at;
            }
            return whole;
        };
        const wholeBox = (element) => { measured.selectNodeContents(element); return measured.getBoundingClientRect(); };
        const stackedIn = (element, row) => { for (let at = element; at && at !== row.parentElement; at = at.parentElement) if (stacked.has(at)) return at; return null; };
        const holdsText = (element) => { for (let at = element.firstElementChild; at; at = at.nextElementSibling) if (at.textContent.length || at.nodeName === 'BR') return true; return false; };
        const isOver = (box, line) => line !== null && (box.top + box.bottom) / 2 <= line.top && box.bottom >= line.top - line.height;
        const isAt = (box, line, back) => Math.abs((back ? line.right : line.left) - box.left) <= box.height;
        const isRaised = (element, box, blockOf) => {
            const after = beside(element, false, blockOf);
            const before = beside(element, true, blockOf);
            return (isOver(box, after) && isOver(box, before)) || (isOver(box, after) && isAt(box, after, false)) || (isOver(box, before) && isAt(box, before, true));
        };
        for (const element of document.body ? document.body.querySelectorAll('*') : []) {
            if (isLifted(element)) lifts.add(element);
            // An element whose children hold nothing (a chord's empty tooltip) holds its name alone too; spaces set before
            // the name in a child of their own, or a line break after it, are part of the line.
            if ((element.childElementCount && (element.childElementCount > 2 || element.textContent.length > 40 || holdsText(element))) || element.closest('ruby, script, style, noscript, textarea')) continue;
            const made = generatedChordOf(element, isChordName);
            if (made) { generated.push({element: element, name: made}); continue; }
            // A <pre>'s chord row over its lyric is written as it is drawn already; only a chord inlaid in its words is not.
            if (element.closest('pre')) { if (isInlaid(element)) inlaid.push(element); continue; }
            for (let at = element; at.parentElement && (isInline(at) || isLifted(at)); at = at.parentElement) if (isLifted(at)) { lifts.add(at); break; }
            let box = chordBox(element);
            if (!box) { if (isInlaid(element)) inlaid.push(element); continue; }
            names.push(element);
            if (isRaised(element, box, block)) { raised.push(element); continue; }
            if (isInlaid(element)) { inlaid.push(element); continue; }
            const whole = stackedChord(element);
            const under = below(whole);
            if (whole !== element) box = wholeBox(whole);
            if (!under || block(under.node.parentElement) === block(whole) || !isOver(box, under.box)) continue;
            // A chunk read from the right starts at its right edge; a chord centred over a chunk of one line stands over it
            // wherever the chunk starts.
            measured.selectNodeContents(under.node);
            const chunkBox = measured.getClientRects().length === 1 ? measured.getBoundingClientRect() : null;
            const starts = getComputedStyle(under.node.parentElement).direction === 'rtl' ? Math.abs(under.box.right - box.right) <= box.height : isAt(box, under.box, false);
            if (starts || (chunkBox && Math.abs(chunkBox.left + chunkBox.right - box.left - box.right) <= box.height)) stacked.set(whole, under.box.bottom - box.top);
        }
        // A name in brackets is a chord set as ChordPro sets it, which the import reads as it is, unless the page inlays
        // its other chords without them.
        if (inlaid.some((element) => !element.textContent.trim().startsWith('['))) raised.push(...inlaid);
        for (const name of names) for (let at = name.parentElement; at; at = at.parentElement) namesIn.set(at, (namesIn.get(at) || 0) + 1);
        // A chord in a lifted box is raised in the line of its anchor, unless the run of stacked chunks it stands in is
        // written again below (which leaves out what it holds).
        // One whose name a count follows in an element of its own (Am, then ×2 for two bars) is that chord, written alone.
        const counted = new Map();
        lifts.forEach((element) => {
            for (const other of raised) if (element.contains(other)) return;
            const name = element.textContent.trim().replace(/\s*[\u00D7x]\s*\d+$/, '');
            const box = name === element.textContent.trim() ? chordBox(element) : isChordName(name) && wholeBox(element);
            if (!box || !isRaised(element, box, flowBlock)) return;
            raised.push(element);
            if (name !== element.textContent.trim()) counted.set(element, name);
        });
        // A chord stacked over a chunk that is a block or a flex item of its own reaches innerText a chunk a line. The run of
        // such chunks it stands in is written again from what is drawn: the chunks of one visual line joined in their order,
        // a space where a gap is drawn between two, each chord before the chunk under it. A part of the page read again from
        // where its characters are drawn (PAGE_DRAWN_LINES_SCRIPT) comes first and is always written so.
        // Which way the parts read from their drawing are written, those innerText already gives as they are drawn included.
        const drawn = new Map();
        const rows = document.body ? drawnRegions(document.body, drawn) : [];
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
        for (let i = generated.length - 1; i >= 0; i--) if (inRow(generated[i].element)) generated.splice(i, 1);
        let chords = inline.length + generated.length;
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
            for (const at of generated) {
                const name = document.createTextNode('\uE000' + at.name + '\uE001');
                at.element.insertBefore(name, at.element.firstChild);
                sentinels.push(name);
            }
            for (const element of inline) {
                // A counted chord is hidden, its name written where its box is anchored, as its count's box would break the line.
                if (counted.has(element)) {
                    lifted.push({element: element, style: element.getAttribute('style')});
                    element.style.setProperty('display', 'none', 'important');
                    const name = document.createTextNode('\uE000' + counted.get(element) + '\uE001');
                    element.parentNode.insertBefore(name, element);
                    sentinels.push(name);
                    continue;
                }
                for (let at = element, owner = flowBlock(element); at && at !== owner; at = at.parentElement) {
                    if (!isLifted(at)) continue;
                    lifted.push({element: at, style: at.getAttribute('style')});
                    at.style.setProperty('position', 'static', 'important');
                    at.style.setProperty('display', 'inline', 'important');
                }
                const open = document.createTextNode('\uE000');
                const close = document.createTextNode(spaced.has(element) ? '\uE006\uE001' : '\uE001');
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
        const lineMarks = document.body ? marksOf(document.body, read, lateNodes, spans, drawn) : [{}];
        if (!sentinels.length) return {text: read, title: document.title || '', address: document.location.href, marks: lineMarks, songs: statedSongs()};
        const chordRows = chordRowsOf(lines, lineMarks);
        return {text: chordRows.text, title: document.title || '', address: document.location.href, marks: chordRows.marks, songs: statedSongs()};
    } finally {
        for (const sentinel of sentinels) sentinel.remove();
        restore(lifted);
        restore(silenced);
        // Not remove(), which a library may replace on the page's elements (Prototype.js's, which throws).
        if (shown.parentNode) shown.parentNode.removeChild(shown);
        restoreBuiltins(builtins);
    }

    function restore(lifted) {
        // Last changed first: an element recorded twice goes back to the style it had before the first change.
        for (const at of lifted.splice(0).reverse()) if (at.style === null) at.element.removeAttribute('style'); else at.element.setAttribute('style', at.style);
    }

    function decodeReferences(text) {
        const named = {amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: '\u00A0'};
        return text.replace(/&(?:#(\d{1,7})|#[xX]([0-9a-fA-F]{1,6})|(amp|lt|gt|quot|apos|nbsp));/g, (whole, decimal, hex, name) => {
            if (name) return named[name];
            const code = decimal ? parseInt(decimal, 10) : parseInt(hex, 16);
            return code < 0x20 || (code >= 0x7F && code < 0xA0) || (code >= 0xD800 && code < 0xE000) || code > 0x10FFFF ? whole : String.fromCodePoint(code);
        });
    }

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

    function generatedChordOf(element, isChordName) {
        const before = getComputedStyle(element, '::before');
        const content = before.content;
        if (!content || content[0] !== '"' || content.length > 32) return null;
        const text = content.slice(1, -1).trim();
        const name = isChordName(text) ? text : text.replace(/\s*\([^()]*\)$/, '');
        if (!/^[A-Z]/.test(name) || !isChordName(name)) return null;
        const raised = (before.position === 'relative' && parseFloat(before.top) < 0) || (before.position === 'absolute' && (parseFloat(before.top) < 0 || parseFloat(before.bottom) > 0)) || /^(super|text-top)$/.test(before.verticalAlign);
        return raised ? name : null;
    }

    function hideModals(shown) {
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
    }

    function hideSpokenTwins() {
        // Text drawn on the page but kept from screen readers (`aria-hidden`) with another wording beside it for them alone,
        // in a box no larger than a dot: the reader sees only the first, and a chord of it would be glued to the second.
        const hidden = [];
        document.querySelectorAll('[aria-hidden="true"]').forEach((drawn) => {
            if (!drawn.parentElement || !drawn.textContent.trim()) return;
            const box = drawn.getBoundingClientRect();
            if (box.width <= 2 || box.height <= 2) return;
            for (const twin of Array.from(drawn.parentElement.children)) {
                if (twin === drawn || !twin.style || !twin.textContent.trim() || !/^(absolute|fixed)$/.test(getComputedStyle(twin).position)) continue;
                const dot = twin.getBoundingClientRect();
                if (dot.width > 2 || dot.height > 2 || getComputedStyle(twin).overflow === 'visible') continue;
                hidden.push({element: twin, style: twin.getAttribute('style')});
                twin.style.setProperty('display', 'none', 'important');
            }
        });
        return hidden;
    }

    function chordRowsOf(lines, lineMarks) {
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
            // A chord raised between two spaced words (\uE006) leaves one of the two spaces.
            let spaced = false;
            line.split(/[\uE000\uE005]([^\uE001]*)\uE001/).forEach((part, index) => {
                if (index % 2 === 0) { append(spaced && /^\s/.test(part) && (!words || /\s$/.test(words)) ? part.slice(1) : part); spaced = false; return; }
                spaced = part.includes('\uE006');
                const name = part.replace(/\uE006/g, '').trim().replace(/^\[(.+)\]$/, '$1');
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
        return {text: written.join('\n').replace(/[\uE000\uE001\uE004\uE005\uE006]/g, ''), marks: marks};
    }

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
            for (let p = pieces.length - 1; p >= 0; p--) {
                const data = pieces[p].node.data;
                for (let at = 0; at < data.length; at++) {
                    measured.setStart(pieces[p].node, at);
                    measured.setEnd(pieces[p].node, at + 1);
                    const box = measured.getBoundingClientRect();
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
            measured.selectNodeContents(node);
            const box = measured.getBoundingClientRect();
            if (!box.height || !box.width) continue;
            const style = getComputedStyle(parent);
            let piece = node.textContent.replace(/\s+/g, ' ');
            if (style.textTransform === 'uppercase') piece = piece.toUpperCase();
            if (style.textTransform === 'lowercase') piece = piece.toLowerCase();
            const blank = !piece.trim();
            if (!blank && measured.getClientRects().length !== 1) return null;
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

    // A text's grapheme clusters. Where a web view has no Intl.Segmenter, a cluster is a letter with the marks and joined
    // characters after it.
    function clustersOf(text) {
        if (segmenter) return Array.from(segmenter.segment(text), (part) => part.segment);
        const clusters = [];
        for (const character of text) {
            const last = clusters.length ? clusters[clusters.length - 1] : '';
            if (last && (/[\p{M}\u200C\u200D\uFE0F\u{1F3FB}-\u{1F3FF}]/u.test(character) || last.endsWith('\u200D'))) clusters[clusters.length - 1] += character; else clusters.push(character);
        }
        return clusters;
    }

    // As Graphemes counts a cluster: as wide as its letters and spacing marks (a vowel sign drawn beside its consonant one,
    // as typed chord sheets count it, and Thai and Lao's am one; a mark drawn over or under a letter, a joiner, and a
    // Hangul vowel or final jamo none, and an East Asian wide character two), an emoji two where drawn as one, and a mark
    // with no letter before it one.
    function clusterWidth(cluster) {
        if (/[\p{Extended_Pictographic}\u{1F1E6}-\u{1F1FF}]/u.test(cluster)) return /[\uFE0F\u{1F000}-\u{1FFFF}]/u.test(cluster) || wideCharacter.test(cluster) ? 2 : 1;
        let letters = 0;
        for (const character of cluster) letters += wideCharacter.test(character) ? 2 : noColumn.test(character) ? 0 : 1;
        return letters || (/^\p{M}/u.test(cluster) ? 1 : 0);
    }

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
    function statedSongs() {
        const songs = [];
        const nameOf = (value) => {
            if (typeof value === 'string') return decodeReferences(decodeReferences(value)).replace(/\s+/g, ' ').trim();
            if (Array.isArray(value)) return value.map(nameOf).filter((name) => name).join(', ');
            return value && typeof value === 'object' ? nameOf(value.name) : '';
        };
        const visit = (node) => {
            if (!node || typeof node !== 'object' || songs.length >= 50) return;
            const isSong = [].concat(node['@type']).some((type) => /(?:^|\/)(?:MusicRecording|MusicComposition|SheetMusic)$/.test(type));
            const title = isSong ? nameOf(node.name) : '';
            if (title && title.length <= 300) {
                const recorded = [].concat(node.recordedAs).map((recording) => recording && recording.byArtist);
                // The author of the page's data is often the site itself.
                const isSite = (value) => [].concat(value && value['@type']).some((type) => /(?:^|\/)(?:Organization|WebSite)$/.test(type));
                const credited = [node.author, node.creator].map((value) => [].concat(value).filter((one) => !isSite(one)));
                const artist = [node.byArtist, recorded, ...credited, node.composer].map(nameOf).find((name) => name) || '';
                songs.push({title: title, artist: artist.length <= 300 && !/&[a-z]+;/i.test(artist) ? artist : ''});
            }
            Object.values(node).forEach(visit);
        };
        for (const script of document.querySelectorAll('script[type="application/ld+json"]')) {
            // A line break inside a name, which many sites write, is no JSON.
            try { visit(JSON.parse(script.textContent.replace(/[\u0000-\u001F]+/g, ' '))); } catch (unreadable) { continue; }
        }
        return songs;
    }
}

var ExtensionPreprocessingJS = {
    run: function (parameters) {
        parameters.completionFunction(readPage());
    },
    finalize: function () {
    },
};
