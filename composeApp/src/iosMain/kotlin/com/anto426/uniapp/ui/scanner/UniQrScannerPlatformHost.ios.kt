package com.anto426.uniapp.ui.scanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import com.zscanner.BarcodeResult
import com.zscanner.ZScannerCameraMode
import com.zscanner.ZScannerFrameRatio
import com.zscanner.ZScannerScreen
import com.zscanner.frame.ScanFrameSpec
import com.zscanner.permission.ZCameraPermissionState
import com.zscanner.permission.rememberZScannerPermissionController
import com.zscanner.rememberZScannerController

private val IosScannerFrameSpec = ScanFrameSpec(
    widthFraction = ScannerWidthFraction,
    heightFraction = ScannerHeightFraction,
    cornerRadius = ScannerCornerRadius,
    verticalCenterFraction = ScannerVerticalCenterFraction,
)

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
    val colorScheme = MaterialTheme.colorScheme
    val permissionController = rememberZScannerPermissionController()
    val scannerController = rememberZScannerController(
        cameraMode = ZScannerCameraMode.FullScreen,
        frameRatio = ZScannerFrameRatio.Ratio_1_1,
        frameColor = colorScheme.primary,
        showTorchButton = false,
        showGalleryButton = false,
    )

    ZScannerScreen(
        onResult = { result ->
            when (result) {
                is BarcodeResult.Success -> {
                    val raw = result.barcode.data
                    if (raw.isNotBlank()) {
                        onScanned(raw)
                    }
                }

                is BarcodeResult.Cancelled -> onClose()

                is BarcodeResult.Failed -> Unit
            }
        },
        onClose = onClose,
        permissionController = permissionController,
        scannerController = scannerController,
        frameSpec = IosScannerFrameSpec,
        chrome = { content -> content() },
        permission = {
            val status = when (state) {
                ZCameraPermissionState.Granted -> QrCameraPermissionStatus.Granted
                ZCameraPermissionState.DeniedAlways -> QrCameraPermissionStatus.DeniedAlways
                else -> QrCameraPermissionStatus.Denied
            }
            permissionOverlay(status, ::requestPermission, ::openAppSettings)
        },
        camera = {
            cameraOverlay(
                frameBounds,
                torchAvailable,
                torchEnabled,
                controller.isProcessing,
                ::toggleTorch,
            )
        },
        loader = {},
    )
}
