package g16.memorylab.labs

import android.os.Build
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

object NativeMemoryBridge {
    val loaded: Boolean = runCatching {
        System.loadLibrary("memorylab_native")
        true
    }.getOrDefault(false)

    external fun nativeGetPageSize(): Long
    external fun nativeAllocateMmap(sizeMb: Int): Long
    external fun nativeGetActiveRegionBytes(): Long
    external fun nativeGetMappedVirtualBytes(): Long
    external fun nativeAdviceDontNeed(): Long
    external fun nativeUnmapAll(): Long
    external fun nativeAllocateAndFree(sizeMb: Int, zeroOnFree: Boolean): Long
}

@Composable
fun Lab3Native16KbScreen() {
    var activeMb by remember { mutableDoubleStateOf(0.0) }
    var virtualMb by remember { mutableDoubleStateOf(0.0) }
    var busy by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("Bấm lần lượt bước 1 → 2 → 3 bên trên và quan sát chỉ số Anon + Swap trên thanh HUD.") }
    val scope = rememberCoroutineScope()

    val pageSize = remember {
        if (NativeMemoryBridge.loaded) NativeMemoryBridge.nativeGetPageSize() else -1L
    }

    DisposableEffect(Unit) {
        onDispose {
            if (NativeMemoryBridge.loaded) NativeMemoryBridge.nativeUnmapAll()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Lab 3: NDK 16 KB, madvise & Zero-on-free",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color(0xFF0F172A)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F3FF)),
            border = BorderStroke(1.5.dp, Color(0xFF8B5CF6)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (pageSize > 0) "PAGE_SIZE: ${pageSize / 1024} KB ($pageSize byte)" else "Không nạp được thư viện .so",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF5B21B6)
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "RAM thật đang giữ: %.1f MB  |  Địa chỉ ảo (mmap): %.1f MB",
                        activeMb,
                        virtualMb
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1E293B)
                )
                Text(
                    text = "ABI hỗ trợ: ${Build.SUPPORTED_ABIS.joinToString(", ")}",
                    fontSize = 12.5.sp,
                    color = Color(0xFF475569)
                )
            }
        }

        Button(
            enabled = NativeMemoryBridge.loaded && !busy,
            onClick = {
                busy = true
                scope.launch {
                    val bytes = withContext(Dispatchers.Default) { NativeMemoryBridge.nativeAllocateMmap(64) }
                    activeMb = NativeMemoryBridge.nativeGetActiveRegionBytes() / (1024.0 * 1024.0)
                    virtualMb = NativeMemoryBridge.nativeGetMappedVirtualBytes() / (1024.0 * 1024.0)
                    logText = if (bytes > 0) {
                        "BEFORE: Đã cấp phát & ghi dữ liệu lên 64 MB mmap.\n→ Quan sát chỉ số Anon + Swap trên HUD tăng +64 MB."
                    } else "Cấp phát thất bại."
                    busy = false
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(
                text = if (busy) "Đang xử lý vùng nhớ Native..." else "1. Cấp phát 64 MB mmap (RAM thật)",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                enabled = NativeMemoryBridge.loaded && !busy,
                onClick = {
                    val released = NativeMemoryBridge.nativeAdviceDontNeed()
                    activeMb = NativeMemoryBridge.nativeGetActiveRegionBytes() / (1024.0 * 1024.0)
                    virtualMb = NativeMemoryBridge.nativeGetMappedVirtualBytes() / (1024.0 * 1024.0)
                    logText = if (released > 0L) {
                        "AFTER: Đã gọi madvise(MADV_DONTNEED) trả ${released / (1024 * 1024)} MB RAM vật lý về nhân.\n→ Địa chỉ ảo vẫn giữ nguyên ${"%.1f".format(Locale.US, virtualMb)} MB."
                    } else {
                        "Chưa có vùng mmap đang giữ RAM vật lý — bấm bước 1 trước."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
            ) {
                Text(
                    text = "2. MADV_DONTNEED",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                enabled = NativeMemoryBridge.loaded && !busy,
                onClick = {
                    val unmapped = NativeMemoryBridge.nativeUnmapAll()
                    activeMb = 0.0
                    virtualMb = 0.0
                    logText = "Đã gọi munmap() giải phóng hoàn toàn ${unmapped / (1024 * 1024)} MB vùng nhớ ảo."
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
            ) {
                Text(
                    text = "munmap tất cả",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Button(
            enabled = NativeMemoryBridge.loaded && !busy,
            onClick = {
                busy = true
                scope.launch {
                    val msg = withContext(Dispatchers.Default) {
                        val tNormal = NativeMemoryBridge.nativeAllocateAndFree(32, false)
                        val tZero = NativeMemoryBridge.nativeAllocateAndFree(32, true)
                        "So sánh chi phí CPU khi giải phóng 32 MB:\n• free() thường: $tNormal µs (còn rác → khó nén zRAM)\n• Zero-on-free (memset 0 + free): $tZero µs (dễ nén zRAM hơn)"
                    }
                    logText = msg
                    busy = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(
                text = "3. Đo free() vs. Zero-on-free (32 MB)",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
        ) {
            Text(
                text = logText,
                modifier = Modifier.padding(14.dp),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = Color(0xFF1E293B)
            )
        }
    }
}
