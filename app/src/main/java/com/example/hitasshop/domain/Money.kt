package com.example.hitasshop.domain

import com.example.hitasshop.domain.model.Product
import java.math.BigDecimal
import java.math.RoundingMode

object LineMath {
    fun lineTotal(unitPrice: Long, qtyBase: Long, factor: Long): Long {
        if (factor <= 0L || unitPrice == 0L || qtyBase == 0L) return 0L
        return BigDecimal.valueOf(unitPrice)
            .multiply(BigDecimal.valueOf(qtyBase))
            .divide(BigDecimal.valueOf(factor), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}

data class StockState(
    val stockBase: Long,
    val stockValue: Long,
    val costAmount: Long,
    val costFactor: Long,
)

fun Product.stockState(): StockState {
    val cost = currentCost
    val costUnit = cost?.let { c -> units.find { it.id == c.unitId } }
    return StockState(
        stockBase = stockBase,
        stockValue = maxOf(stockValue, 0L),
        costAmount = if (cost != null && costUnit != null) cost.amount else 0L,
        costFactor = costUnit?.factor ?: 1L,
    )
}

object Costing {
    fun saleCost(s: StockState, qtyBase: Long): Long {
        if (s.stockBase >= qtyBase && s.stockBase > 0L) {
            return LineMath.lineTotal(maxOf(s.stockValue, 0L), qtyBase, s.stockBase)
        }
        return LineMath.lineTotal(s.costAmount, qtyBase, s.costFactor)
    }

    fun afterSale(s: StockState, qtyBase: Long, cost: Long): StockState {
        val nextBase = s.stockBase - qtyBase
        val nextValue = if (nextBase == 0L) 0L else maxOf(s.stockValue - cost, 0L)
        return s.copy(stockBase = nextBase, stockValue = nextValue)
    }

    fun afterPurchase(
        s: StockState,
        qtyBase: Long,
        lineCost: Long,
        newCostAmount: Long,
        newCostFactor: Long,
    ): StockState = StockState(
        stockBase = s.stockBase + qtyBase,
        stockValue = maxOf(s.stockValue, 0L) + lineCost,
        costAmount = newCostAmount,
        costFactor = newCostFactor,
    )
}
