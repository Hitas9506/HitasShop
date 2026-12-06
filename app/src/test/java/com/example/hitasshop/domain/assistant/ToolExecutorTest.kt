package com.example.hitasshop.domain.assistant

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.SaleBuilder
import com.example.hitasshop.domain.SaleDraft
import com.example.hitasshop.domain.SaleDraftLine
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ToolExecutorTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)

    private fun store() = InMemoryStore().also { s ->
        runBlocking {
            s.upsert(Fixtures.wire().copy(category = "Đồ điện"))
            s.upsert(Customer("c1", "Anh Ba", phone = "0909123456", balance = 300_000))
            s.upsert(Customer("c2", "Chị Tư", phone = "0911000111", balance = 100_000))
            s.upsert(Supplier("s1", "Cadivi", phone = "0988777666", balance = 50_000))
        }
    }

    private fun exec(s: InMemoryStore) = ToolExecutor(s, s, s, s, clock, zone)

    private fun call(name: String, vararg a: Pair<String, String>) =
        ToolCall(name, JsonObject(a.associate { it.first to JsonPrimitive(it.second) }))

    private suspend fun sell(s: InMemoryStore, number: String, at: String) {
        val ok = SaleBuilder.build(
            SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 230_000),
            mapOf("p1" to s.get("p1")!!),
            null,
            number,
            Instant.parse(at),
        ) as SaleOutcome.Ok
        s.commit(ok)
    }

    @Test
    fun `search_products returns stock, prices and a product source`() = runTest {
        val r = exec(store()).execute(call("search_products", "query" to "day dien"))
        assertEquals(listOf<SourceRef>(SourceRef.ProductRef("p1")), r.sources)
        assertTrue(r.json.toString().contains("\"stockBase\":2500"))
    }

    @Test
    fun `search with no match returns a note and no sources`() = runTest {
        val r = exec(store()).execute(call("search_products", "query" to "máy khoan"))
        assertTrue(r.sources.isEmpty())
        assertTrue(r.json.toString().contains("Không có hàng khớp trong kho"))
    }

    @Test
    fun `sales_summary counts the whole last day in store time zone`() = runTest {
        val s = store()
        sell(s, "HD1", "2026-12-05T16:59:00Z")
        sell(s, "HD2", "2026-12-05T17:01:00Z")
        val r = exec(s).execute(call("sales_summary", "from" to "2026-12-05", "to" to "2026-12-05"))
        assertEquals(230_000L, r.json["revenue"]!!.jsonPrimitive.long)
        assertEquals(1, r.json["invoiceCount"]!!.jsonPrimitive.int)
    }

    @Test
    fun `sales_summary rejects reversed, too long and malformed ranges`() = runTest {
        val e = exec(store())
        listOf(
            "2026-12-06" to "2026-12-05",
            "2025-01-01" to "2026-12-06",
            "05/12/2026" to "2026-12-06",
        ).forEach { (f, t) ->
            assertTrue(
                "$f..$t",
                e.execute(call("sales_summary", "from" to f, "to" to t)).json.containsKey("error"),
            )
        }
    }

    @Test
    fun `top_debts is sorted, totals, and never exposes phone numbers`() = runTest {
        val s = store()
        val e = exec(s)
        val c = e.execute(call("top_debts", "party" to "CUSTOMER"))
        assertEquals(400_000L, c.json["total"]!!.jsonPrimitive.long)
        assertEquals(
            listOf(SourceRef.PartyRef(PartyType.CUSTOMER, "c1"), SourceRef.PartyRef(PartyType.CUSTOMER, "c2")),
            c.sources,
        )
        val all = c.json.toString() +
            e.execute(call("top_debts", "party" to "SUPPLIER")).json +
            e.execute(call("search_products", "query" to "dây")).json
        listOf("0909", "0911", "0988").forEach { assertFalse(it, all.contains(it)) }
    }

    @Test
    fun `unknown tool, missing argument and bad enum return errors instead of throwing`() = runTest {
        val e = exec(store())
        assertTrue(e.execute(call("drop_database")).json.containsKey("error"))
        assertTrue(e.execute(call("search_products")).json.containsKey("error"))
        assertTrue(e.execute(call("top_debts", "party" to "ALIEN")).json.containsKey("error"))
    }
}
