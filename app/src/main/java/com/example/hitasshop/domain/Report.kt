package com.example.hitasshop.domain

import com.example.hitasshop.domain.model.SaleInvoice
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class Summary(
    val revenue: Long,
    val grossProfit: Long,
    val invoiceCount: Int,
    val debtIssued: Long,
)

object Report {
    fun validateRange(from: Instant, to: Instant) {
        require(from < to) { "Report range must be start-inclusive and end-exclusive" }
    }

    fun summarize(invoices: List<SaleInvoice>): Summary {
        val revenue = invoices.sumOf { it.total }
        val cost = invoices.sumOf { inv -> inv.lines.sumOf { it.costTotal } }
        val debt = invoices.sumOf { it.debt }
        return Summary(
            revenue = revenue,
            grossProfit = revenue - cost,
            invoiceCount = invoices.size,
            debtIssued = debt,
        )
    }

    fun dayRange(date: LocalDate, zone: ZoneId): Pair<Instant, Instant> {
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        validateRange(start, end)
        return start to end
    }

    fun monthRange(ym: YearMonth, zone: ZoneId): Pair<Instant, Instant> {
        val start = ym.atDay(1).atStartOfDay(zone).toInstant()
        val end = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
        validateRange(start, end)
        return start to end
    }
}
