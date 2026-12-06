package com.example.hitasshop.domain.assistant

import com.example.hitasshop.domain.model.Product
import java.text.Normalizer
import java.util.Locale

object NameNormalizer {
    private val multiSpace = Regex("\\s+")
    private val viLocale = Locale("vi")

    fun normalize(s: String): String =
        s.trim().lowercase(viLocale).replace(multiSpace, " ")
}

object ProductMatcher {
    private val multiSpace = Regex("\\s+")
    private val combiningMarks = Regex("\\p{Mn}+")
    private val viLocale = Locale("vi")

    internal fun fold(s: String): String {
        val decomposed = Normalizer.normalize(s, Normalizer.Form.NFD)
        return combiningMarks.replace(decomposed, "")
            .replace('đ', 'd')
            .replace('Đ', 'd')
            .lowercase(viLocale)
            .trim()
            .replace(multiSpace, " ")
    }

    fun search(query: String, products: List<Product>, limit: Int = 5): List<Product> {
        val foldedQuery = fold(query)
        if (foldedQuery.isEmpty() || limit <= 0) return emptyList()
        val tokens = foldedQuery.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        return products
            .mapNotNull { product ->
                val haystack = buildList {
                    add(product.name)
                    add(product.category)
                    addAll(product.specs.values)
                    addAll(product.supplierCodes.values)
                }.joinToString(" ") { fold(it) }
                val score = tokens.count { haystack.contains(it) }
                if (score > 0) product to score else null
            }
            .sortedWith(compareByDescending<Pair<Product, Int>> { it.second }.thenBy { fold(it.first.name) })
            .take(limit)
            .map { it.first }
    }
}
