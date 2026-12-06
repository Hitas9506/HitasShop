package com.example.hitasshop.feature.assistant

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.assistant.SourceRef
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceCardMapperTest {
    @Test
    fun `party card shows balance and missing record gives null`() = runTest {
        val s = InMemoryStore().also { it.upsert(Customer("c1", "Anh Ba", balance = 300_000)) }
        val m = SourceCardMapper(s, s, s)
        assertEquals(
            SourceCard("Anh Ba", "Còn nợ: 300.000đ"),
            m.map(SourceRef.PartyRef(PartyType.CUSTOMER, "c1")),
        )
        assertNull(m.map(SourceRef.ProductRef("zzz")))
    }
}
