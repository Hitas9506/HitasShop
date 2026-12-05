package com.example.hitasshop.feature.purchase

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class PurchaseViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun setup() = InMemoryStore().also {
        runBlocking {
            it.upsert(Fixtures.wire(0, 0).copy(currentCost = null))
            it.upsert(Supplier("s1", "Cadivi"))
        }
    }

    private fun vm(s: InMemoryStore) = PurchaseViewModel(
        products = s,
        suppliers = s,
        purchases = s,
        clock = Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC),
        random = Random(1),
    )

    @Test
    fun `bad quantity text is rejected and no line is added`() = runTest {
        val v = vm(setup())
        v.selectSupplier("s1")
        v.addLine("p1", "m", "0,005", "25000")
        assertTrue(v.state.value.lines.isEmpty())
        assertNotNull(v.state.value.error)
    }

    @Test
    fun `submit commits stock cost and supplier debt`() = runTest {
        val s = setup()
        val v = vm(s)
        v.selectSupplier("s1")
        v.addLine("p1", "roll", "1", "200000")
        v.setPaid("150000")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1000L, s.get("p1")!!.stockBase)
        assertEquals(50_000L, s.getSupplier("s1")!!.balance)
    }
}
