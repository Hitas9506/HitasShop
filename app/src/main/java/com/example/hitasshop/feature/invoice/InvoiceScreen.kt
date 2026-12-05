package com.example.hitasshop.feature.invoice

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SaleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class InvoiceUiState(
    val invoice: SaleInvoice? = null,
    val units: Map<String, List<UnitDef>> = emptyMap(),
    val lines: List<String> = emptyList(),
)

@HiltViewModel
class InvoiceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    sales: SaleRepository,
    products: ProductRepository,
) : ViewModel() {
    private val invoiceId = savedStateHandle.get<String>("invoiceId").orEmpty()
    private val _state = MutableStateFlow(InvoiceUiState())
    val state: StateFlow<InvoiceUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val inv = sales.getSale(invoiceId)
            val units = products.observeAll().first().associate { it.id to it.units }
            _state.value = InvoiceUiState(
                invoice = inv,
                units = units,
                lines = inv?.let { InvoiceText.lines(it, units) } ?: emptyList(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceScreen(
    onBack: () -> Unit,
    viewModel: InvoiceViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hóa đơn") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Đóng") } },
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
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.lines) { line ->
                    Text(line, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
            state.invoice?.let { inv ->
                Button(
                    onClick = {
                        val file = File(context.cacheDir, "${inv.number}.pdf")
                        file.outputStream().use { InvoicePdfWriter().write(inv, state.units, it) }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Chia sẻ hóa đơn"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Chia sẻ PDF") }
            }
        }
    }
}
