# AndroidMemoryLab — Hướng dẫn mở, build và demo từng bước

Ứng dụng minh họa thực nghiệm các kỹ thuật tối ưu bộ nhớ trên Android (**Kotlin + Jetpack Compose + C++ NDK 16 KB**), đi kèm báo cáo học phần **Tối ưu phần mềm di động** (Nhóm 16 – Học viện Kỹ thuật Mật mã).

---

## Phần 1. Cách mở project và chạy app trên Android Studio

1. **Mở project:**
   * Mở **Android Studio** → chọn **Open** (hoặc `File → Open...`).
   * Chọn đúng thư mục `AndroidMemoryLab` → bấm **OK**.
   * Đợi thanh tiến trình **Gradle Sync** ở góc dưới phải chạy xong (lần đầu mất khoảng 2–5 phút).
2. **Kiểm tra SDK / NDK / CMake (chỉ cần làm 1 lần nếu Sync báo thiếu):**
   * Vào `File → Settings → Languages & Frameworks → Android SDK`.
   * Tab **SDK Platforms:** tick **Android 15.0 (API 35)** → bấm **Apply**.
   * Tab **SDK Tools:** tick **NDK (Side by side)** (r27 trở lên, khuyên dùng r28) và **CMake** (`3.22.1`) → bấm **Apply**.
   * Sau đó bấm biểu tượng **Sync Project with Gradle Files** (hình con voi trên thanh công cụ).
3. **Chọn thiết bị để chạy:**
   * **Máy ảo khuyên dùng:** tạo trong `Device Manager` với cấu hình `Medium Phone`, **API 37.0 (Android 17)**, Services **Google APIs**, chọn dòng **`16 KB Page Size Google APIs Intel x86_64 Atom System Image`**, RAM `3072–4096 MB`.
   * **Hoặc điện thoại thật Android 16:** bật *USB Debugging* trong Developer Options và cắm cáp USB.
4. **Chạy app:**
   * Chọn thiết bị ở thanh trên cùng → bấm nút **Run ▶** màu xanh lá.
   * App sẽ tự build, cài đặt (`g16.memorylab.debug`) và mở lên màn hình. Cả 4 Lab đều chạy trọn vẹn trên đúng 1 lần bấm Run này.

---

## Phần 2. Cách đọc khung đen ở đầu màn hình (LIVE MEMORY HUD)

Khung màu đen ở trên cùng tự cập nhật mỗi **0,5 giây** trực tiếp từ `/proc/self/status`, `Runtime`, `Debug` và `sysconf(_SC_PAGESIZE)`:

| Chỉ số trên HUD                                    | Ý nghĩa dễ hiểu                                                                                             |
| :---------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------- |
| **`Trang nhớ`** (góc trên phải, xanh lá) | Kích thước trang bộ nhớ của nhân Android (`16 KB` trên máy ảo 16 KB, `4 KB` trên máy thường). |
| **`Anon + Swap`** (đỏ nhạt)                | Tổng `RssAnon + VmSwap` — chỉ số chính mà Android 17 dùng để giới hạn RAM app.                     |
| **`VmRSS`** (trắng)                          | Tổng RAM tiến trình đang chiếm (bao gồm cả phần file như `.dex`, `.so`).                           |
| **`Java Heap`** (xanh dương)                | Bộ nhớ các đối tượng Kotlin/Java do ART GC quản lý.                                                    |
| **`Native`** (xanh ngọc)                     | Bộ nhớ C/C++ (NDK) và mảng pixel ảnh Bitmap kiểu phần mềm (`ARGB_8888`).                              |
| **`GC`** (vàng)                              | Số lần bộ thu gom rác đã chạy và tổng thời gian (ms).                                                 |

---

## Phần 3. Kịch bản bấm demo từng tab (từ trái sang phải)

### Tab 1: `Lab 1 — Leak & GC`

Mục tiêu: cho giảng viên thấy tác hại của **rò rỉ bộ nhớ (Memory Leak)** và hiệu quả của **Buffer Pool** giúp giảm số lần GC.

1. **Demo Memory Leak:**
   * Bấm **`Giữ leak (+16 MB)`** 3–4 lần → chỉ **`Java Heap`** và **`Anon + Swap`** trên khung đen tăng vọt ~50–64 MB và không tự giảm.
   * Bấm **`Xả leak`** → RAM tụt lại như ban đầu. *(Lưu ý: LeakCanary chỉ tự quét `Activity`/`Fragment` bị hủy; để xem trực tiếp khối leak tĩnh trong Lab 1, nhìn `Java Heap` và `Anon + Swap` trên HUD.)*
2. **Demo Allocation Churn (Before vs After):**
   * Để công tắc ở màu đỏ **`BEFORE: Leak & Churn`** → bấm **`Chạy đo 5 lượt (200 vòng × 512 KB)`** → chờ vài giây, khung kết quả **BEFORE** sẽ lưu lại thời gian và số lần GC tăng thêm.
   * Gạt công tắc sang màu xanh **`AFTER: Buffer Pool`** → bấm **`Chạy đo 5 lượt`** lần nữa → khung kết quả **AFTER** hiển thị ngay bên cạnh để so sánh trực tiếp (số lần GC giảm mạnh về gần 0, thời gian chạy nhanh hơn).

### Tab 2: `Lab 2 — Bitmap`

Mục tiêu: so sánh ảnh **`ARGB_8888`** (giải mã full trên Native Heap, trần cache 220 MB để chứa đủ 18 ảnh, giữ cache khi chạy `ForegroundService`) với **`Bitmap.Config.HARDWARE`** (hạ mẫu 360×270, giới hạn cache bằng `WindowMetrics` và tự xả cache tại `ON_STOP`).

1. **Chế độ Before (chưa tối ưu):**
   * Mặc định app mở ở chế độ đỏ **`BEFORE: SW ARGB_8888 (giữ cache)`** (lưới ảnh đang để trống để không giữ tham chiếu thừa).
   * Bấm nút đỏ **`Nạp đủ 18 ảnh vào cache`** → chờ ~1–2 giây, **`Cache ảnh hiện tại`** sẽ nhảy lên khoảng **200–206 MB**, đồng thời **`Native`** và **`Anon + Swap`** trên khung đen tăng mạnh.
   * Bấm **`Bật FGS nền`** → bấm nút **Home** ẩn app xuống nền → mở lại app: trạng thái ghi rõ **`ON_STOP: giữ nguyên XX.X MB cache (FGS chưa tối ưu)`**.
2. **Chế độ After (đã tối ưu):**
   * Gạt công tắc sang màu xanh **`AFTER: HARDWARE + xả ON_STOP`** (app tự ẩn lưới, xóa sạch cache cũ và thu hồi bộ nhớ).
   * Bấm nút xanh **`Nạp đủ 18 ảnh vào cache`** → **`Cache ảnh hiện tại`** chỉ khoảng **6–10 MB** và **`Native` / `Anon + Swap`** thấp hơn hẳn.
   * Khi FGS vẫn đang bật, bấm **Home** rồi mở lại app → hộp trạng thái cập nhật ngay **`ON_STOP: đã tự động xả X.X MB → 0.0 MB cache`**.

### Tab 3: `Lab 3 — NDK 16KB`

Mục tiêu: chứng minh thư viện C++ (`libmemorylab_native.so`) tương thích trang **16 KB**, trả RAM vật lý ngay bằng `madvise(MADV_DONTNEED)` và đo đánh đổi của `Zero-on-free`.

1. Chỉ ngay dòng **`PAGE_SIZE: 16 KB (16384 byte)`** trên máy ảo 16 KB (hoặc `4 KB` trên máy thường) — app đọc động, không hardcode 4 KB.
2. Bấm **`1. Cấp phát 64 MB mmap (RAM thật)`** → **`Anon + Swap`** trên HUD nhảy tăng đúng **+64 MB** (đã `memset` toàn bộ vùng nhớ để cấp đủ mọi trang vật lý trên cả máy ảo `x86_64` lẫn máy thật `ARM64`).
3. Bấm **`2. MADV_DONTNEED`** → **`Anon + Swap`** tụt ngay **-64 MB** về mức cũ (trong khi vùng địa chỉ ảo vẫn giữ `64.0 MB`).
4. Bấm **`munmap tất cả`** để dọn sạch vùng nhớ ảo.
5. Bấm **`3. Đo free() vs. Zero-on-free (32 MB)`** → xem chênh lệch thời gian CPU (µs) giữa `free()` thường và `memset(0) + free()`.

### Tab 4: `Lab 4 — Kill & Exit`

Mục tiêu: chứng minh **DataStore** giữ nguyên dữ liệu khi tiến trình nền bị hệ điều hành dừng đột ngột (Silent Kill / Memory Limiter), đồng thời xem lịch sử thoát qua **`ApplicationExitInfo`**.

1. Nhớ **tắt FGS ở Lab 2** trước nếu đang bật (nếu FGS còn chạy, Lab 4 sẽ hiện hộp vàng kèm nút **`Tắt FGS ngay`**).
2. Ghi lại **`PID hiện tại`** ở khung trên cùng, rồi nhập một dòng chữ bất kỳ vào **cả 2 ô**:
   * Ô trên: **`BEFORE — Chỉ giữ RAM (remember)`**
   * Ô dưới: **`AFTER — Lưu DataStore (giữ khi bị kill)`**
3. Bấm **Home** đưa app xuống nền.
4. Mở tab **Terminal** ở góc dưới trái Android Studio và chạy lệnh hiển thị ngay trên màn hình:
   ```powershell
   adb shell am kill g16.memorylab.debug
   ```
5. Mở lại app và vào **Tab 4**:
   * **`PID hiện tại` đã đổi sang số mới** (xác nhận tiến trình cũ đã bị kill thật).
   * Ô **BEFORE** mất trắng chữ, ô **AFTER** vẫn giữ nguyên nội dung.
   * Bấm **`Làm mới lịch sử ApplicationExitInfo`** để xem nguyên nhân thoát gần nhất kèm dung lượng RSS.

---

## Phần 4. Chạy script đo 5 lượt & kiểm toán 16 KB

Mở **PowerShell** tại thư mục `AndroidMemoryLab`, mở sẵn màn hình Lab cần đo trên máy/máy ảo rồi chạy:

```powershell
.\scripts\run_benchmark.ps1 -PackageName "g16.memorylab.debug" -Runs 5
```

Script tự in ra cấu hình thiết bị (`PAGE_SIZE`, Android version, tổng RAM), kiểm tra căn chỉnh `zipalign -c -P 16` trên file APK (nếu đã thêm `build-tools` vào `PATH`) và xuất **trung vị (nhỏ nhất – lớn nhất)** của `VmRSS`, `RssAnon`, `VmSwap`, `RssFile`.

Kiểm toán trực tiếp phân đoạn ELF 16 KB của thư viện native (sau khi giải nén APK):

```powershell
llvm-readelf -lW lib/arm64-v8a/libmemorylab_native.so
```

*(Kỳ vọng mọi phân đoạn `LOAD` có cột `Align >= 0x4000`.)*

### Tóm tắt tương thích Android 16 vs Android 17

| Tính năng                                                                                          |  Điện thoại thật Android 16 (API 36)  | Máy ảo Android 17 + 16 KB (API 37) |
| :--------------------------------------------------------------------------------------------------- | :---------------------------------------: | :----------------------------------: |
| Live HUD, Lab 1, Lab 2, Lab 3 (`madvise`, ELF 16 KB), Lab 4 (DataStore, `am kill`, `ExitInfo`) |             Chạy đầy đủ             |           Chạy đầy đủ           |
| `PAGE_SIZE = 16384 byte (16 KB)` trực tiếp trên HUD                                             | Tùy máy (mặc định thường là 4 KB) |               Có sẵn               |
| `adb root` + `dmabuf_dump -b`                                                                    |         Không (máy chưa root)         |   Có (bản **Google APIs**)   |
| `adb shell am memory-limiter` & mã thoát `17`                                                  |     Không (chỉ có từ Android 17)     |                 Có                 |

> **Lưu ý khi lấy số liệu cho báo cáo:** Đóng cửa sổ **Android Studio Memory Profiler** trong lúc chạy script đo 5 lượt để tránh sai số do Profiler tự chiếm thêm RAM và kích hoạt GC; mở Profiler riêng sau đó nếu cần chụp ảnh minh họa.

---

## Phần 5. Kịch bản thuyết trình & trả lời câu hỏi giảng viên

### 1. Câu mở đầu (15 giây)

> *"Từ Android 15–17, hệ điều hành không chờ hết RAM toàn máy mới xử lý mà theo dõi và giới hạn bộ nhớ theo từng app dựa trên tổng **`RssAnon + VmSwap`** (chính là chỉ số **`Anon + Swap`** màu đỏ trên khung đen). App demo này minh họa **4 nguyên nhân tốn RAM, gây giật hoặc mất dữ liệu phổ biến nhất ở tầng ứng dụng**, đối chiếu trực tiếp **Trước (Before) và Sau (After) khi tối ưu**."*

### 2. Nói gì ở từng Lab (mỗi Lab ~30–45 giây)

| Lab                                       | Vấn đề thực tế                                                                                                                                                   | Cách tối ưu                                                                                                                                                           | Chỉ vào màn hình cho thầy xem                                                                                                                                                                                                                       |
| :---------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Lab 1 — Leak & GC**              | Giữ tham chiếu tĩnh làm RAM tăng mãi; cấp phát lặp 512 KB khiến GC chạy liên tục gây giật khung hình.                                                 | Xả tham chiếu đúng vòng đời; dùng **Buffer Pool** tái sử dụng 1 mảng 512 KB.                                                                           | `Giữ leak (+16 MB)` → `Java Heap` & `Anon + Swap` tăng cứng, `Xả leak` mới tụt. Chạy đo 5 lượt `BEFORE` vs `AFTER`: **số lần GC giảm gần về 0**, chạy nhanh hơn.                                                     |
| **Lab 2 — Bitmap & FGS**           | Ảnh `ARGB_8888` 2000×1500 tốn ~11,4 MB/ảnh trên CPU; khi có `ForegroundService`, Android không gửi `TRIM_MEMORY_UI_HIDDEN` nên cache bị kẹt ở nền. | Hạ mẫu đúng khung (`360×270`), dùng **`Bitmap.Config.HARDWARE`**, giới hạn cache theo **`WindowMetrics`**, xả cache ở **`ON_STOP`**. | `BEFORE` nạp 18 ảnh → cache nhảy ~200–206 MB, ẩn app vẫn giữ nguyên. `AFTER` → cache chỉ ~6–10 MB, ẩn app báo **`ON_STOP: đã tự động xả ... → 0.0 MB`**.                                                                |
| **Lab 3 — NDK 16KB & `madvise`** | Android 15–17 chuyển sang trang **16 KB**; bộ nhớ `mmap` không trả về cho nhân vẫn tính đủ vào hạn mức `RssAnon`.                            | Căn chỉnh ELF 16 KB (`Align >= 0x4000`), đọc động `sysconf(_SC_PAGESIZE)`, gọi **`madvise(MADV_DONTNEED)`**, minh họa **Zero-on-free**.        | Chỉ dòng **`PAGE_SIZE: 16 KB`**. Bấm `1. Cấp phát 64 MB` → `Anon + Swap` **+64 MB**; `2. MADV_DONTNEED` → tụt **-64 MB** (địa chỉ ảo giữ nguyên). Bấm `3. Đo free() vs. Zero-on-free` để xem chi phí CPU. |
| **Lab 4 — Kill & ExitInfo**        | Khi hệ điều hành dừng tiến trình nền đột ngột (Silent Kill / Memory Limiter), dữ liệu chỉ giữ trên RAM bị mất sạch.                                | Lưu bền vững bằng **DataStore**, đọc **`ApplicationExitInfo`** để biết lý do và mức RSS lúc thoát.                                           | Chạy `adb shell am kill` → **`PID hiện tại` đổi số mới**, ô `BEFORE` mất trắng, ô `AFTER` giữ nguyên, khung dưới hiện lịch sử thoát.                                                                                   |

### 3. Bảng đánh đổi (Trade-off) khi tối ưu

* **Lab 1 (Buffer Pool):** giảm số lần GC nhưng code phức tạp hơn và phải giữ cố định một bộ đệm trong RAM.
* **Lab 2 (`HARDWARE` Bitmap):** giảm mạnh RAM phía CPU (`RssAnon`), nhưng không đọc/sửa pixel trực tiếp trên CPU và chuyển sang dùng bộ nhớ đồ họa (`DMA-BUF`).
* **Lab 3 (`Zero-on-free` & trang 16 KB):** `Zero-on-free` giúp zRAM nén tốt hơn nhưng tốn thêm CPU lúc `free()`; trang 16 KB tăng tốc truy cập nhưng có thể lãng phí chút RAM nội bộ hơn trang 4 KB.
* **Lab 4 (`DataStore`):** tránh mất dữ liệu khi tiến trình bị dừng nhưng phát sinh ghi I/O nhẹ so với chỉ lưu trên RAM.

### 4. Gợi ý trả lời nhanh các câu hỏi hay gặp

* ***"Sao không demo trực tiếp Memory Limiter, mmd, DAMON của Android 17?"***Các cơ chế đó nằm trong nhân Linux và System Daemon, app thường không có quyền điều khiển. Demo tập trung vào **những gì lập trình viên kiểm soát được** để hạ chỉ số `RssAnon + VmSwap` — giúp app không bị Memory Limiter hay lmkd dừng oan.
* ***"Đi làm dự án thật nên ưu tiên tối ưu cái nào trước?"***
  1) **Ảnh Bitmap & xả cache đúng vòng đời (Lab 2)** vì giảm RAM lớn nhất (hàng chục–trăm MB);
  2) **Chống Leak & Churn (Lab 1)** để giữ độ mượt và tránh OOM;
  3) **R8 Full Mode (trình bày lý thuyết ở Chương 3)** nên bật mặc định khi phát hành Release vì gần như miễn phí.
