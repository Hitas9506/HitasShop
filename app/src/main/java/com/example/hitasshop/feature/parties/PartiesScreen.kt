package com.example.hitasshop.feature.parties

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartiesScreen(
    onSelectParty: (PartyType, String) -> Unit,
    viewModel: PartiesViewModel = hiltViewModel(),
) {
    var tab by remember { mutableIntStateOf(0) }
    val customers by viewModel.customersOwing.collectAsState()
    val suppliers by viewModel.suppliersOwed.collectAsState()
    val totalReceivable by viewModel.totalReceivable.collectAsState()
    val totalPayable by viewModel.totalPayable.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Công nợ") }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Khách nợ (${VndFormat.format(totalReceivable)}đ)") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Nợ NCC (${VndFormat.format(totalPayable)}đ)") })
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (tab == 0) {
                    items(customers, key = { it.id }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectParty(PartyType.CUSTOMER, c.id) }
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(c.name)
                            Text("${VndFormat.format(c.balance)}đ")
                        }
                        HorizontalDivider()
                    }
                } else {
                    items(suppliers, key = { it.id }) { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectParty(PartyType.SUPPLIER, s.id) }
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(s.name)
                            Text("${VndFormat.format(s.balance)}đ")
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
