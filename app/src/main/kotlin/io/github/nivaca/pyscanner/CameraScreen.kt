// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La pantalla de la cámara: la imagen entera del sensor (4:3, sin recortar),
 * el contorno de la página encima, y los mandos: arriba reiniciar el
 * escaneo, la foto automática y los ajustes; abajo la importación desde la
 * galería, el disparador en el centro y la última página, que lleva a todas.
 * Vista previa, análisis y foto usan la misma imagen del sensor, así que el
 * contorno cae en su sitio y la foto es lo que se ve.
 */
package io.github.nivaca.pyscanner

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import java.util.concurrent.Executor
import java.util.concurrent.Executors

// Verde cuando va a disparar; si no, ámbar
private val Ready = Color(0xFF66BB6A)

@Composable
fun CameraScreen(vm: ScannerViewModel) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasCamera(context)) }
    var refused by remember { mutableStateOf(false) }
    var askCancel by remember { mutableStateOf(false) }
    // Sin repetir la foto, de vuelta a la página
    val stopRetake = { vm.retake?.let { vm.screen = Screen.Review(it) }; vm.retake = null }
    BackHandler(enabled = vm.retake != null) { stopRetake() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok; refused = !ok
    }
    // De vuelta de los ajustes de Android, el permiso puede haber cambiado
    LifecycleResumeEffect(Unit) {
        granted = hasCamera(context)
        onPauseOrDispose { }
    }
    // Hasta 50 fotos de la galería de una vez, en el orden en que se eligen
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris ->
        if (uris.isNotEmpty()) vm.import(uris)
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // Apaisado, los mandos van en columnas a los lados de la imagen
        val wide = maxWidth > maxHeight
        if (granted) {
            Camera(vm, Modifier.align(Alignment.Center))
        } else {
            Permission(refused, onAsk = { ask.launch(Manifest.permission.CAMERA) }, modifier = Modifier.align(Alignment.Center))
        }
        val gallery = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        // Hay algo que cancelar: una foto repetida, páginas tomadas, o una importación
        val retaking = vm.retake?.let { vm.page(it) }
        val cancellable = retaking != null || vm.pages.isNotEmpty() || vm.importing != null || vm.pending > 0
        val cancel = @Composable {
            // Al repetir una foto, «Cancelar» deja la página como estaba; si no, se reinicia el escaneo
            if (retaking != null) CornerButton(Icons.Filled.Close, R.string.cancel) { stopRetake() }
            else if (cancellable) CornerButton(Icons.Filled.RestartAlt, R.string.start_over) { askCancel = true }
        }
        if (retaking != null) RetakeHint(vm.pages.indexOf(retaking) + 1,
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = if (wide) 12.dp else 64.dp))
        val shutter = @Composable { Shutter(enabled = granted && !vm.capturing, onClick = { vm.shoot() }) }

        if (!wide) {
            // Above, three slots too: cancel, the automatic photo, the settings
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { cancel() }
                AutoChip(vm)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { SettingsButton(vm) }
            }
            ImportProgress(vm, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 132.dp))
            // Below, three slots of the same width, so the shutter is in the middle
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ImportButton(gallery) }
                shutter()
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LastPage(vm) }
            }
        } else {
            // A la izquierda: cancelar arriba, la foto automática en medio, los ajustes abajo
            Column(
                Modifier.align(Alignment.CenterStart).fillMaxHeight().safeDrawingPadding().padding(horizontal = 4.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopStart) { cancel() }
                AutoChip(vm, Modifier.padding(start = 8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomStart) { SettingsButton(vm) }
            }
            ImportProgress(vm, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 16.dp))
            // On the right, the same three slots, from top to bottom
            Column(
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LastPage(vm) }
                shutter()
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ImportButton(gallery) }
            }
        }
    }

    // Lo cancelado no se recupera: se pregunta antes
    if (askCancel) StartOverDialog(vm.pages.size + vm.pending, onDismiss = { askCancel = false }) { askCancel = false; vm.clear() }
}

// The button of the top corner: cancel a retake, or start the scan over
@Composable
private fun CornerButton(icon: ImageVector, label: Int, onClick: () -> Unit) = TextButton(onClick = onClick) {
    IconLabel(icon, stringResource(label), Color.White)
}

// Which page the next photo replaces
@Composable
private fun RetakeHint(number: Int, modifier: Modifier) = Text(
    stringResource(R.string.retake_hint, number), color = Color.Black,
    style = MaterialTheme.typography.labelLarge,
    modifier = modifier.background(Amber, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
)

// «Importando 3 de 12…», mientras llegan las fotos de la galería
@Composable
private fun ImportProgress(vm: ScannerViewModel, modifier: Modifier) {
    val (done, total) = vm.importing ?: return
    Text(
        stringResource(R.string.importing, done + 1, total), color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

// Turns the automatic photo on and off
@Composable
private fun AutoChip(vm: ScannerViewModel, modifier: Modifier = Modifier) = FilterChip(
    selected = vm.settings.autoCapture,
    onClick = { vm.settings.autoCapture(!vm.settings.autoCapture) },
    label = { Text(stringResource(R.string.auto_capture)) },
    leadingIcon = { Icon(Icons.Filled.AutoMode, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
    colors = FilterChipDefaults.filterChipColors(labelColor = Color.White, iconColor = Color.White),
    modifier = modifier,
)

@Composable
private fun SettingsButton(vm: ScannerViewModel) = TextButton(onClick = { vm.screen = Screen.Settings }) {
    IconLabel(Icons.Outlined.Settings, stringResource(R.string.settings), Color.White)
}

// La galería, con un borde para que se vea también sobre la imagen clara
@Composable
private fun ImportButton(onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.35f)),
) {
    IconLabel(Icons.Outlined.PhotoLibrary, stringResource(R.string.import_photos), Color.White)
}

/**
 * The last page, with how many there are (those still being looked for
 * too, with a spinner over it); it leads to the pages.
 */
@Composable
private fun LastPage(vm: ScannerViewModel) {
    val last = vm.pages.lastOrNull()
    if (last == null && vm.pending == 0) return
    val count = vm.pages.size + vm.pending
    val done = stringResource(R.string.done_pages, count)
    val shape = RoundedCornerShape(6.dp)
    val frame = Modifier.size(width = 52.dp, height = 68.dp).clip(shape).border(2.dp, Color.White, shape)
    BadgedBox(badge = { Badge { Text("$count") } }) {
        Box(contentAlignment = Alignment.Center) {
            if (last != null) PageThumbnail(vm, last, frame
                .clickable { vm.screen = Screen.Review(last.id) }
                .semantics { contentDescription = done; role = Role.Button }, smallSpinner = true)
            else Box(frame.background(Color.DarkGray))
            // Una foto en camino: la cámara ya puede tomar la siguiente
            if (vm.pending > 0) CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
        }
    }
}

// El botón redondo del disparador
@Composable
private fun Shutter(enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.take_photo)
    Box(
        Modifier.size(76.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape).padding(8.dp)
            .clip(CircleShape).background(if (enabled) Color.White else Color.Gray)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }
    )
}

@Composable
private fun Permission(refused: Boolean, onAsk: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    Column(
        modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.camera_why), color = Color.White, textAlign = TextAlign.Center)
        if (refused) {
            // Tras una negativa, Android puede no volver a mostrar su
            // diálogo: el permiso se da en los ajustes de la app
            Button(onClick = {
                context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)))
            }) { IconLabel(Icons.Outlined.Settings, stringResource(R.string.open_settings)) }
        } else {
            Button(onClick = onAsk) { IconLabel(Icons.Outlined.PhotoCamera, stringResource(R.string.allow_camera)) }
        }
    }
}

private fun hasCamera(context: Context) =
    context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** The camera's image and the outline over it, with the photo taken on [ScannerViewModel.shutter]. */
@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun Camera(vm: ScannerViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
    var outline by remember { mutableStateOf(Outline(null, 0f, 3f / 4f)) }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    // Focal length and the sensor's long side, in mm, for the real proportions
    var optics by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    // La cámara, para el zoom; y el zoom pedido, de 1 al máximo que permite
    var bound by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var ratio by remember { mutableFloatStateOf(1f) }
    val worker = remember(owner) { Executors.newSingleThreadExecutor() }

    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            val use = useCases(view, worker, vm, onOutline = { o -> context.mainExecutor.execute { outline = o } })
            capture = use.second
            provider.unbindAll()
            // CameraX opens and closes the camera with the lifecycle of the window
            val camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, use.first)
            bound = camera
            // Una cámara recién abierta empieza sin zoom
            ratio = 1f
            optics = runCatching {
                val info = Camera2CameraInfo.from(camera.cameraInfo)
                val focal = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                val sensor = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                if (focal != null && sensor != null) focal to maxOf(sensor.width, sensor.height) else null
            }.getOrNull()
        }, context.mainExecutor)
        onDispose {
            // Al salir, la cámara queda libre para otras apps
            if (future.isDone) future.get().unbindAll()
            capture = null
            bound = null
            // Después de soltar la cámara: CameraX aún puede usar el hilo del análisis
            worker.shutdown()
        }
    }

    // Cada vez que se pide una foto (disparador, tecla de volumen, automática);
    // una pedida antes de que la cámara esté lista se toma en cuanto lo está
    var taken by remember { mutableIntStateOf(vm.shutter) }
    LaunchedEffect(vm.shutter, capture) {
        val c = capture ?: return@LaunchedEffect
        if (vm.shutter == taken) return@LaunchedEffect
        taken = vm.shutter
        vm.capturing(true)
        // Con zoom, la foto es un recorte: la focal efectiva crece con él
        val zoom = bound?.cameraInfo?.zoomState?.value?.zoomRatio ?: 1f
        takePhoto(c, vm, optics?.let { (f, s) -> f * zoom to s })
    }

    // La imagen con la forma del sensor, centrada; el contorno en la misma caja
    // (sin fillMaxWidth: apaisada, la altura manda y la imagen no se sale)
    // Pinch to zoom the camera; a double tap goes back to 1×. Never under 1×:
    // on some phones that is the ultra-wide lens, whose distortion bends the page
    val zoomTo = { r: Float ->
        bound?.let { cam ->
            val most = cam.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
            ratio = r.coerceIn(1f, maxOf(1f, most))
            cam.cameraControl.setZoomRatio(ratio)
        }
    }
    Box(
        modifier.aspectRatio(outline.aspect)
            .pointerInput(Unit) { detectTransformGestures { _, _, zoom, _ -> if (zoom != 1f) zoomTo(ratio * zoom) } }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoomTo(1f) }) },
    ) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        PageOutline(outline, Modifier.fillMaxSize())
        if (vm.capturing) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
        // How much it is zoomed, while it is
        if (ratio > 1.04f) Text(
            stringResource(R.string.zoom_ratio, ratio), color = Color.White, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private fun useCases(view: PreviewView, worker: Executor, vm: ScannerViewModel, onOutline: (Outline) -> Unit): Pair<UseCaseGroup, ImageCapture> {
    // Todo en 4:3, la forma del sensor: nada se recorta
    val ratio = AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
    val preview = Preview.Builder()
        .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ratio).build())
        .build().also { it.surfaceProvider = view.surfaceProvider }
    val analysis = ImageAnalysis.Builder()
        // CameraX picks a small size, near 640 × 480
        .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ratio).build())
        // Si el análisis se retrasa, se salta a lo más reciente
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .build()
    analysis.setAnalyzer(worker, PageAnalyzer(
        finder = { vm.finder },
        auto = { vm.settings.autoCapture && !vm.capturing },
        onOutline = onOutline,
        onShoot = { android.os.Handler(android.os.Looper.getMainLooper()).post { vm.shoot() } },
    ))
    // The photo: about 12 megapixels, 4:3, taken as fast as the camera can.
    // A page is made at 300 dpi at most (an A4 is 3508 pixels long), so a
    // larger photo only takes longer, and quality comes from the light anyway
    val capture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ratio)
            .setResolutionStrategy(ResolutionStrategy(android.util.Size(4000, 3000), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
            .build())
        .build()
    val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(analysis).addUseCase(capture).build()
    return group to capture
}

private fun takePhoto(capture: ImageCapture, vm: ScannerViewModel, optics: Pair<Float, Float>?) {
    // Not on the analysis thread, where it would wait for a frame to end; and
    // never shut, so a photo that fails while the camera goes can still say so
    capture.takePicture(Dispatchers.Default.asExecutor(), object : ImageCapture.OnImageCapturedCallback() {
        override fun onCaptureSuccess(image: ImageProxy) {
            // El JPEG tal como sale, y cuánto hay que girarlo
            val buffer = image.planes[0].buffer.apply { rewind() }
            val jpeg = ByteArray(buffer.remaining()).also { buffer.get(it) }
            val rotation = image.imageInfo.rotationDegrees
            image.close()
            vm.addPhoto(jpeg, rotation, optics?.first, optics?.second)
        }

        override fun onError(exception: ImageCaptureException) {
            vm.capturing(false)
            vm.message = R.string.photo_failed
        }
    })
}

/** The page's outline over the preview; it fills in as the automatic photo nears. */
@Composable
private fun PageOutline(outline: Outline, modifier: Modifier) {
    Canvas(modifier) {
        val quad = outline.quad ?: return@Canvas
        val path = Path().apply {
            quad.corners.forEachIndexed { i, p ->
                val at = Offset((p.x * size.width).toFloat(), (p.y * size.height).toFloat())
                if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
            }
            close()
        }
        val color = if (outline.progress > 0.66f) Ready else Amber
        drawPath(path, color.copy(alpha = 0.15f + 0.35f * outline.progress))
        drawPath(path, color, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
    }
}
