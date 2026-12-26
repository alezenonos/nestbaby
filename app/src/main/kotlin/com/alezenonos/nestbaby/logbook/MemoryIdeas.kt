package com.alezenonos.nestbaby.logbook

/** The nappy sizes a parent picks from. */
val NAPPY_SIZES = 1..8

/** The idea that asks for a nappy size, while no saved memory says which came before. */
const val NEW_NAPPY_SIZE = "New nappy size"

private val NAPPY_SIZE_TITLE = Regex("Nappy size (\\d)", RegexOption.IGNORE_CASE)

/** The title of a memory of the first nappy of [size]. */
fun nappySizeTitle(size: Int): String = "Nappy size $size"

/**
 * Ideas for the title of a new memory of the [baby], in the sets the form shows one at a time. They are things
 * that happen to any baby in any order: no age, and nothing a baby should do by now. After a nappy size among the
 * [memories], the first idea is the size after it.
 */
fun memoryIdeas(
    baby: String,
    memories: List<Memory>,
): List<List<String>> =
    listOf(
        listOf(nappyIdea(memories), "New clothes size", "Something new $baby does", "What made us laugh"),
        listOf("A new word", "A favourite toy", "A haircut", "Someone came to visit"),
        listOf("A day out", "A favourite song", "A new pair of shoes", "Just an ordinary day"),
    )

private fun nappyIdea(memories: List<Memory>): String {
    val last = memories.newestFirst().firstNotNullOfOrNull { it.nappySize() }
    return last?.plus(1)?.takeIf { it in NAPPY_SIZES }?.let(::nappySizeTitle) ?: NEW_NAPPY_SIZE
}

/** The size this memory's title names, when it is only that. */
private fun Memory.nappySize(): Int? =
    NAPPY_SIZE_TITLE
        .matchEntire(title)
        ?.groupValues
        ?.last()
        ?.toInt()
        ?.takeIf { it in NAPPY_SIZES }
