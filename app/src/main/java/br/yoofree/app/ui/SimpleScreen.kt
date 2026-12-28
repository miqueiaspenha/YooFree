package br.yoofree.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.yoofree.app.CameraViewModel
import br.yoofree.app.R
import br.yoofree.app.net.NetAddress

/** Tela em pe para quem so quer ver a camera: video e botoes grandes. */
@Composable
internal fun SimplePortraitScreen(vm: CameraViewModel, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(vm, onOpenSettings)
        VideoSurface(vm, Modifier.fillMaxWidth().weight(1f)) {}
        if (vm.connected) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton(
                    icon = Icons.Rounded.ScreenRotation,
                    label = stringResource(R.string.simple_rotate),
                    modifier = Modifier.weight(1f),
                    onClick = { vm.cycleRotation() },
                )
                SoundButton(vm, Modifier.weight(1f))
            }
            BigPtzPad(vm, Modifier.align(Alignment.CenterHorizontally))
        } else {
            val ready = NetAddress.parse(vm.host) != null
            BigButton(
                icon = if (ready) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Settings,
                label = stringResource(
                    when {
                        !ready -> R.string.simple_setup
                        vm.problem != null -> R.string.simple_retry
                        else -> R.string.simple_watch
                    }
                ),
                modifier = Modifier.fillMaxWidth(),
                highlight = true,
                onClick = { if (ready) vm.toggleConnection() else onOpenSettings() },
            )
        }
    }
}

@Composable
private fun SoundButton(vm: CameraViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val silent = vm.streaming && !vm.hasSound
    BigButton(
        icon = if (vm.audioOn && !silent) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
        label = stringResource(
            when {
                silent -> R.string.simple_no_sound
                vm.audioOn -> R.string.desc_audio_off
                else -> R.string.desc_audio_on
            }
        ),
        modifier = modifier,
        onClick = {
            // Sem som vindo da camera, o botao nao faria nada: explica.
            if (silent) Toast.makeText(context, R.string.simple_no_sound_help, Toast.LENGTH_LONG).show()
            else vm.toggleAudio()
        },
    )
}

@Composable
private fun BigPtzPad(vm: CameraViewModel, modifier: Modifier) {
    @Composable
    fun arrow(icon: ImageVector, desc: Int, command: String) = PtzHoldButton(vm, icon, desc, command, 60.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        arrow(Icons.Rounded.KeyboardArrowUp, R.string.desc_ptz_up, "UP")
        Row(horizontalArrangement = Arrangement.spacedBy(60.dp)) {
            arrow(Icons.Rounded.KeyboardArrowLeft, R.string.desc_ptz_left, "LEFT")
            arrow(Icons.Rounded.KeyboardArrowRight, R.string.desc_ptz_right, "RIGHT")
        }
        arrow(Icons.Rounded.KeyboardArrowDown, R.string.desc_ptz_down, "DOWN")
    }
}

@Composable
private fun BigButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (highlight) Accent else MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = if (highlight) OnAccent else TextHigh,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.heightIn(min = 72.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** No meio do video enquanto nao ha imagem: o que houve e o que fazer. */
@Composable
internal fun SimpleVideoMessage(vm: CameraViewModel) {
    if (vm.streaming) return
    val text = vm.problem ?: stringResource(
        when {
            vm.connected -> R.string.simple_opening
            NetAddress.parse(vm.host) == null -> R.string.simple_need_setup
            else -> R.string.simple_stopped
        }
    )
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
