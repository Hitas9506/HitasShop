package com.example.hitasshop.feature.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.data.excel.XlsxReader
import com.example.hitasshop.domain.import.ImportPlan
import com.example.hitasshop.domain.import.ImportRow
import com.example.hitasshop.domain.import.MatchKey
import com.example.hitasshop.domain.import.PriceImportPlanner
import com.example.hitasshop.domain.import.PriceListParser
import com.example.hitasshop.domain.import.SkippedRow
import com.example.hitasshop.domain.model.ColumnMapping
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.CostUpdate
import com.example.hitasshop.domain.repo.SupplierCodeLink
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import javax.inject.Inject

data class PriceImportState(
    val suppliers: List<Supplier> = emptyList(),
    val products: List<Product> = emptyList(),
    val selectedSupplierId: String? = null,
    val rawRows: List<List<String>> = emptyList(),
    val mapping: ColumnMapping = ColumnMapping(1, 0, 1, 2, 3),
    val skipped: List<SkippedRow> = emptyList(),
    val plan: ImportPlan = ImportPlan(emptyList(), emptyList()),
    val approvedIds: Set<String> = emptySet(),
    val appliedCount: Int? = null,
)

@HiltViewModel
class PriceImportViewModel @Inject constructor(
    private val products: ProductRepository,
    private val suppliers: SupplierRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PriceImportState())
    val state: StateFlow<PriceImportState> = _state.asStateFlow()

    private var productList: List<Product> = emptyList()
    private var supplierList: List<Supplier> = emptyList()

    init {
        viewModelScope.launch {
            products.observeAll().collect { list ->
                productList = list
                _state.update { it.copy(products = list.sortedBy { p -> p.name.lowercase() }) }
            }
        }
        viewModelScope.launch {
            suppliers.observeSuppliers().collect { list ->
                supplierList = list
                _state.update { it.copy(suppliers = list.sortedBy { s -> s.name.lowercase() }) }
            }
        }
    }

    fun load(supplierId: String, input: InputStream) {
        val raw = XlsxReader.read(input)
        val sup = supplierList.find { it.id == supplierId }
        val mapping = sup?.importMapping ?: _state.value.mapping
        _state.update {
            it.copy(selectedSupplierId = supplierId, rawRows = raw, mapping = mapping, appliedCount = null)
        }
        replan()
    }

    fun setMapping(m: ColumnMapping) {
        _state.update { it.copy(mapping = m) }
        replan()
    }

    fun link(row: ImportRow, productId: String) {
        val product = productList.find { it.id == productId } ?: return
        val change = PriceImportPlanner.buildChange(product, row, MatchKey.NAME)
        _state.update { s ->
            val nextChanges = s.plan.changes + change
            val nextUnmatched = s.plan.unmatched.filterNot { it.rowNumber == row.rowNumber }
            s.copy(
                plan = ImportPlan(nextChanges, nextUnmatched),
                approvedIds = s.approvedIds + productId,
            )
        }
    }

    fun toggle(productId: String, apply: Boolean) {
        _state.update { s ->
            val next = if (apply) s.approvedIds + productId else s.approvedIds - productId
            s.copy(approvedIds = next)
        }
    }

    suspend fun apply(): Int {
        val s = _state.value
        val sid = s.selectedSupplierId ?: return 0
        val sup = supplierList.find { it.id == sid } ?: return 0
        val approved = s.plan.changes.filter { it.product.id in s.approvedIds }
        if (approved.isEmpty()) return 0
        products.applyPriceImport(
            updates = approved.map { CostUpdate(it.product.id, it.newCost) },
            links = approved.filter { it.matchedBy == MatchKey.NAME }.map { SupplierCodeLink(it.product.id, sid, it.row.code) },
        )
        suppliers.upsert(sup.copy(importMapping = s.mapping))
        _state.update { it.copy(appliedCount = approved.size) }
        return approved.size
    }

    private fun replan() {
        val s = _state.value
        val sup = supplierList.find { it.id == s.selectedSupplierId } ?: return
        val parsed = PriceListParser.parse(s.rawRows, s.mapping)
        val plan = PriceImportPlanner.plan(parsed.rows, sup, productList)
        _state.update {
            it.copy(
                skipped = parsed.skipped,
                plan = plan,
                approvedIds = emptySet(),
            )
        }
    }
}
