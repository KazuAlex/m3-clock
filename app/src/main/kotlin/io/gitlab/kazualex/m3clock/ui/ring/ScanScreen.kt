// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.camera.core.CameraSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.WindowLayout
import io.gitlab.kazualex.m3clock.ui.components.ScaledBox
import io.gitlab.kazualex.m3clock.ui.tablet.FullScreen
import io.gitlab.kazualex.m3clock.ui.windowLayout
import java.util.concurrent.Executors

private val DARK = Color(0xFF121212)
private val DARK_BUTTON = Color(0xFF333333)

/** Shows the camera until a QR code is found. [onCannotScan] offers a way out when there is an alarm to dismiss. */
@Composable
fun ScanScreen(
    title: String,
    text: String,
    onCode: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onCannotScan: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(context.canUseCamera()) }
    var controller by remember { mutableStateOf<LifecycleCameraController?>(null) }
    LifecycleResumeEffect(Unit) {
        hasPermission = context.canUseCamera()
        onPauseOrDispose {}
    }

    Box(modifier.fillMaxSize().background(DARK)) {
        if (hasPermission) CameraView(onCode, onStart = { controller = it }, modifier = Modifier.fillMaxSize())
        val layout = windowLayout()
        val target = @Composable { place: Modifier ->
            if (hasPermission) {
                Frame(place, maxScale = if (layout.isTablet) 1.6f else 1f)
            } else {
                CameraRequest(onAllow = { hasPermission = true })
            }
        }
        val wayOut = @Composable {
            onCannotScan?.let { DarkButton(R.drawable.ic_calculate, stringResource(R.string.cannot_scan), it) }
        }
        if (layout.isTablet) {
            FullScreen(
                isWide = layout == WindowLayout.WideTablet,
                first = target
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(48.dp)
                ) {
                    ScanTexts(title, text)
                    wayOut()
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(top = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ScanTexts(title, text, Modifier.padding(horizontal = 32.dp, vertical = 16.dp))
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { target(Modifier) }
                wayOut()
                Spacer(Modifier.height(32.dp))
            }
        }
        Row(Modifier.fillMaxWidth().safeDrawingPadding().padding(4.dp), Arrangement.SpaceBetween) {
            IconButton(onClose, colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
            controller?.let { TorchButton(it) }
        }
    }
}

@Composable
private fun ScanTexts(title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

private fun Context.canUseCamera() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
private fun CameraView(
    onCode: (String) -> Unit,
    onStart: (LifecycleCameraController) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCode by rememberUpdatedState(onCode)
    val currentOnStart by rememberUpdatedState(onStart)
    val controller = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }
    DisposableEffect(controller, lifecycleOwner) {
        val analysis = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(context)
        controller.setImageAnalysisAnalyzer(analysis, QrCodeAnalyzer { code -> main.execute { currentOnCode(code) } })
        controller.bindToLifecycle(lifecycleOwner)
        currentOnStart(controller)
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            analysis.shutdown()
        }
    }
    AndroidView(
        factory = { PreviewView(it).apply { this.controller = controller } },
        modifier = modifier
    )
}

@Composable
private fun TorchButton(controller: LifecycleCameraController) {
    var isOn by remember { mutableStateOf(false) }
    IconToggleButton(
        checked = isOn,
        onCheckedChange = {
            isOn = it
            controller.enableTorch(it)
        },
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = Color.White,
            checkedContainerColor = Color.White,
            checkedContentColor = DARK
        )
    ) {
        Icon(painterResource(R.drawable.ic_flashlight), stringResource(R.string.flashlight))
    }
}

/** Four corners showing where to put the code. */
@Composable
private fun Frame(modifier: Modifier = Modifier, maxScale: Float = 1f) {
    val scheme = MaterialTheme.colorScheme
    // Of the two, the one that stands out on a dark background.
    val color = if (scheme.surface.luminance() < 0.5f) scheme.primary else scheme.inversePrimary
    ScaledBox(300.dp, modifier, maxScale) {
        Canvas(Modifier.matchParentSize()) {
            val inset = 4.dp.toPx()
            val radius = 40.dp.toPx()
            val line = 72.dp.toPx()
            val square = Size(size.width - 2 * inset, size.height - 2 * inset)
            val corners = listOf(
                Offset.Zero,
                Offset(size.width - line, 0f),
                Offset(0f, size.height - line),
                Offset(size.width - line, size.height - line)
            )
            corners.forEach { corner ->
                clipRect(corner.x, corner.y, corner.x + line, corner.y + line) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(inset, inset),
                        size = square,
                        cornerRadius = CornerRadius(radius),
                        style = Stroke(8.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraRequest(onAllow: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val request = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        when {
            isGranted -> onAllow()

            // Android no longer asks after two refusals: only the settings are left.
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false ->
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                )
        }
    }
    Column(
        modifier = Modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.camera_needed),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        DarkButton(R.drawable.ic_qr_scanner, stringResource(R.string.allow_camera)) {
            request.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
private fun DarkButton(icon: Int, text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(56.dp),
        colors = ButtonDefaults.buttonColors(DARK_BUTTON, Color.White)
    ) {
        Icon(painterResource(icon), null)
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
    }
}
