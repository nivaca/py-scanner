// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Los colores de la app: los del fondo de pantalla del teléfono (Android 12
 * o más nuevo), o si no, unos fijos, claros u oscuros según el sistema.
 */
package io.github.nivaca.pyscanner

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** The amber of the icon's corners: outlines and corners over a photo. */
val Amber = Color(0xFFFFCA28)

// The fixed colours: the icon's teal, on light or dark grounds
private val Teal = Color(0xFF00897B)
private val TealLight = Color(0xFF4DB6AC)

/** The app's colours; [dark] forces the dark ones (the camera and the review are always dark). */
@Composable
fun ScannerTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        // Colores dinámicos, desde Android 12
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = TealLight)
        else -> lightColorScheme(primary = Teal)
    }
    MaterialTheme(colorScheme = colors, content = content)
}
