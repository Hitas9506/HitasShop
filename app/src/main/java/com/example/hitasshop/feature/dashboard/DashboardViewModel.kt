package com.example.hitasshop.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.Report
import com.example.hitasshop.domain.Summary
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SaleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    sales: SaleRepository,
    products: ProductRepository,
    clock: Clock,
    zone: ZoneId,
) : ViewModel() {

    private val todayDate = LocalDate.now(clock.withZone(zone))
    private val todayRange = Report.dayRange(todayDate, zone)
    private val monthRange = Report.monthRange(YearMonth.from(todayDate), zone)

    val dateLabel: String = DateTimeFormatter
        .ofPattern("EEEE, dd/MM", Locale("vi", "VN"))
        .format(todayDate)
        .replaceFirstChar { it.uppercase() }

    val today: StateFlow<Summary> = sales.observeSalesBetween(todayRange.first, todayRange.second)
        .map(Report::summarize)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Summary(0, 0, 0, 0))

    val recentSales: StateFlow<List<SaleInvoice>> = sales.observeSalesBetween(todayRange.first, todayRange.second)
        .map { list -> list.sortedByDescending { it.createdAt }.take(5) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val thisMonth: StateFlow<Summary> = sales.observeSalesBetween(monthRange.first, monthRange.second)
        .map(Report::summarize)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Summary(0, 0, 0, 0))

    val needsReview: StateFlow<List<Product>> = products.observeAll()
        .map { list -> list.filter { it.stockBase < 0L }.sortedBy { it.name.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
