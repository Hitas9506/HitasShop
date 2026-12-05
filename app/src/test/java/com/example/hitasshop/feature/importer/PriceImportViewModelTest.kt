package com.example.hitasshop.feature.importer

import com.example.hitasshop.data.excel.XlsxFixture
import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.model.ColumnMapping
import com.example.hitasshop.domain.model.Cost
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream

@OptIn(ExperimentalCoroutinesApi::class)
class PriceImportViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `nothing changes until apply and apply updates only approved rows`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(supplierCodes = mapOf("s1" to "D25")))
            it.upsert(Supplier("s1", "Cadivi"))
        }
        val vm = PriceImportViewModel(s, s)
        vm.load("s1", ByteArrayInputStream(XlsxFixture.build(listOf(listOf("D25", "Dây", 220000)))))
        vm.setMapping(ColumnMapping(0, 0, 1, 2, null))
        assertEquals(Cost("roll", 200_000), s.get("p1")!!.currentCost)
        vm.toggle("p1", true)
        vm.apply()
        assertEquals(Cost("roll", 220_000), s.get("p1")!!.currentCost)
        assertNotNull(s.getSupplier("s1")!!.importMapping)
    }
}
