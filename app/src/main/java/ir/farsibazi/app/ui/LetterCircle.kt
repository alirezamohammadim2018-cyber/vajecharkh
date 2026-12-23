package ir.farsibazi.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import ir.farsibazi.core.CircleLayout
import ir.farsibazi.core.GameState
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LetterCircle(
    state: GameState,
    path: List<Int>,
    trail: TrailState,
    diameter: Dp,
    fontScale: Float,
    onStart: (Int) -> Unit,
    onEnter: (Int) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
) {
    val density = LocalDensity.current
    val side = with(density) { diameter.toPx() }
    val layout = remember(side, state.slotCount) {
        CircleLayout.of(side, side, state.slotCount, density.density)
    }
    var finger by remember { mutableStateOf<Offset?>(null) }
    val start by rememberUpdatedState(onStart)
    val enter by rememberUpdatedState(onEnter)
    val release by rememberUpdatedState(onRelease)
    val cancel by rememberUpdatedState(onCancel)
    val alpha by animateFloatAsState(if (trail == TrailState.FADING) 0f else 1f, tween(300), label = "trail")

    // The geometry is absolute, so the circle itself must not be mirrored by RTL.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier
                .size(diameter)
                .background(Color.White, CircleShape)
                .pointerInput(layout, state.tiles) {
                    fun tileAt(o: Offset): Int? {
                        val slot = layout.slotAt(o.x, o.y) ?: return null
                        return state.tiles.firstOrNull { it.slot == slot }?.id
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val first = tileAt(down.position) ?: return@awaitEachGesture
                        var released = false
                        try {
                            start(first)
                            finger = down.position
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                // Intermediate samples, so a fast swipe cannot jump over a letter.
                                change.historical.forEach { h -> tileAt(h.position)?.let(enter) }
                                tileAt(change.position)?.let(enter)
                                finger = change.position
                                change.consume()
                                if (!change.pressed) { released = true; break }
                            }
                        } finally {
                            finger = null
                            if (released) release() else cancel()
                        }
                    }
                }
        ) {
            val color = if (trail == TrailState.NORMAL) TrailGray else Wrong
            Canvas(Modifier.fillMaxSize()) {
                val points = path.mapNotNull { id ->
                    state.tiles.firstOrNull { it.id == id }?.let { layout.centers[it.slot] }
                }.map { Offset(it.x, it.y) }
                val all = points + listOfNotNull(finger)
                // A wrong path is also dashed, so it does not rely on colour alone.
                val dash = if (trail == TrailState.NORMAL) null
                else PathEffect.dashPathEffect(floatArrayOf(14.dp(density.density), 12.dp(density.density)))
                all.zipWithNext { a, b ->
                    drawLine(color, a, b, 10.dp(density.density), StrokeCap.Round, dash, alpha)
                }
            }
            val tileDp = with(density) { layout.tile.toDp() }
            val letterSize = with(density) {
                (layout.tile * (0.46f * fontScale).coerceIn(0.36f, 0.62f)).toSp()
            }
            state.tiles.forEach { tile ->
                val c = layout.centers[tile.slot]
                val selected = tile.id in path
                val ring = if (selected && trail != TrailState.NORMAL) Wrong else Teal
                Box(
                    Modifier
                        .absoluteOffset { androidx.compose.ui.unit.IntOffset(
                            (c.x - layout.tile / 2).roundToInt(), (c.y - layout.tile / 2).roundToInt()) }
                        .size(tileDp)
                        .background(if (selected) Amber else Cream, CircleShape)
                        .border(if (selected) with(density) { 4.dp(density.density).toDp() } else with(density) { 2.dp(density.density).toDp() }, ring, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tile.letter.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = letterSize,
                        lineHeight = letterSize,
                        color = Ink,
                    )
                }
            }
            if (trail == TrailState.WRONG) {
                Icon(Icons.Filled.Close, "اشتباه", Modifier.align(Alignment.Center).size(diameter / 5), tint = Wrong)
            }
        }
    }
}

private fun Int.dp(density: Float): Float = this * density
