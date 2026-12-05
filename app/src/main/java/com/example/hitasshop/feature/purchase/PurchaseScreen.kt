package com.example.hitasshop.feature.purchase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.VndFormat
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseScreen(
    onAddSupplier: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: PurchaseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var selectedProductId by remember { mutableStateOf("") }
    var selectedUnitId by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }

    val activeProduct = state.products.find { it.id == selectedProductId } ?: state.products.firstOrNull()
    val activeUnit = activeProduct?.units?.find { it.id == selectedUnitId }
        ?: activeProduct?.units?.find { it.id == activeProduct.purchaseUnitId }
        ?: activeProduct?.units?.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nhập hàng") },
                actions = { TextButton(onClick = onAddSupplier) { Text("+ NCC") } },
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
            Text("Nhà cung cấp", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.suppliers.forEach { sup ->
                    FilterChip(
                        selected = state.selectedSupplierId == sup.id,
                        onClick = { viewModel.selectSupplier(sup.id) },
                        label = { Text(sup.name) },
                    )
                }
            }

            if (activeProduct != null && activeUnit != null) {
                Text("Chọn hàng", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.products.take(5).forEach { p ->
                        FilterChip(
                            selected = activeProduct.id == p.id,
                            onClick = { selectedProductId = p.id; selectedUnitId = p.purchaseUnitId },
                            label = { Text(p.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeProduct.units.forEach { u ->
                        FilterChip(
                            selected = activeUnit.id == u.id,
                            onClick = { selectedUnitId = u.id },
                            label = { Text(u.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("SL (${activeUnit.name})") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Giá nhập") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = {
                        viewModel.addLine(activeProduct.id, activeUnit.id, qtyText, costText)
                        qtyText = ""
                        costText = ""
                    }) { Text("Thêm") }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(state.lines) { idx, line ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val qtyStr = Quantities.format(line.qtyBase, emptyList())
                        Text("${line.productName} ($qtyStr ${line.unitName}) · ${VndFormat.format(line.lineTotal)}đ")
                        TextButton(onClick = { viewModel.removeLine(idx) }) { Text("Xóa") }
                    }
                    HorizontalDivider()
                }
            }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Tổng: ${VndFormat.format(state.total)}đ · Còn nợ: ${VndFormat.format(state.debt)}đ")
            OutlinedTextField(
                value = state.paidText,
                onValueChange = viewModel::setPaid,
                label = { Text("Đã trả") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    scope.launch {
                        val res = viewModel.submit()
                        if (res is SubmitResult.Saved) onSaved(res.number)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Lưu phiếu nhập") }
        }
    }
}
