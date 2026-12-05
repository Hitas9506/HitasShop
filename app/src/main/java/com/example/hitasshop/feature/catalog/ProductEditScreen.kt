package com.example.hitasshop.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceTier
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var unitName by remember { mutableStateOf("") }
    var unitFactor by remember { mutableStateOf("1") }
    var selectedUnitId by remember { mutableStateOf("") }
    var selectedTier by remember { mutableStateOf(PriceTier.RETAIL) }
    var selectedKind by remember { mutableStateOf(PriceKind.FIXED) }
    var priceValue by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.id.isEmpty()) "Thêm hàng" else "Sửa hàng") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Quay lại") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                label = { Text("Tên hàng") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.category,
                onValueChange = viewModel::setCategory,
                label = { Text("Nhóm hàng") },
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Đơn vị quy đổi", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = unitName,
                    onValueChange = { unitName = it },
                    label = { Text("Tên ĐV") },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = unitFactor,
                    onValueChange = { unitFactor = it },
                    label = { Text("Hệ số") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = {
                    val f = unitFactor.trim().toLongOrNull() ?: 0L
                    if (unitName.isNotBlank() && f >= 1L) {
                        viewModel.addUnit(unitName, f)
                        unitName = ""
                        unitFactor = "1"
                    }
                }) { Text("Thêm") }
            }

            state.units.forEach { u ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${u.name} (×${u.factor})")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.purchaseUnitId == u.id,
                            onClick = { viewModel.setPurchaseUnit(u.id) },
                            label = { Text("ĐV nhập") },
                        )
                        TextButton(onClick = { viewModel.removeUnit(u.id) }) { Text("Xóa") }
                    }
                }
            }

            HorizontalDivider()
            Text("Bảng giá", style = MaterialTheme.typography.titleMedium)
            if (state.units.isNotEmpty()) {
                val activeUnit = state.units.find { it.id == selectedUnitId } ?: state.units.first()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.units.forEach { u ->
                        FilterChip(
                            selected = activeUnit.id == u.id,
                            onClick = { selectedUnitId = u.id },
                            label = { Text(u.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PriceTier.entries.forEach { t ->
                        FilterChip(
                            selected = selectedTier == t,
                            onClick = { selectedTier = t },
                            label = { Text(tierLabel(t)) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedKind == PriceKind.FIXED,
                        onClick = { selectedKind = PriceKind.FIXED },
                        label = { Text("Cố định (đ)") },
                    )
                    FilterChip(
                        selected = selectedKind == PriceKind.MARKUP_BP,
                        onClick = { selectedKind = PriceKind.MARKUP_BP },
                        label = { Text("Lời (bp, 2500=25%)") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceValue,
                        onValueChange = { priceValue = it },
                        label = { Text("Giá trị") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = {
                        val v = priceValue.trim().toLongOrNull() ?: 0L
                        if (v > 0L) {
                            viewModel.setPrice(activeUnit.id, selectedTier, selectedKind, v)
                            priceValue = ""
                        }
                    }) { Text("Đặt giá") }
                }
            }

            state.prices.forEach { r ->
                val uName = state.units.find { it.id == r.unitId }?.name ?: r.unitId
                val preview = viewModel.previewPrice(r.unitId, r.tier)
                Text("$uName · ${tierLabel(r.tier)}: ${r.kind} ${r.value}" + (preview?.let { " (≈ ${VndFormat.format(it)}đ)" } ?: ""))
            }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    scope.launch {
                        if (viewModel.save() is SaveResult.Saved) onSaved()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Lưu hàng") }
        }
    }
}

private fun tierLabel(tier: PriceTier): String = when (tier) {
    PriceTier.RETAIL -> "Lẻ"
    PriceTier.CONTRACTOR -> "Thợ"
    PriceTier.WALK_IN -> "Vãng lai"
}
