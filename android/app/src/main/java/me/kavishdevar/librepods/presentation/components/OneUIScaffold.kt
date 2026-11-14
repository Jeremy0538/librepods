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

package me.kavishdevar.librepods.presentation.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private val OneUIToolbarHeight = 56.dp

// One UI's expanded app bar: a large centred title that collapses into the toolbar as content scrolls
@Composable
fun OneUIScaffold(
    modifier: Modifier = Modifier,
    visible: Boolean,
    title: String,
    showBackButton: Boolean,
    onNavigateBack: () -> Unit,
    actionButtons: List<@Composable (backdrop: LayerBackdrop) -> Unit>,
    snackbarHostState: SnackbarHostState,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val expandedTitleHeight = (screenHeight * 0.3f - OneUIToolbarHeight).coerceAtLeast(0.dp)
    val maxCollapse = with(density) { expandedTitleHeight.toPx() }

    // 0 = fully expanded, maxCollapse = collapsed into the toolbar. Kept per screen (keyed by title) so
    // returning to a scrolled screen doesn't re-expand the header over content that stays scrolled.
    val collapseByTitle = remember { mutableStateMapOf<String, Float>() }
    val titleStack = remember { mutableListOf<String>() }
    // Back navigation forgets the screens above; a screen opened again later starts expanded.
    // Runs after composition: a title not seen before has no entry yet, so it reads as expanded anyway.
    LaunchedEffect(title) {
        val position = titleStack.indexOf(title)
        if (position >= 0) {
            titleStack.subList(position + 1, titleStack.size).onEach { collapseByTitle.remove(it) }.clear()
        } else {
            titleStack.add(title)
        }
    }
    fun collapse() = collapseByTitle[title] ?: 0f
    fun setCollapse(value: Float) { collapseByTitle[title] = value }

    val connection = remember(maxCollapse, title) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f) return Offset.Zero
                val new = (collapse() - available.y).coerceAtMost(maxCollapse)
                val consumed = new - collapse()
                setCollapse(new)
                return Offset(0f, -consumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f) return Offset.Zero
                val new = (collapse() - available.y).coerceAtLeast(0f)
                val used = collapse() - new
                setCollapse(new)
                return Offset(0f, used)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (collapse() > 0f && collapse() < maxCollapse) {
                    val target = if (collapse() > maxCollapse / 2) maxCollapse else 0f
                    animate(collapse(), target, animationSpec = tween(200)) { value, _ -> setCollapse(value) }
                }
                return Velocity.Zero
            }
        }
    }

    val fraction = if (maxCollapse > 0f) collapse() / maxCollapse else 1f
    val backdrop = rememberLayerBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (visible) Modifier.nestedScroll(connection) else Modifier)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (visible) {
                Spacer(modifier = Modifier.height(statusBarHeight))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(expandedTitleHeight - with(density) { collapse().toDp() })
                        .alpha((1f - fraction * 1.6f).coerceIn(0f, 1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(OneUIToolbarHeight)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                            .alpha(((fraction - 0.6f) / 0.4f).coerceIn(0f, 1f))
                    )
                    actionButtons.forEach { actionButton ->
                        actionButton(backdrop)
                    }
                }
            }
            Box(
                modifier = modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                content()
            }
        }
        SnackbarHost(
            snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }
}
