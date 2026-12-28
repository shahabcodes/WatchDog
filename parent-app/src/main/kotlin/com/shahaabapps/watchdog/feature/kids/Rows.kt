package com.shahaabapps.watchdog.feature.kids

/**
 * [items] in rows that are all full: as few rows as [perRow] allows, the tiles
 * shared out evenly with the longer rows first (7 with 4 to a row is 4 + 3).
 * Each row then fills the width, so no tile sits beside an empty space.
 */
fun <T> fullRows(items: List<T>, perRow: Int): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    val rows = (items.size + perRow - 1) / perRow
    val base = items.size / rows
    val longer = items.size % rows
    var from = 0
    return List(rows) { row ->
        val size = base + if (row < longer) 1 else 0
        items.subList(from, from + size).also { from += size }
    }
}

/** A name past this many letters is "long": its tile is widened first, then its letters set a little smaller. */
const val LONG_NAME = 9

fun isLongName(name: String): Boolean = name.length > LONG_NAME

/** How many name tiles share a row: [most], or one fewer once a name is long, so that no name is cut. */
fun tilesPerRow(names: List<String>, most: Int = 4): Int = if (names.any(::isLongName)) most - 1 else most
