package com.example.hitasshop.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.components.HitasPrimaryButton
import com.example.hitasshop.ui.theme.HitasColors

private const val QUICK_EMAIL = "tathai64@gmail.com"
private const val QUICK_PASSWORD = "@Thai@090506@"

@Composable
fun LoginScreen(
    state: AuthState,
    onSignIn: (email: String, password: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(HitasColors.Background).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text("HitasShop", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(4.dp))
        Text("Quản lý bán hàng điện nước", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
        Spacer(Modifier.height(24.dp))
        Text("Ứng dụng dùng một tài khoản cửa hàng chung.", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
        Spacer(Modifier.height(16.dp))
        if (state is AuthState.Error) {
            Text(state.message, style = MaterialTheme.typography.bodySmall, color = HitasColors.Accent)
            Spacer(Modifier.height(12.dp))
        }
        if (state is AuthState.Loading) {
            CircularProgressIndicator(color = HitasColors.Accent, modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            HitasPrimaryButton(
                text = "Đăng nhập nhanh",
                onClick = { onSignIn(QUICK_EMAIL, QUICK_PASSWORD) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
