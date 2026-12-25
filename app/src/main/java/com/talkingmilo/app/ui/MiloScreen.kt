package com.talkingmilo.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.talkingmilo.app.audio.VoicePhase
import com.talkingmilo.app.domain.ListenMode
import com.talkingmilo.app.domain.PetStats
import com.talkingmilo.app.viewmodel.MiloViewModel

private enum class OpenSheet { NONE, WARDROBE, SETTINGS }

private fun Context.hasMicPermission() =
    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

@Composable
fun MiloScreen(viewModel: MiloViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val phase by viewModel.voicePhase.collectAsStateWithLifecycle()
    // Read only while drawing, so lip sync does not recompose the screen.
    val mouth = viewModel.mouth.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(OpenSheet.NONE) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = LocalActivity.current

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // If Android will no longer show its dialog, the next tap opens app settings.
        denied = !granted && activity != null &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
        viewModel.onMicPermission(granted)
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume(context.hasMicPermission())
        onPauseOrDispose { viewModel.onPause() }
    }

    val game = state.game
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🪙 ${game.coins}", style = MaterialTheme.typography.titleMedium)
                Box(Modifier.weight(1f))
                TextButton(onClick = { sheet = OpenSheet.WARDROBE }) { Text("👒 Wardrobe") }
                TextButton(onClick = { sheet = OpenSheet.SETTINGS }) { Text("⚙️ Settings") }
            }
            StatBars(game.stats)
        }

        if (!state.micGranted) {
            MicBanner(denied) {
                if (denied) {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                } else {
                    permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        MiloStage(
            game = game,
            reaction = state.reaction,
            mouth = mouth,
            onTap = viewModel::onTap,
            onRub = viewModel::onRub,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )

        Text(
            text = statusText(state.micGranted, game.sleeping, game.settings.listenMode, phase),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(4.dp),
        )

        if (state.micGranted && !game.sleeping && game.settings.listenMode == ListenMode.PUSH_TO_TALK) {
            TalkButton(viewModel::onTalkPressed, viewModel::onTalkReleased)
        }

        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            CareButton("🐟", "Feed", !game.sleeping, viewModel::feed)
            CareButton("🥛", "Drink", !game.sleeping, viewModel::drink)
            CareButton("🫧", "Wash", !game.sleeping, viewModel::wash)
            CareButton(
                if (game.sleeping) "☀️" else "🌙",
                if (game.sleeping) "Wake" else "Sleep",
                true,
                viewModel::toggleSleep,
            )
        }
    }

    when (sheet) {
        OpenSheet.WARDROBE -> WardrobeSheet(
            game = game,
            onAccessory = viewModel::select,
            onTheme = viewModel::select,
            onDismiss = { sheet = OpenSheet.NONE },
        )
        OpenSheet.SETTINGS -> SettingsSheet(
            settings = game.settings,
            onChange = viewModel::updateSettings,
            onReset = viewModel::resetProgress,
            onDismiss = { sheet = OpenSheet.NONE },
        )
        OpenSheet.NONE -> Unit
    }
}

private fun statusText(mic: Boolean, sleeping: Boolean, mode: ListenMode, phase: VoicePhase) = when {
    sleeping -> "Milo is asleep. Tap him to wake him."
    !mic -> "Voice is off. Touch and care still work."
    phase == VoicePhase.ERROR -> "The microphone is unavailable right now."
    phase == VoicePhase.HEARING -> "Listening to you…"
    phase == VoicePhase.PLAYING -> "Milo is talking!"
    mode == ListenMode.PUSH_TO_TALK -> "Hold the button and talk."
    else -> "Say something!"
}

@Composable
private fun StatBars(stats: PetStats) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatBar("🍗 Hunger", stats.hunger, Modifier.weight(1f))
        StatBar("💛 Happy", stats.happiness, Modifier.weight(1f))
        StatBar("⚡ Energy", stats.energy, Modifier.weight(1f))
        StatBar("✨ Clean", stats.cleanliness, Modifier.weight(1f))
    }
}

@Composable
private fun StatBar(label: String, value: Float, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 11.sp, maxLines = 1)
        LinearProgressIndicator(
            progress = { value / 100f },
            color = if (value < 30f) Color(0xFFD64541) else MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth().height(8.dp),
        )
    }
}

@Composable
private fun MicBanner(denied: Boolean, onAllow: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Let Milo hear you so he can talk back. Audio stays in memory on this phone.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAllow) { Text(if (denied) "Open settings" else "Allow mic") }
        }
    }
}

@Composable
private fun TalkButton(onPress: () -> Unit, onRelease: () -> Unit) {
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.primary)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        press()
                        tryAwaitRelease()
                        release()
                    },
                )
            }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("🎤 Hold to talk", color = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun CareButton(icon: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(18.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 20.sp)
            Text(label, fontSize = 11.sp)
        }
    }
}
