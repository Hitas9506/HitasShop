package com.example.hitasshop.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val scale = remember { Animatable(0.72f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f)
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        delay(700)
        onTimeout()
    }
    Column(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(HitasColors.Background, HitasColors.Surface))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(modifier = Modifier.scale(scale.value).alpha(alpha.value), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("HitasShop", style = MaterialTheme.typography.displaySmall, color = HitasColors.Accent)
            Spacer(Modifier.height(8.dp))
            Text("Quản lý bán hàng điện nước", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
        }
    }
}
