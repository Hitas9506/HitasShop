package com.example.hitasshop.feature.sale

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import com.example.hitasshop.domain.SaleError
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.SaleWarning
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.feature.purchase.SubmitResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleScreen(
    onAddCustomer: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: SaleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var selectedProductId by remember { mutableStateOf("") }
    var selectedUnitId by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var overrideText by remember { mutableStateOf("") }

    val activeProduct = state.products.find { it.id == selectedProductId } ?: state.products.firstOrNull()
    val activeUnit = activeProduct?.units?.find { it.id == selectedUnitId } ?: activeProduct?.units?.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bán hàng") },
                actions = { TextButton(onClick = onAddCustomer) { Text("+ Khách") } },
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
                FilterChip(
                    selected = state.selectedCustomerId == null,
                    onClick = { viewModel.selectCustomer(null) },
                    label = { Text("Khách vãng lai") },
                )
                state.customers.take(4).forEach { c ->
                    FilterChip(
                        selected = state.selectedCustomerId == c.id,
                        onClick = { viewModel.selectCustomer(c.id) },
                        label = { Text(c.name) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriceTier.entries.forEach { t ->
                    FilterChip(
                        selected = state.tier == t,
                        onClick = { viewModel.setTier(t) },
                        label = { Text(when (t) {
                            PriceTier.RETAIL -> "Lẻ"
                            PriceTier.CONTRACTOR -> "Thợ"
                            PriceTier.WALK_IN -> "Vãng lai"
                        }) },
                    )
                }
            }

            if (activeProduct != null && activeUnit != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.products.take(4).forEach { p ->
                        FilterChip(
                            selected = activeProduct.id == p.id,
                            onClick = { selectedProductId = p.id; selectedUnitId = p.units.firstOrNull()?.id.orEmpty() },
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
                    OutlinedButton(onClick = {
                        viewModel.addLine(activeProduct.id, activeUnit.id, qtyText)
                        qtyText = ""
                    }) { Text("Thêm") }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(state.lines) { idx, line ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingIndex = idx
                                overrideText = line.unitPrice.toString()
                            }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${line.productName} · ${line.qtyBase / line.factor} ${line.unitName}")
                            val overrideNote = if (line.isOverridden) " (đã sửa, niêm yết ${VndFormat.format(line.listPrice)}đ)" else ""
                            Text("${VndFormat.format(line.unitPrice)}đ$overrideNote = ${VndFormat.format(line.lineTotal)}đ")
                        }
                        TextButton(onClick = { viewModel.removeLine(idx) }) { Text("Xóa") }
                    }
                    HorizontalDivider()
                }
            }

            when (val p = state.preview) {
                is SaleOutcome.Rejected -> {
                    val msg = when (val e = p.error) {
                        is SaleError.InsufficientStock -> "Thiếu kho: cần ${e.requested}, còn ${e.available}"
                        SaleError.DebtWithoutCustomer -> "Khách vãng lai không được nợ"
                        SaleError.PaidExceedsTotal -> "Tiền thu vượt tổng"
                        is SaleError.NoPrice -> "Chưa có giá bán"
                        else -> e.toString()
                    }
                    Text(msg, color = MaterialTheme.colorScheme.error)
                }
                is SaleOutcome.Ok -> {
                    p.warnings.filterIsInstance<SaleWarning.BelowCost>().forEach {
                        Text("Cảnh báo: bán dưới giá vốn (${VndFormat.format(it.lineTotal)}đ < ${VndFormat.format(it.costTotal)}đ)", color = MaterialTheme.colorScheme.error)
                    }
                }
                null -> Unit
            }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Tổng: ${VndFormat.format(state.total)}đ · Còn nợ: ${VndFormat.format(state.debt)}đ")
            OutlinedTextField(
                value = state.paidText,
                onValueChange = viewModel::setPaid,
                label = { Text("Khách trả") },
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
                enabled = state.preview is SaleOutcome.Ok,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Bán") }
        }
    }

    editingIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingIndex = null },
            title = { Text("Sửa giá dòng") },
            text = {
                OutlinedTextField(
                    value = overrideText,
                    onValueChange = { overrideText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.overridePrice(idx, overrideText.trim().toLongOrNull())
                    editingIndex = null
                }) { Text("Áp dụng") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.overridePrice(idx, null)
                    editingIndex = null
                }) { Text("Khôi phục") }
            },
        )
    }
}
