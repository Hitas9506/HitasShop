package com.example.hitasshop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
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
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("Đã đăng nhập HitasShop")
                            Button(onClick = authVm::signOut, modifier = Modifier.padding(top = 16.dp)) {
                                Text("Đăng xuất")
                            }
                        }
                    } else {
                        LoginScreen(state = authState, onSignIn = authVm::signIn)
                    }
                }
            }
        }
    }
}
