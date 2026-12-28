package com.realme.themeengine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realme.themeengine.ui.theme.*

@Composable
fun RteCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(RteSurface)
            .border(1.dp, RteBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val (bg, fg) = when (status.uppercase()) {
        "SUPPORTED" -> Color(0xFF14532D) to RtePrimary
        "SUPPORTED_WITH_SHIZUKU" -> Color(0xFF164E63) to RteSecondary
        "SUPPORTED_WITH_OVERLAY" -> Color(0xFF312E81) to RteAccent
        "SIMULATED" -> Color(0xFF422006) to RteWarning
        "PERMISSION_REQUIRED" -> Color(0xFF431407) to Color(0xFFFB923C)
        "HARDWARE_UNSUPPORTED", "FIRMWARE_RESTRICTED" -> Color(0xFF450A0A) to RteDanger
        else -> RteSurfaceElevated to RteTextSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = status.replace("_", " "),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun ModuleActionBar(
    onPreview: () -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    previewLabel: String = "Preview",
    applyLabel: String = "Apply",
    applyEnabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onPreview,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(previewLabel, maxLines = 1, fontSize = 12.sp)
        }
        Button(
            onClick = onApply,
            enabled = applyEnabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(applyLabel, maxLines = 1, fontSize = 12.sp)
        }
        TextButton(
            onClick = onReset,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Reset", color = RteTextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = RteTextPrimary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, fontWeight = FontWeight.Medium)
    }
}
