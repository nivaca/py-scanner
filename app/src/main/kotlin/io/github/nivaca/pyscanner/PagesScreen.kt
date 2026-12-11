// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * Las páginas del documento: la cuadrícula de todas, donde se arrastran,
 * se eligen, se borran y se ordenan, con la exportación (PDF o imágenes,
 * guardados en una carpeta o compartidos); y la vista de una sola, con su
 * modo de limpieza, el giro, el orden, las esquinas y el borrado.
 */
package io.github.nivaca.pyscanner

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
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
    var orderMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var askBacks by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val grid = rememberLazyGridState()
    // Antes de reordenar: la cuadrícula se queda donde está, sin seguir a la
    // página que estaba arriba
    fun stay() = grid.requestScrollToItem(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
    // Las páginas que ya no están no cuentan como elegidas
    val selected = vm.selected.filter { vm.page(it) != null }.toSet()
    val selecting = selected.isNotEmpty()
    BackHandler { if (selecting) vm.selected = emptySet() else vm.screen = Screen.Camera }
    // Guardar en una carpeta cualquiera, también una que vigile una app de sincronización
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.export {
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { vm.writePdf(it) } ?: false }.getOrDefault(false)
            // Un PDF a medias no se deja en la carpeta
            if (!ok) runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
            ok
        }
    }

    // The last change, with a way back, while the bar is shown
    val undo = vm.undo
    val res = LocalResources.current
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(undo) {
        if (undo == null) return@LaunchedEffect
        val text = if (undo.count > 0) res.getQuantityString(undo.message, undo.count, undo.count) else res.getString(undo.message)
        val result = snackbar.showSnackbar(text, undoLabel, withDismissAction = true, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) { stay(); vm.undo() } else if (vm.undo === undo) vm.keep()
    }
    // Al salir de la cuadrícula, lo borrado se borra de verdad
    DisposableEffect(Unit) { onDispose { vm.keep() } }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = {
        if (selecting) TopAppBar(
            title = { Text(pluralStringResource(R.plurals.selected_title, selected.size, selected.size)) },
            navigationIcon = { TextButton(onClick = { vm.selected = emptySet() }) { Text(stringResource(R.string.cancel)) } },
            actions = {
                TextButton(onClick = { stay(); vm.delete(selected) }) { Text(stringResource(R.string.delete)) }
                Box {
                    MoreButton { moreMenu = true }
                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.select_all)) }, onClick = {
                            moreMenu = false; vm.selectAll()
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.move_to_start)) }, onClick = {
                            moreMenu = false; stay(); vm.selectedToStart()
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.move_to_end)) }, onClick = {
                            moreMenu = false; stay(); vm.selectedToEnd()
                        })
                    }
                }
            },
        ) else TopAppBar(
            title = { Text(pluralStringResource(R.plurals.pages_title, vm.pages.size, vm.pages.size)) },
            navigationIcon = { TextButton(onClick = { vm.screen = Screen.Camera }) { Text(stringResource(R.string.add_pages)) } },
            actions = {
                // El orden de todo el documento
                Box {
                    TextButton(enabled = vm.pages.isNotEmpty(), onClick = { orderMenu = true }) { Text(stringResource(R.string.order)) }
                    DropdownMenu(expanded = orderMenu, onDismissRequest = { orderMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.select_pages)) }, onClick = {
                            orderMenu = false; vm.selected = setOfNotNull(vm.pages.firstOrNull()?.id)
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.reverse_order)) }, enabled = vm.pages.size > 1, onClick = {
                            orderMenu = false; stay(); vm.reverse()
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.by_date)) }, enabled = vm.pages.size > 1, onClick = {
                            orderMenu = false; stay(); vm.sortByDate()
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.fronts_backs)) }, enabled = vm.pages.size > 2, onClick = {
                            orderMenu = false; askBacks = true
                        })
                    }
                }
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
            PageGrid(vm, grid, selected)
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        text = { Text(stringResource(R.string.new_document_confirm)) },
        confirmButton = { TextButton(onClick = { confirmClear = false; vm.clear() }) { Text(stringResource(R.string.delete_all)) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (askBacks) BacksDialog(onDismiss = { askBacks = false }) { reversed -> askBacks = false; stay(); vm.interleave(reversed) }
}

// Three dots, for the menu of what else can be done
@Composable
private fun MoreButton(onClick: () -> Unit) {
    val more = stringResource(R.string.more)
    TextButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = more }) {
        Text("⋮", style = MaterialTheme.typography.titleLarge)
    }
}

/**
 * The pages, in rows. A touch opens a page (or, while some are selected,
 * selects it or not). Touched and held, a page follows the finger to
 * another place; held and let go without moving, it is selected.
 */
@Composable
private fun PageGrid(vm: ScannerViewModel, grid: LazyGridState, selected: Set<String>) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val drag = remember { Drag() }

    // La página bajo el dedo (una de verdad, no el texto del final)
    fun itemAt(p: Offset): LazyGridItemInfo? = grid.layoutInfo.visibleItemsInfo.firstOrNull {
        it.key != HINT && p.x >= it.offset.x && p.x < it.offset.x + it.size.width &&
            p.y >= it.offset.y && p.y < it.offset.y + it.size.height
    }

    fun tap(id: String) {
        if (vm.selected.any { vm.page(it) != null }) vm.toggle(id) else vm.screen = Screen.PageView(id)
    }

    // The dragged page takes the place of the one under the finger
    fun follow() {
        val id = drag.id ?: return
        val target = itemAt(drag.at)?.takeIf { it.key != id } ?: return
        // Si se mueve la primera visible, la cuadrícula no debe seguirla con el scroll
        if (target.index == grid.firstVisibleItemIndex || vm.pages.indexOfFirst { it.id == id } == grid.firstVisibleItemIndex)
            grid.requestScrollToItem(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
        vm.place(id, target.index)
    }

    // Cerca del borde de arriba o de abajo, la cuadrícula se desplaza sola
    LaunchedEffect(drag.id) {
        if (drag.id == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        val fastest = with(density) { 12.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val height = grid.layoutInfo.viewportSize.height
            val speed = when {
                drag.at.y < edge -> -fastest * (1 - drag.at.y / edge).coerceIn(0f, 1f)
                drag.at.y > height - edge -> fastest * (1 - (height - drag.at.y) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
            if (speed != 0f) {
                grid.scrollBy(speed)
                follow()
            }
        }
    }

    val moveEarlier = stringResource(R.string.move_earlier)
    val moveLater = stringResource(R.string.move_later)
    val holdHint = stringResource(R.string.order_hint)

    LazyVerticalGrid(
        GridCells.Adaptive(140.dp),
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    // Sostenida, la página no se abre: eso lo lleva el arrastre
                    onLongPress = {},
                    onTap = { p -> (itemAt(p)?.key as? String)?.let { tap(it) } },
                )
            }
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { p ->
                        itemAt(p)?.let {
                            drag.id = it.key as String
                            drag.at = p
                            drag.grab = p - it.offset.toOffset()
                            drag.moved = false
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDrag = { change, amount ->
                        if (drag.id != null) {
                            change.consume()
                            drag.at += amount
                            drag.moved = true
                            follow()
                        }
                    },
                    onDragEnd = {
                        // Sostenida y soltada sin moverla: queda elegida
                        drag.id?.let { if (!drag.moved) vm.toggle(it) }
                        drag.id = null
                    },
                    onDragCancel = { drag.id = null },
                )
            },
        state = grid,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        // Mientras se arrastra, solo se desplaza cerca de los bordes
        userScrollEnabled = drag.id == null,
    ) {
        itemsIndexed(vm.pages, key = { _, p -> p.id }) { i, page ->
            val dragged = page.id == drag.id
            val chosen = page.id in selected
            val place = if (dragged) Modifier.zIndex(1f).graphicsLayer {
                // Donde está el dedo, menos donde la pone la cuadrícula
                grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == page.id }?.let {
                    val t = drag.at - drag.grab - it.offset.toOffset()
                    translationX = t.x
                    translationY = t.y
                }
                scaleX = 1.06f
                scaleY = 1.06f
                shadowElevation = 12.dp.toPx()
            } else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
            Column(
                place.semantics(mergeDescendants = true) {
                    this.selected = chosen
                    onClick { tap(page.id); true }
                    onLongClick { vm.toggle(page.id); true }
                    // Con TalkBack no se arrastra: se mueve de a un puesto
                    customActions = listOf(
                        CustomAccessibilityAction(moveEarlier) { vm.move(page.id, -1); true },
                        CustomAccessibilityAction(moveLater) { vm.move(page.id, 1); true },
                    )
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    val shape = RoundedCornerShape(6.dp)
                    PageThumbnail(vm, page, Modifier.fillMaxWidth().aspectRatio(0.75f).clip(shape)
                        .then(if (chosen) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier))
                    if (chosen) Text("✓", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 7.dp, vertical = 2.dp))
                }
                Text("${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
            }
        }
        // How to move and select, under the pages
        if (vm.pages.size > 1) item(key = HINT, span = { GridItemSpan(maxLineSpan) }) {
            Text(holdHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}

// La clave del texto del final, que no es una página
private const val HINT = "hint"

/** A page being dragged: its id, the finger, and where the finger took it. */
private class Drag {
    var id by mutableStateOf<String?>(null)
    var at by mutableStateOf(Offset.Zero)
    var grab = Offset.Zero
    var moved = false
}

/** Asks how the backs were taken, before fronts and backs are put together. */
@Composable
private fun BacksDialog(onDismiss: () -> Unit, onConfirm: (backsReversed: Boolean) -> Unit) {
    var reversed by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fronts_backs_title)) },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(stringResource(R.string.fronts_backs_why))
                for ((value, label) in listOf(true to R.string.backs_reversed, false to R.string.backs_in_order)) {
                    Row(Modifier.fillMaxWidth().selectable(reversed == value, role = Role.RadioButton) { reversed = value }
                        .padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reversed == value, onClick = null)
                        Text(stringResource(label), Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(reversed) }) { Text(stringResource(R.string.put_together)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** One page, large, with what can be done to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageScreen(vm: ScannerViewModel, id: String) {
    val page = vm.page(id) ?: run { vm.screen = Screen.Pages; return }
    val index = vm.pages.indexOf(page)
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
                // Se puede deshacer desde la cuadrícula
                OutlinedButton(onClick = { vm.delete(listOf(id)); vm.screen = Screen.Pages }) { Text(stringResource(R.string.delete)) }
            }
        }
    }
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
