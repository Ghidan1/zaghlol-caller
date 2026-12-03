package com.ahmed.zaghlolcaller.data

/** One contact from the phone's address book (name + E.164 number). */
data class ContactEntry(
    val name: String,
    val number: String, // E.164, e.g. +201012345678
)

/** One saver of a number: a circle member (uid + display name) who has it saved. */
data class SaverEntry(
    val uid: String,
    val name: String,
)

/** Spam / safe counters for one number, from Firestore `tags/{phone}/votes`. */
data class NumberTags(
    val number: String, // E.164
    val spamCount: Int,
    val safeCount: Int,
    val myVote: String?, // "spam" | "safe" | null
)

/** Result of a number search: local contact first, then shared tags. */
data class SearchResult(
    val number: String, // E.164
    val localName: String?,
    val tags: NumberTags?,
    val savedBy: List<String>, // display names of circle members who have this number saved
)

/**
 * Normalize a phone number to E.164.
 * Egyptian numbers: 01012345678 / +201012345678 / 00201012345678 all become
 * +201012345678. Other numbers: digits only, prefixed with +.
 */
fun normalizeNumber(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val trimmed = raw.trim()
    if (trimmed.startsWith("+")) {
        val d = trimmed.filter { it.isDigit() }
        return if (d.isEmpty()) "" else "+$d"
    }
    var d = trimmed.filter { it.isDigit() }
    if (d.startsWith("0020")) d = d.substring(2) // 0020... -> 20...
    if (d.startsWith("20") && d.length == 12) return "+$d" // 2010... -> +2010...
    if (d.startsWith("0") && d.length == 11) return "+20" + d.substring(1) // 010... -> +2010...
    return if (d.isEmpty()) "" else "+$d"
}

/** Display form of an E.164 number (+20 101 234 5678). */
fun displayNumber(number: String): String {
    val n = normalizeNumber(number)
    return when {
        n.startsWith("+20") && n.length == 13 ->
            "+20 ${n.substring(3, 6)} ${n.substring(6, 9)} ${n.substring(9)}"
        else -> n
    }
}
