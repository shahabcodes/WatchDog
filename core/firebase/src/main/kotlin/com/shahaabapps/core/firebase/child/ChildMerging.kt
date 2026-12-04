package com.shahaabapps.core.firebase.child

import com.google.firebase.functions.FirebaseFunctions
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.callSafely

/** Renaming a child, and merging several phones into one child (and undoing it). */
internal class ChildMerging {
    private val functions get() = FirebaseFunctions.getInstance()

    suspend fun mergeChildren(childIds: List<String>, name: String): AppResult<String> =
        runCatchingResult {
            Diag.action("child.mergeChildren", "phones=${childIds.size}")
            val data = functions.getHttpsCallable("mergeChildren")
                .callSafely(name = "mergeChildren", data = hashMapOf("childIds" to childIds, "name" to name))
                .getData() as? Map<*, *>
            requireNotNull(data?.get("kidId") as? String) { "No kid returned" }
        }

    suspend fun renameChild(childId: String, name: String): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.renameChild")
            functions.getHttpsCallable("renameChild")
                .callSafely(name = "renameChild", data = hashMapOf("childId" to childId, "name" to name))
            Unit
        }

    suspend fun unmergeChild(childId: String): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.unmergeChild", "childId=$childId")
            functions.getHttpsCallable("unmergeChild").callSafely(name = "unmergeChild", data = hashMapOf("childId" to childId))
            Unit
        }
}
