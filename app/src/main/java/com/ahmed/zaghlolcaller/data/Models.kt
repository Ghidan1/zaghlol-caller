package com.ahmed.zaghlolcaller.data

/** One contact from the phone's address book (name + normalized number). */
data class ContactEntry(
    val name: String,
    val number: String, // normalized: digits only, Egyptian numbers keep leading 0
)

/** One circle member's upload, as stored in Firestore `uploads/{uid}`. */
data class MemberUpload(
    val uid: String,
    val phoneNumber: String,
    val displayName: String,
    val contacts: List<ContactEntry>,
    val previousContacts: List<ContactEntry>,
)

/** Spam / safe counters for one number, from Firestore `tags/{number}`. */
data class NumberTags(
    val number: String,
    val spamCount: Int,
    val safeCount: Int,
    val myVote: String?, // "spam" | "safe" | null
)

/** Result of a number search: local contact first, then shared tags. */
data class SearchResult(
    val number: String,
    val localName: String?,
    val tags: NumberTags?,
    val savedBy: List<String>, // display names of circle members who have this number saved
)

/** Normalize a phone number for matching: keep digits, drop spaces/dashes,
 *  convert +20 / 0020 prefixes to the local 0 form (01xxxxxxxxx). */
fun normalizeNumber(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    var d = raw.filter { it.isDigit() }
    if (d.startsWith("0020")) d = "0" + d.substring(4)
    if (d.startsWith("20") && d.length == 12) d = "0" + d.substring(2)
    return d
}

/** Display form of a normalized number (01x xxxx xxxx). */
fun displayNumber(number: String): String {
    val n = normalizeNumber(number)
    return when {
        n.length == 11 -> "${n.substring(0, 3)} ${n.substring(3, 7)} ${n.substring(7)}"
        else -> n
    }
}
