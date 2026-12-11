// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Cargar imágenes de disco para la ventana, reducidas a lo que hace falta y
 * fuera del hilo principal.
 */
package io.github.nivaca.pyscanner

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** [file] decoded with its longest side near [maxSide] (never smaller), or null. */
fun decodeSampled(file: File, maxSide: Int): ImageBitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    // Potencias de 2, mientras la imagen siga siendo mayor que lo pedido
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

@Composable
fun loadImage(file: File?, maxSide: Int): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, file?.path, maxSide) {
        value = file?.let { withContext(Dispatchers.IO) { decodeSampled(it, maxSide) } }
    }
    return image
}

/** A page's finished image, small; a spinner while it is being made. */
@Composable
fun PageThumbnail(
    vm: ScannerViewModel, page: Page, modifier: Modifier, maxSide: Int = 400,
    background: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val image = loadImage(vm.resultFile(page), maxSide)
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        if (image != null) Image(image, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        if (image == null || page.id in vm.busy) CircularProgressIndicator()
    }
}
