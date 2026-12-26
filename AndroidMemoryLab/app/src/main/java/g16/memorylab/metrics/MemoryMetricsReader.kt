package g16.memorylab.metrics

import android.os.Debug
import android.system.Os
import android.system.OsConstants
import java.io.File

data class MemorySnapshot(
    val vmRssMb: Double = 0.0,
    val rssAnonMb: Double = 0.0,
    val vmSwapMb: Double = 0.0,
    val rssFileMb: Double = 0.0,
    val javaUsedMb: Double = 0.0,
    val javaMaxMb: Double = 0.0,
    val nativeHeapMb: Double = 0.0,
    val gcCount: Long = 0L,
    val gcTimeMs: Long = 0L,
    val pageSizeBytes: Long = 4096L
) {
    val anonPlusSwapMb: Double get() = rssAnonMb + vmSwapMb
}

object MemoryMetricsReader {

    private val cachedPageSize: Long by lazy {
        runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrDefault(4096L)
    }

    fun capture(): MemorySnapshot {
        var vmRssKb = 0L
        var rssAnonKb = 0L
        var vmSwapKb = 0L
        var rssFileKb = 0L

        runCatching {
            File("/proc/self/status").useLines { lines ->
                for (line in lines) {
                    when {
                        line.startsWith("VmRSS:") -> vmRssKb = parseKb(line)
                        line.startsWith("RssAnon:") -> rssAnonKb = parseKb(line)
                        line.startsWith("VmSwap:") -> vmSwapKb = parseKb(line)
                        line.startsWith("RssFile:") -> rssFileKb = parseKb(line)
                    }
                }
            }
        }

        val rt = Runtime.getRuntime()
        val javaUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0)
        val javaMaxMb = rt.maxMemory() / (1024.0 * 1024.0)
        val nativeHeapMb = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
        val gcCount = Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull() ?: 0L
        val gcTimeMs = Debug.getRuntimeStat("art.gc.gc-time")?.toLongOrNull() ?: 0L

        return MemorySnapshot(
            vmRssMb = vmRssKb / 1024.0,
            rssAnonMb = rssAnonKb / 1024.0,
            vmSwapMb = vmSwapKb / 1024.0,
            rssFileMb = rssFileKb / 1024.0,
            javaUsedMb = javaUsedMb,
            javaMaxMb = javaMaxMb,
            nativeHeapMb = nativeHeapMb,
            gcCount = gcCount,
            gcTimeMs = gcTimeMs,
            pageSizeBytes = cachedPageSize
        )
    }

    private fun parseKb(line: String): Long {
        val parts = line.trim().split(Regex("\\s+"))
        return if (parts.size >= 2) parts[1].toLongOrNull() ?: 0L else 0L
    }

    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        } else {
            sorted[mid]
        }
    }
}
