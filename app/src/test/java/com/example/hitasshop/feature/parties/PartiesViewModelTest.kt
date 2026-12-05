package com.example.hitasshop.feature.parties

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class PartiesViewModelTest {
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
    fun `lists only people with a balance, biggest debt first, with totals`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Customer("c1", "A", balance = 100_000))
            it.upsert(Customer("c2", "B", balance = 300_000))
            it.upsert(Customer("c3", "C", balance = 0))
            it.upsert(Supplier("s1", "S", balance = 50_000))
        }
        val vm = PartiesViewModel(s, s)
        assertEquals(listOf("c2", "c1"), vm.customersOwing.first { it.isNotEmpty() }.map { it.id })
        assertEquals(400_000L, vm.totalReceivable.first { it > 0 })
        assertEquals(50_000L, vm.totalPayable.first { it > 0 })
    }

    @Test
    fun `partial payment and over payment`() = runTest {
        val s = InMemoryStore().also { it.upsert(Customer("c1", "A", balance = 100_000)) }
        val vm = PartyDetailViewModel(PartyType.CUSTOMER, "c1", s, Clock.systemUTC())
        assertEquals(LedgerResult.Ok(60_000), vm.pay("40000", "đợt 1"))
        assertEquals(LedgerResult.ExceedsBalance, vm.pay("70000", ""))
        assertEquals(LedgerResult.NonPositive, vm.pay("abc", ""))
    }
}
