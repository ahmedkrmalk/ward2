package com.wardiyati.plus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import org.json.JSONObject

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val json = intent.getStringExtra("json") ?: return
        val o = JSONObject(json)
        val id = o.getString("id")
        val at = o.getLong("at")
        if (!Scheduler.markFired(ctx, "$id@$at")) return

        val kind = o.optString("kind", "normal")
        val mode = o.optString("mode", "both")
        when {
            // salawat: sound only, no notification, no service (plays inside the receiver)
            kind == "salawat" -> playSalawat(ctx)
            // prayer reminders and "notify only" items: a plain notification
            kind == "prePrayer" || mode == "notify" -> Notify.plain(ctx, o.optString("title", "وردياتي"))
            // adhan / shift alarms: foreground service with the notification and the sound
            else -> ContextCompat.startForegroundService(ctx, Intent(ctx, AlarmService::class.java).putExtra("json", json))
        }
        if (kind == "salawat") Scheduler.rescheduleSalawat(ctx, o)
    }

    /** Plays the short salawat clip once on the alarm stream. Uses goAsync so the process stays alive. */
    private fun playSalawat(ctx: Context) {
        val pending = goAsync()
        val handler = Handler(Looper.getMainLooper())
        var player: MediaPlayer? = null
        var done = false
        val finish = Runnable {
            if (done) return@Runnable
            done = true
            try { player?.release() } catch (e: Exception) { }
            player = null
            pending.finish()
        }
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            ctx.resources.openRawResourceFd(R.raw.salawat).use { fd ->
                mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.declaredLength)
            }
            mp.setOnCompletionListener { finish.run() }
            mp.setOnErrorListener { _, _, _ -> finish.run(); true }
            mp.prepare()
            mp.start()
            handler.postDelayed(finish, 30_000L) // safety net
        } catch (e: Exception) {
            finish.run()
        }
    }
}
