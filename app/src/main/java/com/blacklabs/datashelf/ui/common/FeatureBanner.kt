package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FeatureBanner(icon: ImageVector, title: String, detail: String, end: Color = Color(0xFF066C71)) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF101E38), end)))
        .drawBehind {
            repeat(4) { drawCircle(Color.White.copy(.09f), (28 + it * 17).dp.toPx(),
                Offset(size.width, 0f), style = Stroke(2.dp.toPx())) }
        }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).background(Color.White.copy(.16f), RoundedCornerShape(15.dp)), Alignment.Center) {
            Icon(icon, null, Modifier.size(26.dp), Color.White)
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Color(0xFFE0F2FE), fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}
