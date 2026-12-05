package com.example.hitasshop.feature.dashboard

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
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
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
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
    fun `negative stock products need review`() = runTest {
        val s = InMemoryStore().also { it.upsert(Fixtures.wire(stockBase = -50, stockValue = 0)) }
        val vm = DashboardViewModel(s, s, Clock.systemUTC(), ZoneOffset.UTC)
        assertEquals(listOf("p1"), vm.needsReview.first { it.isNotEmpty() }.map { it.id })
    }
}
