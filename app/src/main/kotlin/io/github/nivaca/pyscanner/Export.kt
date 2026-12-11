// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La exportación del documento: el PDF guardado en una carpeta que se elige
 * en el diálogo de Android, o el PDF o las imágenes compartidos con otra
 * app. La usan la cuadrícula de las páginas y la revisión.
 */
package io.github.nivaca.pyscanner

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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

/**
 * The entries that every export menu has after its first: share the PDF,
 * share the images, start a new document ([onNew], which asks first).
 * [close] shuts the menu.
 */
@Composable
fun ShareMenuItems(vm: ScannerViewModel, close: () -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    MenuItem(Icons.Filled.Share, stringResource(R.string.share_pdf)) {
        close(); vm.export { sharePdf(context, vm) }
    }
    MenuItem(Icons.Outlined.Image, stringResource(R.string.share_images)) {
        close(); vm.export { shareImages(context, vm) }
    }
    MenuItem(Icons.AutoMirrored.Outlined.NoteAdd, stringResource(R.string.new_document)) {
        close(); onNew()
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

/** Offers the finished pages, numbered, to another app; false if one is not ready. */
suspend fun shareImages(context: Context, vm: ScannerViewModel): Boolean {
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
