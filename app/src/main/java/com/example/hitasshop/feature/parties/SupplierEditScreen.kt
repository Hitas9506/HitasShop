package com.example.hitasshop.feature.parties

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.SupplierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SupplierEditViewModel @Inject constructor(
    private val repo: SupplierRepository,
) : ViewModel() {
    suspend fun save(name: String, phone: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        repo.upsert(Supplier(id = "", name = trimmed, phone = phone.trim()))
        return true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierEditScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    viewModel: SupplierEditViewModel = hiltViewModel(),
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Thêm nhà cung cấp") },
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
                label = { Text("Tên nhà cung cấp") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Số điện thoại") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { scope.launch { if (viewModel.save(name, phone)) onSaved() } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Lưu") }
        }
    }
}
