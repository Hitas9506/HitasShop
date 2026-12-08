package com.example.hitasshop.feature.assistant

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
fun AssistantFab(
    visible: Boolean,
    onClick: () -> Unit,
) {
    if (!visible) return
    FloatingActionButton(
        onClick = onClick,
        modifier = Modifier.testTag("assistant_fab").size(56.dp),
    ) {
        Icon(Icons.Default.Person, contentDescription = "Chatbot")
    }
}
