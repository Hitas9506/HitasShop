package com.example.hitasshop.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.hitasshop.feature.catalog.ProductEditScreen
import com.example.hitasshop.feature.catalog.ProductListScreen
import com.example.hitasshop.feature.dashboard.DashboardScreen
import com.example.hitasshop.feature.importer.PriceImportScreen
import com.example.hitasshop.feature.importer.StockImportScreen
import com.example.hitasshop.feature.invoice.InvoiceScreen
import com.example.hitasshop.feature.parties.CustomerEditScreen
import com.example.hitasshop.feature.parties.PartiesScreen
import com.example.hitasshop.feature.parties.PartyDetailScreen
import com.example.hitasshop.feature.parties.SupplierEditScreen
import com.example.hitasshop.feature.purchase.PurchaseScreen
import com.example.hitasshop.feature.sale.SaleScreen
import com.example.hitasshop.ui.components.FloatingPillNavBar
import com.example.hitasshop.ui.components.HitasBottomTabs
import com.example.hitasshop.ui.theme.HitasColors

@Composable
fun StoreNavigation(onSignOut: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val topRoutes = remember { HitasBottomTabs.map { it.route }.toSet() }
    var showAssistantDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.fillMaxSize(),
        ) {
            composable("dashboard") {
                DashboardScreen(
                    onImportExcel = { navController.navigate("import/prices") },
                    onOpenPurchase = { navController.navigate("purchase") },
                    onOpenParties = { navController.navigate("parties") },
                    onOpenInvoice = { number -> navController.navigate("invoice/$number") },
                    onOpenCatalog = { navController.navigate("catalog") },
                    onSignOut = onSignOut,
                )
            }
            composable("sale") {
                SaleScreen(
                    onAddCustomer = { navController.navigate("customer/new") },
                    onSaved = { number -> navController.navigate("invoice/$number") },
                )
            }
            composable("purchase") {
                PurchaseScreen(
                    onAddSupplier = { navController.navigate("supplier/new") },
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("catalog") {
                ProductListScreen(
                    onAdd = { navController.navigate("product/new") },
                    onEdit = { id -> navController.navigate("product/$id") },
                )
            }
            composable("parties") {
                PartiesScreen(
                    onSelectParty = { type, id -> navController.navigate("party/${type.name}/$id") },
                )
            }
            composable(
                route = "product/{productId}",
                arguments = listOf(navArgument("productId") { type = NavType.StringType }),
            ) {
                ProductEditScreen(
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("customer/new") {
                CustomerEditScreen(
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("supplier/new") {
                SupplierEditScreen(
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "party/{type}/{partyId}",
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("partyId") { type = NavType.StringType },
                ),
            ) {
                PartyDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "invoice/{invoiceId}",
                arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
            ) {
                InvoiceScreen(onBack = { navController.popBackStack() })
            }
            composable("import/prices") {
                PriceImportScreen(
                    onOpenStockImport = { navController.navigate("import/stock") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("import/stock") {
                StockImportScreen(onBack = { navController.popBackStack() })
            }
        }

        FloatingActionButton(
            onClick = { showAssistantDialog = true },
            containerColor = HitasColors.Ink,
            contentColor = HitasColors.OnAccent,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = if (route == "sale") 220.dp else 156.dp),
        ) {
            Icon(Icons.Default.Person, contentDescription = "Mở chatbot")
        }

        if (route in topRoutes) {
            FloatingPillNavBar(
                currentRoute = route,
                onSelectRoute = { target ->
                    navController.navigate(target) {
                        popUpTo("dashboard") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onAssistantClick = { showAssistantDialog = true },
                onCameraClick = { showAssistantDialog = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showAssistantDialog) {
        AlertDialog(
            onDismissRequest = { showAssistantDialog = false },
            containerColor = HitasColors.Background,
            title = { Text("Trợ lý AI HitasShop") },
            text = { Text("Chatbot gợi ý hàng thay thế và hỏi đáp dữ liệu sẽ ra mắt ở Giai đoạn 2.") },
            confirmButton = {
                TextButton(onClick = { showAssistantDialog = false }) {
                    Text("Đóng", color = HitasColors.Accent)
                }
            },
        )
    }
}

