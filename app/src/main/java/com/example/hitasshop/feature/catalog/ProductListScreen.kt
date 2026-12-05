package com.example.hitasshop.feature.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.ui.components.HitasCard
import com.example.hitasshop.ui.theme.HitasColors
import com.example.hitasshop.ui.theme.TabularNumberStyle

@Composable
fun ProductListScreen(
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val rows by viewModel.items.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tất cả") }

    val categories = remember(rows) {
        listOf("Tất cả") + rows.map { it.product.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(rows, query, selectedCategory) {
        rows.filter { row ->
            val matchCat = selectedCategory == "Tất cả" || row.product.category == selectedCategory
            val q = query.trim()
            val matchQuery = q.isEmpty() ||
                row.product.name.contains(q, ignoreCase = true) ||
                row.product.supplierCodes.values.any { it.contains(q, ignoreCase = true) }
            matchCat && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HitasColors.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Kho hàng", style = MaterialTheme.typography.headlineMedium)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(HitasColors.Ink)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Thêm hàng", tint = Color.White)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Tìm tên hàng, mã...", color = HitasColors.InkMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HitasColors.InkMuted) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = HitasColors.Border,
                focusedBorderColor = HitasColors.Ink,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                val active = cat == selectedCategory
                Surface(
                    onClick = { selectedCategory = cat },
                    shape = CircleShape,
                    color = if (active) HitasColors.Ink else HitasColors.Background,
                    border = if (active) null else BorderStroke(1.dp, HitasColors.Border),
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            color = if (active) Color.White else HitasColors.Ink,
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filtered, key = { it.product.id }) { row ->
                val p = row.product
                val costUnit = p.currentCost?.let { c -> p.units.find { it.id == c.unitId }?.name }
                val costLabel = p.currentCost?.let { c ->
                    "${VndFormat.format(c.amount)} đ" + (costUnit?.let { "/$it" } ?: "")
                } ?: "Chưa có giá vốn"
                val isAlert = row.negativeStock || p.stockBase <= 0L
                val fillFraction = when {
                    p.stockBase <= 0L -> 0.12f
                    p.stockBase >= 2000L -> 0.85f
                    else -> (p.stockBase / 2500f).coerceIn(0.18f, 0.85f)
                }

                HitasCard(onClick = { onEdit(p.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = costLabel,
                            style = TabularNumberStyle,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(HitasColors.SurfaceMuted),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(if (isAlert) HitasColors.Accent else HitasColors.Positive),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (isAlert) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = "Cảnh báo tồn",
                                    tint = HitasColors.Accent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = "Còn ${row.stockText}" + if (row.negativeStock) " — cần kiểm tra" else "",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (isAlert) HitasColors.Accent else HitasColors.InkMuted,
                                ),
                            )
                        }
                        Text(
                            text = "${p.units.size} đơn vị bán",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
