package g16.memorylab.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import g16.memorylab.labs.Lab2StateHolder

/**
 * ForegroundService tối giản dùng cho Lab 2 để mô phỏng trường hợp
 * IMPORTANCE_FOREGROUND_SERVICE làm hệ thống không gửi TRIM_MEMORY_UI_HIDDEN.
 */
class DemoForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AndroidMemoryLab — FGS đang chạy")
            .setContentText("Mô phỏng giữ cache ảnh khi ẩn giao diện (Lab 2)")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        Lab2StateHolder.fgsRunning = true
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Lab2StateHolder.fgsRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Lab 2 FGS Simulation",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "memlab_fgs_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
