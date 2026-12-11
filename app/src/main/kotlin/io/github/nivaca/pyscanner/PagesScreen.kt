// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Las páginas del documento: la cuadrícula de todas, con la exportación
 * (PDF o imágenes, guardados en una carpeta o compartidos), y la vista de
 * una sola, con su modo de limpieza, el giro, el orden, las esquinas y el
 * borrado.
 */
package io.github.nivaca.pyscanner

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.nivaca.pyscanner.imageprocessing.Filter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagesScreen(vm: ScannerViewModel) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    BackHandler { vm.screen = Screen.Camera }
    // Guardar en una carpeta cualquiera, también una que vigile una app de sincronización
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.export {
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { vm.writePdf(it) } ?: false }.getOrDefault(false)
            // Un PDF a medias no se deja en la carpeta
            if (!ok) runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
            ok
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(pluralStringResource(R.plurals.pages_title, vm.pages.size, vm.pages.size)) },
            navigationIcon = { TextButton(onClick = { vm.screen = Screen.Camera }) { Text(stringResource(R.string.add_pages)) } },
            actions = {
                Box {
                    Button(enabled = vm.pages.isNotEmpty() && !vm.exporting, onClick = { menu = true }) {
                        Text(stringResource(R.string.export))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.save_pdf)) }, onClick = {
                            menu = false; savePdf.launch(vm.baseName() + ".pdf")
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.share_pdf)) }, onClick = {
                            menu = false; vm.export { sharePdf(context, vm) }
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.share_images)) }, onClick = {
                            menu = false; vm.export { shareImages(context, vm) }
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.new_document)) }, onClick = {
                            menu = false; confirmClear = true
                        })
                    }
                }
            },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (vm.exporting || vm.busy.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyVerticalGrid(GridCells.Adaptive(140.dp), Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(vm.pages, key = { _, p -> p.id }) { i, page ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PageThumbnail(vm, page, Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(6.dp))
                            .clickable { vm.screen = Screen.PageView(page.id) })
                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        text = { Text(stringResource(R.string.new_document_confirm)) },
        confirmButton = { TextButton(onClick = { confirmClear = false; vm.clear() }) { Text(stringResource(R.string.delete_all)) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** One page, large, with what can be done to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageScreen(vm: ScannerViewModel, id: String) {
    val page = vm.page(id) ?: run { vm.screen = Screen.Pages; return }
    val index = vm.pages.indexOf(page)
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler { vm.screen = Screen.Pages }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.page_title, index + 1, vm.pages.size)) },
            navigationIcon = { TextButton(onClick = { vm.screen = Screen.Pages }) { Text(stringResource(R.string.back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PageThumbnail(vm, page, Modifier.weight(1f).fillMaxWidth().padding(12.dp), maxSide = 2000)
            if (!page.found) Text(stringResource(R.string.no_outline), color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp))
            // Los modos de limpieza
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (f in Filter.entries) {
                    FilterChip(selected = page.filter == f, onClick = { vm.setFilter(id, f) }, label = { Text(stringResource(filterName(f))) })
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.screen = Screen.Corners(id) }) { Text(stringResource(R.string.corners)) }
                OutlinedButton(onClick = { vm.rotate(id) }) { Text(stringResource(R.string.rotate)) }
                OutlinedButton(enabled = index > 0, onClick = { vm.move(id, -1) }) { Text(stringResource(R.string.move_earlier)) }
                OutlinedButton(enabled = index < vm.pages.size - 1, onClick = { vm.move(id, 1) }) { Text(stringResource(R.string.move_later)) }
                OutlinedButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.delete)) }
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        text = { Text(stringResource(R.string.delete_confirm)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(id); vm.screen = Screen.Pages }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

fun filterName(f: Filter) = when (f) {
    Filter.COLOR -> R.string.filter_color
    Filter.GREY -> R.string.filter_grey
    Filter.BLACK_WHITE -> R.string.filter_bw
    Filter.WHITEBOARD -> R.string.filter_whiteboard
    Filter.ORIGINAL -> R.string.filter_original
}

// Lo compartido va a cache/share, que el FileProvider deja leer a la app elegida
private fun shareDir(context: Context) = File(context.cacheDir, "share").apply {
    deleteRecursively(); mkdirs()
}

private suspend fun sharePdf(context: Context, vm: ScannerViewModel): Boolean {
    val file = File(shareDir(context), vm.baseName() + ".pdf")
    if (!file.outputStream().use { vm.writePdf(it) }) return false
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    share(context, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
        .also { it.clipData = ClipData.newRawUri(file.name, uri) })
    return true
}

private suspend fun shareImages(context: Context, vm: ScannerViewModel): Boolean {
    val dir = shareDir(context)
    val base = vm.baseName()
    val uris = withContext(Dispatchers.IO) {
        vm.pages.mapIndexedNotNull { i, page ->
            val result = vm.resultFile(page)?.takeIf { it.isFile } ?: return@withContext null
            val copy = File(dir, "%s-%02d.%s".format(base, i + 1, result.extension))
            result.copyTo(copy, overwrite = true)
            FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
        }
    } ?: return false
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    intent.clipData = ClipData.newRawUri(base, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    share(context, intent)
    return true
}

private suspend fun share(context: Context, intent: Intent) = withContext(Dispatchers.Main) {
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, null))
}
