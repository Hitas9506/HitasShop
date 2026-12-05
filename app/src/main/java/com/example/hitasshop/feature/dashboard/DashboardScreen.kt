package com.example.hitasshop.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.Summary
import com.example.hitasshop.domain.VndFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onImportExcel: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val today by viewModel.today.collectAsState()
    val month by viewModel.thisMonth.collectAsState()
    val review by viewModel.needsReview.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tổng quan") },
                actions = { TextButton(onClick = onImportExcel) { Text("Nạp Excel") } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SummaryCard("Hôm nay", today) }
            item { SummaryCard("Tháng này", month) }
            if (review.isNotEmpty()) {
                item {
                    Text(
                        "Hàng tồn âm cần kiểm tra",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                items(review, key = { it.id }) { p ->
                    Text("${p.name}: ${Quantities.format(p.stockBase, p.units)}", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, s: Summary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text("Doanh thu: ${VndFormat.format(s.revenue)}đ (${s.invoiceCount} đơn)")
            Text("Lời gộp: ${VndFormat.format(s.grossProfit)}đ")
            Text("Ghi nợ: ${VndFormat.format(s.debtIssued)}đ")
        }
    }
}
