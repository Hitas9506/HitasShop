package com.example.hitasshop.core

class StorePaths(val storeId: String) {
    private val root = "stores/$storeId"
    val products: String = "$root/products"
    val customers: String = "$root/customers"
    val suppliers: String = "$root/suppliers"
    val sales: String = "$root/sales"
    val purchases: String = "$root/purchases"
    val payments: String = "$root/payments"
    val movements: String = "$root/movements"
    val members: String = "$root/members"
}
