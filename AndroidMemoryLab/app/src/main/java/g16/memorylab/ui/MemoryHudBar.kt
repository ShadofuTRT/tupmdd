package g16.memorylab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import g16.memorylab.metrics.MemorySnapshot
import java.util.Locale

@Composable
fun MemoryHudBar(snapshot: MemorySnapshot) {
    val pageKb = if (snapshot.pageSizeBytes > 0) snapshot.pageSizeBytes / 1024 else 0
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE MEMORY HUD",
                    color = Color(0xFF93C5FD),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Box(
                    modifier = Modifier
                        .background(Color(0xFF064E3B), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Trang nhớ: $pageKb KB (${snapshot.pageSizeBytes} B)",
                        color = Color(0xFF6EE7B7),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HudMetric("Anon + Swap", fmt(snapshot.anonPlusSwapMb), Color(0xFFFCA5A5))
                HudMetric("VmRSS", fmt(snapshot.vmRssMb), Color.White)
                HudMetric("Java Heap", fmt(snapshot.javaUsedMb), Color(0xFF93C5FD))
                HudMetric("Native", fmt(snapshot.nativeHeapMb), Color(0xFF5EEAD4))
            }

            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RssAnon: ${fmt(snapshot.rssAnonMb)} | Swap: ${fmt(snapshot.vmSwapMb)} | File: ${fmt(snapshot.rssFileMb)}",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.5.sp
                )
                Text(
                    text = "GC: ${snapshot.gcCount} lần (${snapshot.gcTimeMs} ms)",
                    color = Color(0xFFFDE68A),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HudMetric(label: String, value: String, valueColor: Color) {
    Column {
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "$value MB",
            color = valueColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun fmt(v: Double): String = String.format(Locale.US, "%.1f", v)
