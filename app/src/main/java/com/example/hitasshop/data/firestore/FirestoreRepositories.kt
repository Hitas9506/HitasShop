package com.example.hitasshop.data.firestore

import com.example.hitasshop.core.StorePaths
import com.example.hitasshop.data.firestore.Mappers.toMap
import com.example.hitasshop.data.firestore.Mappers.toTimestamp
import com.example.hitasshop.domain.Ledger
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Payment
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.PurchaseInvoice
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.CostUpdate
import com.example.hitasshop.domain.repo.StockAdjustmentWrite
import com.example.hitasshop.domain.repo.SupplierCodeLink
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.PaymentRepository
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.PurchaseRepository
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import javax.inject.Inject

private fun <T> Query.observeSnapshots(mapper: (String, Map<String, Any?>) -> T): Flow<List<T>> =
    callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            if (snap != null) {
                trySend(snap.documents.mapNotNull { doc -> doc.data?.let { mapper(doc.id, it) } })
            }
        }
        awaitClose { reg.remove() }
    }

private fun CollectionReference.docOrNew(id: String): DocumentReference =
    if (id.isBlank()) document() else document(id)

class FirestoreProductRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : ProductRepository {
    private val col get() = db.collection(paths.products)

    override fun observeAll(): Flow<List<Product>> = col.observeSnapshots(Mappers::toProduct)

    override suspend fun get(id: String): Product? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toProduct(snap.id, it) }
    }

    override suspend fun upsert(product: Product): String {
        val ref = col.docOrNew(product.id)
        ref.set(product.copy(id = ref.id).toMap()).await()
        return ref.id
    }

    override suspend fun updateCosts(updates: List<CostUpdate>) {
        if (updates.isEmpty()) return
        val batch = db.batch()
        for (u in updates) {
            batch.update(col.document(u.productId), "currentCost", u.cost.toMap())
        }
        batch.awaitCommit()
    }

    override suspend fun linkSupplierCode(productId: String, supplierId: String, code: String) {
        col.document(productId).update("supplierCodes.$supplierId", code).await()
    }

    override suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String) {
        val batch = db.batch()
        batch.update(
            col.document(productId),
            mapOf(
                "stockBase" to FieldValue.increment(deltaBase),
                "stockValue" to FieldValue.increment(deltaValue),
            ),
        )
        val movRef = db.collection(paths.movements).document()
        batch.set(
            movRef,
            Mappers.movementMap(
                productId = productId,
                type = "ADJUSTMENT",
                deltaBase = deltaBase,
                deltaValue = deltaValue,
                refId = movRef.id,
                note = note,
                createdAt = Instant.now(),
            ),
        )
        batch.awaitCommit()
    }

    override suspend fun applyPriceImport(updates: List<CostUpdate>, links: List<SupplierCodeLink>) {
        if (updates.isEmpty() && links.isEmpty()) return
        val batch = db.batch()
        updates.forEach { u ->
            batch.update(col.document(u.productId), "currentCost", u.cost.toMap())
        }
        links.forEach { l ->
            batch.update(col.document(l.productId), "supplierCodes.${l.supplierId}", l.code)
        }
        batch.awaitCommit()
    }

    override suspend fun applyStockImport(newProducts: List<Product>, adjustments: List<StockAdjustmentWrite>) {
        if (newProducts.isEmpty() && adjustments.isEmpty()) return
        val batch = db.batch()
        val now = Instant.now()
        newProducts.forEach { product ->
            val ref = col.docOrNew(product.id)
            batch.set(ref, product.copy(id = ref.id).toMap())
        }
        adjustments.forEach { adj ->
            batch.update(
                col.document(adj.productId),
                mapOf(
                    "stockBase" to FieldValue.increment(adj.deltaBase),
                    "stockValue" to FieldValue.increment(adj.deltaValue),
                ),
            )
            val movRef = db.collection(paths.movements).document()
            batch.set(
                movRef,
                Mappers.movementMap(
                    productId = adj.productId,
                    type = "ADJUSTMENT",
                    deltaBase = adj.deltaBase,
                    deltaValue = adj.deltaValue,
                    refId = movRef.id,
                    note = adj.note,
                    createdAt = now,
                ),
            )
        }
        batch.awaitCommit()
    }
}

class FirestoreCustomerRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : CustomerRepository {
    private val col get() = db.collection(paths.customers)

    override fun observeCustomers(): Flow<List<Customer>> = col.observeSnapshots(Mappers::toCustomer)

    override suspend fun getCustomer(id: String): Customer? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toCustomer(snap.id, it) }
    }

    override suspend fun upsert(c: Customer): String {
        val ref = col.docOrNew(c.id)
        ref.set(c.copy(id = ref.id).toMap()).await()
        return ref.id
    }
}

class FirestoreSupplierRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : SupplierRepository {
    private val col get() = db.collection(paths.suppliers)

    override fun observeSuppliers(): Flow<List<Supplier>> = col.observeSnapshots(Mappers::toSupplier)

    override suspend fun getSupplier(id: String): Supplier? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toSupplier(snap.id, it) }
    }

    override suspend fun upsert(s: Supplier): String {
        val ref = col.docOrNew(s.id)
        ref.set(s.copy(id = ref.id).toMap()).await()
        return ref.id
    }
}

class FirestoreSaleRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : SaleRepository {
    private val col get() = db.collection(paths.sales)

    override suspend fun commit(ok: SaleOutcome.Ok) {
        db.runTransaction { transaction ->
            val invoiceRef = col.document(ok.invoice.number)
            if (transaction.get(invoiceRef).exists()) return@runTransaction null
            ok.stockEffects.forEach { effect ->
                val productRef = db.collection(paths.products).document(effect.productId)
                val product = transaction.get(productRef)
                transaction.update(productRef, "stockBase", (product.getLong("stockBase") ?: 0L) + effect.deltaBase, "stockValue", (product.getLong("stockValue") ?: 0L) + effect.deltaValue)
                transaction.set(db.collection(paths.movements).document("${ok.invoice.number}-${effect.productId}"), Mappers.movementMap(effect.productId, "SALE", effect.deltaBase, effect.deltaValue, ok.invoice.number, "", ok.invoice.createdAt))
            }
            ok.invoice.customerId?.let { cid ->
                if (ok.customerBalanceDelta != 0L) {
                    val ref = db.collection(paths.customers).document(cid)
                    val customer = transaction.get(ref)
                    transaction.update(ref, "balance", (customer.getLong("balance") ?: 0L) + ok.customerBalanceDelta)
                }
            }
            transaction.set(invoiceRef, ok.invoice.toMap())
            null
        }.await()
    }

    override suspend fun getSale(id: String): SaleInvoice? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toSaleInvoice(snap.id, it) }
    }

    override fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> =
        col.whereGreaterThanOrEqualTo("createdAt", from.toTimestamp())
            .whereLessThan("createdAt", to.toTimestamp())
            .limit(1000)
            .observeSnapshots(Mappers::toSaleInvoice)
}

class FirestorePurchaseRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : PurchaseRepository {
    private val col get() = db.collection(paths.purchases)

    override suspend fun commit(ok: PurchaseOutcome.Ok) {
        db.runTransaction { transaction ->
            val invoiceRef = col.document(ok.invoice.number)
            if (transaction.get(invoiceRef).exists()) return@runTransaction null
            ok.stockEffects.forEach { effect ->
                val productRef = db.collection(paths.products).document(effect.productId)
                val product = transaction.get(productRef)
                val updates = mutableMapOf<String, Any>("stockBase" to ((product.getLong("stockBase") ?: 0L) + effect.deltaBase), "stockValue" to ((product.getLong("stockValue") ?: 0L) + effect.deltaValue))
                effect.newCost?.let { updates["currentCost"] = it.toMap() }
                transaction.update(productRef, updates)
                transaction.set(db.collection(paths.movements).document("${ok.invoice.number}-${effect.productId}"), Mappers.movementMap(effect.productId, "PURCHASE", effect.deltaBase, effect.deltaValue, ok.invoice.number, "", ok.invoice.createdAt))
            }
            if (ok.supplierBalanceDelta != 0L) {
                val ref = db.collection(paths.suppliers).document(ok.invoice.supplierId)
                val supplier = transaction.get(ref)
                transaction.update(ref, "balance", (supplier.getLong("balance") ?: 0L) + ok.supplierBalanceDelta)
            }
            transaction.set(invoiceRef, ok.invoice.toMap())
            null
        }.await()
    }

    override fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> =
        col.whereGreaterThanOrEqualTo("createdAt", from.toTimestamp())
            .whereLessThan("createdAt", to.toTimestamp())
            .limit(1000)
            .observeSnapshots(Mappers::toPurchaseInvoice)
}

class FirestorePaymentRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : PaymentRepository {
    private val col get() = db.collection(paths.payments)

    override suspend fun record(
        type: PartyType,
        partyId: String,
        amount: Long,
        note: String,
        now: Instant,
    ): LedgerResult {
        val partyCol = when (type) {
            PartyType.CUSTOMER -> paths.customers
            PartyType.SUPPLIER -> paths.suppliers
        }
        val partyRef = db.collection(partyCol).document(partyId)
        val snap = partyRef.get().await()
        val balance = (snap.data?.get("balance") as? Number)?.toLong() ?: 0L
        val res = Ledger.pay(balance, amount)
        if (res is LedgerResult.Ok) {
            val payRef = col.document()
            val payment = Payment(payRef.id, type, partyId, amount, note, now)
            val batch = db.batch()
            batch.set(payRef, payment.toMap())
            batch.update(partyRef, "balance", FieldValue.increment(-amount))
            batch.awaitCommit()
        }
        return res
    }

    override fun observeFor(partyId: String): Flow<List<Payment>> =
        col.whereEqualTo("partyId", partyId).observeSnapshots(Mappers::toPayment)
}

private suspend fun com.google.firebase.firestore.WriteBatch.awaitCommit() {
    commit().await()
}
