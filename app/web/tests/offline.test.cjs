/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The pure half of keeping the web build in the browser, run with `node --test app/web/tests/offline.test.cjs`: what
// service-worker.js does with a request, the decisions index.html takes about what to download, what to start and what
// to delete, and how it reads and keeps the shared links the address carries. Both are run as they are shipped - the
// worker file whole, and the page's own campfire-launch script.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const resources = path.join(__dirname, '../src/wasmJsMain/resources');

const worker = vm.createContext({ URL });
vm.runInContext(fs.readFileSync(path.join(resources, 'service-worker.js'), 'utf8'), worker);
const route = (address, mode = 'cors', method = 'GET') => worker.campfireRoute(method, mode, address, SCOPE);

const page = fs.readFileSync(path.join(resources, 'index.html'), 'utf8');
const launchScript = page.match(/<script id="campfire-launch"[^>]*>([\s\S]*?)<\/script>/)[1];
const window = {};
vm.runInContext(launchScript, vm.createContext({ window, URL, URLSearchParams, JSON, Object, AbortController, setTimeout, clearTimeout }));
const launch = window.campfireLaunch;

const SCOPE = 'https://campfire-songbook.com/app/';
const digest = character => character.repeat(64);
const FILES = {
    'campfire.js': { sha256: digest('a'), size: 10 },
    'abc.wasm': { sha256: digest('b'), size: 20 },
    'composeResources/x/font/inter regular.ttf': { sha256: digest('c'), size: 30 },
};
const plain = value => JSON.parse(JSON.stringify(value));

test('the worker answers a navigation to the folder with the kept page, whatever its query string', () => {
    assert.deepEqual(plain(route(SCOPE, 'navigate')), { action: 'page' });
    assert.deepEqual(plain(route(`${SCOPE}?code=abc&state=def`, 'navigate')), { action: 'page' });
    assert.deepEqual(plain(route(`${SCOPE}?/song/x.cho`, 'navigate')), { action: 'page' });
    assert.deepEqual(plain(route(`${SCOPE}index.html`, 'navigate')), { action: 'page' });
});

test('the worker sends a screen\'s address to the form the site\'s 404 page produces', () => {
    assert.deepEqual(plain(route(`${SCOPE}song/green_day-basket_case.cho`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/song/green_day-basket_case.cho`,
    });
    assert.deepEqual(plain(route(`${SCOPE}settings/library/?code=a&state=b`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/settings/library&code=a~and~state=b`,
    });
    assert.deepEqual(plain(route(`${SCOPE}setlist/s%C3%A9t.setlist.json/a.cho`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/setlist/s%C3%A9t.setlist.json/a.cho`,
    });
    assert.deepEqual(plain(route(`${SCOPE}import`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/import`,
    });
    assert.deepEqual(plain(route(`${SCOPE}tuner`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/tuner`,
    });
    assert.deepEqual(plain(route(`${SCOPE}chords`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/chords`,
    });
    assert.deepEqual(plain(route(`${SCOPE}scales`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/scales`,
    });
    assert.deepEqual(plain(route(`${SCOPE}songs`, 'navigate')), {
        action: 'redirect',
        location: `${SCOPE}?/songs`,
    });
});

test('the worker and the development server know every first segment the app writes', () => {
    const routesOf = file => JSON.parse(fs.readFileSync(file, 'utf8').match(/var ROUTES = (\[[^\]]*\]);/)[1].replace(/'/g, '"'));
    const browserRoutes = fs.readFileSync(
        path.join(__dirname, '../../../presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/navigation/BrowserRoutes.kt'),
        'utf8',
    );
    // Every segment constant starts an address but the bare root, an editor's trailing "edit", and "preferences" and
    // "sharing", Settings tabs' old addresses read only after "settings/".
    const segments = [...browserRoutes.matchAll(/private const val [A-Z_]+ = "([^"]*)"/g)]
        .map(match => match[1])
        .filter(segment => !['', 'edit', 'preferences', 'sharing'].includes(segment));
    const worker = routesOf(path.join(resources, 'service-worker.js'));
    assert.deepEqual([...worker].sort(), [...segments].sort());
    assert.deepEqual(routesOf(path.join(__dirname, '../webpack.config.d/routes.js')), worker);
});

test('the worker leaves alone what is not the app\'s', () => {
    assert.equal(route(`${SCOPE}unknown/page`, 'navigate'), null);
    assert.equal(route('https://campfire-songbook.com/', 'navigate'), null);
    assert.equal(route('https://campfire-songbook.com/privacy/'), null);
    assert.equal(route('https://api.dropboxapi.com/2/files/list_folder', 'cors', 'POST'), null);
    assert.equal(route('https://coverartarchive.org/release-group/x/front-250'), null);
    assert.equal(route(`${SCOPE}campfire.js`, 'no-cors', 'POST'), null);
});

test('the worker always sends build.json, its daily copy, and itself to the network', () => {
    assert.equal(route(`${SCOPE}build.json?launch=abc`), null);
    assert.equal(route(`${SCOPE}daily/build.json?launch=abc`), null);
    assert.equal(route(`${SCOPE}service-worker.js`), null);
});

test('the worker answers every other file of the folder from the cache by its exact address', () => {
    assert.deepEqual(plain(route(`${SCOPE}campfire.js?v=0123456789abcdef`, 'no-cors')), { action: 'cache' });
    assert.deepEqual(plain(route(`${SCOPE}composeResources/x/values/strings.commonMain.cvr?v=1`)), { action: 'cache' });
    assert.deepEqual(plain(route(`${SCOPE}index.html`)), { action: 'cache' });
});

test('a file is kept under the address the page asks for it with', () => {
    assert.equal(launch.addressOf('campfire.js', FILES['campfire.js'], SCOPE), `${SCOPE}campfire.js?v=aaaaaaaaaaaaaaaa`);
    assert.equal(
        launch.addressOf('composeResources/x/font/inter regular.ttf', FILES['composeResources/x/font/inter regular.ttf'], SCOPE),
        `${SCOPE}composeResources/x/font/inter%20regular.ttf?v=cccccccccccccccc`,
    );
});

test('a page that lost its graphics starts again by itself once a minute at most', () => {
    const lostAt = 1_000_000;
    assert.equal(launch.isAfterGraphicsLoss(null, lostAt), false);
    assert.equal(launch.isAfterGraphicsLoss(String(lostAt), lostAt + 5_000), true);
    assert.equal(launch.isAfterGraphicsLoss(String(lostAt), lostAt + 60_000), false);
    // A clock set back, and a note that is none of the page's.
    assert.equal(launch.isAfterGraphicsLoss(String(lostAt), lostAt - 5_000), false);
    assert.equal(launch.isAfterGraphicsLoss('soon', lostAt), false);
});

test('a build is missing exactly the files the cache does not hold under their own version', () => {
    const all = launch.missingFiles(FILES, [], SCOPE).map(file => file.path);
    assert.deepEqual(plain(all), ['abc.wasm', 'campfire.js', 'composeResources/x/font/inter regular.ttf']);
    const kept = [
        SCOPE,
        launch.addressOf('campfire.js', FILES['campfire.js'], SCOPE),
        `${SCOPE}abc.wasm?v=dddddddddddddddd`,
    ];
    const missing = launch.missingFiles(FILES, kept, SCOPE);
    assert.deepEqual(plain(missing.map(file => file.path)), ['abc.wasm', 'composeResources/x/font/inter regular.ttf']);
    assert.equal(missing[0].address, `${SCOPE}abc.wasm?v=bbbbbbbbbbbbbbbb`);
    assert.equal(missing[0].entry.size, 20);
    const everything = Object.keys(FILES).map(file => launch.addressOf(file, FILES[file], SCOPE));
    assert.equal(launch.missingFiles(FILES, everything, SCOPE).length, 0);
});

test('the largest files are downloaded first, and the list given is left as it was', () => {
    const missing = launch.missingFiles(FILES, [], SCOPE);
    assert.deepEqual(plain(launch.downloadOrder(missing)).map(file => file.entry.size), [30, 20, 10]);
    assert.deepEqual(plain(missing).map(file => file.path), Object.keys(FILES).sort());
});

test('a file is asked for again only after a failure that may pass, and only twice', () => {
    for (const status of [0, 429, 500, 503]) {
        assert.ok(launch.retryDelay(1, status) > 0);
        assert.ok(launch.retryDelay(2, status) > launch.retryDelay(1, status));
        assert.equal(launch.retryDelay(3, status), null);
    }
    for (const status of [null, 200, 403, 404]) {
        assert.equal(launch.retryDelay(1, status), null);
    }
});

test('a download that went silent is asked for again at once, and only once', () => {
    assert.equal(launch.retryDelay(1, -1), 0);
    assert.equal(launch.retryDelay(2, -1), null);
    assert.equal(launch.retryDelay(3, -1), null);
});

test('the bar goes on after an update only on the page of the build it downloaded', () => {
    const note = launch.progressNote('b2', 0.85);
    assert.equal(launch.resumedShare(note, 'b2', 0.92), 0.85);
    assert.equal(launch.resumedShare(launch.progressNote('b2', 0.99), 'b2', 0.92), 0.92);
    assert.equal(launch.resumedShare(note, 'a1', 0.92), 0);
    for (const unreadable of [null, '', 'b2', 'b2:', 'b2:x', 'b2:-1']) {
        assert.equal(launch.resumedShare(unreadable, 'b2', 0.92), 0);
    }
});

test('only what the build does not name is deleted, and never the kept page', () => {
    const own = launch.addressOf('campfire.js', FILES['campfire.js'], SCOPE);
    const other = `${SCOPE}abc.wasm?v=dddddddddddddddd`;
    assert.deepEqual(plain(launch.staleAddresses(FILES, [SCOPE, own, other], SCOPE)), [other]);
});

test('the files of an update that failed in this launch are kept for the next attempt', () => {
    const own = launch.addressOf('campfire.js', FILES['campfire.js'], SCOPE);
    const next = { 'abc.wasm': { sha256: digest('d'), size: 20 } };
    const downloaded = launch.addressOf('abc.wasm', next['abc.wasm'], SCOPE);
    assert.deepEqual(plain(launch.staleAddresses(FILES, [SCOPE, own, downloaded], SCOPE, next)), []);
    assert.deepEqual(plain(launch.staleAddresses(FILES, [SCOPE, own, downloaded], SCOPE, null)), [downloaded]);
});

test('a kept page is recognized by the id the build wrote into it', () => {
    const id = '0123456789abcdef';
    assert.equal(launch.isPageOf(`var build = {"id":"${id}","binaryCount":2};`, id), true);
    assert.equal(launch.isPageOf('var build = {"id":"fedcba9876543210","binaryCount":2};', id), false);
    assert.equal(launch.isPageOf(page, id), false);
    assert.equal(launch.isPageOf(null, id), false);
});

test('only a build\'s own answer is taken from build.json', () => {
    const answer = { id: 'a', page: digest('e'), files: FILES };
    assert.equal(launch.parseAnswer(answer), answer);
    assert.equal(launch.parseAnswer(null), null);
    assert.equal(launch.parseAnswer({ id: 'a', files: FILES }), null);
    assert.equal(launch.parseAnswer({ id: 1, page: 'x', files: FILES }), null);
    assert.equal(launch.parseAnswer({ id: 'a', page: 'x' }), null);
});

const DAY = 20428;
const MILLIS_PER_DAY = 86400000;
const SITE = 'https://campfire-songbook.com';

test('only the website\'s own origin ever asks the daily copy, so no local or test server is counted', () => {
    assert.equal(launch.deploymentPath(null, DAY * MILLIS_PER_DAY, 'http://localhost:8080'), 'build.json');
    assert.equal(launch.deploymentPath(null, DAY * MILLIS_PER_DAY, 'http://127.0.0.1:41234'), 'build.json');
    assert.equal(launch.deploymentPath(null, DAY * MILLIS_PER_DAY, 'https://www.campfire-songbook.com'), 'build.json');
    assert.equal(launch.deploymentPath(null, DAY * MILLIS_PER_DAY, 'https://pandulapeter.github.io'), 'build.json');
    assert.equal(launch.deploymentPath(null, DAY * MILLIS_PER_DAY, 'null'), 'build.json');
});

test('the first ask of each UTC day goes to the daily copy of build.json', () => {
    assert.equal(launch.deploymentPath(null, DAY * MILLIS_PER_DAY, SITE), 'daily/build.json');
    assert.equal(launch.deploymentPath(String(DAY - 1), DAY * MILLIS_PER_DAY + 5, SITE), 'daily/build.json');
    assert.equal(launch.deploymentPath('not a day', DAY * MILLIS_PER_DAY, SITE), 'daily/build.json');
});

test('once the daily copy has answered that UTC day every other ask goes to build.json', () => {
    assert.equal(launch.deploymentPath(String(DAY), DAY * MILLIS_PER_DAY, SITE), 'build.json');
    assert.equal(launch.deploymentPath(String(DAY), (DAY + 1) * MILLIS_PER_DAY - 1, SITE), 'build.json');
    assert.equal(launch.deploymentPath(String(DAY), (DAY + 1) * MILLIS_PER_DAY, SITE), 'daily/build.json');
});

test('the UTC day is counted from 1970-01-01 whatever the time zone', () => {
    assert.equal(launch.utcDay(Date.UTC(2025, 11, 6, 0, 0, 0)), launch.utcDay(Date.UTC(2025, 11, 6, 23, 59, 59)));
    assert.equal(launch.utcDay(Date.UTC(2025, 11, 7)) - launch.utcDay(Date.UTC(2025, 11, 6, 23, 59, 59)), 1);
    assert.equal(launch.utcDay(0), 0);
});

test('another build is downloaded once per tab, and nothing else is', () => {
    assert.equal(launch.nextStep('a', null, null), 'keep');
    assert.equal(launch.nextStep('a', { id: 'a' }, null), 'keep');
    assert.equal(launch.nextStep('a', { id: 'b' }, null), 'update');
    assert.equal(launch.nextStep('a', { id: 'b' }, 'c'), 'update');
    assert.equal(launch.nextStep('a', { id: 'b' }, 'b'), 'keep');
});

test('a kept build is whole only with its page, its worker and every file of its map', () => {
    const everything = Object.keys(FILES).map(file => launch.addressOf(file, FILES[file], SCOPE));
    assert.equal(launch.isComplete(FILES, [SCOPE, ...everything], SCOPE, true, true), true);
    assert.equal(launch.isComplete(FILES, [SCOPE, ...everything], SCOPE, false, true), false);
    assert.equal(launch.isComplete(FILES, [SCOPE, ...everything], SCOPE, true, false), false);
    assert.equal(launch.isComplete(FILES, [SCOPE, ...everything.slice(1)], SCOPE, true, true), false);
});

test('build.json is waited for briefly only for a whole kept build that no late answer has overtaken', () => {
    assert.equal(launch.answerWindow(true, null, 'a'), 800);
    assert.equal(launch.answerWindow(false, null, 'a'), 3000);
    assert.equal(launch.answerWindow(true, 'other', 'a'), 3000);
    assert.equal(launch.answerWindow(false, 'other', 'a'), 3000);
    assert.equal(launch.answerWindow(true, 'a', 'a'), 800);
});

test('a page restored from the back/forward cache starts again only when another page claimed the library meanwhile', () => {
    assert.equal(launch.isClaimedElsewhere('a', 'a'), false);
    assert.equal(launch.isClaimedElsewhere('a', 'b'), true);
    assert.equal(launch.isClaimedElsewhere('a', null), true);
    assert.equal(launch.isClaimedElsewhere(null, 'a'), true);
});

/** The browser's lock manager for one lock, held by another page until [release] is called. */
function heldLocks() {
    const waiting = [];
    return {
        release: () => waiting.splice(0).forEach(grant => grant()),
        request: (name, { ifAvailable, signal }, callback) => new Promise((resolve, reject) => {
            if (ifAvailable) {
                resolve(callback(null));
                return;
            }
            waiting.push(() => resolve(callback({ name })));
            signal.addEventListener('abort', () => {
                waiting.length = 0;
                reject(signal.reason);
            });
        }),
    };
}
const claim = (locks, patience) => new Promise(resolve => {
    launch.claimLibrary(locks, patience, () => resolve('granted'), () => resolve('refused'));
});

test('a starting page waits for the page before it to let go of the library', async () => {
    const locks = heldLocks();
    const answer = claim(locks, 60_000);
    locks.release();
    assert.equal(await answer, 'granted');
});

test('a library another tab keeps is refused once the patience is over', async () => {
    assert.equal(await claim(heldLocks(), 1), 'refused');
});

test('a page without patience is refused a taken library at once', async () => {
    assert.equal(await claim(heldLocks(), 0), 'refused');
});

test('a browser that has no locks, or refuses them, starts the app', async () => {
    assert.equal(await claim(undefined, 60_000), 'granted');
    assert.equal(await claim({ request: () => Promise.reject(new Error('SecurityError')) }, 60_000), 'granted');
});

const PAYLOAD = '1.setlist.abcdefghijklmnop.abc123def456ghi789jkl.0a1b2c3d4e5f6g7h8i9j0k1l2.Sunday%20Set';

test('a shared link\'s payload is taken from the fragment, whatever version it is', () => {
    assert.equal(launch.sharedLinkPayload(`#${PAYLOAD}`), PAYLOAD);
    assert.equal(launch.sharedLinkPayload('#2.album.whatever.comes.next'), '2.album.whatever.comes.next');
    assert.equal(launch.sharedLinkPayload('#1.song.abcdefghijklmnop.a.b.%C3%A9~_-'), '1.song.abcdefghijklmnop.a.b.%C3%A9~_-');
});

test('any other fragment is left alone', () => {
    assert.equal(launch.sharedLinkPayload(''), null);
    assert.equal(launch.sharedLinkPayload('#'), null);
    assert.equal(launch.sharedLinkPayload(PAYLOAD), null);
    assert.equal(launch.sharedLinkPayload('#0.setlist.x'), null);
    assert.equal(launch.sharedLinkPayload('#1'), null);
    assert.equal(launch.sharedLinkPayload('#1.'), null);
    assert.equal(launch.sharedLinkPayload('#section'), null);
    assert.equal(launch.sharedLinkPayload(`#${PAYLOAD} and more`), null);
    assert.equal(launch.sharedLinkPayload('#1.song.<script>'), null);
    assert.equal(launch.sharedLinkPayload(`#1.${'a'.repeat(4096)}`), null);
    assert.equal(launch.sharedLinkPayload(null), null);
});

test('the stored links are read back, and anything unreadable holds none', () => {
    assert.deepEqual(plain(launch.readSharedLinks(JSON.stringify([PAYLOAD, '2.next']))), [PAYLOAD, '2.next']);
    assert.deepEqual(plain(launch.readSharedLinks(null)), []);
    assert.deepEqual(plain(launch.readSharedLinks('not json')), []);
    assert.deepEqual(plain(launch.readSharedLinks('{"a":1}')), []);
    assert.deepEqual(plain(launch.readSharedLinks(JSON.stringify([PAYLOAD, 3, 'section', null]))), [PAYLOAD]);
});

test('a link is kept once, after the ones already waiting, and only a link is kept', () => {
    assert.deepEqual(plain(launch.withSharedLinks([], [PAYLOAD])), [PAYLOAD]);
    assert.deepEqual(plain(launch.withSharedLinks(['2.first'], [PAYLOAD, '2.first', PAYLOAD])), ['2.first', PAYLOAD]);
    assert.deepEqual(plain(launch.withSharedLinks([PAYLOAD], ['section', 7, null])), [PAYLOAD]);
});

test('a link handed on leaves the list, and the others stay in order', () => {
    assert.deepEqual(plain(launch.withoutSharedLink(['2.a', PAYLOAD, '2.b'], PAYLOAD)), ['2.a', '2.b']);
    assert.deepEqual(plain(launch.withoutSharedLink(['2.a'], PAYLOAD)), ['2.a']);
});

test('only the audience\'s address makes a page the audience\'s, which then says its language', () => {
    assert.equal(launch.displayLanguage('?display=hu'), 'hu');
    assert.equal(launch.displayLanguage('?display'), '');
    assert.equal(launch.displayLanguage(''), null);
    assert.equal(launch.displayLanguage('?code=display&state=x'), null);
});

test('the audience\'s page starts without asking for the library\'s lock', () => {
    const start = page.slice(page.lastIndexOf('if (!isBrowserSupported())'));
    const ofDisplay = start.slice(start.indexOf('} else if (window.campfireLaunch.displayLanguage('));
    const display = ofDisplay.slice(0, ofDisplay.indexOf('} else {'));
    assert.match(display, /startApp\(\)/);
    assert.doesNotMatch(display, /claimLibrary|launch\(\)/);
});
