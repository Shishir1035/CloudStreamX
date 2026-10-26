package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun ProviderPicker(providers: List<String>, selected: String?, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = providers.isNotEmpty()) { Text(selected ?: "No providers installed") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            providers.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onSelect(name) }) }
        }
    }
}
