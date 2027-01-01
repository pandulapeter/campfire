/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Drives the web distribution in headless Chrome through the three flows a user takes in the first minutes that
// .github/flows holds for Android and iOS, for tests.yml: the first visit and a second one, two song files dropped
// on the page (the second while the first is open), and a song typed in the editor; and what only a browser does, telling
// the app of a pen and taking the graphics away from the page. Maestro's web driver reads only the page's DOM, and Compose draws on a
// canvas, so this finds what it presses as Maestro does on the phones: by what the app tells screen readers, which
// Compose mirrors into a shadow root beside its canvas (#cmp_a11y_root). It presses and types through Chrome's input
// events, drops files as the browser does a drag from the desktop, and starts the app again by closing its tab and
// opening a new one on the same profile, whose OPFS library and preferences stay.
//
// The distribution is served under /app/ from localhost as start_web_release_build.mjs serves it, in a fresh profile.
// Every wait is for a condition, bounded; a failure prints what the screen holds and keeps a screenshot in OUTPUT, and an
// uncaught error, a rejected promise, an error on the console, or an exception the app printed fails a flow.
//
// Chrome is driven over its DevTools protocol on a pipe, which needs nothing beyond Node itself. CHROME_BIN names the
// browser, else the PATH's google-chrome or chromium, else macOS's Google Chrome.
//
//     node .github/scripts/run_web_flows.mjs app/web/build/dist/wasmJs/productionExecutable [OUTPUT]

import { spawn } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { delimiter, dirname, extname, join, normalize, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const START_TIMEOUT = 120_000;
const STEP_TIMEOUT = 30_000;
const TYPES = {
    '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm',
    '.json': 'application/json', '.css': 'text/css', '.png': 'image/png', '.svg': 'image/svg+xml', '.ttf': 'font/ttf',
    '.otf': 'font/otf', '.woff2': 'font/woff2', '.txt': 'text/plain', '.xml': 'application/xml',
};
const FIXTURES = resolve(dirname(fileURLToPath(import.meta.url)), '../../tools/screenshots/src/test/resources/songs');
const FIRST_SONG = join(FIXTURES, 'campfire_tests-a_new_song.cho');
const SECOND_SONG = join(FIXTURES, 'campfire_tests-the_long_road_north.cho');

const distribution = process.argv[2];
const output = process.argv[3] ?? mkdtempSync(join(tmpdir(), 'campfire-web-flows-'));
if (!distribution || !existsSync(join(distribution, 'index.html')) || !existsSync(FIRST_SONG)) {
    console.error(`::error::No web distribution at '${distribution}', or no fixtures beside the script.`);
    process.exit(2);
}
mkdirSync(output, { recursive: true });
const root = normalize(distribution + sep);

const server = createServer((request, response) => {
    const path = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
    const file = path === '/app/' ? join(root, 'index.html') : normalize(join(root, path.slice('/app/'.length)));
    if (!path.startsWith('/app/') || !file.startsWith(root) || !existsSync(file) || !statSync(file).isFile()) {
        response.writeHead(404).end();
        return;
    }
    response.writeHead(200, { 'Content-Type': TYPES[extname(file)] ?? 'application/octet-stream', 'Cache-Control': 'no-cache' });
    response.end(readFileSync(file));
});
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
const origin = `http://localhost:${server.address().port}`;

function chromePath() {
    if (process.env.CHROME_BIN) {
        return process.env.CHROME_BIN;
    }
    const names = ['google-chrome', 'google-chrome-stable', 'chromium', 'chromium-browser'];
    const found = (process.env.PATH ?? '').split(delimiter)
        .flatMap((folder) => names.map((name) => join(folder, name)))
        .find(existsSync);
    return found ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
}

const profile = mkdtempSync(join(tmpdir(), 'campfire-web-'));
// As start_web_release_build.mjs says: no sandbox (the runner's AppArmor), and SwiftShader's WebGL for Skia. A runner has
// no mouse, and Chrome says so to the page, which then offers no window for an audience, as on a phone: the blink settings
// give it one (a fine pointer is 4 to Blink, and one that hovers 2).
const chrome = spawn(chromePath(), [
    '--headless', '--remote-debugging-pipe', `--user-data-dir=${profile}`, '--no-first-run', '--no-default-browser-check',
    '--no-sandbox', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--window-size=1280,800',
    '--blink-settings=primaryPointerType=4,availablePointerTypes=4,primaryHoverType=2,availableHoverTypes=2', 'about:blank',
], { stdio: ['ignore', 'ignore', 'pipe', 'pipe', 'pipe'] });
let chromeOutput = '';
chrome.stderr.on('data', (chunk) => {
    chromeOutput += chunk;
});

let flowName = 'starting Chrome';
let sessionId;

async function finish(code, message) {
    if (message) {
        console.log(code === 0 ? message : `::error::${message}`);
    }
    if (code !== 0) {
        await printScreen().catch(() => console.log('(The screen could not be read.)'));
        if (chromeOutput) {
            console.log(chromeOutput.split('\n').slice(-50).join('\n'));
        }
    }
    chrome.kill('SIGKILL');
    server.close();
    try {
        rmSync(profile, { recursive: true, force: true, maxRetries: 10, retryDelay: 100 });
    } catch {
        // The runner's temporary folder is discarded with it.
    }
    process.exit(code);
}

chrome.on('exit', (code) => finish(1, `Chrome exited (${code}) during ${flowName}.`));

let nextId = 0;
const pending = new Map();
const thrown = [];
// Whether the page's graphics are gone and the page has not started again: Skia then complains on the console about each
// shader of a frame it was drawing, which is the loss itself and no failure of the app's.
let isGraphicsLost = false;
let buffer = '';
chrome.stdio[4].on('data', (chunk) => {
    buffer += chunk;
    let end;
    while ((end = buffer.indexOf('\0')) >= 0) {
        const message = JSON.parse(buffer.slice(0, end));
        buffer = buffer.slice(end + 1);
        if (message.id !== undefined) {
            pending.get(message.id)?.(message);
            pending.delete(message.id);
        } else if (message.method === 'Runtime.exceptionThrown') {
            const details = message.params.exceptionDetails;
            thrown.push(details.exception?.description ?? details.text);
        } else if (message.method === 'Runtime.consoleAPICalled') {
            const text = message.params.args.map((argument) => argument.value ?? argument.description ?? '').join(' ');
            const isFailure = message.params.type === 'error' || message.params.type === 'assert' || text.includes('Exception');
            if (isFailure && !(isGraphicsLost && message.params.type === 'error')) {
                thrown.push(`console.${message.params.type}: ${text}`);
            }
        }
    }
});

function send(method, params = {}, session = undefined) {
    const id = ++nextId;
    chrome.stdio[3].write(JSON.stringify({ id, method, params, sessionId: session }) + '\0');
    return new Promise((resolve, reject) => {
        pending.set(id, (message) => {
            if (message.error) {
                reject(new Error(`${method}: ${message.error.message}`));
            } else {
                resolve(message.result);
            }
        });
    });
}

const page = (method, params) => send(method, params, sessionId);

async function evaluate(expression) {
    return (await page('Runtime.evaluate', { expression, returnByValue: true })).result.value;
}

/**
 * Opens the app at the address in a new tab, the one before it closed first: a start of the app, its library kept in the
 * profile. A screen's address is given as the website's 404 page hands it on (?/song/...), the server here having none.
 */
async function startApp(address = '') {
    const { targetInfos } = await send('Target.getTargets');
    const { targetId } = await send('Target.createTarget', { url: 'about:blank' });
    for (const target of targetInfos.filter((target) => target.type === 'page')) {
        await send('Target.closeTarget', { targetId: target.targetId });
    }
    ({ sessionId } = await send('Target.attachToTarget', { targetId, flatten: true }));
    await page('Runtime.enable');
    await page('Page.enable');
    // Chrome keeps some of its window for bars it does not draw, and chrome-headless-shell does not, so the page's own size
    // is set: the flows turn pages, which a taller window has fewer of.
    await page('Emulation.setDeviceMetricsOverride', { width: 1280, height: 660, deviceScaleFactor: 1, mobile: false });
    // Chrome answers that a tab is closed before its page let go of the library, and a start in between waits for it only
    // briefly (index.html's claimLibrary). A plain file of the same origin can wait for the lock without the app.
    await page('Page.navigate', { url: `${origin}/app/build.json` });
    const { exceptionDetails } = await page('Runtime.evaluate', {
        expression: `navigator.locks.request('campfire-library', { signal: AbortSignal.timeout(${STEP_TIMEOUT}) }, () => {})`,
        awaitPromise: true,
    });
    if (exceptionDetails) {
        throw new Error(`The closed tab did not let go of the library: ${exceptionDetails.exception?.description ?? exceptionDetails.text}.`);
    }
    await page('Page.navigate', { url: `${origin}/app/${address}` });
    // The loading screen covers the app, and takes every press, until the page takes it away.
    const startedAt = Date.now();
    for (;;) {
        checkThrown();
        // Until the navigation commits, the document asked is still the blank one, and until it is parsed, the page's
        // has no loading screen yet either.
        const state = await evaluate(`(() => {
            if (location.origin !== ${JSON.stringify(origin)} || document.readyState === 'loading') return 'loading';
            const splash = document.getElementById('splash');
            const message = document.getElementById('splash-message');
            if (message && !message.hidden) return 'failed: ' + message.textContent;
            return !splash || splash.classList.contains('is-done') ? 'ready' : 'loading';
        })()`).catch(() => 'loading');
        if (state === 'ready') {
            return;
        }
        if (state.startsWith('failed') || Date.now() - startedAt > START_TIMEOUT) {
            throw new Error(`The loading screen did not give way to the app: ${state}.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 250));
    }
}

/** Drives the window the page opened at the address that holds the text, instead of the page itself. */
async function attachToWindow(text) {
    const startedAt = Date.now();
    for (;;) {
        const { targetInfos } = await send('Target.getTargets');
        const target = targetInfos.find((candidate) => candidate.type === 'page' && candidate.url.includes(text));
        if (target) {
            ({ sessionId } = await send('Target.attachToTarget', { targetId: target.targetId, flatten: true }));
            await page('Runtime.enable');
            await page('Page.enable');
            return;
        }
        if (Date.now() - startedAt > STEP_TIMEOUT) {
            throw new Error(`No window was opened at ${text}.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 250));
    }
}

/**
 * What the screen holds as screen readers are told it: every node of Compose's mirror with a text or a label whose
 * middle is in the window (a pager keeps its neighbouring pages beside it), with that middle in CSS pixels.
 */
async function screen() {
    return await evaluate(`(() => {
        const find = (scope) => {
            const found = scope.getElementById?.('cmp_a11y_root');
            if (found) return found;
            for (const element of scope.querySelectorAll('*')) {
                const inside = element.shadowRoot && find(element.shadowRoot);
                if (inside) return inside;
            }
            return null;
        };
        const rootNode = find(document);
        if (!rootNode) return [];
        const nodes = [];
        for (const element of rootNode.querySelectorAll('*')) {
            const text = [...element.childNodes].filter((child) => child.nodeType === 3).map((child) => child.textContent).join('').trim();
            const label = element.getAttribute('aria-label') ?? '';
            if (!text && !label) continue;
            const box = element.getBoundingClientRect();
            const x = box.x + box.width / 2;
            const y = box.y + box.height / 2;
            if (x < 0 || y < 0 || x > innerWidth || y > innerHeight) continue;
            nodes.push({ text, label, role: element.getAttribute('role') ?? '', x, y, bottom: Math.min(box.bottom, innerHeight) });
        }
        return nodes;
    })()`).catch(() => []);
}

/** Whether the node's text or label, or a line of either, matches: a list's row is one node of all its lines. */
function matches(node, pattern) {
    return [node.text, node.label, ...node.text.split('\n'), ...node.label.split('\n')].some((said) => pattern.test(said));
}

/** What a screen reader says for the node: its label where it has one, else its text. */
function said(node) {
    return node.label || node.text;
}

function checkThrown() {
    if (thrown.length) {
        throw new Error(`The page threw: ${thrown.join('\n')}`);
    }
}

/** Waits for a node matching the pattern to be on screen, and returns it. */
async function waitFor(pattern, timeout = STEP_TIMEOUT) {
    const startedAt = Date.now();
    for (;;) {
        checkThrown();
        const node = (await screen()).find((candidate) => matches(candidate, pattern));
        if (node) {
            return node;
        }
        if (Date.now() - startedAt > timeout) {
            throw new Error(`${pattern} was not on screen in ${timeout / 1000} s.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 250));
    }
}

async function assertGone(pattern) {
    if ((await screen()).some((node) => matches(node, pattern))) {
        throw new Error(`${pattern} is on screen.`);
    }
}

/** Waits for every node matching the pattern to leave the screen. */
async function waitForGone(pattern, timeout = STEP_TIMEOUT) {
    const startedAt = Date.now();
    while ((await screen()).some((node) => matches(node, pattern))) {
        checkThrown();
        if (Date.now() - startedAt > timeout) {
            throw new Error(`${pattern} was still on screen after ${timeout / 1000} s.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 250));
    }
}

/**
 * A finger's tap at the point, as on a phone's browser: a mouse would hover first, and the tooltip a hover opens on a
 * slow machine can come up under the click.
 */
async function click(x, y) {
    await page('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x, y }] });
    await page('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
}

/** A small picture of the page: what moves on it, a sheet sliding in, is not in the accessibility mirror's places. */
async function thumbnail() {
    const [width, height] = await evaluate('[innerWidth, innerHeight]');
    return (await page('Page.captureScreenshot', { format: 'png', clip: { x: 0, y: 0, width, height, scale: 0.25 } })).data;
}

/**
 * Waits for a node matching the pattern on a screen that settled - the same nodes and the same picture twice in a row, as
 * Maestro waits for the screen to settle - and returns it: a press while a sheet slides in lands on whatever is under
 * the finger then. The mirror tells its places a moment after the picture stands still, so the two looks are further apart
 * than that. A blinking cursor only makes it look again.
 */
async function waitForSettled(pattern) {
    const startedAt = Date.now();
    let before = null;
    for (;;) {
        await waitFor(pattern, Math.max(STEP_TIMEOUT - (Date.now() - startedAt), 0));
        const now = JSON.stringify(await screen()) + await thumbnail();
        if (now === before) {
            break;
        }
        if (Date.now() - startedAt > STEP_TIMEOUT) {
            throw new Error(`The screen with ${pattern} did not settle in ${STEP_TIMEOUT / 1000} s.`);
        }
        before = now;
        await new Promise((resolve) => setTimeout(resolve, 400));
    }
    return await waitFor(pattern);
}

/** Presses a node matching the pattern once the screen settled. [at] says where on the node: its middle unless given. */
async function tap(pattern, at = (node) => node) {
    const { x, y } = at(await waitForSettled(pattern));
    await click(x, y);
}

/** Where a press lands at the foot of a node that may run past the window's bottom. */
function atFoot(node) {
    return { x: node.x, y: node.bottom - 8 };
}

/**
 * Types the text a key at a time, as a keyboard does, into whatever has the focus, each key once the text field shows
 * the one before, as someone typing sees it: keys sent faster than a slow runner draws its frames came out of order
 * (2026-12-06, "Song" typed as "Sogn" at four times Chrome's CPU throttling).
 */
async function type(text) {
    for (let index = 0; index < text.length; index++) {
        const character = text[index];
        await page('Input.dispatchKeyEvent', { type: 'keyDown', key: character, text: character });
        await page('Input.dispatchKeyEvent', { type: 'keyUp', key: character });
        // Without a trailing space, which the screen's text is read without; the next key's wait sees it.
        const typed = text.slice(0, index + 1).trimEnd();
        const startedAt = Date.now();
        while (!(await screen()).some((node) => node.role === 'textbox' && (node.text.includes(typed) || node.label.includes(typed)))) {
            checkThrown();
            if (Date.now() - startedAt > STEP_TIMEOUT) {
                throw new Error(`No text field showed ${JSON.stringify(typed)} in ${STEP_TIMEOUT / 1000} s.`);
            }
            await new Promise((resolve) => setTimeout(resolve, 50));
        }
    }
}

const KEYS = {
    Enter: { key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13, text: '\r' },
    // The editing command beside the key, which a Mac's headless Chrome needs to edit at all (its key bindings are the
    // system's). A word is deleted with Alt+Backspace on a Mac, Ctrl+Backspace elsewhere, as Compose binds them.
    Backspace: { key: 'Backspace', code: 'Backspace', windowsVirtualKeyCode: 8, commands: ['deleteBackward'] },
    PageDown: { key: 'PageDown', code: 'PageDown', windowsVirtualKeyCode: 34 },
    ArrowLeft: { key: 'ArrowLeft', code: 'ArrowLeft', windowsVirtualKeyCode: 37, commands: ['moveLeft'] },
    ArrowRight: { key: 'ArrowRight', code: 'ArrowRight', windowsVirtualKeyCode: 39, commands: ['moveRight'] },
    DeleteWord: {
        key: 'Backspace', code: 'Backspace', windowsVirtualKeyCode: 8, commands: ['deleteWordBackward'],
        modifiers: process.platform === 'darwin' ? 1 : 2,
    },
    Edit: { key: 'e', code: 'KeyE', windowsVirtualKeyCode: 69, modifiers: process.platform === 'darwin' ? 4 : 2 },
    SelectAll: {
        key: 'a', code: 'KeyA', windowsVirtualKeyCode: 65, commands: ['selectAll'],
        modifiers: process.platform === 'darwin' ? 4 : 2,
    },
};

/** The events of a key pressed and released, a letter or a name of KEYS. */
function keyEvents(name) {
    const event = KEYS[name] ?? { key: name, text: name };
    return [
        { type: 'keyDown', ...event },
        { type: 'keyUp', key: event.key, code: event.code, windowsVirtualKeyCode: event.windowsVirtualKeyCode },
    ];
}

/** Presses the keys one after another without waiting for the screen. */
async function press(...keys) {
    for (const event of keys.flatMap(keyEvents)) {
        await page('Input.dispatchKeyEvent', event);
    }
}

/**
 * Presses the keys at a person's pace, each drawn before the next. Keys sent faster than the page draws its frames can
 * change places, and the app then takes up a caret the browser held in between: Compose 1.13's, which the page's
 * script is not to work around any further (app/web/CLAUDE.md), and which failed one run in forty here and one in ten
 * on a slow machine. type_in_a_browser.mjs types faster than the page answers, by hand.
 */
async function pressAtPace(...keys) {
    for (const key of keys) {
        await press(key);
        await frames(5);
    }
}

/**
 * Presses the keys while a frame of the page is long: all of them, 80 ms apart, are in the browser before the page takes
 * the first, so nothing here waits for a key to be taken, as press does.
 */
async function pressInLongFrame(...keys) {
    const taken = [page('Runtime.evaluate', { expression: 'for (const end = performance.now() + 300; performance.now() < end;);' })];
    for (const key of keys) {
        await new Promise((resolve) => setTimeout(resolve, 80));
        taken.push(...keyEvents(key).map((event) => page('Input.dispatchKeyEvent', event)));
    }
    await Promise.all(taken);
}

/** Composes the text as an input method does, each step in the place of the one before, and commits the last. */
async function compose(...steps) {
    for (const text of steps) {
        await page('Input.imeSetComposition', { text, selectionStart: text.length, selectionEnd: text.length });
    }
    await page('Input.insertText', { text: steps.at(-1) });
}

/** Waits for the page to have drawn the number of frames. */
async function frames(count) {
    await page('Runtime.evaluate', {
        expression: `(async () => { for (let i = 0; i < ${count}; i++) await new Promise(requestAnimationFrame); })()`,
        awaitPromise: true,
    });
}

/** Waits for the text field's whole text, as the app holds it, to end with the text. */
async function waitForFieldEnding(ending) {
    await waitForField((field) => field.endsWith(ending), `ended with ${JSON.stringify(ending)}`);
}

/** Waits for the whole text of a text field, as the app holds it, to pass the test, whose words are for the failure. */
async function waitForField(passes, words, timeout = STEP_TIMEOUT / 3) {
    const startedAt = Date.now();
    let text;
    for (;;) {
        checkThrown();
        text = await evaluate(`(() => {
            const fields = [];
            const walk = (scope) => scope.querySelectorAll('*').forEach((element) => {
                if (element.getAttribute('role') === 'textbox') fields.push(element.textContent);
                if (element.shadowRoot) walk(element.shadowRoot);
            });
            walk(document);
            return fields;
        })()`);
        if (text.some(passes)) {
            return;
        }
        if (Date.now() - startedAt > timeout) {
            throw new Error(`No text field ${words}: ${JSON.stringify(text.map((field) => field.slice(-60)))}.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 100));
    }
}

/** Takes the app's WebGL context away, as a crash of the browser's graphics process does. */
async function loseGraphics() {
    isGraphicsLost = true;
    await evaluate(`(() => {
        const find = (root) => {
            for (const element of root.querySelectorAll('*')) {
                const canvas = element.tagName === 'CANVAS' ? element : element.shadowRoot && find(element.shadowRoot);
                if (canvas) return canvas;
            }
        };
        find(document).getContext('webgl2').getExtension('WEBGL_lose_context').loseContext();
    })()`);
}

/** Waits for the page to have started again after [loseGraphics], marked with `isBeforeRestart` before it. */
async function waitForRestart() {
    await waitForPage('!window.isBeforeRestart');
    isGraphicsLost = false;
}

/** Waits for the expression to be true in the page. */
async function waitForPage(expression) {
    const startedAt = Date.now();
    while (!(await evaluate(expression))) {
        checkThrown();
        if (Date.now() - startedAt > STEP_TIMEOUT) {
            throw new Error(`The page never had ${expression}.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 100));
    }
}

/** Drops the files on the middle of the page, as a drag from the desktop does. */
async function drop(...files) {
    const [width, height] = await evaluate('[innerWidth, innerHeight]');
    // Copy, link, and move, which a file manager offers: Chrome drops nothing where copy alone is offered.
    const data = { items: [], files, dragOperationsMask: 1 | 2 | 16 };
    for (const type of ['dragEnter', 'dragOver', 'drop']) {
        await page('Input.dispatchDragEvent', { type, x: width / 2, y: height / 2, data });
    }
}

async function printScreen() {
    console.log('--- the screen ---');
    for (const node of await screen()) {
        console.log(`${node.role || 'node'} ${JSON.stringify(said(node))} @${Math.round(node.x)},${Math.round(node.y)}`);
    }
    const { data } = await page('Page.captureScreenshot', { format: 'png' });
    writeFileSync(join(output, 'failure.png'), Buffer.from(data, 'base64'));
}

async function flow(name, steps) {
    flowName = name;
    const startedAt = Date.now();
    await steps();
    checkThrown();
    console.log(`Passed: ${name} (${((Date.now() - startedAt) / 1000).toFixed(1)} s).`);
}

/** A heading on the audience's page of the song the flow shows, whose words are one node. */
const AUDIENCE_LINES = /^(Verse \d|Chorus|Bridge)$/;

const songsShown = /^House of the Rising Sun$/;

try {
    // The first visit, through every page of the onboarding, then a second one, where it must be gone: one fix of
    // 2026-12-04 brought it back at every start.
    await flow('first_launch', async () => {
        await startApp();
        await waitFor(/^Welcome to Campfire!$/, START_TIMEOUT);
        // Each page is a question of its own, and how many there are depends on the platform.
        const pages = Number(said(await waitFor(/^Step 1 of \d+$/)).match(/of (\d+)/)[1]);
        for (let step = 2; step <= pages; step++) {
            await tap(/^Next$/);
            await waitFor(new RegExp(`^Step ${step} of ${pages}$`));
        }
        await tap(/^Start playing$/);
        await waitFor(songsShown, 60_000);
        await startApp();
        await waitFor(songsShown, START_TIMEOUT);
        await assertGone(/^Welcome to Campfire!$/);
        await assertGone(/^What's new/);
    });

    // A song file dropped on the page opens as a preview; a second one dropped while it is open turns it into a review of
    // both, and both are imported, listed, and there at the next visit.
    await flow('open_first', async () => {
        await drop(FIRST_SONG);
        await waitFor(/^Preview: not in your library yet$/, 60_000);
        await waitFor(/^A New Song$/);
    });
    await flow('open_second', async () => {
        await drop(SECOND_SONG);
        await waitFor(/^Review the import$/, 60_000);
        await tap(/^Import .2..files$/);
        await waitForGone(/^Review the import$/, 60_000);
        await waitFor(/^A New Song$/);
        await waitFor(/^The Long Road North$/);
        await startApp();
        await waitFor(/^A New Song$/, START_TIMEOUT);
        await waitFor(/^The Long Road North$/);
    });

    // A song shown to an audience: its window opens beside the app without asking for the library, shows the page the song is
    // on, hands the keys pressed in it to the app, and is closed by Stop.
    await flow('audience', async () => {
        await startApp('?/song/campfire_tests-the_long_road_north');
        await waitFor(/^The Long Road North$/);
        await tap(/^Song actions$/);
        await tap(/^Audience screen$/);
        await tap(/^New window/);
        const app = sessionId;
        await attachToWindow('?display=');
        const first = said(await waitFor(AUDIENCE_LINES, START_TIMEOUT));
        await press('PageDown');
        await waitForPage(`!document.querySelector('#splash:not(.is-done)')`);
        for (let attempt = 0; said(await waitFor(AUDIENCE_LINES)) === first; attempt++) {
            if (attempt === 40) throw new Error('The page the audience sees did not turn with a key pressed in its window.');
            await new Promise((resolve) => setTimeout(resolve, 250));
        }
        // Its graphics taken away, the window starts again and asks for the page it had.
        await evaluate('window.isBeforeRestart = true');
        await loseGraphics();
        await waitForRestart();
        await waitFor(AUDIENCE_LINES, START_TIMEOUT);
        sessionId = app;
        await tap(/^Audience screen$/);
        await tap(/^Stop$/);
        await waitForGone(/^Audience screen$/);
        await waitForPage('!window.campfireAudienceWindow');
        await startApp();
    });

    // A song drawn on with a pen: its moves over the page draw nothing until it is pressed, nor does the hand beside it once
    // it has drawn, the page asks before it is left while the stroke is in it alone, and the stroke is there at the next visit.
    await flow('drawing', async () => {
        await startApp('?/song/campfire_tests-the_long_road_north');
        await waitFor(/^The Long Road North$/);
        await tap(/^Song actions$/);
        await tap(/^Draw on the song$/);
        await waitFor(/^Save$/);
        const asksBeforeLeaving = '!!window.campfireUnloadWarning';
        // A mirror still changing under a pen sends a mouse's event into its stroke, which Compose ends it at (ROADMAP.md, Blocked).
        const line = await waitForSettled(/^Verse 1$/);
        const across = [0, 20, 40, 60, 80].map((x) => ({ x: line.x + x, y: line.y + 60 }));
        const pen = (type, point, buttons) => page('Input.dispatchMouseEvent', { type, ...point, button: buttons || type === 'mouseReleased' ? 'left' : 'none', buttons, pointerType: 'pen', clickCount: 1 });
        for (const point of across) await pen('mouseMoved', point, 0);
        await frames(10);
        if (await evaluate(asksBeforeLeaving)) throw new Error('A pen moved over the page without touching it drew on the song.');
        await pen('mousePressed', across[0], 1);
        for (const point of across.slice(1)) await pen('mouseMoved', point, 1);
        await pen('mouseReleased', across.at(-1), 0);
        await waitForPage(asksBeforeLeaving);
        await page('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: line.x, y: line.y + 160 }] });
        for (const { x } of across) await page('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [{ x, y: line.y + 160 }] });
        await page('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
        await frames(10);
        await tap(/^Save$/);
        await waitForPage('!window.campfireUnloadWarning');
        // Drawing goes on after Save, until it is closed.
        await tap(/^Close$/);
        await waitFor(/^Song actions$/);
        await startApp('?/song/campfire_tests-the_long_road_north');
        await waitFor(/^The Long Road North$/);
        const { result: { value: strokes } } = await page('Runtime.evaluate', { awaitPromise: true, returnByValue: true, expression: `(async () => {
            const library = await (await navigator.storage.getDirectory()).getDirectoryHandle('library');
            const file = await (await library.getDirectoryHandle('songs')).getFileHandle('campfire_tests-the_long_road_north.cho');
            return (await (await file.getFile()).text()).split('\\n').filter((written) => written.startsWith('{x_campfire_mark')).length;
        })()` });
        if (strokes !== 1) throw new Error(`The song has ${strokes} strokes where the pen drew one.`);
        // The songs by their address: without one, the app opens on the song it was closed on.
        await startApp('?/songs');
    });

    // A song written from the songs list: its title typed into the New song form, a line with a chord typed into the
    // editor and lines typed, broken, and deleted after it, saved, and there at the next visit.
    await flow('editor', async () => {
        await tap(/^New song$/);
        await tap(/^Create a song$/);
        await tap(/^Title$/);
        await type('Typed Song');
        await tap(/^Create$/);
        // The editor opens on Visual; the line is typed into the text.
        await tap(/^Text$/);
        // A press at the text field's foot, below the template's last line, puts the cursor at the end of the text; its
        // middle is on a line of the template where the window is short or the font tall. A wide window shows the editor
        // beside the song's details, so the field is no more than its left half.
        await tap(/^\{title: Typed Song\}$/, atFoot);
        await type('[G]Typed by the flow');
        // Where each key lands at the end of the text: Compose 1.13 put them at the browser's idea of the caret, which
        // Chrome has before a final line break (index.html's campfire-text-input).
        await waitForFieldEnding('{end_of_verse}\n[G]Typed by the flow');
        await pressAtPace('Enter', 'o', 'n', 'e', 'Enter', 't', 'w', 'o');
        await waitForFieldEnding('flow\none\ntwo');
        await pressAtPace('Enter', 'Backspace', 'Enter', 'k', 'e', 'y', 'n', 'Backspace', 'b', 'o', 'a', 'r', 'd');
        await waitForFieldEnding('flow\none\ntwo\nkeyboard');
        // A Backspace pressed in a long frame must not overtake the letter before it; the letter after both shows where
        // they landed.
        await pressInLongFrame('x', 'Backspace');
        await press('s');
        await waitForFieldEnding('flow\none\ntwo\nkeyboards');
        // An arrow moves the caret one place, and a letter typed there stays there: the browser tells of its own caret
        // a moment after a key, which the app must not take up as a wrong one.
        await pressAtPace('ArrowLeft', 'ArrowLeft', 'ArrowLeft', 'x');
        await waitForFieldEnding('flow\none\ntwo\nkeyboaxrds');
        await pressAtPace('Backspace', 'ArrowRight', 'ArrowRight', 'ArrowRight');
        await press('DeleteWord', 'Backspace', 'DeleteWord', 'Backspace', 'DeleteWord', 'Backspace');
        await waitForFieldEnding('{end_of_verse}\n[G]Typed by the flow');
        await tap(/^Save$/);
        await tap(/^Close$/);
        await waitFor(/Typed by the flow/);
        // A song opened by its address hears the keys, and so a pedal, before anything on the page is pressed.
        await startApp('?/song/campfire_tests-a_new_song');
        await waitFor(/^A New Song$/);
        await frames(30);
        await press('Edit');
        await waitFor(/^Save$/);
        await startApp('?/songs');
        await tap(/^Typed Song$/);
        await waitFor(/Typed by the flow/);
        // Text composed on the empty last line belongs there, as one word, and so does what is typed and composed after it.
        await tap(/^Song actions$/);
        await tap(/^Edit song file$/);
        await tap(/^Text$/);
        await tap(/^\{title: Typed Song\}$/, atFoot);
        await press('Enter');
        await waitForFieldEnding('Typed by the flow\n');
        await frames(5);
        // Deleted in the frame it came in, which leaves the app's text as it was, and then composed for good.
        await compose('か');
        await press('Backspace');
        await frames(5);
        await compose('に', 'にほ', '日本');
        await waitForFieldEnding('Typed by the flow\n日本');
        await frames(5);
        await compose('ご', '語');
        await press('x');
        await waitForFieldEnding('Typed by the flow\n日本語x');
        // A letter typed over everything leaves nothing of it, its final line break included. Never saved.
        await press('Enter');
        await waitForFieldEnding('日本語x\n');
        await press('SelectAll');
        await frames(5);
        await press('x');
        await waitForField((field) => field === 'x', 'held "x" alone');
    });

    // The browser taking the graphics away under the open editor: the page starts again by itself, asks nothing about the
    // text that was never saved, and has it. Taken away again right after, it says so and offers to try again.
    await flow('graphics', async () => {
        await evaluate('window.isBeforeRestart = true');
        await loseGraphics();
        // The app goes on running behind a blank canvas, its field with it, so the field alone would say nothing.
        await waitForRestart();
        await waitForField((field) => field === 'x', 'held the unsaved "x" again', START_TIMEOUT);
        await loseGraphics();
        await waitForPage(`/^Campfire cannot show its screen here/.test(document.getElementById('splash-message')?.textContent)`);
        await evaluate('window.isBeforeRestart = true');
        await evaluate(`document.getElementById('splash-retry').click()`);
        await waitForRestart();
        await waitForField((field) => field === 'x', 'held the unsaved "x" after trying again', START_TIMEOUT);
    });
} catch (error) {
    await finish(1, `The web release build failed a flow, ${flowName}: ${error.message}`);
}
await finish(0, 'The web release build passed every flow.');
