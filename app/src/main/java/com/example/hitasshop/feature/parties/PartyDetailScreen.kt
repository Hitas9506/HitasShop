package com.example.hitasshop.feature.parties

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyDetailScreen(
    onBack: () -> Unit,
    viewModel: PartyDetailViewModel = hiltViewModel(),
) {
    val history by viewModel.history.collectAsState()
    val scope = rememberCoroutineScope()
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val actionLabel = if (viewModel.type == PartyType.CUSTOMER) "Thu tiền" else "Trả tiền"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chi tiết công nợ") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Quay lại") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Số tiền") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú") },
                modifier = Modifier.fillMaxWidth(),
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Button(
                onClick = {
                    scope.launch {
                        message = when (val res = viewModel.pay(amountText, note)) {
                            is LedgerResult.Ok -> {
                                amountText = ""
                                note = ""
                                "Đã ghi nhận. Còn nợ: ${VndFormat.format(res.newBalance)}đ"
                            }
                            LedgerResult.NonPositive -> "Số tiền phải lớn hơn 0"
                            LedgerResult.ExceedsBalance -> "Số tiền vượt quá công nợ hiện tại"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(actionLabel) }

            Text("Lịch sử phiếu", style = MaterialTheme.typography.titleMedium)
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(history, key = { it.id }) { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(p.note.ifBlank { actionLabel })
                        Text("${VndFormat.format(p.amount)}đ")
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
