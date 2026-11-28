package com.anto426.uniapp.ui.scanner

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal actual fun UniQrScannerPlatformHost(
    onScanned: (String) -> Unit,
    onClose: () -> Unit,
    permissionOverlay: @Composable (
        status: QrCameraPermissionStatus,
        requestPermission: () -> Unit,
        openAppSettings: () -> Unit,
    ) -> Unit,
    cameraOverlay: @Composable (
        frameBounds: Rect,
        torchAvailable: Boolean,
        torchEnabled: Boolean,
        isProcessing: Boolean,
        toggleTorch: () -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var hasRequestedPermission by remember { mutableStateOf(false) }
    var permissionStatus by remember {
        mutableStateOf(resolveCameraPermissionStatus(context, activity, hasRequestedPermission))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasRequestedPermission = true
        permissionStatus = if (granted) {
            QrCameraPermissionStatus.Granted
        } else {
            resolveCameraPermissionStatus(context, activity, requestedBefore = true)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionStatus = resolveCameraPermissionStatus(context, activity, hasRequestedPermission)
    }

    if (permissionStatus != QrCameraPermissionStatus.Granted) {
        permissionOverlay(
            permissionStatus,
            { permissionLauncher.launch(Manifest.permission.CAMERA) },
            {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            },
        )
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnScanned by rememberUpdatedState(onScanned)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val scannedGuard = remember { AtomicBoolean(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var torchAvailable by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val reader = QRCodeReader()
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            put(DecodeHintType.TRY_HARDER, true)
        }
        var cameraProvider: ProcessCameraProvider? = null

        providerFuture.addListener(
            {
                val provider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
                cameraProvider = provider

                val preview = Preview.Builder().build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .apply {
                        setAnalyzer(analysisExecutor) { image ->
                            try {
                                if (scannedGuard.get()) return@setAnalyzer
                                val decoded = decodeQrFromImageProxy(image, reader, hints)
                                if (!decoded.isNullOrBlank() && scannedGuard.compareAndSet(false, true)) {
                                    mainHandler.post {
                                        isProcessing = true
                                        currentOnScanned(decoded)
                                    }
                                }
                            } finally {
                                image.close()
                            }
                        }
                    }

                runCatching {
                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                    boundCamera = camera
                    torchAvailable = camera.cameraInfo.hasFlashUnit()
                    torchEnabled = false
                }
            },
            mainExecutor,
        )

        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { cameraProvider?.unbindAll() }
            boundCamera = null
            analysisExecutor.shutdown()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val sidePx = minOf(widthPx * ScannerWidthFraction, heightPx * ScannerHeightFraction).coerceAtLeast(0f)
        val left = ((widthPx - sidePx) * 0.5f).coerceAtLeast(0f)
        val top = (heightPx * ScannerVerticalCenterFraction - sidePx * 0.5f)
            .coerceIn(0f, (heightPx - sidePx).coerceAtLeast(0f))
        val frameBounds = Rect(left, top, left + sidePx, top + sidePx)

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
            cameraOverlay(
                frameBounds,
                torchAvailable,
                torchEnabled,
                isProcessing,
                {
                    val camera = boundCamera ?: return@cameraOverlay
                    if (!camera.cameraInfo.hasFlashUnit()) return@cameraOverlay
                    val next = !torchEnabled
                    torchEnabled = next
                    camera.cameraControl.enableTorch(next)
                },
            )
        }
    }
}

private fun decodeQrFromImageProxy(
    image: ImageProxy,
    reader: QRCodeReader,
    hints: Map<DecodeHintType, Any>,
): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val width = image.width
    val height = image.height
    if (width <= 0 || height <= 0) return null

    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val yBytes = ByteArray(width * height)

    if (pixelStride == 1 && rowStride == width) {
        buffer.get(yBytes, 0, yBytes.size)
    } else {
        val rowData = ByteArray(rowStride)
        for (row in 0 until height) {
            val remaining = buffer.remaining()
            if (remaining <= 0) break
            val length = minOf(rowStride, remaining)
            buffer.get(rowData, 0, length)
            val offset = row * width
            if (pixelStride == 1) {
                rowData.copyInto(yBytes, destinationOffset = offset, startIndex = 0, endIndex = minOf(width, length))
            } else {
                for (col in 0 until width) {
                    val srcIdx = col * pixelStride
                    if (srcIdx < length) {
                        yBytes[offset + col] = rowData[srcIdx]
                    }
                }
            }
        }
    }

    val source = PlanarYUVLuminanceSource(
        yBytes,
        width,
        height,
        0,
        0,
        width,
        height,
        false,
    )

    return tryDecode(reader, BinaryBitmap(HybridBinarizer(source)), hints)
        ?: tryDecode(reader, BinaryBitmap(GlobalHistogramBinarizer(source)), hints)
}

private fun tryDecode(
    reader: QRCodeReader,
    bitmap: BinaryBitmap,
    hints: Map<DecodeHintType, Any>,
): String? = try {
    reader.decode(bitmap, hints).text
} catch (_: ReaderException) {
    null
} finally {
    reader.reset()
}

private fun resolveCameraPermissionStatus(
    context: Context,
    activity: Activity?,
    requestedBefore: Boolean,
): QrCameraPermissionStatus {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
        return QrCameraPermissionStatus.Granted
    }
    if (requestedBefore && activity != null &&
        !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
    ) {
        return QrCameraPermissionStatus.DeniedAlways
    }
    return QrCameraPermissionStatus.Denied
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
