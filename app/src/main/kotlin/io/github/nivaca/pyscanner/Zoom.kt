// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Acercar y alejar una página con dos dedos (y con un doble toque), sin
 * quitarle al visor el deslizamiento de un dedo mientras no hay zoom.
 */
package io.github.nivaca.pyscanner

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The zoom of one view: [scale] from 1 to [MAX], and the [offset] of its
 * top left corner, which keeps the view covering its box.
 */
@Stable
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    // El tamaño de la caja, para no dejar ver lo que hay fuera de la página
    internal var size = IntSize.Zero

    /** Whether the view is enlarged at all. */
    val zoomed get() = scale > 1.001f

    /** Zooms by [factor] around [centre] and moves by [pan], in pixels of the box. */
    fun by(factor: Float, pan: Offset, centre: Offset) {
        val s = (scale * factor).coerceIn(1f, MAX)
        // El punto bajo los dedos se queda bajo los dedos
        val o = centre - (centre - offset) * (s / scale) + pan
        scale = s
        offset = clamp(o, s)
    }

    /** Back to the whole page, at once. */
    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    /** A double tap: to [DOUBLE] at [at], or back to the whole page; animated. */
    suspend fun toggle(at: Offset) {
        val (s0, o0) = scale to offset
        val s1 = if (zoomed) 1f else DOUBLE
        val o1 = if (zoomed) Offset.Zero else clamp(at * (1 - s1), s1)
        animate(0f, 1f) { t, _ ->
            scale = s0 + (s1 - s0) * t
            offset = o0 + (o1 - o0) * t
        }
    }

    // Between size × (1 − scale) and 0 on each axis
    private fun clamp(o: Offset, s: Float) = Offset(
        o.x.coerceIn(size.width * (1 - s), 0f),
        o.y.coerceIn(size.height * (1 - s), 0f),
    )

    companion object {
        const val MAX = 5f
        const val DOUBLE = 2.5f
    }
}

/**
 * Pinch to zoom [zoom], pan with one finger once zoomed, double tap to
 * zoom in or out; the content is drawn enlarged. With no zoom, one finger
 * is left to whatever is around (the pager).
 */
fun Modifier.zoomable(zoom: ZoomState): Modifier = this
    .pointerInput(zoom) {
        awaitEachGesture {
            zoom.size = size
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                val fingers = event.changes.count { it.pressed }
                // Dos dedos siempre; uno solo si ya hay zoom
                if (fingers >= 2 || (fingers == 1 && zoom.zoomed)) {
                    zoom.by(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(useCurrent = true))
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
    .pointerInput(zoom) {
        // La animación va en una corrutina propia: el toque no espera por ella
        coroutineScope {
            detectTapGestures(onDoubleTap = { at -> zoom.size = size; launch { zoom.toggle(at) } })
        }
    }
    .graphicsLayer {
        // Desde la esquina de arriba a la izquierda: offset + scale × punto
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = zoom.scale
        scaleY = zoom.scale
        translationX = zoom.offset.x
        translationY = zoom.offset.y
    }
