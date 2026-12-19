/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.data.source.local.implementation.storage.file

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.Promise

/**
 * A JavaScript function answering whether a file name is one of the library's rather than a hidden file: the writer's
 * journal, its commit marker, and its new-file marker (`OpfsWriter`), and Chrome's swap file for a writable stream. Every
 * listing leaves the same ones out, so the test is written once and put into each `js()` block, which takes a constant.
 */
private const val IS_SHOWN_NAME = "function (name) { return !name.endsWith('.campfire-tmp') && !name.endsWith('.campfire-commit') " +
    "&& !name.endsWith('.campfire-new') && !name.endsWith('.crswap'); }"

internal fun isOpfsAvailable(): Boolean =
    js("typeof navigator !== 'undefined' && navigator.storage != null && typeof navigator.storage.getDirectory === 'function'")

internal fun opfsRoot(): Promise<JsAny?> = js("navigator.storage.getDirectory()")

internal fun getDirectoryHandle(parent: JsAny, name: String): Promise<JsAny?> = js("parent.getDirectoryHandle(name, { create: true })")

/**
 * Resolves to `null` instead of rejecting with a `NotFoundError` when the file is not there, or a `TypeMismatchError`
 * when a directory is under its name, which is no file either, as `listEntries` leaves it out. Every other rejection is
 * passed on: a file that is there but cannot be reached is not the same as a missing one.
 */
internal fun getFileHandle(parent: JsAny, name: String): Promise<JsAny?> = js(
    """parent.getFileHandle(name).catch(function (error) {
        if (error && (error.name === 'NotFoundError' || error.name === 'TypeMismatchError')) return null;
        throw error;
    })"""
)

/**
 * Every file of the directory as name, size and last modification time, separated by control characters.
 *
 * An entry that is gone by the time it is asked for its file is left out rather than failing the listing: a sync run
 * deletes files while the live rescan is listing the same directory, and on one thread the two interleave at every
 * `await`. A `NotFoundError` there says the file is not in the directory any more, which is what leaving it out of
 * the listing says too. Every other rejection still fails the listing, since a file that is there and cannot be
 * reached must never be reported as absent - sync plans a deletion for a file it cannot see.
 */
internal fun listEntries(directory: JsAny): Promise<JsString?> = js(
    """(async function () {
        var field = String.fromCharCode(0);
        var isShown = $IS_SHOWN_NAME;
        var handles = [];
        for await (var entry of directory.entries()) if (entry[1].kind === 'file' && isShown(entry[0])) handles.push(entry);
        var files = await Promise.all(handles.map(function (entry) {
            return entry[1].getFile().catch(function (error) { if (error && error.name === 'NotFoundError') return null; throw error; });
        }));
        var entries = [];
        for (var i = 0; i < handles.length; i++) if (files[i]) entries.push(handles[i][0] + field + files[i].size + field + files[i].lastModified);
        return entries.join(String.fromCharCode(1));
    })()"""
)

internal fun listEntryNames(directory: JsAny): Promise<JsString?> = js(
    """(async function () {
        var isShown = $IS_SHOWN_NAME;
        var names = [];
        for await (var name of directory.keys()) if (isShown(name)) names.push(name);
        return names.join(String.fromCharCode(1));
    })()"""
)

/**
 * The handle of every file of the directory by its name, hidden files left out as in `listEntryNames`, for
 * `readFileScans`: the listing hands the handles over anyway, and asking for each one again by name was a third of what
 * reading a large library took. The handles stay in JavaScript, so nothing crosses into Kotlin per entry.
 */
internal fun listFileHandles(directory: JsAny): Promise<JsAny> = js(
    """(async function () {
        var isShown = $IS_SHOWN_NAME;
        var handles = new Map();
        for await (var handle of directory.values()) if (handle.kind === 'file' && isShown(handle.name)) handles.set(handle.name, handle);
        return handles;
    })()"""
)

internal fun fileHandleNames(handles: JsAny): String = js("Array.from(handles.keys()).join(String.fromCharCode(1))")

/**
 * The size and the last modification time of one file, separated by the same control character `listEntries` uses.
 * Resolves to `null` for a file deleted between the handle and the question, which `info`'s contract calls missing.
 */
internal fun fileInfo(handle: JsAny): Promise<JsString?> = js(
    """handle.getFile().then(function (file) {
        return file.size + String.fromCharCode(0) + file.lastModified;
    }).catch(function (error) {
        if (error && error.name === 'NotFoundError') return null;
        throw error;
    })"""
)

/**
 * The text of every file of [names] (separated by the same control character `listEntries` uses), all of them asked
 * for at once, one answer each and in order: the text as `TextDecoder` reads it behind a leading NUL, a lone SOH where
 * the file has to be decoded by `decodeLibraryText` instead (not valid UTF-8, or a NUL in it), `null` for a file that
 * is not there, and STX with the error's name and message for one that is there and could not be read. A failure is its
 * own answer rather than the batch's, and the texts cross into Kotlin as strings, where bytes would cross one call each.
 * A directory under the name is `null`, as for `getFileHandle`.
 */
internal fun readFileTexts(directory: JsAny, names: String): Promise<JsArray<JsString?>> = js(
    """Promise.all((names.length === 0 ? [] : names.split(String.fromCharCode(1))).map(function (name) {
        return directory.getFileHandle(name).then(function (handle) { return handle.getFile(); }).then(function (file) {
            return file.arrayBuffer();
        }).then(function (buffer) {
            var text;
            try { text = new TextDecoder('utf-8', { fatal: true }).decode(buffer); }
            catch (error) { return String.fromCharCode(1); }
            return text.indexOf(String.fromCharCode(0)) >= 0 ? String.fromCharCode(1) : String.fromCharCode(0) + text;
        }).catch(function (error) {
            if (error && (error.name === 'NotFoundError' || error.name === 'TypeMismatchError')) return null;
            return String.fromCharCode(2) + ((error && error.name) || 'Error') + ': ' + ((error && error.message) || String(error));
        });
    }))"""
)

/**
 * `readFileTexts` for a library scan, which also answers each file's size and last modification time from the one
 * `getFile()` per name: behind the leading character come the size and the date, each followed by a space, and then
 * the text where the browser could decode it. ETX with the size and the date is a file larger than [maxSize], which is
 * never read. A name that is a directory resolves to `null` like a file that is not there, since leaving it out of the
 * listing is what `listEntries` does.
 *
 * A name in [handles] (from `listFileHandles`, or `null`) is read through its handle, which is taken out of the map, so
 * the map empties as the scan goes and no handle is used twice. A handle that answers the file is not there is asked
 * again by name: Firefox ties a handle to the file it was listed for, not to its name, so a file written anew since the
 * listing would otherwise be missing.
 */
internal fun readFileScans(directory: JsAny, handles: JsAny?, names: String, maxSize: Double): Promise<JsArray<JsString?>> = js(
    """Promise.all((names.length === 0 ? [] : names.split(String.fromCharCode(1))).map(function (name) {
        var byName = function () { return directory.getFileHandle(name).then(function (handle) { return handle.getFile(); }); };
        var listed = handles && handles.get(name);
        if (listed) handles.delete(name);
        var file = listed ? listed.getFile().catch(function (error) {
            if (error && (error.name === 'NotFoundError' || error.name === 'TypeMismatchError')) return byName();
            throw error;
        }) : byName();
        return file.then(function (file) {
            var head = file.size + ' ' + file.lastModified;
            if (file.size > maxSize) return String.fromCharCode(3) + head;
            return file.arrayBuffer().then(function (buffer) {
                var text;
                try { text = new TextDecoder('utf-8', { fatal: true }).decode(buffer); }
                catch (error) { return String.fromCharCode(1) + head; }
                return text.indexOf(String.fromCharCode(0)) >= 0 ? String.fromCharCode(1) + head : String.fromCharCode(0) + head + ' ' + text;
            });
        }).catch(function (error) {
            if (error && (error.name === 'NotFoundError' || error.name === 'TypeMismatchError')) return null;
            return String.fromCharCode(2) + ((error && error.name) || 'Error') + ': ' + ((error && error.message) || String(error));
        });
    }))"""
)

internal const val FIELD_SEPARATOR_CODE = 0
internal const val ENTRY_SEPARATOR_CODE = 1
