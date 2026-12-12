// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La revisión del escaneo: las páginas una a una, grandes, que se pasan con
 * el dedo. Arriba, el nombre del documento (se cambia tocándolo), en qué
 * página se está y el paso a todas; debajo de la página, una tira con
 * todas, para saltar a cualquiera o añadir más; luego las herramientas de
 * la página que se ve, en una barra redondeada, y al final reiniciar el
 * escaneo o exportarlo, con las salidas en una hoja que sube desde abajo.
 */
package io.github.nivaca.pyscanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nivaca.pyscanner.imageprocessing.Filter
import kotlinx.coroutines.launch

@Composable
fun ReviewScreen(vm: ScannerViewModel, id: String) {
    if (vm.pages.isEmpty()) {
        LaunchedEffect(Unit) { vm.screen = Screen.Camera }
        return
    }
    val pager = rememberPagerState(initialPage = vm.pages.indexOfFirst { it.id == id }.coerceAtLeast(0)) { vm.pages.size }
    val current = vm.pages.getOrNull(pager.currentPage) ?: vm.pages.last()
    vm.viewed = current.id
    // En la pantalla y no en la hoja: la respuesta del diálogo de carpetas llega con la hoja ya cerrada
    val exports = rememberExports(vm)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var filters by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var startOver by remember { mutableStateOf(false) }
    // El zoom de la página mostrada: otra página, un giro o un recorte empiezan sin él; un filtro, no
    val zoom = remember { ZoomState() }
    LaunchedEffect(current.id, current.rotation, current.quad) { zoom.reset() }
    // Back first leaves the zoom, then the review
    BackHandler { if (zoom.zoomed) zoom.reset() else vm.screen = Screen.Camera }
    // The way back from a deletion, as in the grid
    UndoBar(vm, snackbar)
    val colors = MaterialTheme.colorScheme

    // Surface: el texto toma los colores oscuros de esta pantalla
    Surface(Modifier.fillMaxSize(), color = colors.surface) {
        BoxWithConstraints {
            // Apaisada, los mandos van en una columna junto a la página;
            // con poca altura, sin la tira: la página manda
            val wide = maxWidth > maxHeight
            val roomy = !wide && maxHeight >= 600.dp
            val stage: @Composable (Modifier) -> Unit = { modifier ->
                // The pages, one at a time
                Box(modifier.background(colors.surfaceContainerLowest)) {
                    // Con zoom, un dedo mueve la página y no pasa a otra
                    HorizontalPager(
                        pager, Modifier.fillMaxSize(), pageSpacing = 16.dp, userScrollEnabled = !zoom.zoomed,
                        key = { vm.pages.getOrNull(it)?.id ?: it },
                    ) { i ->
                        vm.pages.getOrNull(i)?.let {
                            // Only the page shown takes the zoom; the others stay whole
                            val mine = i == pager.currentPage
                            Box(Modifier.fillMaxSize().clipToBounds().then(if (mine) Modifier.zoomable(zoom) else Modifier)) {
                                // Ampliada, la página se lee con todos sus píxeles
                                PageThumbnail(
                                    vm, it, Modifier.fillMaxSize().padding(16.dp),
                                    maxSide = if (mine && zoom.zoomed) 4000 else 2000, background = Color.Transparent,
                                )
                            }
                        }
                    }
                    if (!current.found) Text(
                        stringResource(R.string.no_outline), color = colors.onErrorContainer, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                            .background(colors.errorContainer, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            val controls = @Composable {
                // Los filtros, cuando se piden, encima de las herramientas
                if (filters) Filters(vm, current)
                // Tools of the page shown, in a rounded bar
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(28.dp), color = colors.surfaceContainerHigh,
                ) {
                    Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                        Tool(Icons.Outlined.PhotoCamera, R.string.retake) { vm.retake = current.id; vm.screen = Screen.Camera }
                        Tool(Icons.Filled.Crop, R.string.crop) { vm.screen = Screen.Corners(current.id) }
                        Tool(Icons.AutoMirrored.Filled.RotateRight, R.string.rotate) { vm.rotate(current.id) }
                        Tool(Icons.Filled.Tune, R.string.filters, selected = filters) { filters = !filters }
                        Tool(Icons.Outlined.Delete, R.string.delete) {
                            // La última página se lleva el escaneo entero: se pregunta
                            if (vm.pages.size == 1) startOver = true else vm.delete(listOf(current.id))
                        }
                    }
                }
                // Empezar de cero, o sacar el documento
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { startOver = true }, Modifier.height(52.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                        IconLabel(Icons.Filled.RestartAlt, stringResource(R.string.start_over))
                    }
                    Button(enabled = !vm.exporting, onClick = { sheet = true }, modifier = Modifier.weight(1f).height(52.dp)) {
                        IconLabel(Icons.Outlined.IosShare, stringResource(R.string.export))
                    }
                }
            }
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(vm, pager.currentPage, onRename = { renaming = true })
                // Una línea fina mientras se hace la página o se exporta
                WorkBar(vm, vm.exporting || current.id in vm.busy, thin = true)
                if (wide) Row(Modifier.weight(1f)) {
                    stage(Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.width(360.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) { controls() }
                } else {
                    stage(Modifier.weight(1f).fillMaxWidth())
                    if (roomy) Strip(vm, pager.currentPage) { i -> scope.launch { pager.animateScrollToPage(i) } }
                    controls()
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 150.dp))
        }
    }

    if (renaming) RenameDialog(vm.title, onDismiss = { renaming = false }) { vm.rename(it); renaming = false }
    if (startOver) StartOverDialog(vm.pages.size, onDismiss = { startOver = false }) { startOver = false; vm.clear() }
    if (sheet) ExportSheet(vm, exports) { sheet = false }
}

// Back, the name with where one is, and the way to all the pages
@Composable
private fun TopBar(vm: ScannerViewModel, shown: Int, onRename: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val rename = stringResource(R.string.rename_title)
    Row(Modifier.fillMaxWidth().height(64.dp).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.screen = Screen.Camera }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
        }
        // El nombre con un lápiz: se toca para cambiarlo
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClickLabel = rename, onClick = onRename)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(vm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp).size(16.dp))
            }
            Text(stringResource(R.string.page_title, shown + 1, vm.pages.size),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        IconButton(onClick = { vm.screen = Screen.Pages }) {
            Icon(Icons.Filled.GridView, stringResource(R.string.all_pages))
        }
    }
}

/**
 * Every page, small, in a row: the one shown is framed, a touch goes to
 * another, and the last place adds pages from the camera.
 */
@Composable
private fun Strip(vm: ScannerViewModel, shown: Int, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val strip = rememberLazyListState()
    // La página que se ve, siempre a la vista en la tira
    LaunchedEffect(shown) {
        val seen = strip.layoutInfo.visibleItemsInfo
        if (seen.size < 2 || shown <= seen.first().index || shown >= seen.last().index)
            strip.animateScrollToItem((shown - 2).coerceAtLeast(0))
    }
    val shape = RoundedCornerShape(6.dp)
    val thumb = Modifier.size(width = 44.dp, height = 58.dp).clip(shape)
    val total = vm.pages.size
    LazyRow(
        state = strip, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(vm.pages, key = { _, p -> p.id }) { i, page ->
            val here = i == shown
            val label = stringResource(R.string.page_title, i + 1, total)
            PageThumbnail(vm, page, thumb
                .border(if (here) 2.dp else 1.dp, if (here) colors.primary else colors.outlineVariant, shape)
                .clickable(role = Role.Button) { onPick(i) }
                .semantics { contentDescription = label; selected = here },
                maxSide = 160, smallSpinner = true)
        }
        item(key = "add") {
            Box(thumb.border(1.dp, colors.outline, shape).clickable(role = Role.Button) { vm.screen = Screen.Camera },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AddAPhoto, stringResource(R.string.add_more), tint = colors.primary)
            }
        }
    }
}

/** One tool: its icon in a pill, lit while its panel is open, over its name. */
@Composable
private fun RowScope.Tool(icon: ImageVector, label: Int, selected: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(width = 52.dp, height = 30.dp).clip(CircleShape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant)
        }
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1,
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
