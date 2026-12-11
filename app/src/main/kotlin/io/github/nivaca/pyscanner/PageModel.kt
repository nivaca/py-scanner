// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * El modelo que encuentra la página (el de FairScan), corrido con LiteRT.
 * Recibe una foto en color y devuelve, para cada punto de 256 × 256, la
 * probabilidad de que sea papel. La preparación de la entrada y la lectura
 * de la salida están en :imageprocessing (ModelDetector), con sus pruebas.
 */
package io.github.nivaca.pyscanner

import android.content.Context
import android.util.Log
import io.github.nivaca.pyscanner.imageprocessing.ModelDetector
import org.opencv.core.Mat
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class PageModel private constructor(private val interpreter: Interpreter) : AutoCloseable {

    private val size = ModelDetector.SIZE
    // Buffers kept between frames: one frame is analysed at a time
    private val input = ByteBuffer.allocateDirect(4 * size * size * 3).order(ByteOrder.nativeOrder())
    private val output = ByteBuffer.allocateDirect(4 * size * size).order(ByteOrder.nativeOrder())

    /** Probabilities of paper (256 × 256, row by row) for an RGB image. */
    fun probabilities(rgb: Mat): FloatArray {
        input.rewind()
        input.asFloatBuffer().put(ModelDetector.input(rgb))
        output.rewind()
        interpreter.run(input, output)
        output.rewind()
        val logits = FloatArray(size * size)
        output.asFloatBuffer().get(logits)
        return ModelDetector.probabilities(logits)
    }

    override fun close() = interpreter.close()

    companion object {
        private const val ASSET = "page-model.tflite"

        /** The model, or null if it cannot run here (then the classic method is used alone). */
        fun load(context: Context): PageModel? = try {
            // Mapped straight from the APK, where it is stored uncompressed
            val model = context.assets.openFd(ASSET).use { fd ->
                FileInputStream(fd.fileDescriptor).channel.use {
                    it.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }
            // Dos hilos: deja procesador libre para la vista previa
            PageModel(Interpreter(model, Interpreter.Options().setNumThreads(2)))
        } catch (e: Exception) {
            Log.w("PageModel", "The model could not be loaded", e)
            null
        } catch (e: UnsatisfiedLinkError) {
            Log.w("PageModel", "LiteRT has no native library for this device", e)
            null
        }
    }
}
