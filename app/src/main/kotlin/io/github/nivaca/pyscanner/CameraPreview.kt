// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La vista de la cámara trasera, con CameraX. Por ahora solo muestra la
 * imagen; el análisis de cada cuadro (el contorno de la página) y la foto
 * se añaden a esta misma vista.
 */
package io.github.nivaca.pyscanner

import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner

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

    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
            // Una sola cámara a la vez: se suelta lo anterior antes de atarla
            provider.unbindAll()
            // CameraX opens and closes the camera with the lifecycle of the window
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
        }, context.mainExecutor)
        onDispose {
            // Al salir de la vista, la cámara queda libre para otras apps
            if (future.isDone) future.get().unbindAll()
        }
    }

    AndroidView(factory = { view }, modifier = modifier)
}
