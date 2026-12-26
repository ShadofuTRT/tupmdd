package g16.memorylab.labs

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import g16.memorylab.service.DemoForegroundService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.labDataStore by preferencesDataStore(name = "memlab_state")
private val KEY_DRAFT_NOTE = stringPreferencesKey("draft_note")

@Composable
fun Lab4LifecycleExitScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // BEFORE: Chỉ giữ trong RAM qua remember{} -> mất sạch khi kill tiến trình
    var volatileNote by remember { mutableStateOf("") }

    // AFTER: Kết hợp rememberSaveable + DataStore (giữ lại cả khi tiến trình bị kill)
    var persistentNote by rememberSaveable { mutableStateOf("") }
    var exitLogs by remember { mutableStateOf("Bấm nút bên dưới để đọc lịch sử ApplicationExitInfo.") }

    LaunchedEffect(Unit) {
        val saved = context.labDataStore.data.first()[KEY_DRAFT_NOTE].orEmpty()
        if (persistentNote.isEmpty() && saved.isNotEmpty()) {
            persistentNote = saved
        }
        exitLogs = readExitReasons(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Lab 4: Chống mất dữ liệu & ApplicationExitInfo",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color(0xFF0F172A)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
            border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Tiến trình hiện tại (PID: ${android.os.Process.myPid()})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = Color(0xFF0369A1)
                )
                Text(
                    text = "Thiết bị: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF334155)
                )
            }
        }

        if (Lab2StateHolder.fgsRunning) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "FGS từ Lab 2 đang chạy — cần tắt trước khi chạy adb shell am kill.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF92400E)
                    )
                    Button(
                        onClick = {
                            context.stopService(Intent(context, DemoForegroundService::class.java))
                            Lab2StateHolder.fgsRunning = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = "Tắt FGS ngay",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = volatileNote,
            onValueChange = { volatileNote = it },
            label = {
                Text(
                    text = "BEFORE — Chỉ giữ RAM (mất khi bị kill)",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
            },
            placeholder = { Text("Nhập thử một dòng chữ...", fontSize = 13.5.sp) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = persistentNote,
            onValueChange = { newText ->
                persistentNote = newText
                scope.launch {
                    context.labDataStore.edit { prefs -> prefs[KEY_DRAFT_NOTE] = newText }
                }
            },
            label = {
                Text(
                    text = "AFTER — Lưu DataStore (giữ khi bị kill)",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
            },
            placeholder = { Text("Nhập thử cùng dòng chữ trên...", fontSize = 13.5.sp) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F172A), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Nhập chữ vào cả 2 ô → bấm Home ẩn app → chạy lệnh sau ở Terminal:",
                fontSize = 12.sp,
                color = Color(0xFFCBD5E1)
            )
            Text(
                text = "adb shell am kill ${context.packageName}",
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF6EE7B7)
            )
            Text(
                text = "(Nếu đang bật FGS ở Lab 2 thì tắt trước để am kill có hiệu lực; khi mở lại app, số PID ở trên sẽ đổi.)",
                fontSize = 11.5.sp,
                color = Color(0xFF94A3B8)
            )
        }

        Button(
            onClick = { exitLogs = readExitReasons(context) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
        ) {
            Text(
                text = "Làm mới lịch sử ApplicationExitInfo",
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
                text = exitLogs,
                modifier = Modifier.padding(14.dp),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = Color(0xFF1E293B)
            )
        }
    }
}

private fun readExitReasons(context: Context): String {
    val am = context.getSystemService(ActivityManager::class.java) ?: return "Không truy cập được ActivityManager."
    val list = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
    if (list.isEmpty()) return "Chưa có bản ghi thoát tiến trình trước đó."

    val df = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault())
    return buildString {
        appendLine("5 lần thoát tiến trình gần nhất:")
        list.forEachIndexed { idx, info ->
            val reasonName = when {
                info.reason == ApplicationExitInfo.REASON_LOW_MEMORY -> "REASON_LOW_MEMORY (lmkd)"
                info.reason == 17 -> "REASON_MEMORY_LIMITER (mã 17, Android 17 QPR2)"
                info.reason == ApplicationExitInfo.REASON_OTHER &&
                    info.description?.contains("MemoryLimiter:AnonSwap") == true ->
                    "REASON_OTHER [MemoryLimiter:AnonSwap]"
                info.reason == ApplicationExitInfo.REASON_USER_REQUESTED -> "REASON_USER_REQUESTED (người dùng / am kill)"
                info.reason == ApplicationExitInfo.REASON_CRASH -> "REASON_CRASH"
                info.reason == ApplicationExitInfo.REASON_EXIT_SELF -> "REASON_EXIT_SELF"
                info.reason == ApplicationExitInfo.REASON_SIGNALED -> "REASON_SIGNALED"
                info.reason == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "REASON_EXCESSIVE_RESOURCE_USAGE"
                info.reason == ApplicationExitInfo.REASON_FREEZER -> "REASON_FREEZER"
                info.reason == ApplicationExitInfo.REASON_OTHER -> "REASON_OTHER"
                else -> "REASON_${info.reason}"
            }
            val rssMb = info.rss / 1024.0
            appendLine("${idx + 1}. ${df.format(Date(info.timestamp))} | $reasonName | RSS ≈ ${"%.1f".format(Locale.US, rssMb)} MB")
            if (!info.description.isNullOrBlank()) {
                appendLine("   Mô tả: ${info.description}")
            }
        }
    }
}
