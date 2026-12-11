// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La vista de la cámara trasera, con CameraX, y el contorno de la página
 * dibujado encima. La vista previa y el análisis comparten la misma zona
 * visible (un ViewPort), así que las coordenadas de 0 a 1 del análisis
 * caen justo sobre la pantalla.
 */
package io.github.nivaca.pyscanner

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

@Composable
fun CameraPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    // La vista de Android donde CameraX dibuja la imagen
    val view = remember {
        PreviewView(context).apply {
            // Fills the screen; the edges of the image may be cut off
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var outline by remember { mutableStateOf<Outline?>(null) }

    DisposableEffect(owner) {
        // Frames are analysed on a thread of their own, never on the main one
        val worker = Executors.newSingleThreadExecutor()
        var model: PageModel? = null
        val future = ProcessCameraProvider.getInstance(context)
        // Cargar el modelo en el hilo de análisis: tarda un momento
        worker.execute { model = PageModel.load(context) }
        future.addListener({
            // The view must have its size first: it gives the visible area
            view.doOnLayout {
                val provider = future.get()
                val group = useCases(context, view, worker, { model }) { outline = it }
                // Una sola cámara a la vez: se suelta lo anterior antes de atarla
                provider.unbindAll()
                // CameraX opens and closes the camera with the lifecycle of the window
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, group)
            }
        }, context.mainExecutor)
        onDispose {
            // Al salir de la vista, la cámara queda libre para otras apps
            if (future.isDone) future.get().unbindAll()
            outline = null
            worker.execute { model?.close() }
            worker.shutdown()
        }
    }

    Box(modifier) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        PageOutline(outline, Modifier.fillMaxSize())
    }
}

// La vista previa y el análisis de cuadros, con la misma zona visible
private fun useCases(
    context: Context,
    view: PreviewView,
    worker: java.util.concurrent.Executor,
    model: () -> PageModel?,
    onOutline: (Outline?) -> Unit,
): UseCaseGroup {
    val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
    val analysis = ImageAnalysis.Builder()
        // 4:3, the sensor's own shape; CameraX picks a small size near 640 × 480
        .setResolutionSelector(
            ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
        )
        // Si el análisis se retrasa, se salta a lo más reciente
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .build()
    // The analyser is made on the worker, after the model has loaded
    worker.execute {
        val analyzer = PageAnalyzer(model()) { found -> context.mainExecutor.execute { onOutline(found) } }
        analysis.setAnalyzer(worker, analyzer)
    }
    val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(analysis)
    // Con el mismo ViewPort, el análisis ve justo lo que muestra la pantalla
    view.viewPort?.let { group.setViewPort(it) }
    return group.build()
}

/** The page's outline over the preview: a translucent fill and a line. */
@Composable
private fun PageOutline(outline: Outline?, modifier: Modifier) {
    Canvas(modifier) {
        val quad = outline?.quad ?: return@Canvas
        val path = Path().apply {
            quad.corners.forEachIndexed { i, p ->
                val at = Offset((p.x * size.width).toFloat(), (p.y * size.height).toFloat())
                if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
            }
            close()
        }
        // Ámbar, como las esquinas del icono
        val amber = Color(0xFFFFCA28)
        drawPath(path, amber.copy(alpha = 0.18f))
        drawPath(path, amber, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
    }
}
