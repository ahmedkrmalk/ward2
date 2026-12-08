package com.wardiyati.plus

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the list of upcoming events (sent by the web page, stored locally)
 * and sets one system alarm per event. Stored events are rescheduled after reboot.
 */
object Scheduler {
    private const val PREFS = "wardiyati_native"
    private const val KEY_ITEMS = "items"
    private const val KEY_FIRED = "fired"
    const val ACTION_ALARM = "com.wardiyati.plus.ALARM"

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun codeOf(id: String): Int = id.hashCode() and 0x7fffffff

    private fun alarmPendingIntent(ctx: Context, id: String, json: String?, flags: Int): PendingIntent? {
        val intent = Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_ALARM)
            .setData(Uri.parse("wardiyati://alarm/" + Uri.encode(id)))
        if (json != null) intent.putExtra("json", json)
        return PendingIntent.getBroadcast(ctx, codeOf(id), intent, flags)
    }

    private fun canExact(am: AlarmManager): Boolean =
        Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()

    /** Replaces the whole schedule with the list from the web page. */
    fun schedule(ctx: Context, json: String): Boolean {
        return try {
            val am = ctx.getSystemService(AlarmManager::class.java)
            val p = prefs(ctx)
            val arr = JSONArray(json)
            val newIds = HashSet<String>()
            for (i in 0 until arr.length()) newIds.add(arr.getJSONObject(i).getString("id"))

            // cancel only the events that disappeared; re-setting the others replaces them in place
            val oldArr = JSONArray(p.getString(KEY_ITEMS, "[]") ?: "[]")
            for (i in 0 until oldArr.length()) {
                val id = oldArr.getJSONObject(i).getString("id")
                if (id !in newIds) {
                    alarmPendingIntent(ctx, id, null, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                        ?.let { am.cancel(it); it.cancel() }
                }
            }

            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val at = o.getLong("at")
                if (at <= System.currentTimeMillis()) continue
                setOne(ctx, am, o.getString("id"), o.toString(), at, o.optString("kind", "normal"), o.optString("mode", "both"))
            }
            p.edit().putString(KEY_ITEMS, json).apply()
            MainActivity.lastScheduleOk = true
            true
        } catch (e: Exception) {
            MainActivity.lastScheduleOk = false
            false
        }
    }

    private fun setOne(ctx: Context, am: AlarmManager, id: String, json: String, at: Long, kind: String, mode: String) {
        val pi = alarmPendingIntent(ctx, id, json, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) ?: return
        val ringing = kind == "adhan" || (kind == "normal" && (mode == "both" || mode == "sound" || mode == "vibrate"))
        if (ringing) {
            // alarm-clock alarms ring through Doze and do not need the exact-alarm permission
            val show = PendingIntent.getActivity(
                ctx, codeOf(id), Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } else if (canExact(am)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Returns true the first time a given "id@time" is seen (blocks duplicate firing). */
    fun markFired(ctx: Context, key: String): Boolean {
        val p = prefs(ctx)
        val set = HashSet(p.getStringSet(KEY_FIRED, emptySet()) ?: emptySet())
        if (set.contains(key)) return false
        if (set.size > 400) set.clear()
        set.add(key)
        p.edit().putStringSet(KEY_FIRED, set).apply()
        return true
    }

    /** Salawat repeats: work out the next time and store it, so it survives reboot. */
    fun rescheduleSalawat(ctx: Context, o: JSONObject) {
        val next = nextSalawat(o) ?: return
        val updated = JSONObject(o.toString()).put("at", next)
        val arr = JSONArray(prefs(ctx).getString(KEY_ITEMS, "[]") ?: "[]")
        val out = JSONArray()
        var replaced = false
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            if (item.getString("id") == o.getString("id")) { out.put(updated); replaced = true } else out.put(item)
        }
        if (!replaced) out.put(updated)
        schedule(ctx, out.toString())
    }

    private fun nextSalawat(o: JSONObject): Long? {
        val repeat = o.optLong("repeatMs", 0L)
        if (repeat <= 0L) return null
        val next = o.getLong("at") + repeat
        if (!o.has("windows")) return next
        val ws = o.getJSONArray("windows")
        for (i in 0 until ws.length()) {
            val w = ws.getJSONObject(i)
            val s = w.getLong("start")
            val e = w.getLong("end")
            if (next in s until e) return next
            if (next < s) return s
        }
        return null
    }
}
