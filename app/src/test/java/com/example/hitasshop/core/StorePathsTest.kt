package com.example.hitasshop.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StorePathsTest {
    @Test
    fun `paths live under the store`() {
        val p = StorePaths("family")
        assertEquals("stores/family/products", p.products)
        assertEquals("stores/family/members", p.members)
    }
}
