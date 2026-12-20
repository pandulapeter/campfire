/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.reflect.KProperty1

/**
 * One thing a screen [S] depends on, at the values worth telling apart ([options]), the first of them its default where
 * it has one. [preferences] are the [UserPreferences] it varies, by name, none for a window or a song.
 */
internal class Setting<S>(val name: String, val preferences: Set<String>, val options: List<Option<S>>)

/** A value of a [Setting], as a failure names it and as it is put on a screen. */
internal class Option<S>(val name: String, val applyTo: (S) -> S)

internal fun <S, T> setting(name: String, values: List<T>, preferences: Set<String> = emptySet(), set: S.(T) -> S) =
    Setting(name, preferences, values.map { value -> Option(value.toString()) { screen: S -> screen.set(value) } })

/** A preference at some of its values. */
internal fun <T> preference(property: KProperty1<UserPreferences, T>, vararg values: T, set: UserPreferences.(T) -> UserPreferences) =
    setting(property.name, values.toList(), setOf(property.name), set)

/** A preference that is on or off. */
internal fun switch(property: KProperty1<UserPreferences, Boolean>, set: UserPreferences.(Boolean) -> UserPreferences) =
    preference(property, true, false, set = set)

/** This setting of the preferences as one of a screen that holds them. */
internal fun <S> Setting<UserPreferences>.on(get: (S) -> UserPreferences, set: S.(UserPreferences) -> S) =
    Setting(name, preferences, options.map { option -> Option(option.name) { screen: S -> screen.set(option.applyTo(get(screen))) } })

/** [start] with the options [row] chooses of these settings. */
internal fun <S> List<Setting<S>>.applyRow(row: List<Int>, start: S) =
    foldIndexed(start) { index, screen, setting -> setting.options[row[index]].applyTo(screen) }

/** How a failure names [row], a line a reader can find the clash in: every setting by the value it had. */
internal fun <S> List<Setting<S>>.describe(row: List<Int>) = withIndex().joinToString { (index, setting) -> "${setting.name}=${setting.options[row[index]].name}" }

/** A combination of some of these settings named by hand, for [coveringRows]: the value of each, by the setting's name. */
internal fun <S> List<Setting<S>>.combination(vararg choices: Pair<String, String>) = choices.associate { (name, value) ->
    val index = indexOfFirst { it.name == name }
    val option = getOrNull(index)?.options?.indexOfFirst { it.name == value } ?: -1
    require(option >= 0) { "There is no $name=$value to combine." }
    index to option
}
