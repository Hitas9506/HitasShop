package com.example.hitasshop.domain.assistant

import com.example.hitasshop.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductMatcherTest {
    private val wire = Fixtures.wire().copy(category = "Đồ điện")
    private val net = wire.copy(id = "p3", name = "Dây mạng Cat6", category = "Mạng")
    private val sw = wire.copy(
        id = "p2",
        name = "Công tắc đôi",
        category = "Công tắc",
        supplierCodes = mapOf("s1" to "CT-02"),
        specs = mapOf("Màu" to "Trắng"),
    )

    private fun ids(q: String, limit: Int = 5) =
        ProductMatcher.search(q, listOf(net, sw, wire), limit).map { it.id }

    @Test
    fun `matches without diacritics`() {
        assertEquals("p1", ids("day dien 2.5").first())
    }

    @Test
    fun `hang khop nhieu tu hon xep truoc`() {
        assertEquals(listOf("p1", "p3"), ids("dây điện"))
    }

    @Test
    fun `matches supplier code and specs`() {
        assertEquals(listOf("p2"), ids("ct-02"))
        assertEquals(listOf("p2"), ids("trắng"))
    }

    @Test
    fun `blank query returns nothing and limit applies`() {
        assertTrue(ids("   ").isEmpty())
        assertEquals(1, ids("dây", limit = 1).size)
    }

    @Test
    fun `normalize keeps diacritics and collapses spaces`() {
        assertEquals("dây điện 2.5", NameNormalizer.normalize("  DÂY   điện 2.5 "))
    }
}
