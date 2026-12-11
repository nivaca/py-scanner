// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La exportación del documento: el PDF guardado en una carpeta que se elige
 * en el diálogo de Android, o el PDF o las imágenes compartidos con otra
 * app. La cuadrícula la ofrece en un menú; la revisión, en una hoja que
 * sube desde abajo.
 */
package io.github.nivaca.pyscanner

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Saving the PDF in a folder chosen in Android's dialog, any folder, also
 * one that a synchronising app watches. Returns what starts it.
 */
@Composable
fun rememberSavePdf(vm: ScannerViewModel): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.export {
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { vm.writePdf(it) } ?: false }.getOrDefault(false)
            // Un PDF a medias no se deja en la carpeta
            if (!ok) runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
            ok
        }
    }
    return { launcher.launch(vm.baseName() + ".pdf") }
}

/** One way out of the document: what it is, and how it starts. */
class ExportWay(val icon: ImageVector, val label: Int, val why: Int, val start: () -> Unit)

/**
 * The three ways out of the document. Called by the screen itself, never
 * inside a menu or a sheet: the folder dialog's answer comes back after
 * they have closed, and must find its launcher still there.
 */
@Composable
fun rememberExports(vm: ScannerViewModel): List<ExportWay> {
    val context = LocalContext.current
    val savePdf = rememberSavePdf(vm)
    return listOf(
        ExportWay(Icons.Outlined.PictureAsPdf, R.string.save_pdf, R.string.save_pdf_why, savePdf),
        ExportWay(Icons.Filled.Share, R.string.share_pdf, R.string.share_pdf_why) { vm.export { sharePdf(context, vm) } },
        ExportWay(Icons.Outlined.Image, R.string.share_images, R.string.share_images_why) { vm.export { shareImages(context, vm) } },
    )
}

/** The export as entries of a menu; [close] shuts it. */
@Composable
fun ExportMenuItems(ways: List<ExportWay>, close: () -> Unit) {
    for (way in ways) MenuItem(way.icon, stringResource(way.label)) { close(); way.start() }
}

/** The export as a sheet from the bottom, each way with a line on what it does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(vm: ScannerViewModel, ways: List<ExportWay>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(vm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        for (way in ways) ListItem(
            headlineContent = { Text(stringResource(way.label)) },
            supportingContent = { Text(stringResource(way.why)) },
            leadingContent = { Icon(way.icon, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(enabled = !vm.exporting, role = Role.Button) { onDismiss(); way.start() },
        )
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * A thin bar while pages are made or exported ([working]); while an export
 * waits for the text, how many pages have it.
 */
@Composable
fun WorkBar(vm: ScannerViewModel, working: Boolean, thin: Boolean = false) {
    val reading = vm.reading
    val bar = if (thin) Modifier.fillMaxWidth().height(3.dp) else Modifier.fillMaxWidth()
    when {
        reading != null -> {
            Text(pluralStringResource(R.plurals.reading_text, reading.second, reading.first, reading.second),
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            LinearProgressIndicator(progress = { reading.first / reading.second.toFloat() }, modifier = bar)
        }
        working -> LinearProgressIndicator(bar)
        // Sin trabajo, el mismo alto, para que nada salte
        thin -> Spacer(Modifier.height(3.dp))
    }
}

// Lo compartido va a cache/share, que el FileProvider deja leer a la app elegida
private fun shareDir(context: Context) = File(context.cacheDir, "share").apply {
    deleteRecursively(); mkdirs()
}

private fun uriOf(context: Context, file: File) = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

/** Writes the PDF and offers it to another app; false if it could not be made. */
suspend fun sharePdf(context: Context, vm: ScannerViewModel): Boolean {
    val file = File(shareDir(context), vm.baseName() + ".pdf")
    if (!file.outputStream().use { vm.writePdf(it) }) return false
    val uri = uriOf(context, file)
    share(context, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
        .also { it.clipData = ClipData.newRawUri(file.name, uri) })
    return true
}

/** Offers the finished pages, numbered, to another app; false if one could not be made. */
suspend fun shareImages(context: Context, vm: ScannerViewModel): Boolean {
    // Las imágenes no esperan el texto, solo a que estén hechas
    if (!vm.awaitImages()) return false
    val dir = shareDir(context)
    val base = vm.baseName()
    val uris = withContext(Dispatchers.IO) {
        vm.pages.mapIndexed { i, page ->
            val result = vm.resultFile(page)?.takeIf { it.isFile } ?: return@withContext null
            val copy = File(dir, "%s-%02d.%s".format(base, i + 1, result.extension))
            result.copyTo(copy, overwrite = true)
            uriOf(context, copy)
        }
    } ?: return false
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    intent.clipData = ClipData.newRawUri(base, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    share(context, intent)
    return true
}

// El selector de Android, con permiso de lectura para la app elegida
private suspend fun share(context: Context, intent: Intent) = withContext(Dispatchers.Main) {
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, null))
}
