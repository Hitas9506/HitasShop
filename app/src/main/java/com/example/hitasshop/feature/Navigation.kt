package com.example.hitasshop.feature

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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

@Composable
fun StoreNavigation() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val topTabs = listOf(
        "sale" to "Bán",
        "purchase" to "Nhập",
        "catalog" to "Hàng",
        "parties" to "Nợ",
        "dashboard" to "Báo cáo",
    )

    Scaffold(
        bottomBar = {
            if (route in topTabs.map { it.first }) {
                NavigationBar {
                    topTabs.forEach { (r, label) ->
                        NavigationBarItem(
                            selected = route == r,
                            onClick = {
                                navController.navigate(r) {
                                    popUpTo("sale") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(label.take(1)) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "sale",
            modifier = Modifier.padding(padding),
        ) {
            composable("sale") {
                SaleScreen(
                    onAddCustomer = { navController.navigate("customer/new") },
                    onSaved = { number -> navController.navigate("invoice/$number") },
                )
            }
            composable("purchase") {
                PurchaseScreen(
                    onAddSupplier = { navController.navigate("supplier/new") },
                    onSaved = { },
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
            composable("dashboard") {
                DashboardScreen(onImportExcel = { navController.navigate("import/prices") })
            }
            composable("import/prices") {
                PriceImportScreen(onOpenStockImport = { navController.navigate("import/stock") })
            }
            composable("import/stock") {
                StockImportScreen(onBack = { navController.popBackStack() })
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
        }
    }
}
