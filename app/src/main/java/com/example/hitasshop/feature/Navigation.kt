package com.example.hitasshop.feature

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.hitasshop.feature.catalog.ProductEditScreen
import com.example.hitasshop.feature.catalog.ProductListScreen

@Composable
fun StoreNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "catalog") {
        composable("catalog") {
            ProductListScreen(
                onAdd = { navController.navigate("product/new") },
                onEdit = { id -> navController.navigate("product/$id") },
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
    }
}
