package g16.memorylab.labs

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.window.layout.WindowMetricsCalculator
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import g16.memorylab.MemoryLabApp
import g16.memorylab.service.DemoForegroundService
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object Lab2StateHolder {
    @Volatile
    var clearOnProcessStop: Boolean = false
    var fgsRunning by mutableStateOf(false)
    var lastStopAction by mutableStateOf("Chưa ẩn ứng dụng")
    var lastTrimEvent by mutableStateOf("Chưa nhận sự kiện onTrimMemory")
}

@Composable
fun Lab2BitmapFgsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as MemoryLabApp
    val scope = rememberCoroutineScope()
    var optimizedMode by remember { mutableStateOf(false) }
    var preloading by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(false) }
    var imageFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var cacheMb by remember { mutableDoubleStateOf(0.0) }
    var statusInfo by remember { mutableStateOf("Đang tạo 18 ảnh mẫu 2000×1500 px...") }

    val adaptiveCapMb = remember {
        val activity = context as? Activity
        if (activity != null) {
            val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(activity)
            val am = context.getSystemService(ActivityManager::class.java)
            MemoryLabApp.computeAdaptiveCacheBytes(metrics.bounds, am) / (1024.0 * 1024.0)
        } else 16.0
    }

    val refreshCacheReadout: () -> Unit = {
        val activeLoader = if (optimizedMode) app.optimizedImageLoader else app.legacyImageLoader
        cacheMb = (activeLoader.memoryCache?.size ?: 0) / (1024.0 * 1024.0)
    }

    val clearAndReclaim: (Boolean?) -> Unit = { nextMode ->
        // Ẩn lưới ngay để Compose nhả toàn bộ tham chiếu AsyncImage trước khi xóa cache
        showGrid = false
        clearing = true
        if (nextMode != null) {
            optimizedMode = nextMode
            Lab2StateHolder.clearOnProcessStop = nextMode
        }
        app.optimizedImageLoader.memoryCache?.clear()
        app.legacyImageLoader.memoryCache?.clear()
        cacheMb = 0.0
        scope.launch {
            withContext(Dispatchers.Default) {
                reclaimNativeBitmaps()
            }
            refreshCacheReadout()
            clearing = false
        }
    }

    LaunchedEffect(Unit) {
        imageFiles = withContext(Dispatchers.IO) { ensureOfflineImages(context, 18) }
        statusInfo = "18 ảnh 2000×1500 px (~11,4 MB/ảnh ARGB_8888)"
    }

    LaunchedEffect(optimizedMode) {
        Lab2StateHolder.clearOnProcessStop = optimizedMode
        while (true) {
            refreshCacheReadout()
            delay(500L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Lab 2: Bitmap HARDWARE & ForegroundService",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color(0xFF0F172A)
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
                        text = if (optimizedMode) "AFTER: HARDWARE + xả ON_STOP" else "BEFORE: SW ARGB_8888 (giữ cache)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = if (optimizedMode) Color(0xFF047857) else Color(0xFFB91C1C)
                    )
                    Text(
                        text = if (optimizedMode) "Hạ mẫu 360×270, tự xả cache khi ẩn app" else "Giải mã đủ 2000×1500 trên Native Heap",
                        fontSize = 12.5.sp,
                        color = Color(0xFF475569)
                    )
                }
                Switch(
                    checked = optimizedMode,
                    enabled = !preloading && !clearing,
                    onCheckedChange = { newMode -> clearAndReclaim(newMode) }
                )
            }
        }

        Button(
            enabled = imageFiles.isNotEmpty() && !preloading && !clearing,
            onClick = {
                val useOpt = optimizedMode
                val targetLoader = if (useOpt) app.optimizedImageLoader else app.legacyImageLoader
                val needReset = showGrid || cacheMb > 0.0
                showGrid = false
                preloading = true
                scope.launch {
                    if (needReset) {
                        app.optimizedImageLoader.memoryCache?.clear()
                        app.legacyImageLoader.memoryCache?.clear()
                        cacheMb = 0.0
                        withContext(Dispatchers.Default) {
                            reclaimNativeBitmaps()
                        }
                    }
                    withContext(Dispatchers.IO) {
                        imageFiles.forEach { file ->
                            val req = buildLab2Request(context, file, useOpt)
                            targetLoader.execute(req)
                        }
                    }
                    refreshCacheReadout()
                    showGrid = true
                    preloading = false
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (optimizedMode) Color(0xFF0F766E) else Color(0xFFB91C1C)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = when {
                    preloading -> "Đang nạp 18 ảnh vào cache..."
                    clearing -> "Đang giải phóng bộ nhớ ảnh..."
                    else -> "Nạp đủ 18 ảnh vào cache"
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    val intent = Intent(context, DemoForegroundService::class.java)
                    if (!Lab2StateHolder.fgsRunning) {
                        ContextCompat.startForegroundService(context, intent)
                        Lab2StateHolder.fgsRunning = true
                    } else {
                        context.stopService(intent)
                        Lab2StateHolder.fgsRunning = false
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 46.dp)
            ) {
                Text(
                    text = if (Lab2StateHolder.fgsRunning) "Tắt FGS nền" else "Bật FGS nền",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(
                enabled = !preloading && !clearing,
                onClick = { clearAndReclaim(null) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 46.dp)
            ) {
                Text(
                    text = "Xóa cache tay",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Cache ảnh hiện tại: %.1f MB  |  Trần WindowMetrics: %.1f MB",
                        cacheMb,
                        adaptiveCapMb
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (optimizedMode) Color(0xFF047857) else Color(0xFFB91C1C)
                )
                Text(
                    text = "Trạng thái: ${Lab2StateHolder.lastStopAction}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F766E)
                )
                Text(
                    text = "$statusInfo • ${Lab2StateHolder.lastTrimEvent}",
                    fontSize = 12.sp,
                    color = Color(0xFF475569)
                )
            }
        }

        if (showGrid && imageFiles.isNotEmpty()) {
            val loader = if (optimizedMode) app.optimizedImageLoader else app.legacyImageLoader
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(imageFiles, key = { it.name }) { file ->
                    val req = buildLab2Request(context, file, optimizedMode)
                    Box(modifier = Modifier.aspectRatio(4f / 3f)) {
                        AsyncImage(
                            model = req,
                            imageLoader = loader,
                            contentDescription = file.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (preloading) {
                            "Đang nạp 18 ảnh vào bộ nhớ cache..."
                        } else {
                            "Lưới ảnh đang trống để không giữ tham chiếu Bitmap.\nBấm \"Nạp đủ 18 ảnh vào cache\" để bắt đầu đo."
                        },
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF475569)
                    )
                }
            }
        }
    }
}

private suspend fun reclaimNativeBitmaps() {
    System.gc()
    @Suppress("DEPRECATION")
    System.runFinalization()
    delay(150L)
    System.gc()
}

private fun buildLab2Request(context: Context, file: File, optimized: Boolean): ImageRequest {
    val key = "${file.name}_${if (optimized) "opt" else "raw"}"
    return if (optimized) {
        ImageRequest.Builder(context)
            .data(file)
            .memoryCacheKey(key)
            .size(360, 270) // Hạ mẫu khớp khung nhìn
            .scale(Scale.FILL)
            .precision(Precision.EXACT)
            .allowHardware(true)
            .build()
    } else {
        ImageRequest.Builder(context)
            .data(file)
            .memoryCacheKey(key)
            .size(2000, 1500) // Ép giải mã đủ độ phân giải gốc trên Native Heap
            .scale(Scale.FILL)
            .precision(Precision.EXACT)
            .allowHardware(false)
            .build()
    }
}

private fun ensureOfflineImages(context: Context, count: Int): List<File> {
    val dir = File(context.cacheDir, "lab2_images").apply { mkdirs() }
    val palette = listOf(
        0xFF1D4ED8.toInt(), 0xFF0F766E.toInt(), 0xFFB45309.toInt(),
        0xFF6D28D9.toInt(), 0xFFBE123C.toInt(), 0xFF0369A1.toInt()
    )
    return (1..count).map { idx ->
        val f = File(dir, "sample_$idx.jpg")
        if (!f.exists() || f.length() == 0L) {
            val bmp = Bitmap.createBitmap(2000, 1500, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(palette[idx % palette.size])
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.WHITE
                textSize = 220f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("IMG #$idx", 1000f, 820f, paint)
            FileOutputStream(f).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            bmp.recycle()
        }
        f
    }
}
