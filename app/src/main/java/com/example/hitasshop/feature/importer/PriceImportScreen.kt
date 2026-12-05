package com.example.hitasshop.feature.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceImportScreen(
    onOpenStockImport: () -> Unit,
    viewModel: PriceImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedSupId by remember { mutableStateOf("") }
    var headerRowsText by remember { mutableStateOf("1") }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val sid = selectedSupId.ifEmpty { state.suppliers.firstOrNull()?.id.orEmpty() }
        if (uri != null && sid.isNotEmpty()) {
            context.contentResolver.openInputStream(uri)?.use { viewModel.load(sid, it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nạp bảng giá Excel") },
                actions = { OutlinedButton(onClick = onOpenStockImport) { Text("Nạp tồn kho") } },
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.suppliers.forEach { sup ->
                    FilterChip(
                        selected = (selectedSupId.ifEmpty { state.selectedSupplierId }) == sup.id,
                        onClick = { selectedSupId = sup.id },
                        label = { Text(sup.name) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = headerRowsText,
                    onValueChange = {
                        headerRowsText = it
                        it.toIntOrNull()?.let { h -> viewModel.setMapping(state.mapping.copy(headerRows = h)) }
                    },
                    label = { Text("Số dòng tiêu đề") },
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = {
                    launcher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                }) { Text("Chọn .xlsx") }
            }

            if (state.rawRows.isNotEmpty()) {
                Text("Xem trước ${minOf(5, state.rawRows.size)} dòng đầu:", style = MaterialTheme.typography.labelLarge)
                state.rawRows.take(5).forEachIndexed { i, r ->
                    Text("${i + 1}: ${r.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall)
                }
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.plan.changes, key = { it.product.id }) { c ->
                    val checked = c.product.id in state.approvedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${c.product.name} (${c.row.code})")
                            Text("Giá nhập mới: ${VndFormat.format(c.newCost.amount)}đ")
                            c.previews.forEach { p ->
                                Text("  ${p.tier}: ${p.old?.let { VndFormat.format(it) } ?: "?"} → ${p.new?.let { VndFormat.format(it) } ?: "?"}đ")
                            }
                        }
                        Switch(checked = checked, onCheckedChange = { viewModel.toggle(c.product.id, it) })
                    }
                    HorizontalDivider()
                }
                if (state.skipped.isNotEmpty()) {
                    item { Text("Dòng bị bỏ (${state.skipped.size}):", color = MaterialTheme.colorScheme.error) }
                    items(state.skipped) { s -> Text("Dòng ${s.rowNumber}: ${s.reason}") }
                }
            }

            state.appliedCount?.let { Text("Đã cập nhật $it mặt hàng", color = MaterialTheme.colorScheme.primary) }
            Button(
                onClick = { scope.launch { viewModel.apply() } },
                enabled = state.approvedIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Áp dụng (${state.approvedIds.size})") }
        }
    }
}
