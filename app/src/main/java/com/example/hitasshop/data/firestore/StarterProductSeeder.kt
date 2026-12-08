package com.example.hitasshop.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.example.hitasshop.core.StorePaths
import javax.inject.Inject
import kotlinx.coroutines.tasks.await

class StarterProductSeeder @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) {
    sealed interface Result {
        data class Added(val count: Int) : Result
        data object NothingToAdd : Result
        data class Failed(val cause: Throwable) : Result
    }
    private val products = listOf(
        listOf("day-dien-2x1-5", "Dây điện 2x1.5", "Dây điện", "15000"),
        listOf("ong-nuoc-pvc-21", "Ống nước PVC 21", "Ống nước", "18000"),
        listOf("bang-keo-dien", "Băng keo điện", "Phụ kiện", "8000"),
        listOf("co-noi-pvc-21", "Cút nối PVC 21", "Phụ kiện", "5000"),
        listOf("voi-nuoc-inox", "Vòi nước inox", "Thiết bị nước", "85000"),
        listOf("bong-den-led-9w", "Bóng đèn LED 9W", "Thiết bị điện", "35000"),
    )

    suspend fun seedIfNeeded(): Result {
        return try {
            seedDocuments()
        } catch (error: Throwable) {
            Result.Failed(error)
        }
    }

    private suspend fun seedDocuments(): Result {
        val collection = db.collection(paths.products)
        val snapshots = products.map { (id, _, _, _) -> collection.document(id).get().await() }
        val batch = db.batch()
        var added = 0
        products.zip(snapshots).forEach { (entry, snapshot) ->
            if (snapshot.exists()) return@forEach
            added++
            val (id, name, category, rawPrice) = entry
            val price = rawPrice.toLong()
            batch.set(collection.document(id), mapOf(
                "schemaVersion" to 1,
                "name" to name,
                "category" to category,
                "units" to listOf(mapOf("id" to "cai", "name" to "cái", "factor" to 1L)),
                "purchaseUnitId" to "cai",
                "specs" to emptyMap<String, String>(),
                "stockBase" to 0L,
                "stockValue" to 0L,
                "currentCost" to null,
                "prices" to listOf(mapOf("unitId" to "cai", "tier" to "RETAIL", "kind" to "FIXED", "value" to price)),
                "supplierCodes" to emptyMap<String, String>(),
            ))
        }
        if (added == 0) return Result.NothingToAdd
        batch.commit().await()
        return Result.Added(added)
    }
}
