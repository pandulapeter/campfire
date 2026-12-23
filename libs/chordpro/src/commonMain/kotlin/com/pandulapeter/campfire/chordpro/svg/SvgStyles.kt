/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

/** Thrown inside the reader of a picture for what it does not know, so that the picture is not drawn at all. */
internal class SvgUnsupportedException : Exception()

/**
 * The rules of a picture's `<style>` elements ([sheets]), which may select every element, one by its name, its class, or its
 * id, or a list of those; any other selector, and any `@` rule, is not known. Every element read asks for what it says
 * here, which is where the [budget] counts it.
 */
internal class SvgStyles(sheets: List<String>, private val budget: SvgReadingBudget) {

    private val rules = HashMap<String, MutableList<Rule>>()

    init {
        sheets.forEach(::read)
    }

    /**
     * What [element] itself says of [SvgStyle]'s properties: its attributes, over them the rules that select it (by
     * everything, its name, its classes, and its id), and over those its `style`.
     */
    fun declarationsOf(element: SvgElement): Map<String, String> {
        budget.readElement(element.children.size + element.attributes.entries.sumOf { (name, value) -> name.length + value.length })
        val own = element.attributes["style"]
        if (rules.isEmpty() && own == null) return element.attributes
        val declarations = HashMap(element.attributes)
        val selectors = listOf("*", element.name) +
            element.attributes["class"].orEmpty().split(' ', '\n', '\t').filter { it.isNotEmpty() }.map { ".$it" } +
            listOfNotNull(element.attributes["id"]?.let { "#$it" })
        selectors.forEach { selector ->
            rules[selector]?.forEach { rule ->
                budget.read(rule.length)
                declarations += rule.declarations
            }
        }
        if (own != null) declarations += declarationsIn(own)
        return declarations
    }

    private fun read(sheet: String) {
        val css = withoutComments(sheet)
        var start = 0
        while (true) {
            val open = css.indexOf('{', start)
            if (open < 0) break
            val close = css.indexOf('}', open).takeIf { it >= 0 } ?: throw SvgUnsupportedException()
            val rule = Rule(declarationsIn(css.substring(open + 1, close)), length = close - open)
            css.substring(start, open).split(',').forEach { written ->
                val selector = written.trim()
                val name = selector.removePrefix(".").removePrefix("#")
                if (selector != "*" && (name.isEmpty() || name.any { !it.isLetterOrDigit() && it != '-' && it != '_' })) throw SvgUnsupportedException()
                rules.getOrPut(selector) { mutableListOf() } += rule
            }
            start = close + 1
        }
        if (css.substring(start).isNotBlank()) throw SvgUnsupportedException()
    }

    /** What a sheet declares between braces, written in [length] characters. */
    private class Rule(val declarations: Map<String, String>, val length: Int)

    private fun withoutComments(css: String): String {
        if ("/*" !in css) return css
        val kept = StringBuilder(css.length)
        var start = 0
        while (true) {
            val open = css.indexOf("/*", start)
            if (open < 0) return kept.append(css, start, css.length).toString()
            kept.append(css, start, open)
            start = css.indexOf("*/", open + 2).takeIf { it >= 0 }?.plus(2) ?: return kept.toString()
        }
    }

    private fun declarationsIn(css: String): Map<String, String> = css.split(';').mapNotNull { declaration ->
        val colon = declaration.indexOf(':')
        if (colon < 0) null else declaration.substring(0, colon).trim().lowercase() to declaration.substring(colon + 1).removeSuffix("!important").trim()
    }.toMap()
}
