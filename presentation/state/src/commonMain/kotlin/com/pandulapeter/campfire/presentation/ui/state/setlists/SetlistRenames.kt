/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

/**
 * The setlists renamed between two readings of the library, old file name to new, each reading being the songs of every
 * setlist in their order, by its file name: their names alone, or with how each is played, where that has to be the same.
 *
 * A setlist's file follows its title, and nothing says that one was renamed: a rename made on another device arrives as a
 * deletion and a new file. So a setlist gone and one that appeared are taken for the same one where each is the only such
 * one with its songs. Its title and its day are no part of that, since both can be edited at once.
 */
fun <T> setlistRenames(previous: Map<String, List<T>>, current: Map<String, List<T>>): Map<String, String> {
    val appeared = current.keys.filter { it !in previous }.groupBy { current[it] }
    return previous.keys.filter { it !in current }.groupBy { previous[it] }.mapNotNull { (songs, gone) ->
        val renamed = appeared[songs]?.singleOrNull()
        if (renamed == null || gone.size > 1) null else gone.single() to renamed
    }.toMap()
}
