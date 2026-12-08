package com.wardiyati.plus

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import java.security.MessageDigest

/**
 * Activation token storage.
 * - Device ID = hash of ANDROID_ID (stays the same after "clear data" and reboot).
 * - Token is kept in app preferences AND in a file in Downloads (Android 10+), which
 *   survives "clear app data". Uninstalling the app can still remove it.
 */
object ActStore {
    private const val PREFS = "wardiyati_native"
    private const val KEY_ACT = "act"
    private const val FILE_NAME = "wardiyati_activation.txt"

    fun deviceId(ctx: Context): String {
        val raw = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "none"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun get(ctx: Context): String {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.getString(KEY_ACT, null)?.takeIf { it.isNotEmpty() }?.let { return it }
        val fromFile = readFile(ctx)
        if (fromFile.isNotEmpty()) p.edit().putString(KEY_ACT, fromFile).apply()
        return fromFile
    }

    fun set(ctx: Context, value: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ACT, value).apply()
        writeFile(ctx, value)
    }

    private fun findRow(ctx: Context): android.net.Uri? {
        if (Build.VERSION.SDK_INT < 29) return null
        val cursor = ctx.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=?",
            arrayOf(FILE_NAME),
            null
        ) ?: return null
        cursor.use {
            if (it.moveToFirst()) return ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, it.getLong(0))
        }
        return null
    }

    private fun readFile(ctx: Context): String {
        return try {
            val uri = findRow(ctx) ?: return ""
            ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().trim() } ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    private fun writeFile(ctx: Context, value: String) {
        if (Build.VERSION.SDK_INT < 29) return
        try {
            val resolver = ctx.contentResolver
            val uri = findRow(ctx) ?: resolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, FILE_NAME)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
            ) ?: return
            resolver.openOutputStream(uri, "wt")?.use { it.write(value.toByteArray()) }
        } catch (e: Exception) {
        }
    }
}
