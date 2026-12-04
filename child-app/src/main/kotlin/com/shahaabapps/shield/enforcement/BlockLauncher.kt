package com.shahaabapps.shield.enforcement

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.BlockAttemptReason

/**
 * Opens the block screen over a caught app, covering it at once with the
 * [bridgeCover] (the block screen takes about a second to appear), and tells the
 * parents. Repeated events for the same app are debounced.
 */
internal class BlockLauncher(
    private val context: Context,
    private val blockAttempts: () -> BlockAttemptRecorder,
) {
    /** Covers a just-caught app until the block screen is up (closes a ~1 s usable gap). */
    val bridgeCover by lazy { BridgeCover(context) }

    private var lastBlockedPackage: String? = null
    private var lastBlockAtMillis: Long = 0L

    /**
     * [ruleUpdatedAt] is when the parent last changed the app's rule: an approval
     * older than that was voided by the change, so the block screen ignores it.
     */
    fun blockApp(packageName: String, label: String, reason: String?, kind: BlockAttemptReason, ruleUpdatedAt: Long = 0L) {
        // Debounce repeated events for the same app.
        val now = System.currentTimeMillis()
        if (packageName == lastBlockedPackage && now - lastBlockAtMillis < DEBOUNCE_MS) return
        lastBlockedPackage = packageName
        lastBlockAtMillis = now
        // The app itself is not named: which apps a child uses is end-to-end encrypted.
        Diag.info("enforce", "app blocked reason=${reason ?: "rule"}")
        blockAttempts().record(packageName, label, kind)
        // Cover the app now; the block screen takes about a second to appear.
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        bridgeCover.show(dark = night)

        val intent = Intent(context, BlockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(BlockActivity.EXTRA_APP_LABEL, label)
            putExtra(BlockActivity.EXTRA_APP_PACKAGE, packageName)
            putExtra(BlockActivity.EXTRA_REASON, reason)
            putExtra(BlockActivity.EXTRA_RULE_UPDATED_AT, ruleUpdatedAt)
        }
        context.startActivity(intent)
    }

    private companion object {
        const val DEBOUNCE_MS = 1500
    }
}
