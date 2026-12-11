// SPDX-License-Identifier: GPL-3.0-or-later
/*
 * La ventana principal: la vista de la cámara, para fotografiar páginas.
 * Si falta el permiso de la cámara, lo explica y lo pide. Al arrancar carga
 * OpenCV (su biblioteca nativa va en el APK) y lo dice en la línea de
 * estado, abajo.
 */
package io.github.nivaca.pyscanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // OpenCV's native library is inside the APK; load it once, here
        val openCv = if (OpenCVLoader.initLocal()) Core.VERSION else null
        setContent {
            ScannerTheme {
                Surface(Modifier.fillMaxSize()) {
                    MainScreen(openCv)
                }
            }
        }
    }
}

/** The camera, or the request for its permission; [openCv] is the loaded version, or null. */
@Composable
private fun MainScreen(openCv: String?) {
    val context = LocalContext.current
    // Si ya se concedió antes, no se vuelve a preguntar
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    // Whether Android already said no once (then the button opens the settings)
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        refused = !ok
    }

    // De vuelta de los ajustes de Android, el permiso puede haber cambiado
    LifecycleResumeEffect(Unit) {
        granted = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }

    Box(Modifier.fillMaxSize()) {
        if (granted) {
            CameraPreview(Modifier.fillMaxSize())
        } else {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.camera_why), textAlign = TextAlign.Center)
                if (refused) {
                    // Tras una negativa, Android puede no volver a mostrar
                    // su diálogo: el permiso se da en los ajustes de la app.
                    Button(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                   Uri.fromParts("package", context.packageName, null))
                        )
                    }) { Text(stringResource(R.string.open_settings)) }
                } else {
                    Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) {
                        Text(stringResource(R.string.allow_camera))
                    }
                }
            }
        }

        // La línea de estado, abajo, sobre la imagen de la cámara
        Text(
            text = if (openCv != null) stringResource(R.string.opencv_ready, openCv)
                   else stringResource(R.string.opencv_missing),
            color = if (granted) Color.White else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .safeDrawingPadding().padding(12.dp),
        )
    }
}
