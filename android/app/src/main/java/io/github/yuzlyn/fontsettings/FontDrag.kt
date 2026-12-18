package io.github.yuzlyn.fontsettings

import androidx.compose.animation.core.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// Keep layout and hit targets in original order until the module confirms the save.
// Only the moving layer observes pixel deltas. Siblings animate on slot crossings.
internal class FontDrag(count: Int, private val scroll: ScrollState, private val scope: CoroutineScope) {
    private val heights = IntArray(count)
    private val offsets = FloatArray(count)
    private var from by mutableIntStateOf(-1)
    private var to by mutableIntStateOf(-1)
    private var distance by mutableFloatStateOf(0f)
    private var held by mutableStateOf(false)
    private var finger = 0f
    private var initialScroll = 0
    private var raw = 0f
    val active get() = from >= 0

    private fun start(index: Int, y: Float) {
        from = index
        to = index
        held = true
        finger = y
        initialScroll = scroll.value
        raw = 0f
        distance = 0f
        offsets[index] = 0f
        for (i in index + 1..heights.lastIndex) offsets[i] = offsets[i - 1] + heights[i]
        for (i in index - 1 downTo 0) offsets[i] = offsets[i + 1] - heights[i]
    }

    private fun update(delta: Float) {
        finger += delta
        raw += delta
        distance = (raw + (scroll.value - initialScroll)).coerceIn(offsets.first(), offsets.last())
        to = offsets.indices.minBy { kotlin.math.abs(offsets[it] - distance) }
    }

    suspend fun scrollAtEdges(edge: Float) {
        var last = withFrameNanos { it }
        while (held) {
            val now = withFrameNanos { it }
            if (!held) break
            val speed = when {
                finger < edge -> finger - edge
                finger > scroll.viewportSize - edge -> finger - scroll.viewportSize + edge
                else -> 0f
            }.coerceIn(-edge, edge)
            if (speed != 0f && scroll.scrollBy(speed * 10 * ((now - last) / 1e9f).coerceAtMost(.04f)) != 0f && held) update(0f)
            last = now
        }
    }

    private fun finish(cancel: Boolean, commit: (Int, Int) -> Job?) {
        if (!held) return
        held = false
        if (cancel) to = from
        scope.launch {
            animate(distance, offsets[to], animationSpec = tween(150)) { value, _ -> distance = value }
            if (from != to) commit(from, to)?.join()
            from = -1
            to = -1
        }
    }

    fun handle(index: Int, enabled: Boolean, top: () -> Float, commit: (Int, Int) -> Job?) =
        Modifier.pointerInput(this, index, enabled) {
            if (!enabled || heights.size < 2) return@pointerInput
            var owns = false
            try {
                detectVerticalDragGestures(
                    onDragStart = {
                        owns = !active
                        if (owns) start(index, top() + it.y)
                    },
                    onDragEnd = { if (owns) finish(false, commit) },
                    onDragCancel = { if (owns) finish(true, commit) }
                ) { change, delta ->
                    if (owns) {
                        change.consume()
                        update(delta)
                    }
                }
            } finally {
                if (owns) finish(true, commit)
            }
        }

    fun position(index: Int) = when {
        index == from -> to
        index > from && index <= to -> index - 1
        index < from && index >= to -> index + 1
        else -> index
    }

    @Composable
    fun row(index: Int): Modifier {
        val moving = index == from
        val shift = if (moving || !active) 0f else (position(index) - index) * heights[from].toFloat()
        val offset by animateFloatAsState(shift, tween(165), label = "make room")
        val lift by animateFloatAsState(if (moving && held) 1f else 0f, tween(140), label = "lift")
        val colors = MochiTheme.colorScheme
        val outline = remember { RoundedCornerShape(16.dp) }
        return Modifier.onSizeChanged { heights[index] = it.height }.zIndex(if (moving) 1f else 0f)
            .graphicsLayer {
                translationY = if (moving) distance else offset
                scaleX = 1f + .018f * lift
                scaleY = scaleX
                shadowElevation = 9.dp.toPx() * lift
                shape = outline
                clip = moving
            }.drawBehind {
                drawRect(colors.surface)
                if (moving) drawRect(colors.primary, alpha = lift * .12f)
            }
    }
}
