package com.ahmed.zaghlolcaller.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The Zaghlol "Z" — same brand mark as Zaghlol Player / Zaghlol Remote. */
@Composable
fun ZLogo(sizeDp: Int = 44, fontSp: Int = 24) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF7C6CFF)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Z",
            color = Color.White,
            fontSize = fontSp.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

/** A card that explains the server is not wired in yet (placeholder config). */
@Composable
fun ServerNotConnectedCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "السيرفر لسه متوصلش",
                color = Color(0xFFF1F5F9),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "دي نسخة تجريبية بملف إعدادات مؤقت. عشان الوسوم و\"مين مسجّل رقمي\" يشتغلوا، لازم يتحط ملف الإعدادات الحقيقي من مشروع Firebase وبعدها إعادة بناء التطبيق. لحد ما ده يحصل، التطبيق شغال محليًا بس: البحث في جهات اتصالك والوسوم المحلية.",
                color = MutedText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

/** Small label + value row used on the privacy screen. */
@Composable
fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text = label, color = MutedText, fontSize = 13.sp)
        Text(
            text = value,
            color = Color(0xFFF1F5F9),
            fontSize = 15.sp,
            textAlign = TextAlign.Start,
        )
    }
}
