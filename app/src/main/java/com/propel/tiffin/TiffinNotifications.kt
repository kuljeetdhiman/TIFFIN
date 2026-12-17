package com.propel.tiffin

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object TiffinNotifications {
    private const val CHANNEL_ID = "tiffin_subscription"
    private const val NOTIFICATION_ID = 2401

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Subscription updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Updates about your TIFFIN trial and plan"
                }
            )
        }
    }

    fun showTrialActivated(context: Context) {
        show(context, "Your 24-hour trial is active", "Weekly menus and delivery slots are now unlocked.", NOTIFICATION_ID)
    }

    fun showPlanActivated(context: Context) {
        show(context, "Tiffin Plus is now active", "Your trial ended. The ₹249/month plan is marked active in this demo. No real payment was taken.", NOTIFICATION_ID + 1)
    }

    private fun show(context: Context, title: String, message: String, id: Int) {
        createChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
