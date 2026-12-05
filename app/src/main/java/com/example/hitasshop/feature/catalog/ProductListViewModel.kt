package com.example.hitasshop.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.repo.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ProductRow(
    val product: Product,
    val stockText: String,
    val negativeStock: Boolean,
)

@HiltViewModel
class ProductListViewModel @Inject constructor(
    repo: ProductRepository,
) : ViewModel() {
    val items: StateFlow<List<ProductRow>> = repo.observeAll()
        .map { list ->
            list.sortedBy { it.name.lowercase() }.map { p ->
                ProductRow(
                    product = p,
                    stockText = Quantities.format(p.stockBase, p.units),
                    negativeStock = p.stockBase < 0L,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
