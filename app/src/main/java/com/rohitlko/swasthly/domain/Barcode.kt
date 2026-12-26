package com.rohitlko.swasthly.domain

/**
 * Returns the number in its 13-digit form (or 8 for small packs), or null if it isn't a product
 * barcode. The last digit is a check digit, which catches most typing mistakes.
 */
fun productBarcode(text: String): String? {
    val digits = text.filterNot { it == ' ' }
    if (digits.length !in listOf(8, 12, 13) || digits.any { it !in '0'..'9' }) return null
    val sum = digits.reversed().mapIndexed { i, digit -> digit.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum()
    if (sum % 10 != 0 || digits.all { it == '0' }) return null
    // American 12-digit codes are the same as 13-digit ones starting with 0.
    return if (digits.length == 12) "0$digits" else digits
}

/** Small American packs shorten the 12-digit code to 8 by leaving out zeros. This puts them back. */
fun expandShortAmericanBarcode(code: String): String? {
    if (code.length != 8 || code.any { it !in '0'..'9' }) return null
    val middle = code.substring(1, 7)
    val full = when (val last = middle[5]) {
        '0', '1', '2' -> middle.take(2) + last + "0000" + middle.substring(2, 5)
        '3' -> middle.take(3) + "00000" + middle.substring(3, 5)
        '4' -> middle.take(4) + "00000" + middle[4]
        else -> middle.take(5) + "0000" + last
    }
    return productBarcode("${code.first()}$full${code.last()}")
}
