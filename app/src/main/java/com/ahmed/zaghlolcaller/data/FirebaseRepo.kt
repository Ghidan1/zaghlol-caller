package com.ahmed.zaghlolcaller.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * All Firebase access (Anonymous Auth + Cloud Firestore).
 *
 * Every function checks [FirebaseConfig.isConfigured] first: with the
 * placeholder google-services.json the call returns [RepoResult.NotConfigured]
 * and never touches the network, so the UI shows "server not connected yet"
 * instead of crashing. Swap in the real google-services.json and the same
 * code just works.
 *
 * Collections:
 *   users/{uid}            profile: phoneNumber, displayName
 *   uploads/{uid}          contacts (current) + previousContacts (last upload)
 *   tags/{number}          spamCount / safeCount
 *   tags/{number}/votes/{uid}  one vote per user: spam | safe
 */
sealed class RepoResult<out T> {
    data class Ok<T>(val value: T) : RepoResult<T>()
    data class NotConfigured(val message: String = "السيرفر لسه متوصلش") : RepoResult<Nothing>()
    data class Error(val message: String) : RepoResult<Nothing>()
}

class FirebaseRepo {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    /** Anonymous sign-in (no phone, no password, no personal account). */
    suspend fun ensureSignedIn(): RepoResult<String> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val user = auth.currentUser ?: auth.signInAnonymously().await().user
            val uid = user?.uid
            if (uid.isNullOrBlank()) RepoResult.Error("تعذر تسجيل الدخول")
            else RepoResult.Ok(uid)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر الاتصال بالسيرفر")
        }
    }

    fun currentUid(): String? = try {
        if (!FirebaseConfig.isConfigured) null else auth.currentUser?.uid
    } catch (_: Exception) {
        null
    }

    /** Upload my contact list. Keeps the previous list so "who deleted me" works. */
    suspend fun uploadContacts(
        uid: String,
        myNumber: String,
        displayName: String,
        contacts: List<ContactEntry>,
    ): RepoResult<Unit> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val docRef = db.collection("uploads").document(uid)
            val existing = docRef.get().await()
            val previous = parseContacts(existing.get("contacts"))
            val payload = mapOf(
                "phoneNumber" to normalizeNumber(myNumber),
                "displayName" to displayName,
                "contacts" to contacts.map { mapOf("name" to it.name, "number" to it.number) },
                "previousContacts" to previous.map { mapOf("name" to it.name, "number" to it.number) },
                "updatedAt" to System.currentTimeMillis(),
            )
            docRef.set(payload).await()
            db.collection("users").document(uid).set(
                mapOf(
                    "phoneNumber" to normalizeNumber(myNumber),
                    "displayName" to displayName,
                    "updatedAt" to System.currentTimeMillis(),
                ),
            ).await()
            RepoResult.Ok(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر رفع جهات الاتصال")
        }
    }

    /** All circle members' uploads (each member can read the circle's lists — that is the feature). */
    suspend fun fetchAllUploads(): RepoResult<List<MemberUpload>> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val snap = db.collection("uploads").get().await()
            val list = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                MemberUpload(
                    uid = doc.id,
                    phoneNumber = (data["phoneNumber"] as? String).orEmpty(),
                    displayName = (data["displayName"] as? String).orEmpty(),
                    contacts = parseContacts(data["contacts"]),
                    previousContacts = parseContacts(data["previousContacts"]),
                )
            }
            RepoResult.Ok(list)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل بيانات الدايرة")
        }
    }

    /**
     * Who saved my number / who deleted it.
     * Returns (savedByNames, deletedByNames).
     */
    suspend fun whoSavedMyNumber(myNumber: String): RepoResult<Pair<List<String>, List<String>>> {
        val target = normalizeNumber(myNumber)
        if (target.isEmpty()) return RepoResult.Error("سجّل رقمك الأول من شاشة البداية")
        return when (val r = fetchAllUploads()) {
            is RepoResult.Ok -> {
                val saved = r.value
                    .filter { m -> m.contacts.any { it.number == target } }
                    .map { it.displayName.ifBlank { displayNumber(it.phoneNumber) } }
                val deleted = r.value
                    .filter { m ->
                        m.contacts.none { it.number == target } &&
                            m.previousContacts.any { it.number == target }
                    }
                    .map { it.displayName.ifBlank { displayNumber(it.phoneNumber) } }
                RepoResult.Ok(saved to deleted)
            }
            is RepoResult.NotConfigured -> r
            is RepoResult.Error -> r
        }
    }

    /** Spam/safe counters for one number + my own vote. */
    suspend fun getTags(number: String, uid: String?): RepoResult<NumberTags> {
        val n = normalizeNumber(number)
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val doc = db.collection("tags").document(n).get().await()
            val spam = (doc.getLong("spamCount") ?: 0L).toInt()
            val safe = (doc.getLong("safeCount") ?: 0L).toInt()
            var myVote: String? = null
            if (uid != null) {
                val vote = db.collection("tags").document(n)
                    .collection("votes").document(uid).get().await()
                myVote = vote.getString("type")
            }
            RepoResult.Ok(NumberTags(n, spam, safe, myVote))
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل الوسوم")
        }
    }

    /** Tag a number as spam or safe (one vote per user; changing a vote moves the counters). */
    suspend fun vote(number: String, uid: String, type: String, note: String = ""): RepoResult<Unit> {
        val n = normalizeNumber(number)
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        if (type != "spam" && type != "safe") return RepoResult.Error("وسم غير معروف")
        return try {
            val tagRef = db.collection("tags").document(n)
            val voteRef = tagRef.collection("votes").document(uid)
            val current = voteRef.get().await().getString("type")
            if (current == type) return RepoResult.Ok(Unit)
            val batch = db.batch()
            var spamDelta = 0L
            var safeDelta = 0L
            if (current == "spam") spamDelta -= 1
            if (current == "safe") safeDelta -= 1
            if (type == "spam") spamDelta += 1
            if (type == "safe") safeDelta += 1
            batch.set(
                tagRef,
                mapOf(
                    "spamCount" to FieldValue.increment(spamDelta),
                    "safeCount" to FieldValue.increment(safeDelta),
                    "updatedAt" to System.currentTimeMillis(),
                ),
                SetOptions.merge(),
            )
            batch.set(
                voteRef,
                mapOf(
                    "type" to type,
                    "note" to note,
                    "at" to System.currentTimeMillis(),
                ),
            )
            batch.commit().await()
            RepoResult.Ok(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر حفظ الوسم")
        }
    }

    /** Numbers with the most spam votes (for the Tags screen). */
    suspend fun topSpam(limit: Long = 20): RepoResult<List<NumberTags>> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val snap = db.collection("tags")
                .orderBy("spamCount")
                .limit(limit)
                .get().await()
            val list = snap.documents.map { doc ->
                NumberTags(
                    number = doc.id,
                    spamCount = (doc.getLong("spamCount") ?: 0L).toInt(),
                    safeCount = (doc.getLong("safeCount") ?: 0L).toInt(),
                    myVote = null,
                )
            }.sortedByDescending { it.spamCount }
            RepoResult.Ok(list)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل قائمة المزعجين")
        }
    }

    /** Search every member's upload for a number: who has it saved, under what name. */
    suspend fun whoHasNumber(number: String): RepoResult<List<String>> {
        val n = normalizeNumber(number)
        return when (val r = fetchAllUploads()) {
            is RepoResult.Ok -> {
                val names = r.value.mapNotNull { m ->
                    val entry = m.contacts.firstOrNull { it.number == n } ?: return@mapNotNull null
                    "${m.displayName.ifBlank { "عضو" }}: ${entry.name}"
                }
                RepoResult.Ok(names)
            }
            is RepoResult.NotConfigured -> r
            is RepoResult.Error -> r
        }
    }

    /** Delete everything about me on the server: profile, uploads, my votes. */
    suspend fun deleteMyData(uid: String): RepoResult<Unit> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            // My votes live in tags/*/votes/{uid}: find them (small MVP data,
            // so scan the group and keep mine), delete them, and roll the
            // counters back.
            val votes = db.collectionGroup("votes").get().await()
            val batch = db.batch()
            for (vote in votes.documents.filter { it.id == uid }) {
                val type = vote.getString("type")
                val tagRef = vote.reference.parent.parent ?: continue
                if (type == "spam") {
                    batch.set(tagRef, mapOf("spamCount" to FieldValue.increment(-1)), SetOptions.merge())
                } else if (type == "safe") {
                    batch.set(tagRef, mapOf("safeCount" to FieldValue.increment(-1)), SetOptions.merge())
                }
                batch.delete(vote.reference)
            }
            batch.delete(db.collection("uploads").document(uid))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            try {
                auth.currentUser?.delete()?.await()
            } catch (_: Exception) {
                // Account delete is best-effort; the data is already gone.
            }
            RepoResult.Ok(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر حذف بياناتك")
        }
    }

    private fun parseContacts(raw: Any?): List<ContactEntry> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val name = map["name"] as? String ?: return@mapNotNull null
            val number = normalizeNumber(map["number"] as? String)
            if (number.isEmpty()) null else ContactEntry(name, number)
        }
    }
}
