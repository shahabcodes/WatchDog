package com.shahaabapps.watchdog.feature.deskshots

import android.content.Context
import java.io.File

/**
 * One desktop screenshot on this phone: [file] is the image, or null when the
 * screen was hidden (a private window) at that moment.
 */
data class DeskEntry(
    val capturedAtMillis: Long,
    val file: File?,
)

/**
 * A child's desktop screenshots kept on the parent's phone only, under
 * `filesDir/deskshots/{parentUid}/{childId}/{millis}.jpg` (or `{millis}.hidden`
 * for "the screen was hidden"). Namespaced by parent account, like watched-app
 * screenshots, and pruned after [KEEP_MS]. Unlike watched-app shots there is no
 * per-app folder — each picture is the whole screen.
 */
object LocalDeskShotStore {

    const val KEEP_MS = 14L * 24 * 60 * 60 * 1000

    private fun childDir(context: Context, parentUid: String, childId: String): File =
        File(File(File(context.filesDir, "deskshots"), parentUid), childId)

    /**
     * Deleted captures, one empty file per capture time, kept beside the child's
     * folder: the server still holds a shot for a few days after it arrives, and
     * these stop it from downloading again.
     */
    private fun deletedDir(context: Context, parentUid: String, childId: String): File =
        File(File(File(context.filesDir, "deskshots"), parentUid), "$childId.deleted")

    fun has(context: Context, parentUid: String, childId: String, millis: Long): Boolean {
        val dir = childDir(context, parentUid, childId)
        return File(dir, "$millis.jpg").exists() || File(dir, "$millis.hidden").exists()
    }

    fun save(context: Context, parentUid: String, childId: String, millis: Long, image: ByteArray?) {
        val dir = childDir(context, parentUid, childId).apply { mkdirs() }
        if (image == null) File(dir, "$millis.hidden").writeBytes(ByteArray(0))
        else File(dir, "$millis.jpg").writeBytes(image)
    }

    /** Every capture time on this phone or deleted from it, so those aren't fetched again. */
    fun knownMillis(context: Context, parentUid: String, childId: String): MutableSet<Long> =
        (list(context, parentUid, childId).map { it.capturedAtMillis } +
            deletedDir(context, parentUid, childId).listFiles().orEmpty().mapNotNull { it.name.toLongOrNull() })
            .toHashSet()

    /** Newest capture time stored for this child (child's clock), 0 when none. */
    fun newestMillis(context: Context, parentUid: String, childId: String): Long = maxOf(
        list(context, parentUid, childId).maxOfOrNull { it.capturedAtMillis } ?: 0L,
        deletedDir(context, parentUid, childId).listFiles()?.maxOfOrNull { it.name.toLongOrNull() ?: 0L } ?: 0L,
    )

    /** All captures for this child, newest first. */
    fun list(context: Context, parentUid: String, childId: String): List<DeskEntry> {
        val dir = childDir(context, parentUid, childId)
        return dir.listFiles().orEmpty().mapNotNull { f ->
            val millis = f.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            when (f.extension) {
                "jpg" -> DeskEntry(millis, f)
                "hidden" -> DeskEntry(millis, null)
                else -> null
            }
        }.sortedByDescending { it.capturedAtMillis }
    }

    fun delete(entry: DeskEntry, context: Context, parentUid: String, childId: String) =
        delete(listOf(entry), context, parentUid, childId)

    fun delete(entries: Collection<DeskEntry>, context: Context, parentUid: String, childId: String) {
        val dir = childDir(context, parentUid, childId)
        val deleted = deletedDir(context, parentUid, childId).apply { mkdirs() }
        for (entry in entries) {
            runCatching { File(deleted, entry.capturedAtMillis.toString()).createNewFile() }
            runCatching { File(dir, "${entry.capturedAtMillis}.jpg").delete() }
            runCatching { File(dir, "${entry.capturedAtMillis}.hidden").delete() }
        }
    }

    fun prune(context: Context, parentUid: String, childId: String) {
        val cutoff = System.currentTimeMillis() - KEEP_MS
        childDir(context, parentUid, childId).listFiles()?.forEach { f ->
            val millis = f.nameWithoutExtension.toLongOrNull() ?: return@forEach
            if (millis < cutoff) runCatching { f.delete() }
        }
        deletedDir(context, parentUid, childId).listFiles()?.forEach { f ->
            val millis = f.name.toLongOrNull() ?: return@forEach
            if (millis < cutoff) runCatching { f.delete() }
        }
    }
}
