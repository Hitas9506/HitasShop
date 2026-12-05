package com.example.hitasshop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.hitasshop.feature.StoreNavigation
import com.example.hitasshop.feature.auth.AuthState
import com.example.hitasshop.feature.auth.AuthViewModel
import com.example.hitasshop.feature.auth.LoginScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val authVm: AuthViewModel = hiltViewModel()
                    val authState by authVm.state.collectAsState()
                    if (authState is AuthState.SignedIn) {
                        StoreNavigation()
                    } else {
                        LoginScreen(state = authState, onSignIn = authVm::signIn)
                    }
                }
            }
        }
    }
}
