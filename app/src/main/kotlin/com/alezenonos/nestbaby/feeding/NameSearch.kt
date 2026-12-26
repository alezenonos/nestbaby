package com.alezenonos.nestbaby.feeding

/**
 * The [used] items, then the [listed] ones not among them, that match [query], nearest spelling first. Every
 * word typed must match a word of the item's [names], in any order: its start, letters inside it, or either
 * with a wrong letter or two. The start of a name typed without its spaces matches too. Once a listed name is
 * spelled as typed, names that are only near it are left out; a misspelled name in [used] never hides the
 * listed one it was meant to be. The first of the [names] is the item's own. A blank query finds them all.
 */
internal fun <T> findNames(
    query: String,
    used: List<T>,
    listed: List<T>,
    names: (T) -> List<String>,
): List<T> {
    val typed = query.words()
    val all = (used + listed).distinctBy { names(it).first().bare() }
    val findable = { item: T -> names(item).flatMap { it.wordsToFind() } }
    val started = { item: T -> names(item).any { it.bare().startsWith(query.bare()) } }
    val misses =
        (all + listed).distinct().associateWith { item ->
            if (started(item)) typed.map { 0 } else misses(typed, findable(item))
        }
    val spelledRight = listed.any { misses[it]?.all { miss -> miss <= INSIDE } == true }
    return all
        .mapNotNull { item -> misses[item]?.let { item to it } }
        .filter { (_, misses) -> !spelledRight || misses.all { it <= INSIDE } }
        .sortedBy { (_, misses) -> misses.sum() }
        .map { it.first }
}

/** Whether two names are the same, whatever their case, accents, signs and spaces. */
fun sameName(
    one: String,
    other: String,
): Boolean = one.bare() == other.bare()

/** How many single-letter changes turn one text into the other. */
internal fun editsBetween(
    one: String,
    other: String,
): Int {
    var before = (0..other.length).toList()
    one.forEachIndexed { i, letter ->
        val row = mutableListOf(i + 1)
        other.forEachIndexed { j, otherLetter ->
            val swapped = before[j] + if (letter == otherLetter) 0 else 1
            row += minOf(before[j + 1] + 1, row[j] + 1, swapped)
        }
        before = row
    }
    return before.last()
}

/** How many wrong letters are forgiven in a text of [length] letters. */
internal fun forgiven(length: Int): Int =
    when {
        length >= TWO_WRONG_FROM -> 2
        length >= ONE_WRONG_FROM -> 1
        else -> 0
    }

/** The words of a name as they are compared: without case, accents or signs; an "&" is an "and". */
internal fun String.words(): List<String> =
    foldForSearch()
        .replace("&", " and ")
        .replace(apostrophe, "")
        .split(apart)
        .filter { it.isNotEmpty() }

/** A name with nothing between its words, so "S-26", "S 26" and "S26" are one. */
internal fun String.bare(): String = words().joinToString("")

/** The words a name is found by: its own, and those written with a sign inside, such as "S-26", in one piece too. */
private fun String.wordsToFind(): List<String> = words() + split(space).map { it.bare() }

/** How far each of the [typed] words is from the nearest of the [words]; null when one of them is not there. */
private fun misses(
    typed: List<String>,
    words: List<String>,
): List<Int>? = typed.map { part -> words.mapNotNull { miss(part, it) }.minOrNull() ?: return null }

private fun miss(
    typed: String,
    word: String,
): Int? =
    when {
        word.startsWith(typed) -> 0
        typed.length >= INSIDE_FROM && typed in word -> INSIDE
        else ->
            minOf(editsBetween(typed, word), editsBetween(typed, word.take(typed.length)))
                .takeIf { it <= forgiven(typed.length) }
                ?.plus(INSIDE)
    }

private const val INSIDE = 1
private const val INSIDE_FROM = 3
private const val ONE_WRONG_FROM = 4
private const val TWO_WRONG_FROM = 6
private val apostrophe = Regex("['’]")
private val space = Regex("\\s+")
private val apart = Regex("[^\\p{L}\\p{N}]+")

/** Whether [typed] can be added to these [names]: two letters or more, and not one of them already. */
internal fun isNewName(
    typed: String,
    names: List<String>,
): Boolean = typed.bare().length > 1 && names.none { sameName(it, typed) }
