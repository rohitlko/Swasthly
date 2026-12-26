package com.rohitlko.swasthly.domain

import java.text.Normalizer

/** A food prepared for searching, so typing stays fast. */
class SearchableFood(val key: String, val name: String, val caloriesPer100g: Double, aliases: String) {
    /** The part before the first comma is the food itself: "Rice, white, cooked" is rice. */
    internal val headWords = words(name.substringBefore(','))
    internal val nameWords = words(name)
    internal val aliasWords = words(aliases)
    internal val allWords = nameWords + aliasWords
}

/** Every word has to match the start of a word in the food, in any order. Best matches first. */
fun searchFoods(foods: List<SearchableFood>, query: String, limit: Int = 50): List<SearchableFood> {
    val wanted = words(query)
    if (wanted.isEmpty()) return emptyList()
    return foods
        .filter { food -> wanted.all { word -> food.allWords.any { it.startsWith(word) } } }
        .sortedWith(compareBy({ rank(it, wanted) }, { it.name.length }, { it.name }))
        .take(limit)
}

private val WORD = Regex("[\\p{L}\\p{N}%]+")

/** The parts of [name] that match what was typed. Matches in other names of the food aren't in here. */
fun matchingParts(name: String, query: String): List<IntRange> {
    val wanted = words(query)
    return WORD.findAll(name).mapNotNull { word ->
        val plain = words(word.value).singleOrNull() ?: return@mapNotNull null
        val length = wanted.filter { plain.startsWith(it) }.maxOfOrNull { it.length } ?: return@mapNotNull null
        word.range.first until (word.range.first + length).coerceAtMost(word.range.last + 1)
    }.toList()
}

/** Lower is better. */
private fun rank(food: SearchableFood, wanted: List<String>): Int = when {
    food.headWords == wanted -> 0
    // "White rice" is "Rice, white, cooked" rather than "Beans and white rice".
    wanted.size > 1 && food.nameWords.take(wanted.size).containsAll(wanted) -> 1
    food.headWords.containsAll(wanted) || food.aliasWords.containsAll(wanted) -> 2
    food.nameWords.containsAll(wanted) -> 3
    food.allWords.containsAll(wanted) -> 4
    wanted.all { word -> food.headWords.any { it.startsWith(word) } } -> 5
    else -> 6
}

private val ACCENTS = Regex("\\p{M}+")
private val SEPARATORS = Regex("[^\\p{L}\\p{N}%]+")

internal fun words(text: String): List<String> =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .split(SEPARATORS)
        .filter { it.isNotEmpty() }
        .map(::singular)

/** Rough, but the same rule is used for foods and searches, so "eggs" finds "egg". */
private fun singular(word: String): String = when {
    word.length > 4 && word.endsWith("oes") -> word.dropLast(2)
    word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
    else -> word
}
