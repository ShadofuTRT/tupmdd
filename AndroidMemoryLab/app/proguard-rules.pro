# Giữ nguyên lớp và toàn bộ phương thức JNI gọi từ C++ trong R8 Full Mode (Release)
-keep class g16.memorylab.labs.NativeMemoryBridge { *; }

# Giữ thông tin dòng để tiện đọc stack trace khi cần
-keepattributes SourceFile,LineNumberTable
