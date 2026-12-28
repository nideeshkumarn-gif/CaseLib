package com.nucmed.caselib.ui

import androidx.compose.foundation.layout.heightIn
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.hardware.camera2.CaptureRequest
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nucmed.caselib.LibraryViewModel
import com.nucmed.caselib.data.ImageStore
import java.util.Locale
import kotlin.math.roundToInt

/** White-balance presets. Index 1 (≈6500 K) matches typical medical displays (D65). */
private val WB_MODES = listOf(
    "Auto" to CaptureRequest.CONTROL_AWB_MODE_AUTO,
    "Monitor 6500K" to CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
    "Daylight" to CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
    "Fluorescent" to CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT,
    "Warm" to CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
)

private val CamBg = Color(0xFF06090E)
private val Chip = Color(0xFF9AA4B2)

@Composable
fun CameraScreen(
    vm: LibraryViewModel,
    caseId: Long,
    label: String,
    date: Long,
    note: String,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().background(CamBg).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Camera permission is needed to capture images.", color = Color.White)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onDone) { Text("Back", color = Color.White) }
        }
        return
    }
    CameraContent(vm, caseId, label, date, note, onDone)
}

@SuppressLint("ClickableViewAccessibility")
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun CameraContent(
    vm: LibraryViewModel,
    caseId: Long,
    label: String,
    date: Long,
    note: String,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var monitorMode by remember { mutableStateOf(true) }
    var wb by remember { mutableIntStateOf(1) }
    var aeLock by remember { mutableStateOf(false) }
    var ev by remember { mutableIntStateOf(0) }
    var grid by remember { mutableStateOf(true) }
    var count by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                p.unbindAll()
                camera = p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            } catch (e: Exception) {
                Toast.makeText(context, "Camera unavailable: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbindAll() }
    }

    fun monitorEv(cam: Camera): Int {
        val st = cam.cameraInfo.exposureState
        if (!st.isExposureCompensationSupported) return 0
        val step = st.exposureCompensationStep.toFloat()
        if (step <= 0f) return 0
        return (-0.7f / step).roundToInt()
            .coerceIn(st.exposureCompensationRange.lower, st.exposureCompensationRange.upper)
    }

    // First bind: apply monitor preset
    LaunchedEffect(camera) {
        val cam = camera ?: return@LaunchedEffect
        if (monitorMode) ev = monitorEv(cam)
    }
    LaunchedEffect(camera, wb, aeLock) {
        val cam = camera ?: return@LaunchedEffect
        Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(
            CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, WB_MODES[wb].second)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, aeLock)
                .setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)
                .build()
        )
    }
    LaunchedEffect(camera, ev) {
        val cam = camera ?: return@LaunchedEffect
        if (cam.cameraInfo.exposureState.isExposureCompensationSupported) {
            cam.cameraControl.setExposureCompensationIndex(ev)
        }
    }

    fun capture() {
        if (busy) return
        busy = true
        val file = ImageStore.newFile(context)
        imageCapture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    vm.addImageFile(caseId, file, label, date, note)
                    count += 1
                    busy = false
                }

                override fun onError(exception: ImageCaptureException) {
                    busy = false
                    Toast.makeText(context, "Capture failed: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    Column(Modifier.fillMaxSize().background(CamBg).statusBarsPadding().navigationBarsPadding()) {
        // Top bar
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(Icons.Outlined.Close, "Close camera", onDone)
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = {
                    monitorMode = !monitorMode
                    val cam = camera
                    if (monitorMode) {
                        wb = 1; if (cam != null) ev = monitorEv(cam)
                    } else {
                        wb = 0; ev = 0; aeLock = false
                    }
                },
                shape = RoundedCornerShape(18.dp),
                color = if (monitorMode) ToolTealSoft.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.DesktopWindows, null,
                        tint = if (monitorMode) ToolTealSoft else Chip, modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (monitorMode) "  Monitor mode on" else "  Monitor mode off",
                        color = if (monitorMode) ToolTealSoft else Chip,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            GlassIconButton(Icons.Outlined.GridOn, if (grid) "Hide grid" else "Show grid") { grid = !grid }
        }

        // Viewfinder
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1A1F27))
        ) {
            AndroidView(
                factory = {
                    previewView.apply {
                        setOnTouchListener { v, ev2 ->
                            if (ev2.action == MotionEvent.ACTION_UP) {
                                val pt = meteringPointFactory.createPoint(ev2.x, ev2.y)
                                camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(pt).build())
                                v.performClick()
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (grid) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Color.White.copy(alpha = 0.25f)
                    for (k in 1..2) {
                        val x = size.width * k / 3f
                        val y = size.height * k / 3f
                        drawLine(c, Offset(x, 0f), Offset(x, size.height), 1.5f)
                        drawLine(c, Offset(0f, y), Offset(size.width, y), 1.5f)
                    }
                }
            }
            Text(
                "Hold parallel to the screen · dim room lights · tap to focus",
                color = Color.White, fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .background(CamBg.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
            Text(
                "$label · ${fmtDate(date)}",
                color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .background(CamBg.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // Settings
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingButton("White bal.", WB_MODES[wb].first, wb != 0, Modifier.weight(1.4f)) {
                wb = (wb + 1) % WB_MODES.size
            }
            val step = camera?.cameraInfo?.exposureState?.exposureCompensationStep?.toFloat() ?: 0f
            SettingButton(
                "Exposure", String.format(Locale.US, "%+.1f EV", ev * step), ev != 0, Modifier.weight(1f)
            ) { ev = 0 }
            SettingButton("AE lock", if (aeLock) "Locked" else "Off", aeLock, Modifier.weight(1f)) {
                aeLock = !aeLock
            }
        }
        val st = camera?.cameraInfo?.exposureState
        if (st != null && st.isExposureCompensationSupported) {
            val lo = st.exposureCompensationRange.lower
            val hi = st.exposureCompensationRange.upper
            Slider(
                value = ev.toFloat(),
                onValueChange = { ev = it.roundToInt() },
                valueRange = lo.toFloat()..hi.toFloat(),
                steps = (hi - lo - 1).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = ToolTealSoft,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Shutter row
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (count == 0) "" else "$count saved",
                color = Chip, fontSize = 13.sp, modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(78.dp)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = { capture() },
                    shape = CircleShape,
                    color = if (busy) Color.White.copy(alpha = 0.5f) else Color.White,
                    modifier = Modifier.fillMaxSize()
                ) {}
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ToolTeal)
                ) { Text("Done", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun SettingButton(
    title: String,
    value: String,
    active: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) ToolTealSoft.copy(alpha = 0.10f) else Color.Transparent,
        border = BorderStroke(1.dp, if (active) ToolTealSoft.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f)),
        modifier = modifier.heightIn(min = 58.dp)
    ) {
        // Wraps its content (at least 58 dp tall) – must not fill the screen, or the preview and shutter disappear
        Column(
            Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 11.sp, color = Color(0xFFAEB7C4))
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
        }
    }
}
