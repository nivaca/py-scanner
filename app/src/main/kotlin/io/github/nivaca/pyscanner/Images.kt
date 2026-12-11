// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Cargar imágenes de disco para la ventana, reducidas a lo que hace falta y
 * fuera del hilo principal.
 */
package io.github.nivaca.pyscanner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [file] decoded with its longest side near [maxSide] (never smaller), and
 * turned clockwise by [turn] degrees; or null.
 */
fun decodeSampled(file: File, maxSide: Int, turn: Int = 0): ImageBitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    // Potencias de 2, mientras la imagen siga siendo mayor que lo pedido
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    if (turn % 360 == 0) return bitmap.asImageBitmap()
    // Las fotos de la cámara se guardan sin girar
    val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn.toFloat()) }, true)
    if (turned !== bitmap) bitmap.recycle()
    return turned.asImageBitmap()
}

@Composable
fun loadImage(file: File?, maxSide: Int, turn: Int = 0): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, file?.path, maxSide, turn) {
        value = file?.let { withContext(Dispatchers.IO) { decodeSampled(it, maxSide, turn) } }
    }
    return image
}

/**
 * A page's finished image, small; a spinner while it is being made
 * ([smallSpinner] for the smallest thumbnails).
 */
@Composable
fun PageThumbnail(
    vm: ScannerViewModel, page: Page, modifier: Modifier, maxSide: Int = 400,
    background: Color = MaterialTheme.colorScheme.surfaceVariant, smallSpinner: Boolean = false,
) {
    val image = loadImage(vm.resultFile(page), maxSide)
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        if (image != null) Image(image, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        if (image == null || page.id in vm.busy) {
            if (smallSpinner) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else CircularProgressIndicator()
        }
    }
}
