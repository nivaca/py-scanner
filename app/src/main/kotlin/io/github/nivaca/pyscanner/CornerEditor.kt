// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Ajustar a mano las esquinas de una página sobre su foto. Hay asas en las
 * cuatro esquinas y en el medio de cada lado (que mueve el lado entero), y
 * mientras se arrastra, una lupa en la esquina de arriba que no tapa el
 * dedo muestra el sitio aumentado. Las asas a mitad de lado y la lupa son
 * ideas de doc-skanner (Paul Rybitskyi, Apache-2.0); su código solo se leyó.
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.nivaca.pyscanner.imageprocessing.Point
import io.github.nivaca.pyscanner.imageprocessing.Quad
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CornerEditor(vm: ScannerViewModel, id: String) {
    val page = vm.page(id)
    if (page == null) {
        // La página ya no está: a las demás
        LaunchedEffect(Unit) { vm.screen = Screen.Pages }
        return
    }
    // La foto a unos 2000 píxeles: nítida para la lupa, ligera en memoria
    val image = loadImage(vm.photoFile(page), 2000, page.turn)
    var corners by remember(id) { mutableStateOf(page.quad.corners) }
    var dragging by remember { mutableStateOf<Int?>(null) }
    val done = { vm.screen = Screen.Review(id) }
    BackHandler(onBack = done)

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Text(stringResource(R.string.corners_hint), color = Color.White, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (image == null) {
                CircularProgressIndicator()
            } else {
                // Escala de la foto (en sus píxeles) a la pantalla, con la foto ajustada al hueco
                var layout by remember { mutableStateOf(Fit(1f, Offset.Zero)) }
                val handle = with(androidx.compose.ui.platform.LocalDensity.current) { 32.dp.toPx() }
                Canvas(
                    Modifier.fillMaxSize().padding(16.dp).pointerInput(id) {
                        detectDragGestures(
                            onDragStart = { at ->
                                // El asa más cercana, si está a menos de un dedo
                                val points = handles(corners).map { layout.toScreen(it) }
                                val i = points.indices.minByOrNull { (points[it] - at).getDistance() }
                                dragging = i?.takeIf { (points[it] - at).getDistance() < handle * 1.5f }
                            },
                            onDrag = { change, delta ->
                                val i = dragging ?: return@detectDragGestures
                                change.consume()
                                val d = Point(delta.x / layout.scale.toDouble(), delta.y / layout.scale.toDouble())
                                corners = move(corners, i, d, page.photoWidth, page.photoHeight)
                            },
                            onDragEnd = { dragging = null },
                            onDragCancel = { dragging = null },
                        )
                    }
                ) {
                    val scale = min(size.width / page.photoWidth, size.height / page.photoHeight)
                    val shown = Size(page.photoWidth * scale, page.photoHeight * scale)
                    val origin = Offset((size.width - shown.width) / 2, (size.height - shown.height) / 2)
                    layout = Fit(scale, origin)
                    drawImage(image, dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                        dstSize = IntSize(shown.width.roundToInt(), shown.height.roundToInt()))
                    val good = Quad(corners[0], corners[1], corners[2], corners[3]).isConvex
                    val color = if (good) Amber else Color.Red
                    val path = Path().apply {
                        corners.forEachIndexed { i, p -> layout.toScreen(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                        close()
                    }
                    drawPath(path, color.copy(alpha = 0.15f))
                    drawPath(path, color, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                    handles(corners).forEachIndexed { i, p ->
                        val at = layout.toScreen(p)
                        // Las esquinas, círculos llenos; los lados, huecos
                        if (i < 4) drawCircle(color, 10.dp.toPx(), at)
                        else drawCircle(color, 8.dp.toPx(), at, style = Stroke(3.dp.toPx()))
                    }
                    // La lupa: el sitio del asa, aumentado tres veces
                    dragging?.let { i ->
                        val target = handles(corners)[i]
                        val radius = 56.dp.toPx()
                        val finger = layout.toScreen(target)
                        val centre = Offset(if (finger.x > size.width / 2) radius + 8.dp.toPx() else size.width - radius - 8.dp.toPx(), radius + 8.dp.toPx())
                        // Píxeles de la imagen cargada por píxel de la foto, y cuántos caben en la lupa
                        val px = image.width.toFloat() / page.photoWidth
                        val src = (2 * radius / (3f * scale) * px).roundToInt().coerceIn(2, minOf(image.width, image.height))
                        val srcLeft = (target.x * px - src / 2).roundToInt().coerceIn(0, image.width - src)
                        val srcTop = (target.y * px - src / 2).roundToInt().coerceIn(0, image.height - src)
                        val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(centre, radius)) }
                        clipPath(circle) {
                            drawRect(Color.Black)
                            drawImage(image, srcOffset = IntOffset(srcLeft, srcTop), srcSize = IntSize(src, src),
                                dstOffset = IntOffset((centre.x - radius).roundToInt(), (centre.y - radius).roundToInt()),
                                dstSize = IntSize((2 * radius).roundToInt(), (2 * radius).roundToInt()))
                        }
                        drawCircle(Color.White, radius, centre, style = Stroke(2.dp.toPx()))
                        // La cruz marca el punto exacto
                        val k = 8.dp.toPx()
                        val mark = Offset(centre.x + ((target.x.toFloat() * px - srcLeft - src / 2f) * 2 * radius / src),
                                          centre.y + ((target.y.toFloat() * px - srcTop - src / 2f) * 2 * radius / src))
                        drawLine(color, mark - Offset(k, 0f), mark + Offset(k, 0f), 2.dp.toPx())
                        drawLine(color, mark - Offset(0f, k), mark + Offset(0f, k), 2.dp.toPx())
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = done) { IconLabel(Icons.Filled.Close, stringResource(R.string.cancel), Color.White) }
            TextButton(onClick = { corners = whole(page.photoWidth, page.photoHeight).corners }) {
                IconLabel(Icons.Filled.CropFree, stringResource(R.string.whole_photo), Color.White)
            }
            val quad = Quad.of(corners)
            Button(enabled = quad.isConvex, onClick = {
                vm.setCorners(id, quad)
                done()
            }) { IconLabel(Icons.Filled.Check, stringResource(R.string.apply)) }
        }
    }
}

// La escala y el origen de la foto en la pantalla
private data class Fit(val scale: Float, val origin: Offset) {
    fun toScreen(p: Point) = Offset(origin.x + p.x.toFloat() * scale, origin.y + p.y.toFloat() * scale)
}

// Las cuatro esquinas y, después, el medio de cada lado
private fun handles(c: List<Point>): List<Point> =
    c + (0 until 4).map { i -> val a = c[i]; val b = c[(i + 1) % 4]; Point((a.x + b.x) / 2, (a.y + b.y) / 2) }

// Mueve un asa: una esquina sola, o las dos de un lado; siempre dentro de la foto
private fun move(c: List<Point>, handle: Int, d: Point, w: Int, h: Int): List<Point> {
    val moved = c.toMutableList()
    val which = if (handle < 4) listOf(handle) else listOf(handle - 4, (handle - 3) % 4)
    for (i in which) moved[i] = Point((c[i].x + d.x).coerceIn(0.0, w - 1.0), (c[i].y + d.y).coerceIn(0.0, h - 1.0))
    return moved
}

