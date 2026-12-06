package com.example.hitasshop.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object StarterProductSeeder {
    private val products = listOf(
        listOf("day-dien-2x1-5", "Dây điện 2x1.5", "Dây điện", "15000"),
        listOf("ong-nuoc-pvc-21", "Ống nước PVC 21", "Ống nước", "18000"),
        listOf("bang-keo-dien", "Băng keo điện", "Phụ kiện", "8000"),
        listOf("co-noi-pvc-21", "Cút nối PVC 21", "Phụ kiện", "5000"),
        listOf("voi-nuoc-inox", "Vòi nước inox", "Thiết bị nước", "85000"),
        listOf("bong-den-led-9w", "Bóng đèn LED 9W", "Thiết bị điện", "35000"),
    )

    suspend fun seedIfNeeded(db: FirebaseFirestore) {
        val collection = db.collection("stores/family/products")
        val existing = collection.limit(1).get().await()
        if (!existing.isEmpty) return
        val batch = db.batch()
        products.forEach { (id, name, category, rawPrice) ->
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
        batch.commit().await()
    }
}

