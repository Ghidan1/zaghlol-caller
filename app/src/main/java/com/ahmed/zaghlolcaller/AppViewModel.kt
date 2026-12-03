package com.ahmed.zaghlolcaller

import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.zaghlolcaller.data.ContactsHelper
import com.ahmed.zaghlolcaller.data.FirebaseConfig
import com.ahmed.zaghlolcaller.data.FirebaseRepo
import com.ahmed.zaghlolcaller.data.LocalStore
import com.ahmed.zaghlolcaller.data.NumberTags
import com.ahmed.zaghlolcaller.data.RepoResult
import com.ahmed.zaghlolcaller.data.SearchResult
import com.ahmed.zaghlolcaller.data.normalizeNumber
import kotlinx.coroutines.launch

/**
 * Single state holder for the app. All Firebase calls go through here and
 * degrade gracefully when the placeholder config is in place
 * ([FirebaseConfig.isConfigured] == false): the screens show the
 * "server not connected yet" state and local features keep working.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val store = LocalStore(application)
    private val repo = FirebaseRepo()

    val isConfigured: Boolean = FirebaseConfig.isConfigured

    // Identity + settings (backed by LocalStore)
    var myNumber by mutableStateOf(store.myNumber)
        private set
    var displayName by mutableStateOf(store.displayName)
        private set
    var consentGiven by mutableStateOf(store.consentGiven)
        private set
    var contactsUploaded by mutableStateOf(store.contactsUploaded)
        private set
    var lastUploadAt by mutableStateOf(store.lastUploadAt)
        private set
    var popupEnabled by mutableStateOf(store.popupEnabled)
        private set
    var syncEnabled by mutableStateOf(store.syncEnabled)
        private set
    var onboardingDone by mutableStateOf(store.onboardingDone)
        private set

    // Search
    var searchQuery by mutableStateOf("")
    var searchResult by mutableStateOf<SearchResult?>(null)
        private set
    var searchBusy by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set

    // Who saved my number
    var savedBy by mutableStateOf<List<String>>(emptyList())
        private set
    var deletedBy by mutableStateOf<List<String>>(emptyList())
        private set
    var whoBusy by mutableStateOf(false)
        private set
    var whoError by mutableStateOf<String?>(null)
        private set
    var lastWhoRefresh by mutableStateOf(0L)
        private set

    // Tags
    var topSpam by mutableStateOf<List<NumberTags>>(emptyList())
        private set
    var tagsBusy by mutableStateOf(false)
        private set
    var tagsError by mutableStateOf<String?>(null)
        private set

    // Transient status / errors (shown as a small banner, cleared by the UI)
    var busyMessage by mutableStateOf<String?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun clearError() {
        errorMessage = null
    }

    fun updatePopupEnabled(v: Boolean) {
        popupEnabled = v
        store.popupEnabled = v
    }

    fun updateSyncEnabled(v: Boolean) {
        syncEnabled = v
        store.syncEnabled = v
    }

    fun saveIdentity(number: String, name: String) {
        store.myNumber = number
        store.displayName = name
        myNumber = store.myNumber
        displayName = store.displayName
    }

    fun finishOnboarding() {
        store.onboardingDone = true
        onboardingDone = true
    }

    fun hasContactsPermission(): Boolean {
        val ctx = getApplication<Application>()
        return ContextCompat.checkSelfPermission(
            ctx, android.Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Consent accepted: anonymous sign-in, then upload the address book. */
    fun giveConsentAndUpload() {
        viewModelScope.launch {
            if (!hasContactsPermission()) {
                errorMessage = "لازم تسمح بالوصول لجهات الاتصال الأول"
                return@launch
            }
            store.consentGiven = true
            consentGiven = true
            if (!isConfigured) {
                errorMessage = "السيرفر لسه متوصلش — جهات اتصالك هتفضل على جهازك بس"
                return@launch
            }
            busyMessage = "جارٍ تسجيل الدخول…"
            val uid = when (val r = repo.ensureSignedIn()) {
                is RepoResult.Ok -> r.value
                is RepoResult.NotConfigured -> {
                    busyMessage = null
                    errorMessage = "السيرفر لسه متوصلش"
                    return@launch
                }
                is RepoResult.Error -> {
                    busyMessage = null
                    errorMessage = r.message
                    return@launch
                }
            }
            busyMessage = "جارٍ قراءة جهات اتصالك…"
            val ctx = getApplication<Application>().applicationContext
            val contacts = try {
                ContactsHelper.readAll(ctx)
            } catch (e: Exception) {
                busyMessage = null
                errorMessage = e.localizedMessage ?: "تعذر قراءة جهات الاتصال"
                return@launch
            }
            busyMessage = "جارٍ رفع ${contacts.size} جهة اتصال…"
            when (val r = repo.uploadContacts(
                uid,
                store.myNumber,
                store.displayName,
                contacts,
                store.lastUploadedNumbers,
            )) {
                is RepoResult.Ok -> {
                    store.contactsUploaded = true
                    store.lastUploadAt = System.currentTimeMillis()
                    store.lastUploadedNumbers = contacts.map { it.number }.toSet()
                    contactsUploaded = true
                    lastUploadAt = store.lastUploadAt
                }
                is RepoResult.Error -> errorMessage = r.message
                is RepoResult.NotConfigured -> errorMessage = "السيرفر لسه متوصلش"
            }
            busyMessage = null
        }
    }

    /** Re-upload after the address book changed (keeps the previous snapshot). */
    fun reuploadContacts() {
        if (!consentGiven || !syncEnabled) return
        giveConsentAndUpload()
    }

    fun search(raw: String) {
        val number = normalizeNumber(raw)
        if (number.length < 7) {
            searchError = "اكتب رقم صحيح (11 رقم مثلًا)"
            return
        }
        viewModelScope.launch {
            searchBusy = true
            searchError = null
            val ctx = getApplication<Application>().applicationContext
            val localName = try {
                if (hasContactsPermission()) ContactsHelper.lookupName(ctx, number) else null
            } catch (_: Exception) {
                null
            }
            var tags: NumberTags? = null
            var savedByList: List<String> = emptyList()
            if (isConfigured) {
                val uid = repo.currentUid()
                when (val r = repo.getTags(number, uid)) {
                    is RepoResult.Ok -> tags = r.value
                    is RepoResult.Error -> searchError = r.message
                    else -> {}
                }
                when (val r = repo.whoHasNumber(number)) {
                    is RepoResult.Ok -> savedByList = r.value
                    else -> {}
                }
            } else {
                // Local-only mode: my own vote is the only tag source.
                val v = store.myVote(number)
                tags = NumberTags(
                    number = number,
                    spamCount = if (v == "spam") 1 else 0,
                    safeCount = if (v == "safe") 1 else 0,
                    myVote = v,
                )
            }
            searchResult = SearchResult(number, localName, tags, savedByList)
            searchBusy = false
        }
    }

    fun vote(number: String, type: String) {
        val n = normalizeNumber(number)
        store.setMyVote(n, type)
        store.setLocalSpam(n, type == "spam")
        viewModelScope.launch {
            if (!isConfigured) {
                // Local-only: refresh the on-screen result from local votes.
                search(n)
                return@launch
            }
            val uid = when (val r = repo.ensureSignedIn()) {
                is RepoResult.Ok -> r.value
                is RepoResult.NotConfigured -> return@launch
                is RepoResult.Error -> {
                    errorMessage = r.message
                    return@launch
                }
            }
            when (val r = repo.vote(n, uid, type)) {
                is RepoResult.Error -> errorMessage = r.message
                else -> {}
            }
            search(n)
        }
    }

    fun refreshWhoSaved() {
        viewModelScope.launch {
            whoBusy = true
            whoError = null
            if (!isConfigured) {
                whoError = "not-configured"
                whoBusy = false
                return@launch
            }
            if (myNumber.isBlank()) {
                whoError = "سجّل رقمك الأول من شاشة البداية"
                whoBusy = false
                return@launch
            }
            when (val r = repo.whoSavedMyNumber(myNumber)) {
                is RepoResult.Ok -> {
                    // "Who deleted me" = savers from the last refresh who are
                    // gone now (kept in LocalStore.lastSavers as "uid|name").
                    val currentUids = r.value.map { it.uid }.toSet()
                    val previous = store.lastSavers.mapNotNull { entry ->
                        val parts = entry.split("|", limit = 2)
                        if (parts.size == 2) parts[0] to parts[1] else null
                    }
                    deletedBy = previous
                        .filter { (uid, _) -> uid !in currentUids }
                        .map { (_, name) -> name }
                    savedBy = r.value.map { it.name.ifBlank { it.uid } }
                    store.lastSavers = r.value
                        .map { "${it.uid}|${it.name}" }
                        .toSet()
                    lastWhoRefresh = System.currentTimeMillis()
                }
                is RepoResult.NotConfigured -> whoError = "not-configured"
                is RepoResult.Error -> whoError = r.message
            }
            whoBusy = false
        }
    }

    fun refreshTopSpam() {
        viewModelScope.launch {
            tagsBusy = true
            tagsError = null
            if (!isConfigured) {
                tagsError = "not-configured"
                tagsBusy = false
                return@launch
            }
            when (val r = repo.topSpam()) {
                is RepoResult.Ok -> topSpam = r.value
                is RepoResult.NotConfigured -> tagsError = "not-configured"
                is RepoResult.Error -> tagsError = r.message
            }
            tagsBusy = false
        }
    }

    /** Delete everything about me on the server + my local identity. */
    fun deleteMyData() {
        viewModelScope.launch {
            busyMessage = "جارٍ حذف بياناتك…"
            if (isConfigured) {
                repo.currentUid()?.let { uid ->
                    when (val r = repo.deleteMyData(uid)) {
                        is RepoResult.Error -> errorMessage = r.message
                        else -> {}
                    }
                }
            }
            store.clearIdentity()
            myNumber = ""
            displayName = ""
            consentGiven = false
            contactsUploaded = false
            lastUploadAt = 0L
            savedBy = emptyList()
            deletedBy = emptyList()
            busyMessage = null
        }
    }

    /** Opt out of sync: delete the server copy and stop future uploads. */
    fun optOutOfSync() {
        updateSyncEnabled(false)
        viewModelScope.launch {
            if (isConfigured) {
                repo.currentUid()?.let { uid ->
                    repo.deleteMyData(uid)
                }
            }
            store.clearIdentity()
            myNumber = ""
            displayName = ""
            consentGiven = false
            contactsUploaded = false
            lastUploadAt = 0L
        }
    }
}
