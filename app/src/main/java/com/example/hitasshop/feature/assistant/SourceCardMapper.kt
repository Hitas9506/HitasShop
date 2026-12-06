package com.example.hitasshop.feature.assistant

import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.assistant.SourceRef
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SupplierRepository

data class SourceCard(
    val title: String,
    val subtitle: String,
    val productId: String? = null,
)

class SourceCardMapper(
    private val products: ProductRepository,
    private val customers: CustomerRepository,
    private val suppliers: SupplierRepository,
) {
    suspend fun map(ref: SourceRef): SourceCard? = when (ref) {
        is SourceRef.ProductRef -> {
            val product = products.get(ref.productId) ?: return null
            SourceCard(
                title = product.name,
                subtitle = "Tồn: ${Quantities.format(product.stockBase, product.units)}",
                productId = product.id,
            )
        }
        is SourceRef.SummaryRef -> SourceCard(
            title = "Doanh thu ${ref.from} đến ${ref.to}",
            subtitle = "",
            productId = null,
        )
        is SourceRef.PartyRef -> when (ref.type) {
            PartyType.CUSTOMER -> {
                val c = customers.getCustomer(ref.partyId) ?: return null
                SourceCard(
                    title = c.name,
                    subtitle = "Còn nợ: ${VndFormat.format(c.balance)}đ",
                    productId = null,
                )
            }
            PartyType.SUPPLIER -> {
                val s = suppliers.getSupplier(ref.partyId) ?: return null
                SourceCard(
                    title = s.name,
                    subtitle = "Còn nợ: ${VndFormat.format(s.balance)}đ",
                    productId = null,
                )
            }
        }
    }
}
