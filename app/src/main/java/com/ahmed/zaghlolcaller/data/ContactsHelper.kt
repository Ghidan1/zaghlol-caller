package com.ahmed.zaghlolcaller.data

import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract

/**
 * Reads the phone's own address book. Only name + phone number are ever
 * read — nothing else. Callers decide what (if anything) leaves the phone.
 */
object ContactsHelper {

    /** All contacts with at least one phone number, de-duplicated by number. */
    fun readAll(context: Context): List<ContactEntry> {
        val out = linkedMapOf<String, ContactEntry>()
        val resolver: ContentResolver = context.contentResolver
        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            ),
            null, null, null,
        ) ?: return emptyList()
        cursor.use {
            val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                val name = it.getString(nameIdx)?.trim().orEmpty()
                val number = normalizeNumber(it.getString(numIdx))
                if (name.isEmpty() || number.length < 7) continue
                out.putIfAbsent(number, ContactEntry(name, number))
            }
        }
        return out.values.sortedBy { it.name }
    }

    /** Local name for one number, or null if it is not in the address book. */
    fun lookupName(context: Context, rawNumber: String): String? {
        val target = normalizeNumber(rawNumber)
        if (target.isEmpty()) return null
        val resolver: ContentResolver = context.contentResolver
        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME),
            "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?",
            arrayOf("%${target.takeLast(9)}"),
            null,
        ) ?: return null
        cursor.use {
            if (it.moveToFirst()) {
                return it.getString(0)?.trim()?.takeIf { s -> s.isNotEmpty() }
            }
        }
        return null
    }
}
