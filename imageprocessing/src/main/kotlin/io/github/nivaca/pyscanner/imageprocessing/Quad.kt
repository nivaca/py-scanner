// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La geometría del contorno de una página: un cuadrilátero con sus cuatro
 * esquinas en orden (arriba a la izquierda, arriba a la derecha, abajo a la
 * derecha, abajo a la izquierda), en píxeles de la imagen, con y hacia
 * abajo. Aquí no hay OpenCV: solo cuentas, que se prueban en la JVM.
 */
package io.github.nivaca.pyscanner.imageprocessing

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A point of the image, in pixels (y grows downwards). */
data class Point(val x: Double, val y: Double) {
    operator fun minus(o: Point) = Point(x - o.x, y - o.y)

    // La distancia a otro punto
    fun distanceTo(o: Point) = hypot(x - o.x, y - o.y)
}

/** Width and height of an image, in pixels. */
data class Size(val width: Int, val height: Int)

/**
 * The outline of a page: four corners, always in the order top-left,
 * top-right, bottom-right, bottom-left (clockwise on the screen).
 */
data class Quad(val topLeft: Point, val topRight: Point, val bottomRight: Point, val bottomLeft: Point) {

    /** The corners in their order. */
    val corners: List<Point> get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    /** The area, by the shoelace formula. */
    val area: Double
        get() {
            var twice = 0.0
            // Cada lado suma el producto cruzado de sus dos extremos
            for (i in 0..3) {
                val a = corners[i]
                val b = corners[(i + 1) % 4]
                twice += a.x * b.y - b.x * a.y
            }
            return abs(twice) / 2
        }

    /** Whether the four corners make a convex shape (no corner dented in). */
    val isConvex: Boolean
        get() {
            // Todos los giros deben ir hacia el mismo lado; uno nulo (tres
            // esquinas en línea) tampoco vale.
            val turns = (0..3).map { i ->
                val a = corners[i]
                val b = corners[(i + 1) % 4]
                val c = corners[(i + 2) % 4]
                val ab = b - a
                val bc = c - b
                ab.x * bc.y - ab.y * bc.x
            }
            return turns.all { it > 0 } || turns.all { it < 0 }
        }

    /**
     * The largest |cosine| of the four inner angles: 0 for a rectangle, near
     * 1 for a shape squashed flat. Used to tell a page from other shapes.
     * (The measure of OpenCV's sample squares.cpp, Apache-2.0; written anew.)
     */
    val maxCosine: Double
        get() = (0..3).maxOf { i ->
            val prev = corners[(i + 3) % 4]
            val here = corners[i]
            val next = corners[(i + 1) % 4]
            cosine(prev - here, next - here)
        }

    /**
     * The size of the page once straightened: the longer of each pair of
     * opposite sides, so that no detail is lost. (A better guess of the
     * real proportions, from the camera's focal length, comes later.)
     *
     * Es la regla de fourPointTransform en OpenNoteScanner (Claudemir Todo
     * Bom, GPL-3.0), la del tutorial de PyImageSearch (Adrian Rosebrock,
     * 2014); solo se leyó, y aquí está escrita de nuevo.
     */
    fun outputSize(): Size {
        val top = topLeft.distanceTo(topRight)
        val bottom = bottomLeft.distanceTo(bottomRight)
        val left = topLeft.distanceTo(bottomLeft)
        val right = topRight.distanceTo(bottomRight)
        return Size(max(top, bottom).roundToInt(), max(left, right).roundToInt())
    }

    /** This quad with every corner scaled, from one image size to another. */
    fun scaled(factor: Double) = Quad(
        Point(topLeft.x * factor, topLeft.y * factor),
        Point(topRight.x * factor, topRight.y * factor),
        Point(bottomRight.x * factor, bottomRight.y * factor),
        Point(bottomLeft.x * factor, bottomLeft.y * factor),
    )

    companion object {
        /**
         * The quad of four points given in any order.
         *
         * The points are sorted by their angle around the centre, which
         * keeps a page rotated by 45° in one piece (sorting by quadrant, or
         * by x + y and y − x, mixes its corners up there); then the list
         * starts at the corner nearest the top-left of the image.
         */
        fun of(points: List<Point>): Quad {
            require(points.size == 4) { "a quad needs 4 points, not ${points.size}" }
            val cx = points.sumOf { it.x } / 4
            val cy = points.sumOf { it.y } / 4
            // Con y hacia abajo, ordenar por atan2 creciente es ir en el
            // sentido de las agujas del reloj en la pantalla.
            val clockwise = points.sortedBy { atan2(it.y - cy, it.x - cx) }
            // La primera, la de menor x + y; si empatan (un rombo), la de
            // menor y, para que el orden no dependa de la entrada.
            val first = clockwise.indices.minWith(
                compareBy<Int>({ clockwise[it].x + clockwise[it].y }, { clockwise[it].y })
            )
            val c = (0..3).map { clockwise[(first + it) % 4] }
            return Quad(c[0], c[1], c[2], c[3])
        }

        // |cos| del ángulo entre dos vectores; 1, lo peor, si alguno es
        // nulo (dos esquinas en el mismo punto)
        private fun cosine(u: Point, v: Point): Double {
            val norms = sqrt(u.x * u.x + u.y * u.y) * sqrt(v.x * v.x + v.y * v.y)
            return if (norms == 0.0) 1.0 else abs(u.x * v.x + u.y * v.y) / norms
        }
    }
}
