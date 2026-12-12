// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La ventana «Acerca de»: qué es la app, su versión, su autor, su licencia
 * y dónde está su código; y desde ella, las licencias de lo que lleva de
 * otros, con el texto entero de cada una.
 */
package io.github.nivaca.pyscanner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Las direcciones que la ventana muestra
private const val SOURCE = "https://github.com/nivaca/py-scanner"
private const val EMAIL = "nicolasvaughan@proton.me"

/** About py-scanner, with a way to the licences; [onDismiss] closes it. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }
    // Licencias abiertas, y cuál de ellas en texto entero
    var licences by rememberSaveable { mutableStateOf(false) }

    if (licences) {
        LicencesDialog(onDismiss = { licences = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("py-scanner · " + stringResource(R.string.version, version), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.about_text))
                // El autor y su correo, que se abre al tocarlo
                Text(buildAnnotatedString {
                    append("© 2026 Nicolas Vaughan\n")
                    withLink(link("mailto:$EMAIL")) { append(EMAIL) }
                })
                Text(stringResource(R.string.licence))
                Text(buildAnnotatedString { withLink(link(SOURCE)) { append(SOURCE) } })
                // The notice that libjpeg asks of any program that carries it
                Text(stringResource(R.string.ijg_notice), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        dismissButton = { TextButton(onClick = { licences = true }) { Text(stringResource(R.string.licences)) } },
    )
}

// Un enlace subrayado, en el color de los botones
@Composable
private fun link(url: String) = LinkAnnotation.Url(
    url, TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)),
)

/** What the APK carries from others; a touch shows the full text of a licence. */
@Composable
private fun LicencesDialog(onDismiss: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    open?.let { i ->
        LicenceText(Licenses.components[i], onDismiss = { open = null })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.licences)) },
        text = {
            LazyColumn {
                items(Licenses.components.withIndex().toList()) { (i, c) ->
                    Column(Modifier.clickable { open = i }.padding(vertical = 8.dp)) {
                        Text(c.name + (if (c.version.isNotEmpty()) " " + c.version else ""), style = MaterialTheme.typography.titleSmall)
                        Text(c.holder + " · " + c.license, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) } },
    )
}

// El texto entero de las licencias de [c], leído de los assets
@Composable
private fun LicenceText(c: Component, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val body by produceState("", c) {
        value = withContext(Dispatchers.IO) {
            c.files.joinToString("\n\n") { f -> context.assets.open(f).bufferedReader().use { Licenses.reflow(it.readText()) } }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(c.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(buildAnnotatedString { withLink(link(c.url)) { append(c.url) } })
                // Se puede seleccionar y copiar
                SelectionContainer { Text(body, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) } },
    )
}
