/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package me.kavishdevar.librepods

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import me.kavishdevar.librepods.bluetooth.AACPManager
import me.kavishdevar.librepods.data.AirPodsNotifications
import me.kavishdevar.librepods.data.Battery
import me.kavishdevar.librepods.data.BatteryComponent
import me.kavishdevar.librepods.data.BatteryStatus
import me.kavishdevar.librepods.data.NoiseControlMode
import me.kavishdevar.librepods.presentation.components.OneUICardRadius
import me.kavishdevar.librepods.presentation.components.OneUIDivider
import me.kavishdevar.librepods.presentation.components.OneUINoiseControl
import me.kavishdevar.librepods.presentation.components.OneUISlider
import me.kavishdevar.librepods.presentation.components.OneUISwitch
import me.kavishdevar.librepods.services.AirPodsService

// Quick settings tile panel in One UI style: a bottom card like Samsung's media output panel,
// replacing the iOS Control Center imitation when the One UI design is selected.
@Composable
fun OneUIQuickPanel(service: AirPodsService, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sharedPreferences = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    var volume by remember { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var listeningMode by remember { mutableStateOf(service.getANC()) }
    var conversationAwareness by remember {
        mutableStateOf(
            service.aacpManager.getControlCommandStatus(
                AACPManager.Companion.ControlCommandIdentifiers.CONVERSATION_DETECT_CONFIG
            )?.value?.getOrNull(0)?.let { it == 0x01.toByte() }
                ?: sharedPreferences.getBoolean("conversational_awareness", true)
        )
    }
    var battery by remember { mutableStateOf(service.getBattery()) }
    val showOff = remember {
        service.aacpManager.getControlCommandStatus(AACPManager.Companion.ControlCommandIdentifiers.ALLOW_OFF_OPTION)
            ?.value?.getOrNull(0)?.let { it == 0x01.toByte() }
            ?: sharedPreferences.getBoolean("off_listening_mode", true)
    }
    val name = remember { sharedPreferences.getString("name", "AirPods") ?: "AirPods" }

    val isDark = isSystemInDarkTheme()
    val sheetColor = if (isDark) Color(0xFF1C1C1C) else MaterialTheme.colorScheme.surfaceContainer
    val cardColor = if (isDark) Color(0xFF2C2C2C) else MaterialTheme.colorScheme.surface

    DisposableEffect(service) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    AirPodsNotifications.ANC_DATA -> listeningMode = intent.getIntExtra("data", listeningMode)
                    AirPodsNotifications.BATTERY_DATA -> {
                        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableArrayListExtra("data", Battery::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableArrayListExtra("data")
                        }
                        if (!list.isNullOrEmpty()) battery = list
                    }
                    "android.media.VOLUME_CHANGED_ACTION" ->
                        volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                }
            }
        }
        val internal = IntentFilter().apply {
            addAction(AirPodsNotifications.ANC_DATA)
            addAction(AirPodsNotifications.BATTERY_DATA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, internal, Context.RECEIVER_NOT_EXPORTED)
            context.registerReceiver(receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, internal)
            context.registerReceiver(receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"))
        }
        service.sendBatteryBroadcast()
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Slide in on open; slide out before the activity finishes
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    LaunchedEffect(Unit) {
        snapshotFlow { visible.isIdle && !visible.targetState }.first { it }
        onDismiss()
    }
    val dismiss = { visible.targetState = false }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = slideInVertically(tween(300)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220))
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .fillMaxWidth()
                    .background(sheetColor, RoundedCornerShape(32.dp))
                    // Swallow taps so they don't reach the dismissing background
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .verticalScroll(rememberScrollState()) // short windows: Done and More settings stay reachable
            ) {
                // Header: device and battery
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val budsRes = service.airpodsInstance?.model?.budsRes ?: R.drawable.airpods_pro_2_buds
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(cardColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(painterResource(budsRes), contentDescription = null, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = batterySummary(battery),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Volume
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardColor, RoundedCornerShape(OneUICardRadius))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.airpods),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    OneUISlider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0) }
                        },
                        valueRange = 0f..maxVolume.toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(4.dp))

                val options = buildList {
                    if (showOff) add(Triple(NoiseControlMode.OFF, R.string.off, R.drawable.noise_cancellation))
                    add(Triple(NoiseControlMode.TRANSPARENCY, R.string.transparency, R.drawable.transparency))
                    add(Triple(NoiseControlMode.ADAPTIVE, R.string.adaptive, R.drawable.adaptive))
                    add(Triple(NoiseControlMode.NOISE_CANCELLATION, R.string.noise_cancellation, R.drawable.noise_cancellation))
                }
                OneUINoiseControl(
                    options = options,
                    selectedMode = NoiseControlMode.entries[(listeningMode - 1).coerceIn(0, NoiseControlMode.entries.lastIndex)],
                    onSelect = { mode ->
                        service.aacpManager.sendControlCommand(
                            identifier = AACPManager.Companion.ControlCommandIdentifiers.LISTENING_MODE.value,
                            value = mode.ordinal + 1
                        )
                        listeningMode = mode.ordinal + 1
                    },
                    containerColor = cardColor,
                    idleButtonColor = if (isDark) Color(0xFF3D3D3D) else MaterialTheme.colorScheme.secondaryContainer
                )

                Spacer(Modifier.height(12.dp))

                // Conversation awareness, then a link to the full settings
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardColor, RoundedCornerShape(OneUICardRadius))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = conversationAwareness, role = Role.Switch) { enabled ->
                                service.aacpManager.sendControlCommand(
                                    identifier = AACPManager.Companion.ControlCommandIdentifiers.CONVERSATION_DETECT_CONFIG.value,
                                    value = enabled
                                )
                                conversationAwareness = enabled
                            }
                            .heightIn(min = 62.dp)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.conversational_awareness),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        OneUISwitch(checked = conversationAwareness, onCheckedChange = null)
                    }
                    OneUIDivider()
                    Text(
                        text = stringResource(R.string.quick_panel_more_settings),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                context.startActivity(
                                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                                dismiss()
                            }
                            .heightIn(min = 62.dp)
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = dismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    elevation = null
                ) {
                    Text(stringResource(R.string.popup_done), style = MaterialTheme.typography.labelMediumEmphasized)
                }
            }
        }
    }
}

@Composable
private fun batterySummary(list: List<Battery>): String {
    fun level(component: Int) = list.find {
        it.component == component && it.status != BatteryStatus.DISCONNECTED && it.level > 0
    }?.level
    val parts = listOfNotNull(
        level(BatteryComponent.LEFT)?.let { "${stringResource(R.string.left)} $it%" },
        level(BatteryComponent.RIGHT)?.let { "${stringResource(R.string.right)} $it%" },
        level(BatteryComponent.CASE)?.let { "${stringResource(R.string.popup_case)} $it%" }
    )
    return if (parts.isEmpty()) stringResource(R.string.island_connected_text) else parts.joinToString(" · ")
}
