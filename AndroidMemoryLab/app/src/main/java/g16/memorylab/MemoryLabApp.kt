package g16.memorylab

import android.app.ActivityManager
import android.app.Application
import android.graphics.Rect
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil.ImageLoader
import coil.memory.MemoryCache
import g16.memorylab.labs.Lab2StateHolder

class MemoryLabApp : Application() {

    lateinit var optimizedImageLoader: ImageLoader
        private set

    lateinit var legacyImageLoader: ImageLoader
        private set

    override fun onCreate() {
        super.onCreate()
        val am = getSystemService(ActivityManager::class.java)
        // BEFORE: Tắt HARDWARE bitmap (pixel trên Native Heap), trần cache 220 MB để chứa trọn 18 × ~11.4 MB
        val legacyCacheBytes = 220 * 1024 * 1024
        legacyImageLoader = ImageLoader.Builder(this)
            .allowHardware(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(legacyCacheBytes)
                    .build()
            }
            .build()

        // AFTER: Bật HARDWARE bitmap (DMA-BUF/gralloc) + cache thích ứng cửa sổ
        val dm = resources.displayMetrics
        val defaultCap = computeAdaptiveCacheBytes(Rect(0, 0, dm.widthPixels, dm.heightPixels), am)
        optimizedImageLoader = ImageLoader.Builder(this)
            .allowHardware(true)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(defaultCap.toInt())
                    .build()
            }
            .build()

        // Xả cache ảnh tối ưu khi tiến trình xuống nền bằng ProcessLifecycleOwner ON_STOP
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                if (Lab2StateHolder.clearOnProcessStop) {
                    val beforeMb = (optimizedImageLoader.memoryCache?.size ?: 0) / (1024.0 * 1024.0)
                    optimizedImageLoader.memoryCache?.clear()
                    System.gc()
                    val afterMb = (optimizedImageLoader.memoryCache?.size ?: 0) / (1024.0 * 1024.0)
                    Lab2StateHolder.lastStopAction = String.format(
                        java.util.Locale.US,
                        "ON_STOP: đã tự động xả %.1f MB → %.1f MB cache",
                        beforeMb,
                        afterMb
                    )
                } else {
                    val keptMb = (legacyImageLoader.memoryCache?.size ?: 0) / (1024.0 * 1024.0)
                    Lab2StateHolder.lastStopAction = String.format(
                        java.util.Locale.US,
                        "ON_STOP: giữ nguyên %.1f MB cache (FGS chưa tối ưu)",
                        keptMb
                    )
                }
            }
        })
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level == TRIM_MEMORY_UI_HIDDEN) {
            Lab2StateHolder.lastTrimEvent = "Nhận TRIM_MEMORY_UI_HIDDEN"
        } else if (level == TRIM_MEMORY_BACKGROUND) {
            Lab2StateHolder.lastTrimEvent = "Nhận TRIM_MEMORY_BACKGROUND"
        }
    }

    companion object {
        fun computeAdaptiveCacheBytes(windowBounds: Rect, am: ActivityManager?): Long {
            val windowBytes = windowBounds.width().toLong() * windowBounds.height().toLong() * 4L
            val heapBytes = (am?.memoryClass ?: 128).toLong() * 1024L * 1024L
            val capRatio = if (am?.isLowRamDevice == true) 0.12 else 0.20
            return minOf(2L * windowBytes, (capRatio * heapBytes).toLong())
                .coerceAtLeast(8L * 1024L * 1024L)
        }
    }
}
