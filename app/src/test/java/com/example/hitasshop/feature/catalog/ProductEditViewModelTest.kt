package com.example.hitasshop.feature.catalog

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProductEditViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(store: InMemoryStore = InMemoryStore()) = ProductEditViewModel(store, null) to store

    @Test
    fun `saves a roll and metre product`() = runTest {
        val (vm, store) = vm()
        vm.setName("Dây điện 2.5")
        vm.setCategory("Đồ điện")
        vm.addUnit("cm", 1)
        vm.addUnit("m", 100)
        vm.addUnit("cuộn", 1000)
        vm.setPurchaseUnit(vm.state.value.units.first { it.name == "cuộn" }.id)
        val r = vm.save() as SaveResult.Saved
        assertEquals(3, store.get(r.id)!!.units.size)
    }

    @Test
    fun `rejects duplicate unit names and missing base unit`() = runTest {
        val (vm, _) = vm()
        vm.setName("X")
        vm.addUnit("m", 100)
        assertTrue(vm.save() is SaveResult.Invalid)
        vm.addUnit("cm", 1)
        vm.addUnit("M", 50)
        assertTrue(vm.save() is SaveResult.Invalid)
    }

    @Test
    fun `editing keeps stock fields`() = runTest {
        val store = InMemoryStore().also { it.upsert(Fixtures.wire()) }
        val vm = ProductEditViewModel(store, "p1")
        vm.setName("Dây điện 2.5 mm")
        vm.save()
        assertEquals(2500L, store.get("p1")!!.stockBase)
    }
}
