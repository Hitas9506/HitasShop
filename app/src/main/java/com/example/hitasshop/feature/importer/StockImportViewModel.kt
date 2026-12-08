package com.example.hitasshop.feature.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.data.excel.XlsxReader
import com.example.hitasshop.domain.import.StockColumns
import com.example.hitasshop.domain.import.StockImportPlanner
import com.example.hitasshop.domain.import.StockPlan
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.StockAdjustmentWrite
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import javax.inject.Inject

data class StockImportState(
    val columns: StockColumns = StockColumns(1, 0, 1, 2, 3),
    val plan: StockPlan = StockPlan(emptyList(), emptyList(), emptyList()),
    val applied: Boolean = false,
)

@HiltViewModel
class StockImportViewModel @Inject constructor(
    private val products: ProductRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(StockImportState())
    val state: StateFlow<StockImportState> = _state.asStateFlow()

    private var productList: List<Product> = emptyList()
    private var rawRows: List<List<String>> = emptyList()

    init {
        viewModelScope.launch {
            products.observeAll().collect { productList = it }
        }
    }

    fun load(input: InputStream) {
        rawRows = XlsxReader.read(input)
        val plan = StockImportPlanner.plan(rawRows, _state.value.columns, productList)
        _state.update { it.copy(plan = plan, applied = false) }
    }

    suspend fun apply() {
        val plan = _state.value.plan
        if (plan.skipped.isNotEmpty()) return
        products.applyStockImport(
            newProducts = plan.newProducts.map { it.product },
            adjustments = plan.adjustments.map { StockAdjustmentWrite(it.productId, it.deltaBase, it.deltaValue, "Nạp tồn ban đầu") },
        )
        _state.update { it.copy(applied = true) }
    }
}
