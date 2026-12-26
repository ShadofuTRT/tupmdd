# KỊCH BẢN THUYẾT TRÌNH — NHÓM 16 (13–14 PHÚT)

* **Đề tài:** *Các giải pháp tối ưu hóa bộ nhớ trên hệ điều hành Android hiện đại và kỷ nguyên On-Device AI*
* **GVHD:** ThS. Lê Bá Cường | **Học phần:** Tối ưu phần mềm di động
* **Ghi chú sân khấu:** Các đoạn trong ngoặc vuông `[...]` là thao tác chuyển slide, chỉ hình hoặc bấm nút trên app — **không đọc thành tiếng**.

---

### SLIDE 1 — Trang bìa *(~20 giây)*

> Xin chào thầy và các bạn. Hôm nay nhóm 16 trình bày đề tài: **"Các giải pháp tối ưu hóa bộ nhớ trên hệ điều hành Android hiện đại và kỷ nguyên On-Device AI"**.
>
> `[Chuyển Slide 2]`

---

### SLIDE 2 — Đặt vấn đề & Cấu trúc trình bày *(~45 giây)*

> Trước đây, tối ưu bộ nhớ Android thường chỉ xoay quanh việc giảm kích thước ảnh hay tránh rò rỉ bộ nhớ ở tầng ứng dụng. Nhưng gần đây bối cảnh đã thay đổi khá nhiều: phần cứng phân hóa mạnh từ máy RAM thấp đến máy đa nhiệm, màn hình gập làm tăng diện tích điểm ảnh, và đặc biệt là xu hướng tích hợp mô hình AI chạy trực tiếp trên thiết bị.
>
> Trong khi đó, cơ chế cũ là `lmkd` chỉ phản ứng khi RAM toàn máy sắp cạn, nên rất dễ giết dây chuyền nhiều ứng dụng nền đang chạy bình thường.
>
> Vì vậy, bài trình bày của nhóm gồm 4 phần chính: đầu tiên là phân vùng bộ nhớ và thước đo mới `RssAnon + VmSwap`; thứ hai là so sánh các thay đổi ở tầng hệ điều hành từ Android 14 trở về trước lên Android 15–17; thứ ba là các kỹ thuật tầng ứng dụng, 5 bài toán mở nổi cộm và xu hướng On-Device AI; cuối cùng là kết quả thực nghiệm và demo trực tiếp ứng dụng `AndroidMemoryLab`.
>
> `[Chuyển Slide 3]`

---

### SLIDE 3 — Phân vùng bộ nhớ & Thước đo `RssAnon + VmSwap` *(~50 giây)*

> Để so sánh các giải pháp cho công bằng, trước hết cần thống nhất cách đo bộ nhớ. Trước đây nhìn vào RSS hay PSS tổng thể rất dễ bị sai: khi nhân Linux nén dữ liệu vào zRAM thì RSS tụt xuống giả tạo, còn các trang file sạch như `.dex` hay `.so` lại làm RSS phình to dù hệ thống có thể xóa và nạp lại bất cứ lúc nào. Thêm nữa, với ảnh Bitmap, phần wrapper trên Java Heap chỉ nặng khoảng 56 byte, còn toàn bộ mảng pixel lại nằm dưới Native Heap.
>
> `[Chỉ vào khung nét đứt bên trái của hình fig1]`
>
> Vì vậy, trên Android 17, hệ thống chuẩn hóa hạn ngạch theo công thức **`AnonSwap = RssAnon + VmSwap`**. Nghĩa là toàn bộ dữ liệu động của Java Heap, Native Heap và cả phần đã nén vào zRAM — vì vẫn đang chiếm RAM vật lý — đều được cộng thẳng vào hạn ngạch của từng app.
>
> `[Chỉ sang khung nét đứt bên phải]`
>
> Còn phần `RSS File` và vùng đồ họa `DMA-BUF` thì nằm ngoài hạn ngạch này; riêng `DMA-BUF` không nén được vào zRAM nên Android vitals theo dõi riêng ở ngưỡng cảnh báo 200 MB với ứng dụng nền hoặc FGS, và 400 MB với ứng dụng đã cached.
>
> `[Chuyển Slide 4]`

---

### SLIDE 4 — Kiến trúc quản lý bộ nhớ 4 tầng trên Android 17 *(~40 giây)*

> Nhìn tổng thể, sự thay đổi lớn nhất từ Android 14 trở về trước lên Android 15–17 là chuyển từ **thu hồi bị động toàn cục** sang **kiểm soát ngân sách chủ động theo từng tiến trình**.
>
> `[Chỉ lần lượt từ dưới lên trên hình fig2]`
>
> Ở tầng 1 là nhân Linux GKI 6.18 với `DAMON`, trang nhớ 16 KB và `DMA-BUF Heaps`. Tầng 2 là các daemon gồm `mmd` viết bằng Rust, `pmgd` và `lmkd` giữ vai trò dự phòng. Tầng 3 là Framework với `Memory Limiter`, `MemoryBudgetManager` và `ApplicationExitInfo`. Tầng 4 là ART Runtime với `Generational CMC GC`, `Time-based GC Trigger` và `ProfilingManager`.
>
> Tiếp theo là 4 điểm thay đổi quan trọng nhất ở các tầng này.
>
> `[Chuyển Slide 5]`

---

### SLIDE 5 — Tầng Framework: LMKD vs. Memory Limiter *(~55 giây)*

> Đầu tiên là sự khác biệt giữa `lmkd` truyền thống và `Memory Limiter`.
>
> `[Chỉ cột bên trái của hình fig3]`
>
> Với `lmkd` ở Android 14 trở về trước, hệ thống không có hạn ngạch riêng cho từng ứng dụng. Nếu có một app chạy `ForegroundService` bị rò rỉ RAM, nó đẩy áp lực bộ nhớ toàn máy (PSI) vượt ngưỡng, và kết quả là `lmkd` phải dừng hàng loạt ứng dụng nền vô tội để cứu máy, trong khi app bị lỗi vẫn tiếp tục chạy.
>
> `[Chỉ cột bên phải của hình fig3]`
>
> Lên Android 17, `Memory Limiter` dùng `cgroups v2` đặt hạn ngạch riêng cho từng app. Khi vượt ngưỡng mềm `memory.high`, nhân Linux thu hồi trực tiếp và nén zRAM, chỉ làm chậm đúng app vi phạm. Nếu tiếp tục vượt ngưỡng cứng `memory.max` hoặc `memory.swap.max`, nhân dừng riêng tiến trình đó và ghi nhận mã thoát `MemoryLimiter:AnonSwap` — mã 17 ở QPR2.
>
> Đổi lại, cơ chế này có hai đánh đổi: thứ nhất là app bị dừng thẳng từ nhân nên không có `OutOfMemoryError` hay stack trace để gỡ lỗi kiểu cũ; thứ hai là nếu cấu hình ngưỡng mềm chưa hợp lý thì app có thể bị giật giao diện do bị điều tiết liên tục mà chưa bị dừng.
>
> `[Chuyển Slide 6]`

---

### SLIDE 6 — Tầng Daemons & Kernel: `mmd`, `pmgd` và `DAMON` *(~50 giây)*

> Thay đổi thứ hai nằm ở cách quản lý vùng nhớ nén zRAM. Trước đây Android cấu hình `swapon_all` tĩnh một lần lúc khởi động và chỉ nén bằng một thuật toán nhanh như `lz4`, nên các vùng nhớ lâu không dùng vẫn chiếm giữ RAM nén trong hàng giờ.
>
> `[Chỉ lần lượt từ trái qua phải trên hình fig4]`
>
> Trên Android 15–17, dịch vụ `mmd` viết bằng Rust quản lý cả một chu trình nhiều tầng: lúc app vừa xuống nền sẽ nén nhanh bằng `lz4`; khi máy rảnh và đủ pin thì `mmd` nén lại các vùng nhớ nhàn rỗi bằng `zstd` để tiết kiệm RAM hơn; nếu ứng dụng đóng băng lâu và swap đủ lớn thì đẩy xuống bộ nhớ flash UFS (`writeback`), và khi người dùng mở lại app thì nạp trước nền bất đồng bộ để giảm độ trễ. Đồng thời, `DAMON` trên GKI 6.18 giúp theo dõi và thu hồi sớm các vùng nhớ ít dùng.
>
> Điểm đáng chú ý là để bảo vệ tuổi thọ flash, Android tắt hẳn per-process writeback trên eMMC, còn trên UFS vẫn phải giữ giới hạn ghi tối đa 24 GiB/ngày và chừa ít nhất 1,5 GiB trống.
>
> `[Chuyển Slide 7]`

---

### SLIDE 7 — Tầng Kernel: Chuyển đổi trang nhớ 4 KB → 16 KB *(~50 giây)*

> Thay đổi thứ ba là chuyển kích thước trang bộ nhớ từ 4 KB lên 16 KB. Nhìn vào bảng so sánh, ở phương án 16 KB Base Page, kích thước bảng trang giảm chỉ còn 1/4 và mỗi mục TLB phủ gấp 4 lần vùng nhớ — giúp hiệu năng chung tăng khoảng 5–10%, thời gian mở ứng dụng nhanh hơn từ 3,16% đến 30% và giảm khoảng 4,56% điện năng tiêu thụ.
>
> Ngoài ra, có một giải pháp trung gian là `16KB mTHP` giữ độ phân giải 4 KB để tương thích ngược, nhưng vẫn phụ thuộc việc tìm đủ các khối liên tiếp.
>
> Tuy nhiên, trang 16 KB cũng có hai cái giá phải trả: dễ lãng phí RAM hơn với các cấp phát nhỏ, và bắt buộc toàn bộ thư viện C/C++ phải căn chỉnh lại phân đoạn ELF tối thiểu `0x4000`, đồng thời lập trình viên NDK không được fix cứng `4096` byte mà phải đọc động qua `sysconf(_SC_PAGESIZE)`.
>
> `[Chuyển Slide 8]`

---

### SLIDE 8 — Tầng Runtime: ART Generational CMC GC *(~50 giây)*

> Thay đổi cuối cùng ở tầng hệ điều hành là bộ thu gom rác ART. Từ `Concurrent Copying` dùng Baker Read Barrier tốn phụ tải CPU trên từng phép đọc tham chiếu, Android 16 chuyển sang `Non-Generational CMC` dựa trên `userfaultfd` để bỏ read barrier, và lên Android 17 bổ sung thêm mô hình phân thế hệ 3 tầng: **`young → mid → old`**.
>
> `[Chỉ vào 3 hộp Young / Mid / Old trên hình fig5]`
>
> Đối tượng mới cấp phát vào vùng `TLAB` riêng của từng luồng để không phải khóa. Nếu sống qua 1 lần GC sẽ chuyển sang `mid`, qua 2 lần mới lên `old`. Nhờ `Card Table` ghi nhận các tham chiếu chéo từ `old` sang `young`, mỗi lần Young GC không phải duyệt lại toàn bộ vùng `old`. Kết hợp thêm `Time-based GC Trigger`, bộ thu gom rác chạy gọn hơn, ít gây nhiễu luồng giao diện và giảm peak RSS.
>
> Tiếp theo là phần kỹ thuật tối ưu ở tầng ứng dụng, các bài toán mở, xu hướng On-Device AI và phần kiểm chứng thực nghiệm.
>
> `[Chuyển Slide 9]`

---

### SLIDE 9 — Tầng Ứng dụng: 4 nhóm kỹ thuật tối ưu cốt lõi *(~55 giây)*

> Tiếp nối các cơ chế ở tầng hệ điều hành, về phía lập trình viên ứng dụng, để giữ `RssAnon + VmSwap` ở mức an toàn thì có 4 nhóm kỹ thuật chính.
>
> Thứ nhất là kiểm soát rò rỉ bộ nhớ và cấp phát lặp: tránh giữ tham chiếu tĩnh vào đối tượng ngắn hạn, tái sử dụng bộ đệm bằng `Buffer Pool`, và kết hợp đúng công cụ chẩn đoán như `LeakCanary` lúc debug, `heapprofd` hoặc `ProfilingManager` từ API 35.
>
> Thứ hai là tối ưu ảnh Bitmap — thường là nguồn ngốn RAM lớn nhất. Cần hạ kích thước ảnh đúng khung hiển thị, bật `Bitmap.Config.HARDWARE`, giới hạn cache theo `WindowMetrics`, và đặc biệt là tự xả cache ở `ProcessLifecycleOwner ON_STOP` vì khi app có `ForegroundService`, Android không gửi `TRIM_MEMORY_UI_HIDDEN`.
>
> Thứ ba là bật `R8 Full Mode` lúc build Release để giảm mã thừa trong APK và giảm phần `.dex` nạp vào `RssFile`. Thứ tư là với mã C/C++ NDK, phải căn chỉnh ELF 16 KB, dùng `madvise(MADV_DONTNEED)` để trả RAM vật lý sớm và cân nhắc `Zero-on-free` để dễ nén zRAM hơn.
>
> `[Chuyển Slide 10]`

---

### SLIDE 10 — 5 Bài toán mở nổi cộm trên Android hiện đại *(~50 giây)*

> Trong quá trình khảo sát, nhóm cũng tổng hợp 5 bài toán mở hiện vẫn còn xung đột và chưa có lời giải hoàn toàn triệt để.
>
> `[Lướt tay theo từng dòng bảng]`
>
> Một là xung đột giữa `onTrimMemory()` và Background Freezer — app dọn cache đúng lúc hệ thống muốn đóng băng tức thì nên dễ bị trễ hoặc tốn pin. Hai là tình trạng Silent Kernel Kill của `Memory Limiter`, bỏ qua callback vòng đời nên nếu không lưu dữ liệu sớm bằng `DataStore` hay `rememberSaveable` thì người dùng sẽ mất trắng. Ba là phân mảnh trang 16 KB khi cấp phát nhỏ giữ sống cả trang. Bốn là mâu thuẫn giữa zRAM writeback và hao mòn chip nhớ flash — hiện vẫn phải giới hạn ghi trên UFS và tắt trên eMMC. Và năm là màn hình gập cùng chi phí runtime của khung UI hiện đại, khi diện tích pixel tăng gần 3,9 lần và bộ nhớ nền của Compose cao hơn XML truyền thống khoảng 11 MB.
>
> `[Chuyển Slide 11]`

---

### SLIDE 11 — Xu hướng nghiên cứu: Bộ nhớ cho On-Device AI *(~45 giây)*

> Ở góc độ xu hướng nghiên cứu mới nhất là On-Device AI, nút thắt bộ nhớ không chỉ còn là trọng số mô hình mà còn là `KV-Cache` khi ngữ cảnh dài, và vùng activation khi tinh chỉnh tại chỗ — vốn có thể chiếm tới 84% bộ nhớ.
>
> Các công trình gần đây đi theo ba hướng chính: với **suy luận LLM**, `mzCache` chia sẻ buffer CPU-GPU và phân tầng zRAM/flash giúp giảm thời gian phản hồi đầu tiên từ 2,1 đến 5,5 lần; `TierKV` giảm tới 34% RAM cho KV-Cache; còn `Kitty` lượng hóa 2-bit cho thông lượng cao hơn 2,1 đến 4,1 lần so với FP16. Với **fine-tune trên điện thoại**, `MeBP` chạy trong dưới 1 GB RAM và `DAF` giảm tới 22,9 lần bộ nhớ. Còn với **GUI Agent**, `MAGNET` và `SE-GA` tổ chức bộ nhớ phân cấp để tránh tràn ngữ cảnh.
>
> Do giới hạn phần cứng thiết bị thử nghiệm, phần On-Device AI nhóm chỉ dừng ở nghiên cứu tổng hợp lý thuyết, không đưa vào app demo.
>
> `[Chuyển Slide 12]`

---

### SLIDE 12 — Ứng dụng kiểm chứng `AndroidMemoryLab` & Môi trường đo *(~45 giây)*

> Để kiểm chứng định lượng các kỹ thuật ở tầng ứng dụng, nhóm xây dựng ứng dụng `AndroidMemoryLab` bằng Kotlin, Jetpack Compose và một thư viện C++ NDK nhẹ.
>
> `[Chỉ thanh HUD trên đỉnh hình fig6]`
>
> Phía trên màn hình luôn có thanh `Live Memory HUD` cập nhật mỗi 500 ms trực tiếp từ `/proc/self/status`, `Java Heap`, `Native Heap`, thống kê GC và `sysconf(_SC_PAGESIZE)`. Bên dưới là 4 Lab đối chứng **Before / After**.
>
> Toàn bộ số liệu nhóm báo cáo được đo lặp 5 lượt bằng script tự động `run_benchmark.ps1` trên máy ảo `Medium Phone`, chạy **Android 17 (API 37)**, **4 GB RAM** và nhân trang nhớ **16 KB (`16384 byte`)**. Khi lấy số RAM, nhóm đóng Memory Profiler để tránh sai số do công cụ đo.
>
> `[Chuyển Slide 13]`

### SLIDE 13 — Kết luận, Hạn chế & Hướng phát triển *(~40 giây)*

> Tóm lại, nhóm đã hệ thống hóa sự chuyển dịch quản lý bộ nhớ Android từ Android 14 lên 15–17 qua 4 tầng, tổng hợp 5 bài toán mở cùng xu hướng On-Device AI, và kiểm chứng được hiệu quả rõ rệt của 4 kỹ thuật tầng ứng dụng qua ứng dụng `AndroidMemoryLab`.
>
> Về hạn chế, báo cáo chưa can thiệp trực tiếp vào các tiến trình lõi như `mmd`, `pmgd`, `DAMON`, chưa chạy được mô hình On-Device AI thật, và số liệu thực nghiệm được đo trên máy ảo `x86_64` 16 KB nên `VmSwap` nền bằng `0,0 MB`.
>
> Hướng phát triển tiếp theo là lặp lại bộ phép đo trên điện thoại ARM64 16 KB thật ở nhiều mức RAM 4, 8 và 12 GB khi có áp lực zRAM, kiểm thử ép ngưỡng `Memory Limiter`, `ProfilingManager` và bổ sung kịch bản `Paging 3`.
>
> Bài trình bày của nhóm 16 đến đây là kết thúc. Cảm ơn thầy và các bạn đã lắng nghe, rất mong nhận được góp ý và câu hỏi từ thầy và các bạn.

---

## PHẦN DỰ PHÒNG — TRẢ LỜI NHANH Q&A

* **1. *"Vì sao nhóm không demo trực tiếp `Memory Limiter`, `mmd` hay `DAMON`?"***Các cơ chế đó nằm ở nhân Linux và System Daemon, ứng dụng người dùng không có quyền điều khiển trực tiếp. Demo tập trung vào **phần lập trình viên kiểm soát được** để kéo giảm trực tiếp `RssAnon + VmSwap`, giúp app không bị `Memory Limiter` hay `lmkd` dừng oan.
* **2. *"Các kỹ thuật trong demo có đánh đổi (trade-off) gì không?"***

  * **Lab 1 (`Buffer Pool`):** giảm GC nhưng code phức tạp hơn và phải giữ cố định một bộ đệm trong RAM.
  * **Lab 2 (`HARDWARE` Bitmap):** giảm mạnh `RssAnon` bên CPU nhưng không đọc/sửa pixel trực tiếp trên CPU và chuyển sang dùng bộ nhớ đồ họa (`DMA-BUF`).
  * **Lab 3 (`Zero-on-free` & 16 KB):** tốn thêm CPU lúc `free()` (thực đo `6.139 µs` vs. `3.981 µs`) để đổi lấy tỷ lệ nén zRAM tốt hơn; trang 16 KB dễ tốn RAM hơn với cấp phát nhỏ.
  * **Lab 4 (`DataStore`):** tránh mất dữ liệu khi bị kill nhưng phát sinh thêm ghi I/O nhẹ so với chỉ lưu trên RAM.
* **3. *"Đo trên máy ảo 4 GB có khác nhiều máy thật không?"***Có khác ở 2 điểm chính mà nhóm đã ghi rõ trong phần giới hạn: `DMA-BUF` trên máy ảo ánh xạ qua GPU máy chủ nên không giống hệt máy tầm trung thật, và máy ảo không tạo áp lực nén zRAM nền nên `VmSwap = 0,0 MB`. Tuy nhiên, các tỷ lệ giảm của `Buffer Pool`, `Bitmap HARDWARE`, `MADV_DONTNEED`, căn chỉnh ELF `0x4000` và khôi phục `DataStore` đều phản ánh đúng bản chất kỹ thuật.
* **4. *"Làm dự án thật thì nên ưu tiên tối ưu cái nào trước?"***

  1) **Ảnh Bitmap & xả cache đúng vòng đời** (giảm RAM rõ rệt nhất — thực đo giảm gần 200 MB);
  2) **Chống Leak & Churn** (giữ mượt UI và tránh OOM);
  3) **Bật R8 Full Mode** khi build Release (gần như miễn phí).
* **5. *"Sao đề tài có nhắc On-Device AI nhưng không demo?"***
  Nhóm có tổng hợp lý thuyết và các công trình tiêu biểu (`mzCache`, `TierKV`, `Kitty`, `MeBP`, `DAF`, `FBLayout`, `MAGNET`/`SE-GA`) ở Mục 3.4 để cập nhật xu hướng mới, nhưng do phần cứng máy tính và thiết bị thử nghiệm chưa phù hợp để chạy mô hình LLM/VLM ổn định nên nhóm giữ phần đó ở phạm vi nghiên cứu xu hướng.
