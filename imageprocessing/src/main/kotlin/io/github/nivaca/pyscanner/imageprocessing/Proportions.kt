// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Las proporciones reales de una página vista en perspectiva. El lado más
 * largo de cada par de lados opuestos (Quad.outputSize) basta cuando la
 * foto se toma de frente; de lado, la página sale estirada. Con la
 * distancia focal de la cámara se puede deshacer la perspectiva y saber
 * cuánto mide de ancho por cada unidad de alto.
 *
 * El método es el de Zhengyou Zhang y Li-wei He, «Whiteboard scanning and
 * image enhancement», Digital Signal Processing 17 (2007), 414–432: de las
 * cuatro esquinas se sacan las direcciones de los dos lados en el espacio
 * y, de ellas, la razón entre ancho y alto, y también la distancia focal
 * cuando no se conoce. Escrito aquí a partir del artículo. FairScan
 * (GPL-3.0-or-later) hace lo mismo por otro camino (puntos de fuga), y de
 * él viene la idea de tomar la distancia focal de los datos de la cámara;
 * su código solo se leyó.
 */
package io.github.nivaca.pyscanner.imageprocessing

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Proportions {

    // Una distancia focal típica de la cámara principal de un teléfono,
    // en fracciones del lado largo de la foto (unos 26 mm equivalentes)
    private const val TYPICAL_FOCAL = 0.75

    /**
     * Width over height of the real page, for a page whose corners in an
     * image of [width] × [height] are [quad]. [focal] is the camera's focal
     * length in pixels of that image, if known; otherwise it is estimated
     * from the quad, or a typical one is used.
     */
    fun ratio(quad: Quad, width: Int, height: Int, focal: Double? = null): Double {
        val u0 = width / 2.0
        val v0 = height / 2.0
        // Las esquinas en coordenadas homogéneas, en el orden del artículo:
        // m1 arriba a la izquierda, m2 arriba a la derecha, m3 abajo a la
        // izquierda, m4 abajo a la derecha
        val m1 = vec(quad.topLeft)
        val m2 = vec(quad.topRight)
        val m3 = vec(quad.bottomLeft)
        val m4 = vec(quad.bottomRight)
        val k2 = dot(cross(m1, m4), m3) / dot(cross(m2, m4), m3)
        val k3 = dot(cross(m1, m4), m2) / dot(cross(m3, m4), m2)
        if (!k2.isFinite() || !k3.isFinite()) return fallback(quad)
        // Directions of the top and left sides, up to the unknown scale
        val n2 = DoubleArray(3) { k2 * m2[it] - m1[it] }
        val n3 = DoubleArray(3) { k3 * m3[it] - m1[it] }

        val f = focal?.takeIf { it > 0 } ?: estimateFocal(n2, n3, u0, v0, max(width, height)) ?: TYPICAL_FOCAL * max(width, height)
        val ratio = sqrt(norm2(n2, f, u0, v0) / norm2(n3, f, u0, v0))
        // Una razón absurda es un contorno mal hallado: mejor la simple
        return if (ratio.isFinite() && ratio in 0.1..10.0) ratio else fallback(quad)
    }

    /**
     * The size to straighten the page to: its real proportions, and large
     * enough that neither side is shorter than it is in the photo, so no
     * detail is lost.
     */
    fun size(quad: Quad, width: Int, height: Int, focal: Double? = null): Size {
        val ratio = ratio(quad, width, height, focal)
        val seen = quad.outputSize()
        // The smallest scale that keeps both sides at least as long as seen
        val scale = max(seen.width / ratio, seen.height.toDouble())
        return Size((scale * ratio).roundToInt().coerceAtLeast(1), scale.roundToInt().coerceAtLeast(1))
    }

    // f² del artículo (ecuación 11): solo si la página está bastante
    // inclinada; de frente, los dos lados no dicen nada de la focal
    private fun estimateFocal(n2: DoubleArray, n3: DoubleArray, u0: Double, v0: Double, longSide: Int): Double? {
        val zz = n2[2] * n3[2]
        if (abs(zz) < 1e-9) return null
        val f2 = -((n2[0] * n3[0] - (n2[0] * n3[2] + n2[2] * n3[0]) * u0 + zz * u0 * u0) +
                   (n2[1] * n3[1] - (n2[1] * n3[2] + n2[2] * n3[1]) * v0 + zz * v0 * v0)) / zz
        if (f2 <= 0) return null
        val f = sqrt(f2)
        // Fuera de lo que tiene un teléfono, la estimación no es de fiar
        return f.takeIf { it in 0.4 * longSide..2.5 * longSide }
    }

    // |A⁻¹ n|², with A the camera's matrix (focal f, centre u0, v0)
    private fun norm2(n: DoubleArray, f: Double, u0: Double, v0: Double): Double {
        val x = (n[0] - u0 * n[2]) / f
        val y = (n[1] - v0 * n[2]) / f
        return x * x + y * y + n[2] * n[2]
    }

    private fun fallback(quad: Quad): Double = quad.outputSize().let { it.width.toDouble() / it.height }

    private fun vec(p: Point) = doubleArrayOf(p.x, p.y, 1.0)
    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
}
