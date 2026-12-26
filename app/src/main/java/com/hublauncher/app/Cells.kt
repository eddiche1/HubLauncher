@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.hublauncher.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** Soft shadow so white labels stay readable on any wallpaper. */
val LabelShadow = TextStyle(
    shadow = Shadow(color = Color(0xCC000000), offset = Offset(0f, 2f), blurRadius = 6f),
)

/**
 * THE ANIMATION. Wraps one icon (or the clock block).
 * When [active] becomes true (page shown) or [replayTick] changes, the content starts hidden
 * and above its place, waits [delayMs] (rows get a longer delay = cascade), then drops down.
 *  - style 0: spring with bounce
 *  - style 1: soft ease-out fade
 * When the page is [away] (fully left) it is reset to hidden, ready for the next drop.
 */
@Composable
fun DropIn(
    enabled: Boolean,
    style: Int,
    delayMs: Int,
    active: Boolean,
    away: Boolean,
    replayTick: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (enabled) 0f else 1f) }

    LaunchedEffect(active, replayTick, enabled, style) {
        if (!enabled) {
            progress.snapTo(1f)
        } else if (active) {
            progress.snapTo(0f)
            delay(delayMs.toLong())
            if (style == 0) {
                progress.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                )
            } else {
                progress.animateTo(1f, tween(durationMillis = 450, easing = FastOutSlowInEasing))
            }
        }
    }
    LaunchedEffect(away, enabled) {
        if (away && enabled) progress.snapTo(0f)
    }

    val dropPx = with(LocalDensity.current) { 60.dp.toPx() }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = -(1f - p) * dropPx
            val s = 0.7f + 0.3f * p
            scaleX = s
            scaleY = s
        },
    ) {
        content()
    }
}

@Composable
fun AppCell(
    label: String,
    icon: ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(54.dp))
        } else {
            Spacer(Modifier.size(54.dp))
        }
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = LabelShadow,
            )
        }
    }
}

@Composable
fun FolderTile(
    name: String,
    keys: List<String>,
    icons: Map<String, ImageBitmap>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Color(0x77101012))
                .padding(5.dp),
        ) {
            val firstFour = keys.take(4)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (r in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (c in 0 until 2) {
                            val k = firstFour.getOrNull(r * 2 + c)
                            val ic = if (k != null) icons[k] else null
                            if (ic != null) {
                                Image(bitmap = ic, contentDescription = null, modifier = Modifier.size(20.dp))
                            } else {
                                Spacer(Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            color = Color.White,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = LabelShadow,
        )
    }
}

/** Popup that opens when a folder is tapped. The icons fall in with the same animation. */
@Composable
fun FolderDialog(
    folder: FolderItem,
    apps: Map<String, AppEntry>,
    icons: Map<String, ImageBitmap>,
    settings: LauncherSettings,
    onLaunch: (AppEntry) -> Unit,
    onLong: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xF01A1B1F))
                    // swallow taps so touching the panel does not close it
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(16.dp),
            ) {
                Text(
                    text = folder.name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(COLS),
                    modifier = Modifier.heightIn(max = 440.dp),
                ) {
                    itemsIndexed(folder.keys) { index, key ->
                        val app = apps[key]
                        if (app != null) {
                            val d = settings.rowDelayMs
                            DropIn(
                                enabled = settings.animEnabled,
                                style = settings.style,
                                delayMs = (index / COLS) * d + (index % COLS) * d / 3,
                                active = true,
                                away = false,
                                replayTick = 0,
                                modifier = Modifier.height(88.dp),
                            ) {
                                AppCell(
                                    label = app.label,
                                    icon = icons[key],
                                    onClick = { onLaunch(app) },
                                    onLongClick = { onLong(app) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Small popup with a title and a list of actions (info, uninstall, move...). */
@Composable
fun MenuDialog(
    title: String,
    options: List<Pair<String, () -> Unit>>,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1E1F24))
                    .padding(vertical = 12.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                for ((label, action) in options) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                action()
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}
