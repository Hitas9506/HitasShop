package com.example.hitasshop.feature.purchase

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.ui.components.HitasAlertBanner
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.components.HitasDashedButton
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseScreen(
    onAddSupplier: () -> Unit,
    onSaved: (String) -> Unit,
    onBack: () -> Unit = {},
    viewModel: PurchaseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var showSupplierSheet by remember { mutableStateOf(false) }
    var showProductSheet by remember { mutableStateOf(false) }
    val selectedSup = state.suppliers.find { it.id == state.selectedSupplierId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
            }
            Text("Phiếu nhập hàng", style = MaterialTheme.typography.headlineMedium)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HitasCard(onClick = { showSupplierSheet = true }) {
                    Text("Nhà cung cấp", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = selectedSup?.name ?: "Chạm để chọn nhà cung cấp",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selectedSup == null) HitasColors.InkMuted else HitasColors.Ink,
                    )
                }
            }

            itemsIndexed(state.lines) { idx, line ->
                val qtyLabel = BigDecimal.valueOf(line.qtyBase)
                    .divide(BigDecimal.valueOf(line.factor.coerceAtLeast(1L)))
                    .stripTrailingZeros()
                    .toPlainString()
                    .replace('.', ',')
                HitasCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.productName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "$qtyLabel ${line.unitName} × ${VndFormat.format(line.unitCost)} đ",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            text = "${VndFormat.format(line.lineTotal)} đ",
                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.End,
                        )
                        IconButton(onClick = { viewModel.removeLine(idx) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Xóa", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            item {
                HitasDashedButton(text = "+ Thêm hàng nhập", onClick = { showProductSheet = true })
            }

            state.error?.let { err ->
                item { HitasAlertBanner(text = err) }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HorizontalDivider(color = HitasColors.Border)
            OutlinedTextField(
                value = state.paidText,
                onValueChange = viewModel::setPaid,
                label = { Text("Số tiền đã trả nhà cung cấp (VNĐ)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Tổng nhập", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
                    if (state.debt > 0L) {
                        Text(
                            text = "Còn nợ NCC: ${VndFormat.format(state.debt)} đ",
                            style = MaterialTheme.typography.bodySmall.copy(color = HitasColors.Accent),
                        )
                    }
                }
                Text(
                    text = "${VndFormat.format(state.total)} đ",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp),
                )
            }
            HitasPrimaryButton(
                text = "Lưu phiếu nhập",
                onClick = {
                    scope.launch {
                        val res = viewModel.submit()
                        if (res is SubmitResult.Saved) onSaved(res.number)
                    }
                },
            )
        }
    }

    if (showSupplierSheet) {
        var query by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showSupplierSheet = false }, containerColor = HitasColors.Background) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Chọn nhà cung cấp", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = {
                        showSupplierSheet = false
                        onAddSupplier()
                    }) { Text("+ Thêm NCC", color = HitasColors.Accent) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Tìm nhà cung cấp...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                val filtered = state.suppliers.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(filtered, key = { it.id }) { sup ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectSupplier(sup.id)
                                    showSupplierSheet = false
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(sup.name, style = MaterialTheme.typography.titleMedium)
                            if (sup.phone.isNotBlank()) Text(sup.phone, style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
            }
        }
    }

    if (showProductSheet) {
        var query by remember { mutableStateOf("") }
        var selected by remember { mutableStateOf<Product?>(null) }
        var unitId by remember { mutableStateOf("") }
        var qtyText by remember { mutableStateOf("") }
        var costText by remember { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { showProductSheet = false }, containerColor = HitasColors.Background) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Chọn hàng nhập", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Tìm tên hàng...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                val filtered = state.products.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
                LazyColumn(modifier = Modifier.height(200.dp)) {
                    items(filtered, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected?.id == p.id) HitasColors.SurfaceMuted else HitasColors.Background)
                                .clickable {
                                    selected = p
                                    unitId = p.purchaseUnitId.ifEmpty { p.units.firstOrNull()?.id.orEmpty() }
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Text(p.category, style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider(color = HitasColors.Border)
                    }
                }
                selected?.let { p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        p.units.forEach { u ->
                            FilterChip(selected = unitId == u.id, onClick = { unitId = u.id }, label = { Text(u.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text("Số lượng") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = costText,
                            onValueChange = { costText = it },
                            label = { Text("Giá nhập (đ)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HitasPrimaryButton(
                        text = "Thêm vào phiếu nhập",
                        onClick = {
                            viewModel.addLine(p.id, unitId, qtyText, costText)
                            showProductSheet = false
                        },
                    )
                }
            }
        }
    }
}



