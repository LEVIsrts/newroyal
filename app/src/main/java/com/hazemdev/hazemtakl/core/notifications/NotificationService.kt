package com.hazemdev.hazemtakl.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.core.constants.ApiConstants

class NotificationService(private val context: Context) {

    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(ApiConstants.NOTIFICATION_CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                ApiConstants.NOTIFICATION_CHANNEL_ID,
                ApiConstants.NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = ApiConstants.NOTIFICATION_CHANNEL_DESC
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun dispatch(notificationId: Int, title: String, body: String) {
        ensureChannel()
        if (!canPostNotifications()) return

        val notification = NotificationCompat.Builder(context, ApiConstants.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    fun showSuccess(lastReservedDate: String, nextScheduledRunDate: String) {
        dispatch(
            ApiConstants.NOTIFICATION_ID_SUCCESS,
            "✅ تم حجز وجبات 3 أيام بنجاح",
            "تم تأكيد الحجز حتى يوم $lastReservedDate. الموعد القادم للتجديد التلقائي: $nextScheduledRunDate"
        )
    }

    fun showPartialSuccess(confirmedCount: Int, requestedCount: Int) {
        dispatch(
            ApiConstants.NOTIFICATION_ID_PARTIAL,
            "⚠️ تم إكمال الحجز جزئياً",
            "تم تأكيد $confirmedCount من $requestedCount حجوزات. تحقق من التفاصيل."
        )
    }

    fun showFailure(humanReadableError: String) {
        dispatch(
            ApiConstants.NOTIFICATION_ID_FAILURE,
            "❌ تعذر إكمال الحجز",
            humanReadableError
        )
    }
}
