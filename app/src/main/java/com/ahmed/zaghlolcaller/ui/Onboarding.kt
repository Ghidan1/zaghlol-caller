package com.ahmed.zaghlolcaller.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.zaghlolcaller.AppViewModel
import com.ahmed.zaghlolcaller.data.normalizeNumber

/**
 * First-run onboarding (3 steps):
 *  0 — welcome: what the app does.
 *  1 — my number + display name.
 *  2 — consent: exactly what is uploaded, why, who sees it, and how to
 *      delete it. Upload happens only after explicit agreement.
 * Skipping step 2 ("مش دلوقتي") keeps the app in local-only mode.
 */
@Composable
fun OnboardingScreen(
    vm: AppViewModel,
    onRequestContacts: () -> Unit,
    onDone: () -> Unit,
) {
    var step by remember { mutableStateOf(0) }
    var number by remember { mutableStateOf(vm.myNumber) }
    var name by remember { mutableStateOf(vm.displayName) }
    var numberError by remember { mutableStateOf<String?>(null) }
    var agreed by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ZLogo(sizeDp = 72, fontSp = 40)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "زغلول كولر",
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black,
        )
        Text(
            text = "اعرف مين مسجّل رقمك، وعرّف المتصلين المجهولين",
            color = MutedText, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))

        when (step) {
            0 -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("• نافذة باسم المتصل لما حد يتصل بيك", color = Color.White, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("• ابحث عن أي رقم وشوف وسوم الدايرة عليه", color = Color.White, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("• اعرف مين من دايرتك مسجّل رقمك ومين مسحه", color = Color.White, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("• بلّغ عن الأرقام المزعجة — الدايرة كلها تشوفها", color = Color.White, fontSize = 15.sp)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { step = 1 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealAccent, contentColor = TealDarkText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("ابدأ") }
            }

            1 -> {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it; numberError = null },
                    label = { Text("رقم موبايلك") },
                    placeholder = { Text("01xxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                numberError?.let {
                    Text(text = it, color = SpamRed, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسمك (هيظهر للدايرة)") },
                    placeholder = { Text("مثال: أحمد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        val n = normalizeNumber(number)
                        if (n.length != 13 || !n.startsWith("+201")) {
                            numberError = "اكتب رقم موبايل مصري صحيح (11 رقم يبدأ بـ 01)"
                            return@Button
                        }
                        if (name.isBlank()) {
                            numberError = "اكتب اسمك — هو اللي هيظهر للدايرة"
                            return@Button
                        }
                        vm.saveIdentity(n, name.trim())
                        step = 2
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealAccent, contentColor = TealDarkText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("التالي") }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { vm.finishOnboarding(); onDone() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("تخطَّ كل ده — استخدم التطبيق محليًا بس") }
            }

            2 -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "عشان ميزة \"مين مسجّل رقمي\" تشتغل، التطبيق هيرفع للدايرة:",
                            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("• أسماء جهات اتصالك وأرقامها — بس.", color = Color.White, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("• لا رسايل، لا صور، لا سجل مكالمات، لا موقع.", color = Color.White, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("• اللي يشوفها أعضاء الدايرة بس — مش عامة ومش بتتباع.", color = Color.White, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("• تقدر تمسحها نهائيًا في أي وقت من شاشة الخصوصية.", color = Color.White, fontSize = 15.sp)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (!vm.hasContactsPermission()) {
                    OutlinedButton(
                        onClick = onRequestContacts,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("اسمح بالوصول لجهات الاتصال الأول") }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                    Text(
                        "قرأت وفهمت اللي هيترفع، وموافق",
                        color = Color.White, fontSize = 14.sp,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        vm.giveConsentAndUpload()
                        vm.finishOnboarding()
                        onDone()
                    },
                    enabled = agreed && vm.hasContactsPermission(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealAccent, contentColor = TealDarkText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("أوافق وأرفع جهات اتصالي") }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { vm.finishOnboarding(); onDone() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("مش دلوقتي") }
                vm.errorMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = it, color = SpamRed, fontSize = 13.sp)
                }
            }
        }
    }
}
