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
 * The function [PAGE_SNAPSHOT_SCRIPT] reads the songs with that a page states for search engines (schema.org's
 * `MusicRecording`, `MusicComposition`, and `SheetMusic` in its JSON-LD), kept apart only for the size of the file: each
 * one's title and its performer, or else whoever wrote it, in the page's order. The page's own song is among the ones it
 * only links to, and which one it is is not decided here. A block that is no JSON is left out. The names are read out of
 * character references twice, as some sites escape them before they write the JSON.
 */
internal const val PAGE_STATED_SONGS_SCRIPT = """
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
"""
