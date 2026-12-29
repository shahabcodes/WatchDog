package com.shahaabapps.watchdog.feature.screenshot

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS

internal fun mimeFor(shot: LocalShot): String =
    if (shot.file.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"

/** Writes one screenshot into the device gallery; returns success (no toast). */
private fun writeToGallery(context: Context, shot: LocalShot): Boolean = runCatching {
    val name = "WatchDog_${shot.capturedAtMillis}.${shot.file.extension.ifBlank { "jpg" }}"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, mimeFor(shot))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/WatchDog",
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return@runCatching false
    resolver.openOutputStream(uri)?.use { out -> shot.file.inputStream().use { it.copyTo(out) } }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    true
}.getOrDefault(false)

internal fun saveToGallery(context: Context, shot: LocalShot) {
    val ok = writeToGallery(context, shot)
    Toast.makeText(
        context,
        if (ok) str(R.string.p_saved_to_gallery) else str(R.string.p_couldnt_save_to_gallery),
        Toast.LENGTH_SHORT,
    ).show()
}

internal fun saveAllToGallery(context: Context, shots: List<LocalShot>) {
    val saved = shots.count { writeToGallery(context, it) }
    Toast.makeText(
        context,
        if (saved > 0) str(R.string.p_saved_x_of_x_to_gallery, saved, shots.size) else str(R.string.p_couldnt_save_to_gallery),
        Toast.LENGTH_SHORT,
    ).show()
}

internal fun shareLocalShot(context: Context, shot: LocalShot) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shot.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeFor(shot)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, str(R.string.p_share_screenshot)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** "just now", "5m ago", "3h ago", "2d ago" for a screenshot taken at [millis]; empty when unknown. */
internal fun relativeTime(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return ""
    val mins = (nowMillis - millis) / MINUTE_MS
    return when {
        mins < 1 -> str(R.string.pa_just_now)
        mins < MINUTES_PER_HOUR -> str(R.string.p_x_m_ago, mins)
        mins < MINUTES_PER_DAY -> str(R.string.p_x_h_ago_2, mins / MINUTES_PER_HOUR)
        else -> str(R.string.p_x_d_ago_2, mins / MINUTES_PER_DAY)
    }
}
