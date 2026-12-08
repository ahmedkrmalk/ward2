package com.wardiyati.plus

import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface

/** Methods exposed to the web page as window.WardiyatiNative. */
class Bridge(private val activity: MainActivity) {

    @JavascriptInterface
    fun scheduleEvents(json: String): String =
        if (Scheduler.schedule(activity, json)) "scheduled" else "failed"

    @JavascriptInterface
    fun showNotification(msg: String, mode: String) {
        if (MainActivity.foreground) return // the page already shows its own banner
        Notify.plain(activity, msg)
    }

    @JavascriptInterface
    fun openAlarmSettings() {
        activity.runOnUiThread { activity.openSettingsFor() }
    }

    /** Opens a link in the outside app (WhatsApp for wa.me links), not inside the WebView. */
    @JavascriptInterface
    fun openExternal(url: String) {
        activity.runOnUiThread { activity.openOutside(url) }
    }

    @JavascriptInterface
    fun onAppReady() {
        activity.pushStatus()
    }

    @JavascriptInterface
    fun getDeviceId(): String = ActStore.deviceId(activity)

    @JavascriptInterface
    fun getAct(): String = ActStore.get(activity)

    @JavascriptInterface
    fun saveAct(value: String) {
        ActStore.set(activity, value)
    }

    @JavascriptInterface
    fun stopAlarms() {
        AlarmService.stopNow(activity)
    }
}
