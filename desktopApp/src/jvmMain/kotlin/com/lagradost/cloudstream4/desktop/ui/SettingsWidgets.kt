package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.PrefKey
import com.lagradost.cloudstream4.desktop.Prefs

/** Section header inside a settings page. */
@Composable
fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        content()
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String?, onClick: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        trailing()
    }
}

@Composable
fun SwitchSetting(prefs: Prefs, key: PrefKey<Boolean>, title: String, subtitle: String? = null) {
    val on = prefs[key]
    SettingRow(title, subtitle, { prefs[key] = !on }) { Switch(on, { prefs[key] = it }) }
}

/** Pick one of [options] (value to label); the current label is shown as the subtitle. */
@Composable
fun <T : Any> ChoiceSetting(prefs: Prefs, key: PrefKey<T>, title: String, options: List<Pair<T, String>>, subtitle: String? = null) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == prefs[key] }?.second ?: prefs[key].toString()
    Box {
        SettingRow(title, listOfNotNull(subtitle, current).joinToString("\n"), { open = true })
        DropdownMenu(open, { open = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(text = { Text(label, fontWeight = if (value == prefs[key]) FontWeight.Bold else null) }, onClick = { open = false; prefs[key] = value })
            }
        }
    }
}

@Composable
fun SliderSetting(prefs: Prefs, key: PrefKey<Float>, title: String, range: ClosedFloatingPointRange<Float>, steps: Int, subtitle: String? = null, format: (Float) -> String = { "%.1f".format(it) }) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(format(prefs[key]), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Slider(prefs[key].coerceIn(range), { prefs[key] = it }, Modifier.widthIn(max = 480.dp), valueRange = range, steps = steps)
    }
}

@Composable
fun TextSetting(prefs: Prefs, key: PrefKey<String>, title: String, subtitle: String? = null, placeholder: String = "") {
    var text by remember(prefs[key]) { mutableStateOf(prefs[key]) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        OutlinedTextField(text, { text = it; prefs[key] = it }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, placeholder = { Text(placeholder) })
    }
}

@Composable
fun ActionSetting(title: String, subtitle: String? = null, onClick: () -> Unit) = SettingRow(title, subtitle, onClick)

@Composable
fun InfoSetting(text: String) =
    Text(text, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun IntSliderSetting(prefs: Prefs, key: PrefKey<Int>, title: String, range: IntRange, subtitle: String? = null, format: (Int) -> String = { "$it" }) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(format(prefs[key]), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Slider(prefs[key].toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()), { prefs[key] = it.toInt() }, Modifier.widthIn(max = 480.dp), valueRange = range.first.toFloat()..range.last.toFloat())
    }
}
