package com.child.app.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.child.app.R
import com.child.app.MainActivity

object NotificationHelper {
    const val CHANNEL_ID_ALERTS = "child_control_alerts"
    const val CHANNEL_NAME_ALERTS = "Security & System Alerts"
    const val CHANNEL_DESC_ALERTS = "Notifications for security threats and system status changes"

    const val CHANNEL_ID_LIMITS = "child_control_limits"
    const val CHANNEL_NAME_LIMITS = "Usage Limits"
    const val CHANNEL_DESC_LIMITS = "Notifications for screen time and app usage limits"

    fun showNotification(
        context: Context, 
        title: String, 
        message: String, 
        channelId: String = CHANNEL_ID_ALERTS,
        notificationId: Int = System.currentTimeMillis().toInt()
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val (name, desc) = when (channelId) {
                CHANNEL_ID_LIMITS -> CHANNEL_NAME_LIMITS to CHANNEL_DESC_LIMITS
                else -> CHANNEL_NAME_ALERTS to CHANNEL_DESC_ALERTS
            }
            
            val channel = NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_HIGH).apply {
                description = desc
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 
            0, 
            intent, 
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_lightning)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        notificationManager.notify(notificationId, builder.build())
    }
}
