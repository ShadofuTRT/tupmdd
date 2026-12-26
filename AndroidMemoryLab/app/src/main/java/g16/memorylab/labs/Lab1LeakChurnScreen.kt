package g16.memorylab.labs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import g16.memorylab.metrics.MemoryMetricsReader
import java.util.Locale

// BEFORE: Singleton giữ tham chiếu mạnh gây rò rỉ bộ nhớ (LeakCanary sẽ cảnh báo)
object LeakyHolder {
    val retainedPayloads = mutableListOf<ByteArray>()
}

@Composable
fun Lab1LeakChurnScreen() {
    var optimizedMode by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var leakCount by remember { mutableIntStateOf(LeakyHolder.retainedPayloads.size) }
    var leakNotice by remember { mutableStateOf<String?>(null) }
    var beforeResult by remember { mutableStateOf<String?>(null) }
    var afterResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Lab 1: Memory Leak & Allocation Churn",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color(0xFF0F172A)
        )
        Text(
            text = "So sánh giữ tham chiếu tĩnh + cấp phát lặp 512 KB/vòng (Before) với xả tham chiếu + tái sử dụng Buffer Pool (After).",
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = Color(0xFF475569)
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (optimizedMode) Color(0xFFECFDF5) else Color(0xFFFEF2F2)
            ),
            border = BorderStroke(
                1.5.dp,
                if (optimizedMode) Color(0xFF10B981) else Color(0xFFEF4444)
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (optimizedMode) "AFTER: Buffer Pool" else "BEFORE: Leak & Churn",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (optimizedMode) Color(0xFF047857) else Color(0xFFB91C1C)
                    )
                    Text(
                        text = if (optimizedMode) "Tái sử dụng 1 bộ đệm 512 KB" else "Cấp phát mới mỗi vòng lặp",
                        fontSize = 12.5.sp,
                        color = Color(0xFF475569)
                    )
                }
                Switch(checked = optimizedMode, onCheckedChange = { optimizedMode = it })
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    try {
                        val block = ByteArray(16 * 1024 * 1024) { 0x1A }
                        LeakyHolder.retainedPayloads.add(block)
                        leakCount = LeakyHolder.retainedPayloads.size
                        leakNotice = "Đang giữ ${leakCount * 16} MB leak tĩnh trong LeakyHolder."
                    } catch (_: OutOfMemoryError) {
                        leakNotice = "Đã chạm trần Java Heap (OutOfMemoryError) — bấm \"Xả leak\" để giải phóng."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
            ) {
                Text(
                    text = "Giữ leak (+16 MB)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(
                onClick = {
                    LeakyHolder.retainedPayloads.clear()
                    leakCount = 0
                    leakNotice = "Đã xả toàn bộ leak tĩnh và yêu cầu GC thu hồi."
                    scope.launch {
                        withContext(Dispatchers.Default) {
                            System.gc()
                            @Suppress("DEPRECATION")
                            System.runFinalization()
                            delay(100L)
                            System.gc()
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
            ) {
                Text(
                    text = "Xả leak ($leakCount khối)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (leakNotice != null) {
            Text(
                text = leakNotice.orEmpty(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (leakNotice!!.contains("OutOfMemoryError")) Color(0xFFB91C1C) else Color(0xFF334155)
            )
        }

        Button(
            enabled = !running,
            onClick = {
                val usePool = optimizedMode
                running = true
                scope.launch {
                    val summary = withContext(Dispatchers.Default) {
                        runChurnBenchmark(usePool = usePool, iterations = 200, runs = 5)
                    }
                    if (usePool) afterResult = summary else beforeResult = summary
                    running = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(
                text = if (running) "Đang chạy 5 lượt đo..." else "Chạy đo 5 lượt (200 vòng × 512 KB)",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Giữ đồng thời kết quả Before & After để giảng viên dễ đối chiếu trực tiếp
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SO SÁNH KẾT QUẢ (trung vị, min–max)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFF334155)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "BEFORE (Cấp phát lặp)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFFB91C1C)
                    )
                    Text(
                        text = beforeResult ?: "Chưa đo — gạt công tắc đỏ rồi bấm Chạy đo.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFF1E293B)
                    )
                }
                HorizontalDivider(color = Color(0xFFCBD5E1))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "AFTER (Buffer Pool)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF047857)
                    )
                    Text(
                        text = afterResult ?: "Chưa đo — gạt công tắc xanh rồi bấm Chạy đo.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFF1E293B)
                    )
                }
            }
        }
    }
}

private fun runChurnBenchmark(usePool: Boolean, iterations: Int, runs: Int): String {
    val payload = ByteArray(512 * 1024) { 0x2F }
    val timesMs = mutableListOf<Double>()
    val gcDeltas = mutableListOf<Double>()
    val gcTimeDeltas = mutableListOf<Double>()

    // 1 lượt làm nóng
    val warmPool = ByteArray(512 * 1024)
    repeat(20) {
        val dst = if (usePool) warmPool else ByteArray(512 * 1024)
        System.arraycopy(payload, 0, dst, 0, payload.size)
    }

    repeat(runs) {
        System.gc()
        Thread.sleep(60L)
        val before = MemoryMetricsReader.capture()
        val t0 = System.nanoTime()
        val pool = ByteArray(512 * 1024)
        var checksum = 0L
        repeat(iterations) { idx ->
            val dst = if (usePool) pool else ByteArray(512 * 1024)
            System.arraycopy(payload, 0, dst, 0, payload.size)
            checksum += dst[idx % dst.size].toLong()
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        val after = MemoryMetricsReader.capture()
        timesMs.add(elapsedMs)
        gcDeltas.add((after.gcCount - before.gcCount).coerceAtLeast(0L).toDouble())
        gcTimeDeltas.add((after.gcTimeMs - before.gcTimeMs).coerceAtLeast(0L).toDouble())
        if (checksum == Long.MIN_VALUE) println(checksum)
    }

    val medT = MemoryMetricsReader.median(timesMs)
    val medGc = MemoryMetricsReader.median(gcDeltas)
    val medGcT = MemoryMetricsReader.median(gcTimeDeltas)
    return buildString {
        appendLine(String.format(Locale.US, "• Thời gian: %.1f ms (%.1f–%.1f ms)", medT, timesMs.min(), timesMs.max()))
        appendLine(String.format(Locale.US, "• Số lần GC tăng: %.0f (%.0f–%.0f)", medGc, gcDeltas.min(), gcDeltas.max()))
        append(String.format(Locale.US, "• Thời gian GC: %.0f ms (%.0f–%.0f ms)", medGcT, gcTimeDeltas.min(), gcTimeDeltas.max()))
    }
}
