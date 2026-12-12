// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Lo que comparten las pantallas: un icono pequeño delante del texto de un
 * botón, del tamaño y a la distancia que pide Material; las entradas de los
 * menús con su icono; el diálogo de reiniciar el escaneo, y el nombre de
 * cada modo de limpieza.
 */
package io.github.nivaca.pyscanner

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.nivaca.pyscanner.imageprocessing.Filter

/** A button's content: [icon], then [text]; both in [color] if given, else the button's own. */
@Composable
fun RowScope.IconLabel(icon: ImageVector, text: String, color: Color = Color.Unspecified) {
    // El icono no se lee aparte: el texto ya dice qué hace el botón
    Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize),
        tint = if (color.isSpecified) color else LocalContentColor.current)
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(text, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** An entry of a menu, with its icon. */
@Composable
fun MenuItem(icon: ImageVector, text: String, enabled: Boolean = true, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text) },
    onClick = onClick,
    enabled = enabled,
    leadingIcon = { Icon(icon, contentDescription = null) },
)

/**
 * Asks before the scan starts over from nothing, which cannot be taken
 * back: [pages] pages go, and the name (0: only an import stops).
 */
@Composable
fun StartOverDialog(pages: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Filled.RestartAlt, contentDescription = null) },
    title = { Text(stringResource(R.string.start_over_title)) },
    text = {
        Text(if (pages > 0) pluralStringResource(R.plurals.start_over_pages, pages, pages) else stringResource(R.string.start_over_import))
    },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.start_over)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.keep_scanning)) } },
)

/** The name of a mode of cleaning, as a string resource. */
fun filterName(f: Filter) = when (f) {
    Filter.COLOR -> R.string.filter_color
    Filter.GREY -> R.string.filter_grey
    Filter.SOFT_GREY -> R.string.filter_soft_grey
    Filter.BLACK_WHITE -> R.string.filter_bw
    Filter.WHITEBOARD -> R.string.filter_whiteboard
    Filter.ORIGINAL -> R.string.filter_original
    Filter.ORIGINAL_GREY -> R.string.filter_original_grey
}
