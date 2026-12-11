// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Lo común a los botones de la app: un icono pequeño delante del texto, del
 * tamaño y a la distancia que pide Material, y las entradas de los menús
 * con su icono.
 */
package io.github.nivaca.pyscanner

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow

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
