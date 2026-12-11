// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La revisión del escaneo: las páginas una a una, grandes, que se pasan con
 * el dedo. Arriba, el nombre del documento (se cambia tocándolo) y
 * compartir; abajo, las herramientas de la página que se ve (repetir la
 * foto, recortar, girar, filtros, ordenar, borrar), seguir escaneando y
 * guardar el PDF, con las demás salidas en un menú.
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowUp

import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nivaca.pyscanner.imageprocessing.Filter

// Las barras, casi negras; la página, sobre un gris oscuro
private val Bars = Color(0xFF111111)
private val Stage = Color(0xFF2B2B2B)

@Composable
fun ReviewScreen(vm: ScannerViewModel, id: String) {
    if (vm.pages.isEmpty()) {
        LaunchedEffect(Unit) { vm.screen = Screen.Camera }
        return
    }
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = vm.pages.indexOfFirst { it.id == id }.coerceAtLeast(0)) { vm.pages.size }
    val current = vm.pages.getOrNull(pager.currentPage) ?: vm.pages.last()
    vm.viewed = current.id
    val savePdf = rememberSavePdf(vm)
    val snackbar = remember { SnackbarHostState() }
    var filters by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var lastPage by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    BackHandler { vm.screen = Screen.Camera }
    // The way back from a deletion, as in the grid
    UndoBar(vm, snackbar)

    Box(Modifier.fillMaxSize().background(Bars)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Arriba: volver a la cámara, el nombre del documento y compartir
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.screen = Screen.Camera }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Title(vm.title) { renaming = true }
                }
                IconButton(enabled = !vm.exporting, onClick = { vm.export { sharePdf(context, vm) } }) {
                    Icon(Icons.Filled.Share, stringResource(R.string.share_pdf), tint = Color.White)
                }
            }
            // Una línea fina mientras se hace la página o se exporta
            if (vm.exporting || current.id in vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp))
            else Spacer(Modifier.height(3.dp))

            // The pages, one at a time, with the number of the one shown
            Box(Modifier.weight(1f).fillMaxWidth().background(Stage)) {
                HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 16.dp, key = { vm.pages.getOrNull(it)?.id ?: it }) { i ->
                    vm.pages.getOrNull(i)?.let {
                        PageThumbnail(vm, it, Modifier.fillMaxSize().padding(20.dp), maxSide = 2000, background = Color.Transparent)
                    }
                }
                if (!current.found) Text(
                    stringResource(R.string.no_outline), color = Color.White, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Text(
                    stringResource(R.string.page_title, pager.currentPage + 1, vm.pages.size), color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            // Los filtros, cuando se piden, encima de las herramientas
            if (filters) Filters(vm, current)

            // Tools of the page shown, each an icon with its name
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                Tool(Icons.Outlined.PhotoCamera, R.string.retake) { vm.retake = current.id; vm.screen = Screen.Camera }
                Tool(Icons.Filled.Crop, R.string.crop) { vm.screen = Screen.Corners(current.id) }
                Tool(Icons.AutoMirrored.Filled.RotateRight, R.string.rotate) { vm.rotate(current.id) }
                Tool(Icons.Filled.Tune, R.string.filters, selected = filters) { filters = !filters }
                Tool(Icons.Filled.GridView, R.string.reorder) { vm.screen = Screen.Pages }
                Tool(Icons.Outlined.Delete, R.string.delete) {
                    // La última página se lleva el escaneo entero: se pregunta
                    if (vm.pages.size == 1) lastPage = true else vm.delete(listOf(current.id))
                }
            }

            // Seguir escaneando, o guardar; lo demás, en el menú de la flecha
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { vm.screen = Screen.Camera }, modifier = Modifier.weight(1f).height(48.dp),
                    border = BorderStroke(1.5.dp, Color.White),
                    // Menos margen: el texto en español es largo
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { IconLabel(Icons.Outlined.AddAPhoto, stringResource(R.string.keep_scanning), Color.White) }
                Row(
                    Modifier.weight(1f).height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val on = MaterialTheme.colorScheme.onPrimary
                    Row(Modifier.weight(1f).fillMaxHeight().clickable(enabled = !vm.exporting, role = Role.Button) { savePdf() }
                        .padding(start = 8.dp, end = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        // El mismo tipo de letra que un botón de Material
                        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                            IconLabel(Icons.Outlined.PictureAsPdf, stringResource(R.string.save_pdf_short), on)
                        }
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 12.dp).background(on.copy(alpha = 0.5f)))
                    Box(Modifier.width(40.dp).fillMaxHeight().clickable(enabled = !vm.exporting, role = Role.Button) { menu = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.more), tint = on)
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            MenuItem(Icons.Filled.Share, stringResource(R.string.share_pdf)) {
                                menu = false; vm.export { sharePdf(context, vm) }
                            }
                            MenuItem(Icons.Outlined.Image, stringResource(R.string.share_images)) {
                                menu = false; vm.export { shareImages(context, vm) }
                            }
                            MenuItem(Icons.AutoMirrored.Outlined.NoteAdd, stringResource(R.string.new_document)) {
                                menu = false; confirmClear = true
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 140.dp))
    }

    if (renaming) RenameDialog(vm.title, onDismiss = { renaming = false }) { vm.rename(it); renaming = false }
    if (lastPage) AlertDialog(
        onDismissRequest = { lastPage = false },
        title = { Text(stringResource(R.string.cancel_scan_title)) },
        text = { Text(pluralStringResource(R.plurals.cancel_scan_pages, 1, 1)) },
        confirmButton = { TextButton(onClick = { lastPage = false; vm.clear() }) { Text(stringResource(R.string.cancel_scan)) } },
        dismissButton = { TextButton(onClick = { lastPage = false }) { Text(stringResource(R.string.keep_scanning)) } },
    )
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        text = { Text(stringResource(R.string.new_document_confirm)) },
        confirmButton = { TextButton(onClick = { confirmClear = false; vm.clear() }) { Text(stringResource(R.string.delete_all)) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

// El nombre, subrayado de puntos: se toca para cambiarlo
@Composable
private fun Title(title: String, onClick: () -> Unit) {
    val line = Color.White.copy(alpha = 0.7f)
    Text(
        title, color = Color.White, style = MaterialTheme.typography.titleMedium,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .drawBehind {
                val dash = 2.dp.toPx()
                drawLine(line, Offset(0f, size.height + dash), Offset(size.width, size.height + dash), strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
            },
    )
}

/** One tool: its icon over its name; [selected] while its panel is open. */
@Composable
private fun RowScope.Tool(icon: ImageVector, label: Int, selected: Boolean = false, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.primary else Color.White
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Text(stringResource(label), color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

// Los modos de limpieza de la página que se ve, y el mismo para todas
@Composable
private fun Filters(vm: ScannerViewModel, page: Page) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        for (f in Filter.entries) {
            FilterChip(selected = page.filter == f, onClick = { vm.setFilter(page.id, f) }, label = { Text(stringResource(filterName(f))) })
        }
        TextButton(enabled = vm.pages.any { it.filter != page.filter }, onClick = { vm.setFilterAll(page.filter) }) {
            IconLabel(Icons.Filled.DoneAll, stringResource(R.string.apply_all))
        }
    }
}

/** Asks for the document's name, with the old one selected. */
@Composable
private fun RenameDialog(old: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(TextFieldValue(old, TextRange(0, old.length))) }
    // El campo recibe el foco, y con él el teclado
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.focusRequester(focus)) },
        confirmButton = {
            TextButton(enabled = name.text.isNotBlank(), onClick = { onRename(name.text) }) { Text(stringResource(R.string.rename)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
