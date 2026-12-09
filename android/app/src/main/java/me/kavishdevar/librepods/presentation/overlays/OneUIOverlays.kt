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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package me.kavishdevar.librepods.presentation.overlays

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.MainActivity
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.data.AirPodsNotifications
import me.kavishdevar.librepods.data.Battery
import me.kavishdevar.librepods.data.BatteryComponent
import me.kavishdevar.librepods.data.BatteryStatus
import me.kavishdevar.librepods.presentation.theme.DesignSystem
import me.kavishdevar.librepods.presentation.theme.LibrePodsTheme
import me.kavishdevar.librepods.services.ServiceManager
import kotlin.math.abs
import kotlin.math.roundToInt

// The lid-open sheet and the connection island, drawn as One UI cards instead of iOS imitations.
// Both are plain Compose overlays without window resizing, video playback or custom stretch physics.

/** What the service needs from the bottom sheet popup, whichever design draws it. */
interface ConnectionPopup {
    fun open(name: String, batteryNotification: AirPodsNotifications.BatteryNotification)
    fun close()
}

/** What the service needs from the connection island, whichever design draws it. */
interface IslandPopup {
    val isVisible: Boolean
    fun show(
        name: String,
        batteryPercentage: Int,
        context: Context,
        type: IslandType = IslandType.CONNECTED,
        reversed: Boolean = false,
        otherDeviceName: String? = null
    )
    fun close()
}

/** A ComposeView outside an activity needs its own lifecycle and saved-state owners. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    fun attach(view: ComposeView) {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * Shared plumbing: one overlay window holding a ComposeView whose content animates in and out,
 * plus live battery updates from the service.
 */
private abstract class OneUIOverlay(protected val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoClose = Runnable { close() }
    protected val visibleState = MutableTransitionState(false)
    protected val battery: MutableState<List<Battery>> = mutableStateOf(emptyList())

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AirPodsNotifications.BATTERY_DATA) return
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra("data", Battery::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra("data")
            }
            if (!list.isNullOrEmpty()) battery.value = list
        }
    }

    val attached: Boolean get() = view != null

    protected abstract val layoutParams: WindowManager.LayoutParams
    protected abstract val autoCloseMillis: Long

    @Composable
    protected abstract fun Content()

    protected open fun onRemoved() {}

    @SuppressLint("ClickableViewAccessibility", "UnspecifiedRegisterReceiverFlag")
    protected fun attach() {
        if (view != null) return
        val overlayOwner = OverlayOwner()
        val composeView = ComposeView(context).apply {
            overlayOwner.attach(this)
            setContent {
                LibrePodsTheme(designSystem = DesignSystem.OneUI) {
                    this@OneUIOverlay.Content()
                }
                // Remove the window only once the exit animation has finished
                LaunchedEffect(Unit) {
                    snapshotFlow { visibleState.isIdle && !visibleState.currentState && !visibleState.targetState }
                        .first { it }
                    remove()
                }
            }
            // FLAG_WATCH_OUTSIDE_TOUCH delivers taps elsewhere on screen as ACTION_OUTSIDE
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) close()
                false
            }
        }
        try {
            windowManager.addView(composeView, layoutParams)
        } catch (e: Exception) {
            Log.e("OneUIOverlay", "Could not add overlay: ${e.message}")
            overlayOwner.destroy()
            onRemoved()
            return
        }
        view = composeView
        owner = overlayOwner
        visibleState.targetState = true

        val filter = IntentFilter(AirPodsNotifications.BATTERY_DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(batteryReceiver, filter)
        }
        ServiceManager.getService()?.sendBatteryBroadcast()
        restartAutoClose()
    }

    protected fun restartAutoClose() {
        handler.removeCallbacks(autoClose)
        handler.postDelayed(autoClose, autoCloseMillis)
    }

    protected fun pauseAutoClose() {
        handler.removeCallbacks(autoClose)
    }

    open fun close() {
        handler.removeCallbacks(autoClose)
        if (view == null) return
        visibleState.targetState = false
    }

    private fun remove() {
        val composeView = view ?: return
        view = null
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        try {
            windowManager.removeView(composeView)
        } catch (e: Exception) {
            Log.e("OneUIOverlay", "Could not remove overlay: ${e.message}")
        }
        owner?.destroy()
        owner = null
        onRemoved()
    }
}

// The sheet is modal-ish (dimmed, closes on outside taps); the heads-up card leaves the rest of the screen alone
private fun overlayParams(gravity: Int, dim: Boolean) = WindowManager.LayoutParams(
    WindowManager.LayoutParams.MATCH_PARENT,
    WindowManager.LayoutParams.WRAP_CONTENT,
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        (if (dim) WindowManager.LayoutParams.FLAG_DIM_BEHIND or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else 0),
    PixelFormat.TRANSLUCENT
).apply {
    this.gravity = gravity
    dimAmount = 0.25f
    windowAnimations = 0
    title = "LibrePods"
}

private fun List<Battery>.level(component: Int): Battery? =
    find { it.component == component && it.status != BatteryStatus.DISCONNECTED && it.level > 0 }

private fun budsAndCaseImages(): Pair<Int, Int> {
    val model = ServiceManager.getService()?.airpodsInstance?.model
    return (model?.budsRes ?: R.drawable.airpods_pro_2_buds) to (model?.caseRes ?: R.drawable.airpods_pro_2_case)
}

/** Vertical drag that follows the finger and dismisses past a threshold in [dismissDirection] (+1 down, -1 up). */
@Composable
private fun Modifier.swipeToDismiss(
    dismissDirection: Int,
    onDragStart: () -> Unit,
    onDragCancel: () -> Unit,
    onDismiss: () -> Unit
): Modifier {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    return this
        .offset { IntOffset(0, offset.value.roundToInt()) }
        .draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta ->
                scope.launch {
                    val next = offset.value + delta
                    // Resist dragging the wrong way
                    offset.snapTo(if (next * dismissDirection < 0) next * 0.3f else next)
                }
            },
            onDragStarted = { onDragStart() },
            onDragStopped = { velocity ->
                if (offset.value * dismissDirection > 120f || velocity * dismissDirection > 1500f) {
                    onDismiss()
                } else {
                    offset.animateTo(0f, tween(200))
                    onDragCancel()
                }
            }
        )
}

@Composable
private fun BatteryRing(level: Int, charging: Boolean, size: Int = 44) {
    val track = MaterialTheme.colorScheme.secondaryContainer
    val color = when {
        charging -> Color(0xFF3DBF6E)
        level <= 20 -> Color(0xFFF2564B)
        else -> MaterialTheme.colorScheme.primary
    }
    Box(modifier = Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size.dp)) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * level / 100f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(
            text = "$level",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BatteryLabel(label: String, battery: Battery?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (battery != null) {
            BatteryRing(battery.level, battery.status == BatteryStatus.CHARGING)
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Galaxy Buds style connection sheet: a floating card with buds, case and battery levels. */
class OneUIPopupWindow(
    context: Context,
    private val onCloseCallback: () -> Unit = {}
) : ConnectionPopup {
    private val overlay = object : OneUIOverlay(context) {
        var name = mutableStateOf("AirPods")

        override val layoutParams = overlayParams(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, dim = true)
        override val autoCloseMillis = 12_000L

        fun show() = attach()

        fun setBattery(list: List<Battery>) {
            battery.value = list
        }

        override fun onRemoved() = onCloseCallback()

        @Composable
        override fun Content() {
            val (budsRes, caseRes) = remember { budsAndCaseImages() }
            AnimatedVisibility(
                visibleState = visibleState,
                enter = slideInVertically(tween(350)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250))
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .swipeToDismiss(
                            dismissDirection = 1,
                            onDragStart = ::pauseAutoClose,
                            onDragCancel = ::restartAutoClose,
                            onDismiss = ::close
                        )
                        .shadow(8.dp, RoundedCornerShape(32.dp))
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(32.dp))
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = name.value,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.island_connected_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(budsRes),
                            contentDescription = null,
                            modifier = Modifier.size(130.dp)
                        )
                        Image(
                            painter = painterResource(caseRes),
                            contentDescription = null,
                            modifier = Modifier.size(120.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    val list = battery.value
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        BatteryLabel(stringResource(R.string.left), list.level(BatteryComponent.LEFT))
                        BatteryLabel(stringResource(R.string.right), list.level(BatteryComponent.RIGHT))
                        BatteryLabel(stringResource(R.string.popup_case), list.level(BatteryComponent.CASE))
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = ::close,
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
                        Text(
                            text = stringResource(R.string.popup_done),
                            style = MaterialTheme.typography.labelMediumEmphasized
                        )
                    }
                }
            }
        }
    }

    override fun open(name: String, batteryNotification: AirPodsNotifications.BatteryNotification) {
        if (overlay.attached) return
        overlay.name.value = name
        overlay.show()
        // Fill in what we already know; the service's broadcast refreshes it
        batteryNotification.getBattery().takeIf { it.isNotEmpty() }?.let { overlay.setBattery(it) }
    }

    override fun close() = overlay.close()
}

/** Heads-up style card under the status bar, used instead of the iOS Dynamic Island imitation. */
class OneUIIslandWindow(private val appContext: Context) : IslandPopup {
    private val overlay = object : OneUIOverlay(appContext) {
        val name = mutableStateOf("AirPods")
        val status = mutableStateOf("")
        val fallbackLevel = mutableStateOf(0)
        val showTakeBack = mutableStateOf(false)

        override val layoutParams = overlayParams(Gravity.TOP or Gravity.CENTER_HORIZONTAL, dim = false)
        override val autoCloseMillis = 5_000L

        fun show() = attach()

        override fun onRemoved() {
            ServiceManager.getService()?.islandOpen = false
        }

        @Composable
        override fun Content() {
            val (budsRes, _) = remember { budsAndCaseImages() }
            AnimatedVisibility(
                visibleState = visibleState,
                enter = slideInVertically(tween(300)) { -it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(220))
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .swipeToDismiss(
                            dismissDirection = -1,
                            onDragStart = ::pauseAutoClose,
                            onDragCancel = ::restartAutoClose,
                            onDismiss = ::close
                        )
                        .shadow(6.dp, RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(28.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            appContext.startActivity(
                                Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                            close()
                        }
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(budsRes),
                            contentDescription = null,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = status.value,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = name.value,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    if (showTakeBack.value) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    ServiceManager.getService()?.takeOver("reverse")
                                }
                                close()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            elevation = null
                        ) {
                            Text(stringResource(R.string.popup_use_here), style = MaterialTheme.typography.labelMediumEmphasized.copy(fontSize = 15.sp))
                        }
                    } else {
                        val list = battery.value
                        val left = list.level(BatteryComponent.LEFT)
                        val right = list.level(BatteryComponent.RIGHT)
                        val level = listOfNotNull(left?.level, right?.level).minOrNull()
                            ?: fallbackLevel.value.takeIf { it > 0 }
                        if (level != null) {
                            val charging = listOfNotNull(left, right).any { it.status == BatteryStatus.CHARGING }
                            BatteryRing(level, charging, size = 40)
                        }
                    }
                }
            }
        }
    }

    override val isVisible: Boolean get() = overlay.attached

    override fun show(
        name: String,
        batteryPercentage: Int,
        context: Context,
        type: IslandType,
        reversed: Boolean,
        otherDeviceName: String?
    ) {
        val service = ServiceManager.getService()
        if (service?.islandOpen == true) return
        service?.islandOpen = true

        overlay.name.value = name
        overlay.fallbackLevel.value = batteryPercentage
        overlay.showTakeBack.value = type == IslandType.MOVED_TO_OTHER_DEVICE && !reversed
        overlay.status.value = when (type) {
            IslandType.CONNECTED -> appContext.getString(R.string.island_connected_text)
            IslandType.TAKING_OVER -> appContext.getString(R.string.island_taking_over_text)
            IslandType.MOVED_TO_REMOTE -> appContext.getString(R.string.island_moved_to_remote_text)
            IslandType.MOVED_TO_OTHER_DEVICE ->
                if (reversed) appContext.getString(R.string.island_moved_to_other_device_reversed_text)
                else appContext.getString(R.string.island_moved_to_other_device_text, otherDeviceName ?: "")
        }
        overlay.show()
    }

    override fun close() = overlay.close()
}
