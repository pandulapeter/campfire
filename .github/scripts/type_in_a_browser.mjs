/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Types into the editor of the web distribution in Firefox, Safari, or Chrome, by hand, where run_web_flows.mjs types in
// Chrome alone, and faster than a person: index.html's campfire-text-input rests on what each browser does with its keys, edits, and selection changes,
// and each does it differently. A song of two thousand lines is put into the library, opened in the editor, and typed
// into at its end and inside a line, key by key, faster than the page answers, and while a frame is long; every step
// is checked against the text the app holds.
//
// The browser is driven through its WebDriver, which needs nothing beyond Node itself: geckodriver (GECKODRIVER, else
// the PATH's; FIREFOX_BIN names a Firefox that is not installed), macOS's safaridriver (`safaridriver --enable` once), or
// chromedriver (CHROMEDRIVER, CHROME_BIN). Safari shows its window; the others run headless unless HEADED is set. Every step is printed, and the run goes on after
// a failed one, since what each browser gets wrong is what the run is for.
//
// With `serve` for the browser, the distribution is only served, at the address printed, until the script is stopped:
// for a browser nothing can drive, a phone's with its own keyboard (the iOS simulator's Safari reaches the Mac's
// localhost).
//
//     node .github/scripts/type_in_a_browser.mjs app/web/build/dist/wasmJs/productionExecutable firefox|safari|chrome|serve

import { spawn } from 'node:child_process';
import { existsSync, readFileSync, statSync } from 'node:fs';
import { createServer } from 'node:http';
import { extname, join, normalize, sep } from 'node:path';

const START_TIMEOUT = 120_000;
const STEP_TIMEOUT = 30_000;
const DRIVER_PORT = 4459;
const TYPES = {
    '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm',
    '.json': 'application/json', '.css': 'text/css', '.png': 'image/png', '.svg': 'image/svg+xml', '.ttf': 'font/ttf',
    '.otf': 'font/otf', '.woff2': 'font/woff2', '.txt': 'text/plain', '.xml': 'application/xml',
};
const KEYS = {
    Enter: '\uE007', Backspace: '\uE003', Delete: '\uE017', ArrowLeft: '\uE012', ArrowRight: '\uE014', ArrowDown: '\uE015',
    End: '\uE010', Home: '\uE011', Control: '\uE009', Alt: '\uE00A', Meta: '\uE03D', Shift: '\uE008',
};
const TITLE = 'Two Thousand Lines';

const DRIVERS = {
    safari: () => spawn('safaridriver', ['-p', String(DRIVER_PORT)], { stdio: 'ignore' }),
    firefox: () => spawn(process.env.GECKODRIVER ?? 'geckodriver', ['--port', String(DRIVER_PORT)], { stdio: 'ignore' }),
    chrome: () => spawn(process.env.CHROMEDRIVER ?? 'chromedriver', [`--port=${DRIVER_PORT}`], { stdio: 'ignore' }),
};
const CAPABILITIES = {
    safari: { browserName: 'safari' },
    firefox: {
        browserName: 'firefox',
        'moz:firefoxOptions': {
            ...(process.env.FIREFOX_BIN ? { binary: process.env.FIREFOX_BIN } : {}),
            args: process.env.HEADED ? [] : ['-headless'],
        },
    },
    // SwiftShader's WebGL for Skia, as run_web_flows.mjs asks for it.
    chrome: {
        browserName: 'chrome',
        'goog:chromeOptions': {
            ...(process.env.CHROME_BIN ? { binary: process.env.CHROME_BIN } : {}),
            args: [...(process.env.HEADED ? [] : ['--headless=new']), '--use-angle=swiftshader', '--enable-unsafe-swiftshader'],
        },
    },
};

const [distribution, browserName] = process.argv.slice(2);
const isServing = browserName === 'serve';
if (!distribution || !existsSync(join(distribution, 'index.html')) || !(isServing || Object.hasOwn(DRIVERS, browserName))) {
    console.error('Usage: node type_in_a_browser.mjs <web distribution> firefox|safari|chrome|serve');
    process.exit(2);
}
const isMac = process.platform === 'darwin';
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
// A port of its own when only serving: the library a browser keeps belongs to the address, so the next run finds it.
await new Promise((resolve) => server.listen(isServing ? 8089 : 0, '127.0.0.1', resolve));
const origin = `http://localhost:${server.address().port}`;
if (isServing) {
    console.log(`Serving ${distribution} at ${origin}/app/ until stopped.`);
    await new Promise(() => {});
}
const driver = DRIVERS[browserName]();

let session = '';
const failures = [];

/** Asks the driver, and answers with what it said. */
async function ask(method, path, body) {
    const response = await fetch(`http://127.0.0.1:${DRIVER_PORT}${path}`, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
    });
    const { value } = await response.json();
    if (value?.error) {
        throw new Error(`${value.error}: ${value.message}`);
    }
    return value;
}

async function finish(code) {
    if (session) {
        await ask('DELETE', `/session/${session}`).catch(() => {});
    }
    driver.kill();
    server.close();
    process.exit(code);
}

const evaluate = (script, ...args) => ask('POST', `/session/${session}/execute/sync`, { script, args });
const evaluateAsync = (script, ...args) => ask('POST', `/session/${session}/execute/async`, { script, args });
const pause = (duration) => new Promise((resolve) => setTimeout(resolve, duration));

/** Opens the app, and waits for its loading screen to give way. A page left with a draft asks nothing of a driver. */
async function startApp() {
    await ask('POST', `/session/${session}/url`, { url: `${origin}/app/campfire.js.LICENSE.txt` });
    await ask('POST', `/session/${session}/url`, { url: `${origin}/app/` });
    const startedAt = Date.now();
    for (;;) {
        const state = await evaluate(`
            if (document.readyState === 'loading') return 'loading';
            const splash = document.getElementById('splash');
            const message = document.getElementById('splash-message');
            if (message && !message.hidden) return 'failed: ' + message.textContent;
            return !splash || splash.classList.contains('is-done') ? 'ready' : 'loading';
        `).catch(() => 'loading');
        if (state === 'ready') {
            break;
        }
        if (state.startsWith('failed') || Date.now() - startedAt > START_TIMEOUT) {
            throw new Error(`The loading screen did not give way to the app: ${state}.`);
        }
        await pause(250);
    }
    await evaluate(`
        window.campfireThrown = [];
        addEventListener('error', (event) => campfireThrown.push(String(event.message)));
        addEventListener('unhandledrejection', (event) => campfireThrown.push(String(event.reason)));
    `);
}

/** What the screen holds as screen readers are told it, as run_web_flows.mjs reads it. */
async function screen() {
    return await evaluate(`
        const find = (scope) => {
            const found = scope.getElementById && scope.getElementById('cmp_a11y_root');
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
            const label = element.getAttribute('aria-label') || '';
            if (!text && !label) continue;
            const box = element.getBoundingClientRect();
            const x = box.x + box.width / 2;
            const y = box.y + box.height / 2;
            if (x < 0 || y < 0 || x > innerWidth || y > innerHeight) continue;
            nodes.push({ text: text.slice(0, 200), label: label.slice(0, 200), x, y });
        }
        return nodes;
    `).catch(() => []);
}

const matches = (node, pattern) => [...node.text.split('\n'), ...node.label.split('\n')].some((said) => pattern.test(said));

async function waitFor(pattern, timeout = STEP_TIMEOUT) {
    const startedAt = Date.now();
    for (;;) {
        const node = (await screen()).find((candidate) => matches(candidate, pattern));
        if (node) {
            return node;
        }
        if (Date.now() - startedAt > timeout) {
            throw new Error(`${pattern} was not on screen in ${timeout / 1000} s: ${JSON.stringify((await screen()).map((one) => one.label || one.text)).slice(0, 1500)}`);
        }
        await pause(250);
    }
}

/** Presses the node matching the pattern with the mouse, once the screen holds the same nodes twice in a row. */
async function tap(pattern) {
    let before = null;
    for (const startedAt = Date.now(); Date.now() - startedAt < STEP_TIMEOUT;) {
        await waitFor(pattern);
        const now = JSON.stringify(await screen());
        if (now === before) {
            break;
        }
        before = now;
        await pause(300);
    }
    const { x, y } = await waitFor(pattern);
    await click(x, y);
}

async function click(x, y) {
    await ask('POST', `/session/${session}/actions`, {
        actions: [{
            type: 'pointer', id: 'mouse', parameters: { pointerType: 'mouse' },
            actions: [
                { type: 'pointerMove', duration: 0, origin: 'viewport', x: Math.round(x), y: Math.round(y) },
                { type: 'pointerDown', button: 0 },
                { type: 'pointerUp', button: 0 },
            ],
        }],
    });
}

/**
 * Presses the song's text in the part of it the window shows: a text of two thousand lines has its middle far below the
 * window, where the screen read above leaves it out.
 */
async function tapSongText() {
    const startedAt = Date.now();
    for (;;) {
        const point = await evaluate(`
            let found = null;
            const walk = (scope) => scope.querySelectorAll('*').forEach((element) => {
                if (element.getAttribute('role') === 'textbox' && element.textContent.includes(arguments[0])) found = element;
                if (element.shadowRoot) walk(element.shadowRoot);
            });
            walk(document);
            if (!found) return null;
            const box = found.getBoundingClientRect();
            const top = Math.max(box.top, 0);
            return { x: box.x + box.width / 2, y: (top + Math.min(box.bottom, innerHeight)) / 2 };
        `, `{title: ${TITLE}}`);
        if (point) {
            await click(point.x, point.y);
            return;
        }
        if (Date.now() - startedAt > STEP_TIMEOUT) {
            throw new Error('The editor did not show the song\'s text.');
        }
        await pause(250);
    }
}

/** The key actions of a letter, a name of KEYS, or keys held together ("Control+Backspace"). */
function keyActions(name, gap) {
    const keys = name.length === 1 ? [name] : name.split('+').map((key) => KEYS[key] ?? key);
    return [
        ...keys.map((value) => ({ type: 'keyDown', value })),
        ...keys.toReversed().map((value) => ({ type: 'keyUp', value })),
        ...(gap ? [{ type: 'pause', duration: gap }] : []),
    ];
}

/** Presses the keys in one go, [gap] milliseconds apart, without waiting for the page between them. */
async function press(keys, gap = 0) {
    await ask('POST', `/session/${session}/actions`, { actions: [{ type: 'key', id: 'keyboard', actions: keys.flatMap((key) => keyActions(key, gap)) }] });
}

/** Presses the keys while a frame of the page is long, so that all of them are in the browser before the page takes one. */
async function pressInLongFrame(keys) {
    await evaluate('setTimeout(() => { for (const end = performance.now() + 400; performance.now() < end;); }, 30);');
    await press(keys, 60);
}

/** The whole text of each text field, as the app holds it. */
async function fields() {
    return await evaluate(`
        const fields = [];
        const walk = (scope) => scope.querySelectorAll('*').forEach((element) => {
            if (element.getAttribute('role') === 'textbox') fields.push(element.textContent);
            if (element.shadowRoot) walk(element.shadowRoot);
        });
        walk(document);
        return fields;
    `);
}

/** Does the step and waits for a text field to pass the test; a failure is printed, kept, and the run goes on. */
async function step(name, act, passes) {
    let text = [];
    try {
        await act();
        for (const startedAt = Date.now(); Date.now() - startedAt < STEP_TIMEOUT / 3;) {
            text = await fields();
            if (text.some(passes)) {
                break;
            }
            await pause(100);
        }
        const thrown = await evaluate('return window.campfireThrown.splice(0);');
        if (thrown.length) {
            throw new Error(`the page threw ${thrown.join('; ')}`);
        }
        if (!text.some(passes)) {
            throw new Error(`the text ends with ${JSON.stringify(text.map((field) => field.slice(-70)))}`);
        }
        console.log(`Passed: ${name}.`);
    } catch (error) {
        failures.push(name);
        console.log(`FAILED: ${name}: ${error.message}`);
    }
}

const endsWith = (ending) => (field) => field.endsWith(ending);
const word = isMac ? 'Alt' : 'Control';
const command = isMac ? 'Meta' : 'Control';
// Through safaridriver an arrow held with Option says a control character for its key ("\u001c"), which no keyboard
// does and Compose takes for no arrow at all: the caret is moved a letter at a time there.
const twoWordsBack = browserName === 'safari' ? Array('beta gamma2'.length).fill('ArrowLeft') : Array(2).fill(`${word}+ArrowLeft`);

try {
    for (const startedAt = Date.now(); !session;) {
        try {
            ({ sessionId: session } = await ask('POST', '/session', { capabilities: { alwaysMatch: CAPABILITIES[browserName] } }));
        } catch (error) {
            if (Date.now() - startedAt > STEP_TIMEOUT) {
                throw error;
            }
            await pause(500);
        }
    }
    await ask('POST', `/session/${session}/window/rect`, { x: 0, y: 0, width: 1280, height: 900 });
    console.log(`Typing in ${browserName}: ${await evaluate('return navigator.userAgent;')}`);

    await startApp();
    await waitFor(/^Welcome to Campfire!$/, START_TIMEOUT);
    const first = await waitFor(/^Step 1 of \d+$/);
    const pages = Number((first.label || first.text).match(/of (\d+)/)[1]);
    for (let page = 2; page <= pages; page++) {
        await tap(/^Next$/);
        await waitFor(new RegExp(`^Step ${page} of ${pages}$`));
    }
    await tap(/^Start playing$/);
    await waitFor(/^House of the Rising Sun$/, 60_000);

    // The long song goes into the library behind the app's back, from a plain page of the origin (Firefox shows a .json in a viewer of its own that starts no worker), through
    // the only way of writing a file every browser has: a worker's access handle.
    await ask('POST', `/session/${session}/url`, { url: `${origin}/app/campfire.js.LICENSE.txt` });
    const lines = Array.from({ length: 2000 }, (_, index) => `[G]Line ${index + 1} of a long [C]song, sung to no [D]tune at all`);
    const planted = await evaluateAsync(`
        const [name, text, done] = arguments;
        const source = 'onmessage = async ({ data }) => { try {' +
            'let folder = await navigator.storage.getDirectory();' +
            'for (const part of ["library", "songs"]) folder = await folder.getDirectoryHandle(part, { create: true });' +
            'const handle = await (await folder.getFileHandle(data.name, { create: true })).createSyncAccessHandle();' +
            'handle.truncate(0); handle.write(new TextEncoder().encode(data.text)); handle.flush(); handle.close();' +
            'postMessage("written"); } catch (error) { postMessage(String(error)); } };';
        const worker = new Worker(URL.createObjectURL(new Blob([source], { type: 'text/javascript' })));
        worker.onmessage = ({ data }) => done(data);
        worker.onerror = (event) => done("the worker failed: " + event.message);
        navigator.locks.request('campfire-library', () => worker.postMessage({ name, text }));
    `, 'typed-two_thousand_lines.cho', `{title: ${TITLE}}\n{artist: Typed}\n\n${lines.join('\n')}\n`);
    if (planted !== 'written') {
        throw new Error(`The long song could not be put into the library: ${planted}.`);
    }
    await startApp();
    await tap(new RegExp(`^${TITLE}$`));
    // The first song opened asks how songs are laid out, over everything.
    await waitFor(/^How should songs be laid out\?$/);
    await tap(/^Confirm$/);
    while ((await screen()).some((node) => matches(node, /^How should songs be laid out\?$/))) {
        await pause(250);
    }
    await tap(/^Song actions$/);
    await tap(/^Edit song file$/);
    await tap(/^Text$/);
    await pause(1500);
    await tapSongText();
    await press([isMac ? 'Meta+ArrowDown' : 'Control+End']);
    await pause(1000);

    await step('a line typed after the last line break, key by key', () => press([...'[Am]Typed by hand'], 120), endsWith('at all\n[Am]Typed by hand'));
    await step('lines typed faster than the page answers', () => press(['Enter', ...'one', 'Enter', ...'two'], 15), endsWith('hand\none\ntwo'));
    await step('keys with no pause at all', () => press(['Enter', 'Backspace', 'Enter', ...'keyn', 'Backspace', ...'board']), endsWith('two\nkeyboard'));
    await step('a Backspace in a long frame stays behind its letter', async () => {
        await pressInLongFrame(['x', 'Backspace']);
        await press(['s']);
    }, endsWith('two\nkeyboards'));
    await step('a word typed in a long frame keeps its letters in order', () => pressInLongFrame([' ', ...'campfire songbook']), endsWith('keyboards campfire songbook'));
    await step('letters typed inside a line stay where they were typed', async () => {
        await press(['ArrowLeft', 'ArrowLeft', 'ArrowLeft', 'ArrowLeft'], 50);
        await pause(700);
        await press([...'XYZ'], 15);
    }, endsWith('songXYZbook'));
    await step('a chord typed inside a line closes where it was opened', async () => {
        await pressInLongFrame([...'[Em]']);
        await press([isMac ? 'Meta+ArrowDown' : 'Control+End']);
        await pause(700);
        await press(['!']);
    }, endsWith('songXYZ[Em]book!'));
    await step('a letter over a selection of a whole line replaces it', async () => {
        await press(['Enter', ...'gone'], 15);
        await pause(700);
        await press([isMac ? 'Meta+Shift+ArrowLeft' : 'Shift+Home']);
        await pause(700);
        await press(['k']);
    }, endsWith('book!\nk'));
    await step('letters and words deleted back to the line typed first', () => press([
        ...Array('\nk'.length + ' campfire songXYZ[Em]book!'.length).fill('Backspace'),
        `${word}+Backspace`, 'Backspace', `${word}+Backspace`, 'Backspace', `${word}+Backspace`, 'Backspace',
    ], 25), endsWith('at all\n[Am]Typed by hand'));
    await step('a letter typed on an empty last line lands on it', async () => {
        await press(['Enter']);
        await pause(700);
        await press(['z']);
    }, endsWith('hand\nz'));
    await step('letters typed between keys that move the caret land where it was moved to', () => press([
        'Enter', ...'alpha beta gamma', isMac ? 'Meta+ArrowLeft' : 'Home', '1', isMac ? 'Meta+ArrowRight' : 'End', '2',
        ...twoWordsBack, '3', 'ArrowRight', 'ArrowRight', '4', 'Delete',
    ], 40), endsWith('hand\nz\n1alpha 3be4a gamma2'));
    await step('a letter typed over everything leaves it alone', async () => {
        await press([`${command}+a`]);
        await pause(700);
        await press(['x']);
    }, (field) => field === 'x');
    console.log(failures.length ? `${failures.length} failed in ${browserName}: ${failures.join('; ')}.` : `Every step passed in ${browserName}.`);
    await finish(failures.length ? 1 : 0);
} catch (error) {
    console.error(`The run stopped: ${error.message}`);
    await finish(1);
}
