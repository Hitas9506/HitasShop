package com.example.hitasshop.feature.parties

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.repo.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomerEditViewModel @Inject constructor(
    private val repo: CustomerRepository,
) : ViewModel() {
    suspend fun save(name: String, phone: String, tier: PriceTier): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        repo.upsert(Customer(id = "", name = trimmed, phone = phone.trim(), defaultTier = tier))
        return true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerEditScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    viewModel: CustomerEditViewModel = hiltViewModel(),
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf(PriceTier.RETAIL) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Thêm khách hàng") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Quay lại") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tên khách") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Số điện thoại") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriceTier.entries.forEach { t ->
                    FilterChip(
                        selected = tier == t,
                        onClick = { tier = t },
                        label = { Text(t.name) },
                    )
                }
            }
            Button(
                onClick = { scope.launch { if (viewModel.save(name, phone, tier)) onSaved() } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Lưu") }
        }
    }
}
