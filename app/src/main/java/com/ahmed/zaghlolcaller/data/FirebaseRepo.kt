package com.ahmed.zaghlolcaller.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * All Firebase access (Anonymous Auth + Cloud Firestore).
 *
 * Data model — EXACTLY matches the firestore.rules in this repo
 * (and the rules Ahmed pasted into the console):
 *   users/{uid}                       profile: phoneNumber (E.164), displayName
 *   users/{uid}/contacts/{phone}      my uploaded contacts (owner only)
 *   savedBy/{phone}/savers/{uid}      who-saved-me index: one entry per contact
 *                                     ({uid, name = uploader's display name, at})
 *   tags/{phone}/votes/{uid}          one spam/safe vote per user per number
 *                                     (counts are computed from the votes —
 *                                     there is no counters document)
 *
 * Every function checks [FirebaseConfig.isConfigured] first: with the
 * placeholder google-services.json the call returns [RepoResult.NotConfigured]
 * and never touches the network, so the UI shows "server not connected yet"
 * instead of crashing. Swap in the real google-services.json and the same
 * code just works.
 *
 * "Who deleted my number" is detected client-side: the app keeps the last
 * known savers list in [LocalStore.lastSavers]; a saver who disappears
 * between refreshes is flagged as deleted.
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

    private sealed class BatchOp {
        class Set(val ref: DocumentReference, val data: Map<String, Any>) : BatchOp()
        class Delete(val ref: DocumentReference) : BatchOp()
    }

    /** Commits batched writes in chunks of 400 (Firestore batch limit is 500). */
    private suspend fun runBatched(ops: List<BatchOp>) {
        var batch = db.batch()
        var count = 0
        for (op in ops) {
            when (op) {
                is BatchOp.Set -> batch.set(op.ref, op.data)
                is BatchOp.Delete -> batch.delete(op.ref)
            }
            count++
            if (count >= 400) {
                batch.commit().await()
                batch = db.batch()
                count = 0
            }
        }
        if (count > 0) batch.commit().await()
    }

    /**
     * Upload my contact list.
     * - Profile upsert in users/{uid}.
     * - Each contact goes to users/{uid}/contacts/{phone} AND to the
     *   savedBy/{phone}/savers/{uid} index (so others can see I saved them).
     * - Numbers I no longer have (lastUploaded - current) are removed from
     *   both places, so "who deleted me" stays accurate.
     */
    suspend fun uploadContacts(
        uid: String,
        myNumber: String,
        displayName: String,
        contacts: List<ContactEntry>,
        lastUploaded: Set<String>,
    ): RepoResult<Unit> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val now = System.currentTimeMillis()
            val myE164 = normalizeNumber(myNumber)
            db.collection("users").document(uid).set(
                mapOf(
                    "phoneNumber" to myE164,
                    "displayName" to displayName,
                    "updatedAt" to now,
                ),
            ).await()
            val current = contacts.map { it.number }.toSet()
            val ops = mutableListOf<BatchOp>()
            for (c in contacts) {
                ops += BatchOp.Set(
                    db.collection("users").document(uid)
                        .collection("contacts").document(c.number),
                    mapOf("name" to c.name, "number" to c.number, "at" to now),
                )
                ops += BatchOp.Set(
                    db.collection("savedBy").document(c.number)
                        .collection("savers").document(uid),
                    mapOf("uid" to uid, "name" to displayName, "at" to now),
                )
            }
            for (removed in lastUploaded - current) {
                ops += BatchOp.Delete(
                    db.collection("users").document(uid)
                        .collection("contacts").document(removed),
                )
                ops += BatchOp.Delete(
                    db.collection("savedBy").document(removed)
                        .collection("savers").document(uid),
                )
            }
            runBatched(ops)
            RepoResult.Ok(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر رفع جهات الاتصال")
        }
    }

    /** Circle members who have this number saved (uid + display name each). */
    suspend fun whoSavedMyNumber(myNumber: String): RepoResult<List<SaverEntry>> {
        val target = normalizeNumber(myNumber)
        if (target.isEmpty()) return RepoResult.Error("سجّل رقمك الأول من شاشة البداية")
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val snap = db.collection("savedBy").document(target)
                .collection("savers").get().await()
            val savers = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val name = (data["name"] as? String).orEmpty()
                SaverEntry(uid = doc.id, name = name)
            }
            RepoResult.Ok(savers)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل مين مسجّل رقمك")
        }
    }

    /** Spam/safe counts for one number + my own vote (counted from votes). */
    suspend fun getTags(number: String, uid: String?): RepoResult<NumberTags> {
        val n = normalizeNumber(number)
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val snap = db.collection("tags").document(n)
                .collection("votes").get().await()
            var spam = 0
            var safe = 0
            var myVote: String? = null
            for (doc in snap.documents) {
                when (doc.getString("type")) {
                    "spam" -> spam++
                    "safe" -> safe++
                }
                if (doc.id == uid) myVote = doc.getString("type")
            }
            RepoResult.Ok(NumberTags(n, spam, safe, myVote))
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل الوسوم")
        }
    }

    /** Tag a number as spam or safe (one vote document per user). */
    suspend fun vote(number: String, uid: String, type: String, note: String = ""): RepoResult<Unit> {
        val n = normalizeNumber(number)
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        if (type != "spam" && type != "safe") return RepoResult.Error("وسم غير معروف")
        return try {
            db.collection("tags").document(n)
                .collection("votes").document(uid)
                .set(
                    mapOf(
                        "type" to type,
                        "note" to note,
                        "at" to System.currentTimeMillis(),
                    ),
                ).await()
            RepoResult.Ok(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر حفظ الوسم")
        }
    }

    /** Numbers with the most spam votes (votes aggregated client-side). */
    suspend fun topSpam(limit: Int = 20): RepoResult<List<NumberTags>> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val snap = db.collectionGroup("votes").get().await()
            val counts = mutableMapOf<String, Pair<Int, Int>>() // phone -> (spam, safe)
            for (doc in snap.documents) {
                val phone = doc.reference.parent.parent?.id ?: continue
                val (spam, safe) = counts[phone] ?: (0 to 0)
                when (doc.getString("type")) {
                    "spam" -> counts[phone] = (spam + 1) to safe
                    "safe" -> counts[phone] = spam to (safe + 1)
                }
            }
            val list = counts.entries
                .map { (phone, c) -> NumberTags(phone, c.first, c.second, null) }
                .sortedByDescending { it.spamCount }
                .take(limit)
            RepoResult.Ok(list)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل قائمة المزعجين")
        }
    }

    /** Display names of circle members who have this number saved. */
    suspend fun whoHasNumber(number: String): RepoResult<List<String>> {
        val n = normalizeNumber(number)
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val snap = db.collection("savedBy").document(n)
                .collection("savers").get().await()
            val names = snap.documents.mapNotNull { doc ->
                (doc.data?.get("name") as? String)?.takeIf { it.isNotBlank() }
            }
            RepoResult.Ok(names)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر تحميل مين مسجّل الرقم")
        }
    }

    /** Delete everything about me on the server: profile, my contacts, my
     *  savedBy entries, and my votes. */
    suspend fun deleteMyData(uid: String): RepoResult<Unit> {
        if (!FirebaseConfig.isConfigured) return RepoResult.NotConfigured()
        return try {
            val ops = mutableListOf<BatchOp>()
            // My contacts + the savedBy entries they created.
            val contactsSnap = db.collection("users").document(uid)
                .collection("contacts").get().await()
            for (doc in contactsSnap.documents) {
                val number = doc.id
                ops += BatchOp.Delete(
                    db.collection("savedBy").document(number)
                        .collection("savers").document(uid),
                )
                ops += BatchOp.Delete(doc.reference)
            }
            ops += BatchOp.Delete(db.collection("users").document(uid))
            // My votes anywhere in tags/*/votes/{uid}.
            val votes = db.collectionGroup("votes").get().await()
            for (vote in votes.documents.filter { it.id == uid }) {
                ops += BatchOp.Delete(vote.reference)
            }
            runBatched(ops)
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
}
