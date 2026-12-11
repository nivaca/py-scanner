// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Enderezar una página: la parte de la foto dentro de su contorno pasa a
 * ser un rectángulo, como si se hubiera fotografiado de frente. OpenCV
 * hace la transformación de perspectiva.
 */
package io.github.nivaca.pyscanner.imageprocessing

import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.imgproc.Imgproc
import org.opencv.core.Point as CvPoint
import org.opencv.core.Size as CvSize

object Perspective {

    /**
     * The page inside [quad], straightened into a new image of [size]
     * (by default the one of [Quad.outputSize]). [image] is left as it is.
     */
    fun straighten(image: Mat, quad: Quad, size: Size = quad.outputSize()): Mat {
        require(size.width > 0 && size.height > 0) { "empty output size $size" }
        // Las esquinas de origen, en el orden de Quad, y las de destino
        val from = MatOfPoint2f(*quad.corners.map { CvPoint(it.x, it.y) }.toTypedArray())
        val w = size.width.toDouble()
        val h = size.height.toDouble()
        val to = MatOfPoint2f(CvPoint(0.0, 0.0), CvPoint(w, 0.0), CvPoint(w, h), CvPoint(0.0, h))
        val transform = Imgproc.getPerspectiveTransform(from, to)
        val out = Mat()
        // Cubic interpolation keeps small print sharper than linear
        Imgproc.warpPerspective(image, out, transform, CvSize(w, h), Imgproc.INTER_CUBIC)
        // Mats live in native memory: free them now, not when the GC runs
        from.release()
        to.release()
        transform.release()
        return out
    }
}
