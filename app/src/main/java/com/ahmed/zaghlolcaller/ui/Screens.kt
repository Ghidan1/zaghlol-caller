package com.ahmed.zaghlolcaller.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.zaghlolcaller.AppViewModel
import com.ahmed.zaghlolcaller.data.displayNumber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtTime(ms: Long): String {
    if (ms <= 0) return "—"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("ar", "EG")).format(Date(ms))
}

@Composable
fun ScreenContainer(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
fun ErrorBanner(message: String?, onDismiss: () -> Unit) {
    if (message == null) return
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3F1D1D)),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = message, color = SpamRed, fontSize = 14.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("حسنًا", color = Color.White) }
        }
    }
}

@Composable
fun BusyBanner(message: String?) {
    if (message == null) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator(color = TealAccent, modifier = Modifier.padding(2.dp))
        Text(text = message, color = MutedText, fontSize = 14.sp)
    }
}

/** Tab 1 — search a number in local contacts + shared tags. */
@Composable
fun SearchScreen(vm: AppViewModel) {
    ScreenContainer {
        ErrorBanner(vm.errorMessage) { vm.clearError() }
        BusyBanner(vm.busyMessage)
        Text("ابحث عن رقم", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = vm.searchQuery,
            onValueChange = { vm.searchQuery = it },
            label = { Text("رقم الموبايل") },
            placeholder = { Text("01xxxxxxxxx") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            keyboardActions = KeyboardActions(onSearch = { vm.search(vm.searchQuery) }),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = { vm.search(vm.searchQuery) },
            enabled = !vm.searchBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = TealAccent, contentColor = TealDarkText,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (vm.searchBusy) "جارٍ البحث…" else "ابحث")
        }
        if (vm.searchBusy) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator(color = TealAccent)
        }
        vm.searchError?.let { err ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = err, color = SpamRed, fontSize = 14.sp)
        }
        vm.searchResult?.let { r ->
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = r.localName ?: displayNumber(r.number),
                        color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    )
                    Text(text = displayNumber(r.number), color = MutedText, fontSize = 14.sp)
                    r.tags?.let { t ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "بلاغات مزعج: ${t.spamCount}   •   آمن: ${t.safeCount}",
                            color = if (t.spamCount > t.safeCount && t.spamCount > 0) SpamRed
                            else if (t.safeCount > t.spamCount) SafeGreen else MutedText,
                            fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    if (!vm.isConfigured) {
                        Text(
                            text = "الوسوم دي محلية بس — السيرفر لسه متوصلش.",
                            color = MutedText, fontSize = 13.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val myVote = r.tags?.myVote
                        OutlinedButton(
                            onClick = { vm.vote(r.number, "spam") },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (myVote == "spam") Color.White else SpamRed,
                                containerColor = if (myVote == "spam") SpamRed else Color.Transparent,
                            ),
                            modifier = Modifier.weight(1f),
                        ) { Text("بلّغ مزعج") }
                        OutlinedButton(
                            onClick = { vm.vote(r.number, "safe") },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (myVote == "safe") Color.White else SafeGreen,
                                containerColor = if (myVote == "safe") SafeGreen else Color.Transparent,
                            ),
                            modifier = Modifier.weight(1f),
                        ) { Text("آمن") }
                    }
                    if (r.savedBy.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("مسجّل عند:", color = MutedText, fontSize = 14.sp)
                        r.savedBy.forEach { line ->
                            Text("• $line", color = Color(0xFFE2E8F0), fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Tab 2 — who saved my number / who deleted it. */
@Composable
fun WhoSavedScreen(vm: AppViewModel, onOpenOnboardingNumber: () -> Unit) {
    ScreenContainer {
        ErrorBanner(vm.errorMessage) { vm.clearError() }
        BusyBanner(vm.busyMessage)
        Text("مين مسجّل رقمي؟", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        if (!vm.isConfigured) {
            ServerNotConnectedCard()
            return@ScreenContainer
        }
        if (vm.myNumber.isBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("سجّل رقمك الأول عشان نعرف مين مسجّله.", color = Color.White, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onOpenOnboardingNumber,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TealAccent, contentColor = TealDarkText,
                        ),
                    ) { Text("سجّل رقمي") }
                }
            }
            return@ScreenContainer
        }
        if (!vm.consentGiven) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "عشان تعرف مين مسجّل رقمك، لازم توافق على رفع جهات اتصالك للدايرة — وده اختياري تمامًا، وتقدر تمسح بياناتك في أي وقت من شاشة الخصوصية.",
                        color = Color.White, fontSize = 15.sp, lineHeight = 22.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { vm.giveConsentAndUpload() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TealAccent, contentColor = TealDarkText,
                        ),
                    ) { Text("أوافق وأرفع جهات اتصالي") }
                }
            }
            return@ScreenContainer
        }
        Button(
            onClick = { vm.refreshWhoSaved() },
            enabled = !vm.whoBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = TealAccent, contentColor = TealDarkText,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (vm.whoBusy) "جارٍ التحديث…" else "حدّث القايمة") }
        if (vm.lastWhoRefresh > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("آخر تحديث: ${fmtTime(vm.lastWhoRefresh)}", color = MutedText, fontSize = 13.sp)
        }
        vm.whoError?.let { err ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (err == "not-configured") "السيرفر لسه متوصلش" else err,
                color = SpamRed, fontSize = 14.sp,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "مسجّلين رقمي (${vm.savedBy.size})",
                            color = SafeGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (vm.savedBy.isEmpty()) {
                            Text("لسه محدش من الدايرة مسجّل رقمك.", color = MutedText, fontSize = 14.sp)
                        } else {
                            vm.savedBy.forEach { name ->
                                Text("• $name", color = Color(0xFFE2E8F0), fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "مسحوا رقمي (${vm.deletedBy.size})",
                            color = SpamRed, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "دي أسماء كان رقمك عندهم في رفع قديم ومبقاش موجود في آخر رفع.",
                            color = MutedText, fontSize = 13.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (vm.deletedBy.isEmpty()) {
                            Text("محدش مسح رقمك — أو لسه مفيش رفع قديم نقارن بيه.", color = MutedText, fontSize = 14.sp)
                        } else {
                            vm.deletedBy.forEach { name ->
                                Text("• $name", color = Color(0xFFE2E8F0), fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Tab 3 — spam tags: most-reported numbers + my local votes note. */
@Composable
fun TagsScreen(vm: AppViewModel, onSearchNumber: (String) -> Unit) {
    LaunchedEffect(Unit) {
        if (vm.isConfigured) vm.refreshTopSpam()
    }
    ScreenContainer {
        ErrorBanner(vm.errorMessage) { vm.clearError() }
        Text("الوسوم والمزعجين", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        if (!vm.isConfigured) {
            ServerNotConnectedCard()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "وسومك المحلية شغالة: أي رقم تبلّغ عنه من شاشة البحث بيتسجّل على جهازك، وهيتزامن مع الدايرة أول ما السيرفر يتوصل.",
                color = MutedText, fontSize = 14.sp, lineHeight = 20.sp,
            )
            return@ScreenContainer
        }
        if (vm.tagsBusy) {
            CircularProgressIndicator(color = TealAccent)
        }
        vm.tagsError?.let { err ->
            Text(
                text = if (err == "not-configured") "السيرفر لسه متوصلش" else err,
                color = SpamRed, fontSize = 14.sp,
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(vm.topSpam) { t ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    shape = RoundedCornerShape(14.dp),
                    onClick = { onSearchNumber(t.number) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(displayNumber(t.number), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("مزعج: ${t.spamCount}  •  آمن: ${t.safeCount}", color = MutedText, fontSize = 13.sp)
                        }
                        Text(
                            text = if (t.spamCount > t.safeCount) "مزعج" else "مختلط",
                            color = if (t.spamCount > t.safeCount) SpamRed else MutedText,
                            fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (vm.topSpam.isEmpty() && !vm.tagsBusy) {
                item {
                    Text("لسه مفيش أرقام متبلّغ عنها في الدايرة.", color = MutedText, fontSize = 14.sp)
                }
            }
        }
    }
}

/** Tab 4 — privacy: what is stored, delete my data, opt out. */
@Composable
fun PrivacyScreen(vm: AppViewModel) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmOptOut by remember { mutableStateOf(false) }
    ScreenContainer {
        ErrorBanner(vm.errorMessage) { vm.clearError() }
        BusyBanner(vm.busyMessage)
        Text("الخصوصية وبياناتي", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("إيه اللي متخزّن؟", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                InfoRow("رقمي", if (vm.myNumber.isBlank()) "مش متسجّل" else displayNumber(vm.myNumber))
                InfoRow("الاسم المعروض", vm.displayName.ifBlank { "—" })
                InfoRow("حالة السيرفر", if (vm.isConfigured) "متصل" else "لسه متوصلش (وضع محلي بس)")
                InfoRow("موافقة رفع جهات الاتصال", if (vm.consentGiven) "موافق" else "مش موافق")
                InfoRow("جهات الاتصال اترفعت؟", if (vm.contactsUploaded) "أيوه" else "لأ")
                InfoRow("آخر رفع", fmtTime(vm.lastUploadAt))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "اللي بيترفع للدايرة: أسماء جهات اتصالك وأرقامها بس — لا رسايل، لا صور، لا سجل مكالمات. أعضاء الدايرة يقدروا يشوفوا مين مسجّل مين، وده أساس ميزة \"مين مسجّل رقمي\". بياناتك مش عامة ومش بتتباع، وتقدر تمسحها في أي وقت من هنا.",
                    color = MutedText, fontSize = 13.sp, lineHeight = 19.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = { confirmDelete = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SpamRed),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("احذف كل بياناتي من السيرفر") }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { confirmOptOut = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("أوقف المزامنة وامسح بياناتي") }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف بياناتي؟") },
            text = { Text("هيمسح رقمك وجهات اتصالك المرفوعة ووسومك من السيرفر نهائيًا. الإجراء ده مش بيرجع.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteMyData()
                }) { Text("احذف", color = SpamRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") }
            },
        )
    }
    if (confirmOptOut) {
        AlertDialog(
            onDismissRequest = { confirmOptOut = false },
            title = { Text("إيقاف المزامنة؟") },
            text = { Text("هيوقف رفع جهات اتصالك ويمسح النسخة اللي على السيرفر. التطبيق هيفضل شغال محليًا بس.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmOptOut = false
                    vm.optOutOfSync()
                }) { Text("أوقف وامسح", color = SpamRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOptOut = false }) { Text("إلغاء") }
            },
        )
    }
}

/** Settings screen (from the top-bar gear): popup + sync + permissions. */
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    overlayGranted: Boolean,
    phonePerm: Boolean,
    callLogPerm: Boolean,
    contactsPerm: Boolean,
    notifPerm: Boolean,
    onRequestRuntimePermissions: () -> Unit,
    onRequestOverlay: () -> Unit,
) {
    ScreenContainer {
        Text("الإعدادات", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("نافذة اسم المتصل", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("تظهر فوق شاشة الاتصال لما حد يتصل بيك", color = MutedText, fontSize = 13.sp)
                    }
                    Switch(checked = vm.popupEnabled, onCheckedChange = { vm.updatePopupEnabled(it) })
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("مزامنة جهات الاتصال", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("رفع جهات اتصالك للدايرة (بعد موافقتك)", color = MutedText, fontSize = 13.sp)
                    }
                    Switch(checked = vm.syncEnabled, onCheckedChange = { vm.updateSyncEnabled(it) })
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("الأذونات", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                PermRow("حالة المكالمات (لعرض النافذة)", phonePerm)
                PermRow("سجل المكالمات", callLogPerm)
                PermRow("جهات الاتصال", contactsPerm)
                PermRow("الإشعارات", notifPerm)
                PermRow("الظهور فوق التطبيقات (النافذة)", overlayGranted)
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestRuntimePermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealAccent, contentColor = TealDarkText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("اطلب الأذونات الناقصة") }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRequestOverlay,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("افتح إعداد الظهور فوق التطبيقات") }
                Text(
                    "النافذة محتاجة إذن \"الظهور فوق التطبيقات\" من إعدادات النظام — من غيره مش هتظهر لما حد يتصل.",
                    color = MutedText, fontSize = 13.sp, lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun PermRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color(0xFFE2E8F0), fontSize = 14.sp)
        Text(
            text = if (granted) "مسموح" else "مش مسموح",
            color = if (granted) SafeGreen else SpamRed,
            fontSize = 14.sp, fontWeight = FontWeight.Bold,
        )
    }
}
