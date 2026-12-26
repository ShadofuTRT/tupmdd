#include <jni.h>
#include <sys/mman.h>
#include <unistd.h>
#include <android/log.h>
#include <chrono>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <vector>

#define LOG_TAG "MemoryLabNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {

struct MappedRegion {
    void* addr;
    size_t alignedSize;
    bool physicalReleased;
};

std::mutex g_mutex;
std::vector<MappedRegion> g_regions;

size_t getSystemPageSize() {
    long sz = sysconf(_SC_PAGESIZE);
    return (sz > 0) ? static_cast<size_t>(sz) : 4096UL;
}

size_t alignUp(size_t value, size_t alignment) {
    return (value + alignment - 1UL) & ~(alignment - 1UL);
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeGetPageSize(
        JNIEnv* /*env*/, jobject /*thiz*/) {
    return static_cast<jlong>(getSystemPageSize());
}

JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeAllocateMmap(
        JNIEnv* /*env*/, jobject /*thiz*/, jint sizeMb) {
    if (sizeMb <= 0) return 0L;
    const size_t pageSize = getSystemPageSize();
    const size_t rawBytes = static_cast<size_t>(sizeMb) * 1024UL * 1024UL;
    const size_t alignedBytes = alignUp(rawBytes, pageSize);

    void* ptr = mmap(nullptr, alignedBytes, PROT_READ | PROT_WRITE,
                     MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
    if (ptr == MAP_FAILED) {
        LOGI("mmap failed for %zu bytes", alignedBytes);
        return -1L;
    }

    // Ghi toàn bộ vùng nhớ bằng giá trị khác 0 để ép nhân cấp đủ RAM vật lý (RssAnon).
    // Không nhảy theo sysconf(_SC_PAGESIZE) vì trên máy ảo x86_64 giả lập 16 KB, trang phần cứng vẫn là 4 KB
    // nên nhảy mỗi 16 KB sẽ chỉ chạm 1/4 số trang thật (64 MB chỉ lên 16 MB).
    auto* bytes = static_cast<uint8_t*>(ptr);
    std::memset(bytes, 0x5A, alignedBytes);
    asm volatile("" : : "r"(bytes) : "memory");

    std::lock_guard<std::mutex> lock(g_mutex);
    g_regions.push_back(MappedRegion{ptr, alignedBytes, false});
    LOGI("Allocated mmap: %zu bytes (pageSize=%zu)", alignedBytes, pageSize);
    return static_cast<jlong>(alignedBytes);
}

JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeGetActiveRegionBytes(
        JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    size_t total = 0;
    for (const auto& r : g_regions) {
        if (!r.physicalReleased) total += r.alignedSize;
    }
    return static_cast<jlong>(total);
}

JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeGetMappedVirtualBytes(
        JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    size_t total = 0;
    for (const auto& r : g_regions) {
        total += r.alignedSize;
    }
    return static_cast<jlong>(total);
}

// AFTER: Giữ nguyên dải địa chỉ ảo để tái sử dụng nhanh nhưng trả ngay RAM vật lý về nhân
JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeAdviceDontNeed(
        JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    size_t released = 0;
    for (auto& r : g_regions) {
        if (!r.physicalReleased) {
            if (madvise(r.addr, r.alignedSize, MADV_DONTNEED) == 0) {
                r.physicalReleased = true;
                released += r.alignedSize;
            }
        }
    }
    LOGI("madvise(MADV_DONTNEED) released %zu bytes physical RAM", released);
    return static_cast<jlong>(released);
}

JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeUnmapAll(
        JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    size_t unmapped = 0;
    for (const auto& r : g_regions) {
        munmap(r.addr, r.alignedSize);
        unmapped += r.alignedSize;
    }
    g_regions.clear();
    return static_cast<jlong>(unmapped);
}

// So sánh free() thông thường (Before) vs Zero-on-free memset(0) + free() (After)
JNIEXPORT jlong JNICALL
Java_g16_memorylab_labs_NativeMemoryBridge_nativeAllocateAndFree(
        JNIEnv* /*env*/, jobject /*thiz*/, jint sizeMb, jboolean zeroOnFree) {
    if (sizeMb <= 0) return -1L;
    const size_t totalBytes = static_cast<size_t>(sizeMb) * 1024UL * 1024UL;

    // 1 lượt làm nóng để bộ cấp phát ổn định, giúp so sánh free() vs Zero-on-free công bằng ngay lần đầu
    if (auto* warm = static_cast<uint8_t*>(std::malloc(totalBytes))) {
        std::memset(warm, 0x33, totalBytes);
        asm volatile("" : : "r"(warm) : "memory");
        std::free(warm);
    }

    auto* ptr = static_cast<uint8_t*>(std::malloc(totalBytes));
    if (!ptr) return -1L;

    // Ghi dữ liệu thật trên toàn bộ vùng nhớ (cấp đủ RAM vật lý, tránh tối ưu bỏ qua)
    std::memset(ptr, 0x5A, totalBytes);
    asm volatile("" : : "r"(ptr) : "memory");

    auto start = std::chrono::steady_clock::now();
    if (zeroOnFree == JNI_TRUE) {
        // Zero-on-free ngay lúc dữ liệu còn nóng trong CPU cache để tối ưu tỷ lệ nén zRAM.
        // Memory barrier ngăn Clang -O2 loại bỏ memset ngay trước free() (dead-store elimination).
        std::memset(ptr, 0, totalBytes);
        asm volatile("" : : "r"(ptr) : "memory");
    }
    std::free(ptr);
    auto end = std::chrono::steady_clock::now();

    return static_cast<jlong>(
            std::chrono::duration_cast<std::chrono::microseconds>(end - start).count());
}

} // extern "C"
