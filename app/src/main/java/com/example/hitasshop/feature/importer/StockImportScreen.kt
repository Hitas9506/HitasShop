package com.example.hitasshop.feature.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockImportScreen(
    onBack: () -> Unit,
    viewModel: StockImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use(viewModel::load)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nạp tồn kho ban đầu") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Quay lại") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { launcher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Chọn file .xlsx") }

            LazyColumn(modifier = Modifier.weight(1f)) {
                item { Text("Tạo mới (${state.plan.newProducts.size})", style = MaterialTheme.typography.titleMedium) }
                items(state.plan.newProducts) { n ->
                    Text("+ ${n.product.name}: ${n.row.qtyBase} ${n.row.unitName} (${VndFormat.format(n.product.stockValue)}đ)")
                }
                item { Text("Cộng tồn (${state.plan.adjustments.size})", style = MaterialTheme.typography.titleMedium) }
                items(state.plan.adjustments) { a ->
                    Text("• ${a.row.name}: +${a.deltaBase} (${VndFormat.format(a.deltaValue)}đ)")
                }
                if (state.plan.skipped.isNotEmpty()) {
                    item { Text("Dòng lỗi (${state.plan.skipped.size})", color = MaterialTheme.colorScheme.error) }
                    items(state.plan.skipped) { s -> Text("Dòng ${s.rowNumber}: ${s.reason}") }
                }
            }

            if (state.applied) {
                Text("Đã nạp tồn kho xong", color = MaterialTheme.colorScheme.primary)
            }
            Button(
                onClick = { scope.launch { viewModel.apply() } },
                enabled = state.plan.newProducts.isNotEmpty() || state.plan.adjustments.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Áp dụng") }
        }
    }
}
