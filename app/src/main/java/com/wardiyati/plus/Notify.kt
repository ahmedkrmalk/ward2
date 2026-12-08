package com.wardiyati.plus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat

object Notify {
    const val CH_ALARM = "wardiyati_alarm"     // shift alarms: no notification sound, the ring is played by the service
    const val CH_ADHAN = "wardiyati_adhan"     // adhan: silent notification, the adhan audio is played by the service
    const val CH_NORMAL = "wardiyati_normal"   // reminders: normal notification sound

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "تنبيهات الورديات", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ADHAN, "الأذان", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_NORMAL, "إشعارات الورديات", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
                )
            }
        )
    }

    fun plain(ctx: Context, msg: String) {
        ensureChannels(ctx)
        val pi = PendingIntent.getActivity(
            ctx, 3, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CH_NORMAL)
            .setSmallIcon(R.drawable.ic_stat_wardiyati)
            .setContentTitle("وردياتي")
            .setContentText(msg)
            .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java)
            .notify((System.currentTimeMillis() and 0x7fffffff).toInt(), n)
    }
}
