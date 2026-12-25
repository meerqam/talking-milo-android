package com.talkingmilo.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.talkingmilo.app.domain.Accessory
import com.talkingmilo.app.domain.GameState
import com.talkingmilo.app.domain.ListenMode
import com.talkingmilo.app.domain.RoomTheme
import com.talkingmilo.app.domain.Settings
import com.talkingmilo.app.domain.VoiceFilter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
fun WardrobeSheet(
    game: GameState,
    onAccessory: (Accessory) -> Unit,
    onTheme: (RoomTheme) -> Unit,
    onDismiss: () -> Unit,
) = Sheet("Wardrobe  •  🪙 ${game.coins}", onDismiss) {
    for (item in Accessory.entries) {
        val owned = item in game.owned
        ShopRow(
            label = item.label,
            action = when {
                item in game.equipped -> "Take off"
                owned -> "Wear"
                else -> "Buy 🪙 ${item.price}"
            },
            enabled = owned || game.coins >= item.price,
        ) { onAccessory(item) }
    }
    Text("Rooms", style = MaterialTheme.typography.titleMedium)
    for (theme in RoomTheme.entries) {
        val owned = theme in game.ownedThemes
        ShopRow(
            label = theme.label,
            action = when {
                game.theme == theme -> "In use"
                owned -> "Use"
                else -> "Buy 🪙 ${theme.price}"
            },
            enabled = game.theme != theme && (owned || game.coins >= theme.price),
        ) { onTheme(theme) }
    }
}

@Composable
private fun ShopRow(label: String, action: String, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Button(onClick = onClick, enabled = enabled) { Text(action) }
    }
}

@Composable
fun SettingsSheet(
    settings: Settings,
    onChange: ((Settings) -> Settings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) = Sheet("Settings & privacy", onDismiss) {
    var confirmReset by remember { mutableStateOf(false) }
    var pitch by remember(settings.pitch) { mutableFloatStateOf(settings.pitch) }

    Text("Voice", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (filter in VoiceFilter.entries) {
            FilterChip(
                selected = settings.filter == filter,
                onClick = { onChange { it.copy(filter = filter) } },
                label = { Text(filter.label) },
            )
        }
    }
    Text("Pitch ×${String.format(Locale.US, "%.2f", settings.filter.basePitch * pitch)}")
    Slider(
        value = pitch,
        onValueChange = { pitch = it },
        onValueChangeFinished = { onChange { it.copy(pitch = pitch) } },
        valueRange = 0.85f..1.15f,
    )
    ToggleRow("Push-to-Talk (for noisy rooms)", settings.listenMode == ListenMode.PUSH_TO_TALK) { on ->
        onChange { it.copy(listenMode = if (on) ListenMode.PUSH_TO_TALK else ListenMode.AMBIENT) }
    }
    ToggleRow("Mute sound effects", !settings.sfxEnabled) { muted ->
        onChange { it.copy(sfxEnabled = !muted) }
    }
    Text(
        "Privacy: microphone audio is processed temporarily in memory on this phone. " +
            "It is never saved to storage or sent anywhere. This app has no internet permission.",
        style = MaterialTheme.typography.bodySmall,
    )
    OutlinedButton(onClick = { confirmReset = true }) { Text("Reset pet progress") }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset Milo?") },
            text = { Text("Stats, coins and everything in the wardrobe will be lost.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onReset()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
