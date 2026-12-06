/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Starts the web distribution in headless Chrome, for tests.yml. Binaryen's optimizer and the dead code elimination of
// the production build change what runs, and what they break fails only in a browser, so the distribution is served
// under /app/ from localhost (a secure context, as the site's https is: OPFS, the Web Lock, and the service worker need
// one; a local origin also never asks the daily build.json the website counts) and loaded as a first visit, then again
// at the address of every screen the Android check's app links open (start_android_release_build.sh: the app links are
// the web's addresses), in the "?/" form the site's 404.html redirects a screen address to. Each load has to take the loading screen away within its time, which the page does
// only once the app drew its first frames, keep its address, and throw nothing: an uncaught error, a rejected promise,
// or a Wasm trap, which Chrome reports as uncaught too, an error on the console, or an exception the app printed fails
// it.
//
// Chrome is driven over its DevTools protocol on a pipe, which needs nothing beyond Node itself. CHROME_BIN (which the
// runner sets, as Karma reads it) names the browser, else the PATH's google-chrome or chromium, else macOS's Google
// Chrome.
//
//     node .github/scripts/start_web_release_build.mjs app/web/build/dist/wasmJs/productionExecutable

import { spawn } from 'node:child_process';
import { existsSync, mkdtempSync, readFileSync, rmSync, statSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { delimiter, extname, join, normalize, sep } from 'node:path';

const LOAD_TIMEOUT = 120_000;
const SETTLE = 5_000;
const SCREEN_TOUR_TIMEOUT = 600_000;
const TYPES = {
    '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm',
    '.json': 'application/json', '.css': 'text/css', '.png': 'image/png', '.svg': 'image/svg+xml', '.ttf': 'font/ttf',
    '.otf': 'font/otf', '.woff2': 'font/woff2', '.txt': 'text/plain', '.xml': 'application/xml',
};

const distribution = process.argv[2];
if (!distribution || !existsSync(join(distribution, 'index.html'))) {
    console.error(`::error::No web distribution at '${distribution}'.`);
    process.exit(2);
}
const root = normalize(distribution + sep);

const server = createServer((request, response) => {
    const path = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
    const file = path === '/app/' ? join(root, 'index.html') : normalize(join(root, path.slice('/app/'.length)));
    if (!path.startsWith('/app/') || !file.startsWith(root) || !existsSync(file) || !statSync(file).isFile()) {
        response.writeHead(404).end();
        return;
    }
    const type = TYPES[extname(file)] ?? 'application/octet-stream';
    response.writeHead(200, { 'Content-Type': type, 'Cache-Control': 'no-cache' });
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
// The sandbox is left out, since the runner's AppArmor refuses the user namespaces it is made of and the page is the
// build's own. A GPU there is not: WebGL, which Skia draws the canvas with, is SwiftShader's, which Chrome gives a page
// only when asked to.
const chrome = spawn(chromePath(), [
    '--headless', '--remote-debugging-pipe', `--user-data-dir=${profile}`, '--no-first-run', '--no-default-browser-check',
    '--no-sandbox', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--window-size=1280,800', 'about:blank',
], { stdio: ['ignore', 'ignore', 'pipe', 'pipe', 'pipe'] });
let chromeOutput = '';
chrome.stderr.on('data', (chunk) => {
    chromeOutput += chunk;
});

function finish(code, message) {
    if (message) {
        console.log(code === 0 ? message : `::error::${message}`);
    }
    if (code !== 0 && chromeOutput) {
        console.log(chromeOutput.split('\n').slice(-50).join('\n'));
    }
    chrome.kill('SIGKILL');
    server.close();
    // A killed Chrome's helpers may still be writing the profile for a moment, and a temporary folder left behind is
    // no reason to fail a check that has already been decided.
    try {
        rmSync(profile, { recursive: true, force: true, maxRetries: 10, retryDelay: 100 });
    } catch {
        // The runner's temporary folder is discarded with it.
    }
    process.exit(code);
}

chrome.on('exit', (code) => finish(1, `Chrome exited (${code}) before the check was done.`));

let nextId = 0;
const pending = new Map();
const thrown = [];
let screenTour = null;
let loadEvents = 0;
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
        } else if (message.method === 'Page.loadEventFired') {
            loadEvents++;
        } else if (message.method === 'Runtime.exceptionThrown') {
            const details = message.params.exceptionDetails;
            thrown.push(details.exception?.description ?? details.text);
        } else if (message.method === 'Runtime.consoleAPICalled') {
            // What the app prints is the console's (println), and the desktop's check fails on an exception it logs.
            const text = message.params.args.map((argument) => argument.value ?? argument.description ?? '').join(' ');
            if (/Screen tour (passed|failed)/.test(text)) {
                screenTour = text;
            } else if (message.params.type === 'error' || message.params.type === 'assert' || text.includes('Exception')) {
                thrown.push(`console.${message.params.type}: ${text}`);
            }
        }
    }
});

function send(method, params = {}, sessionId = undefined) {
    const id = ++nextId;
    chrome.stdio[3].write(JSON.stringify({ id, method, params, sessionId }) + '\0');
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

const { targetInfos } = await send('Target.getTargets');
const { targetId } = targetInfos.find((target) => target.type === 'page');
const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
const page = (method, params) => send(method, params, sessionId);
await page('Runtime.enable');
await page('Page.enable');

async function evaluate(expression) {
    return (await page('Runtime.evaluate', { expression, returnByValue: true })).result.value;
}

/** Loads the page at the address, waits for the app to take the loading screen away, then for it to settle. */
async function load(address, expectedPath) {
    const startedAt = Date.now();
    const loadsBefore = loadEvents;
    await page('Page.navigate', { url: `${origin}/app/${address}` });
    for (;;) {
        if (thrown.length) {
            finish(1, `The web release build threw while loading ${expectedPath}: ${thrown.join('\n')}`);
        }
        const state = await evaluate(`(() => {
            const splash = document.getElementById('splash');
            const message = document.getElementById('splash-message');
            if (message && !message.hidden) return 'failed: ' + message.textContent;
            return !splash || splash.classList.contains('is-done') ? 'ready' : 'loading';
        })()`).catch(() => 'loading');
        // Until the new page's load event, the document asked may still be the one before it.
        if (state === 'ready' && loadEvents > loadsBefore) {
            break;
        }
        if (state.startsWith('failed')) {
            finish(1, `The web release build showed its loading failure at ${expectedPath}: ${state}`);
        }
        if (Date.now() - startedAt > LOAD_TIMEOUT) {
            finish(1, `The web release build did not draw ${expectedPath} in ${LOAD_TIMEOUT / 1000} s.`);
        }
        await new Promise((resolve) => setTimeout(resolve, 250));
    }
    await new Promise((resolve) => setTimeout(resolve, SETTLE));
    if (thrown.length) {
        finish(1, `The web release build threw after drawing ${expectedPath}: ${thrown.join('\n')}`);
    }
    const path = await evaluate('location.pathname');
    if (path !== expectedPath) {
        finish(1, `The web release build left ${expectedPath} for ${path}.`);
    }
    console.log(`Drawn in ${((Date.now() - startedAt - SETTLE) / 1000).toFixed(1)} s: ${expectedPath}.`);
}

try {
    await load('', '/app/songs');
    // What a first visit opens over the songs (the onboarding, or What's new) would be opened again by the next load
    // instead of its address until it is left, which Escape does as it would for a user.
    for (const type of ['keyDown', 'keyUp']) {
        await page('Input.dispatchKeyEvent', { type, key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
    }
    await new Promise((resolve) => setTimeout(resolve, SETTLE));
    // Every screen start_android_release_build.sh opens by an app link, which is a web address (BrowserRoutes), by the
    // demo library's file names. New song and Paste a song name no place, and the web opens its home screen for them.
    // The editor is last, as there, though with nothing unsaved it holds no later load back.
    const song = 'traditional_american-house_of_the_rising_sun';
    const setlistSong = 'getting_started/traditional_american-home_on_the_range_my_western_home';
    for (const [address, expectedPath] of [
        ['setlists', 'setlists'], ['metronome', 'metronome'], ['tuner', 'tuner'], ['chords', 'chords'],
        ['scales', 'scales'],
        ['settings', 'settings/general'], ['settings/about', 'settings/about'], [`song/${song}`, `song/${song}`],
        [`setlist/${setlistSong}`, `setlist/${setlistSong}`], [`song/${song}/edit`, `song/${song}/edit`],
    ]) {
        await load(`?/${address}`, `/app/${expectedPath}`);
    }
    // Every screen, dialog, and menu, which the app tours by itself, offline, when a global says so before its scripts
    // run (ScreenTour), which nothing but this protocol can set: waited for by its line, bounded, never for a fixed time.
    // Not load(), since the tour leaves the address it was opened at before load() would look at it.
    await page('Page.addScriptToEvaluateOnNewDocument', { source: 'globalThis.campfireScreenTour = true;' });
    const tourStartedAt = Date.now();
    await page('Page.navigate', { url: `${origin}/app/` });
    while (screenTour === null && !thrown.length && Date.now() - tourStartedAt < SCREEN_TOUR_TIMEOUT) {
        await new Promise((resolve) => setTimeout(resolve, 1_000));
    }
    if (thrown.length) {
        finish(1, `The web release build threw during the screen tour: ${thrown.join('\n')}`);
    }
    if (!screenTour?.includes('Screen tour passed')) {
        finish(1, `The web release build's screen tour did not pass: ${screenTour ?? `no word in ${SCREEN_TOUR_TIMEOUT / 1000} s`}.`);
    }
    console.log(screenTour);
} catch (error) {
    finish(1, `Chrome could not be driven: ${error.message}`);
}
finish(0, 'The web release build started, drew every address, and toured every screen.');
