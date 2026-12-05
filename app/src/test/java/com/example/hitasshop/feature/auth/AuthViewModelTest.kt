package com.example.hitasshop.feature.auth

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

class FakeAuthGateway(
    private val result: Result<Unit> = Result.success(Unit),
) : AuthGateway {
    var calls = 0
        private set
    private var signedIn = false

    override suspend fun signIn(email: String, password: String): Result<Unit> {
        calls++
        if (result.isSuccess) signedIn = true
        return result
    }

    override fun isSignedIn(): Boolean = signedIn

    override fun signOut() {
        signedIn = false
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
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
    fun `blank email is rejected without calling the gateway`() = runTest {
        val gw = FakeAuthGateway()
        val vm = AuthViewModel(gw)
        vm.signIn("  ", "secret")
        assertTrue(vm.state.value is AuthState.Error)
        assertEquals(0, gw.calls)
    }

    @Test
    fun `successful sign in moves to SignedIn`() = runTest {
        val vm = AuthViewModel(FakeAuthGateway())
        vm.signIn("a@b.com", "secret")
        assertEquals(AuthState.SignedIn, vm.state.value)
    }
}
