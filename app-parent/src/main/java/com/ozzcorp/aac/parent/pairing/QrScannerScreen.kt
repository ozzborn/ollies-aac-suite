package com.ozzcorp.aac.parent.pairing

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.ozzcorp.aac.parent.BuildConfig
import com.ozzcorp.aac.shared.crypto.QrCodeUtil
import com.ozzcorp.aac.shared.protocol.PairingPayload
import kotlinx.serialization.json.Json
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@Composable
fun QrScannerScreen(
    onPaired: (PairingPayload) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var statusText by remember { mutableStateOf("Point camera at the Kid Tablet QR code to link") }
    var scanned by remember { mutableStateOf(false) }
    var showDownloadKidQr by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Pair Kid Tablet", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(statusText, fontSize = 15.sp, color = Color(0xFFB0BEC5))
        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = { showDownloadKidQr = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("📲 Need Kid App? Show Download QR")
        }

        Spacer(Modifier.height(12.dp))

        if (!hasCameraPermission) {
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant Camera Permission")
            }
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    val scanner = BarcodeScanning.getClient()
                    val executor = Executors.newSingleThreadExecutor()

                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { imageAnalysis ->
                                imageAnalysis.setAnalyzer(executor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null && !scanned) {
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        scanner.process(inputImage)
                                            .addOnSuccessListener { barcodes ->
                                                val raw = barcodes.firstOrNull()?.rawValue
                                                if (raw != null && !scanned) {
                                                    try {
                                                        val payload = Json.decodeFromString<PairingPayload>(raw)
                                                        if (System.currentTimeMillis() <= payload.expiresAtEpochMs) {
                                                            scanned = true
                                                            onPaired(payload)
                                                        } else {
                                                            statusText = "QR expired. Generate a new one on the tablet."
                                                        }
                                                    } catch (_: Exception) {
                                                        statusText = "Invalid QR code."
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener { imageProxy.close() }
                                    } else {
                                        imageProxy.close()
                                    }
                                }
                            }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                }
            )
        }
    }

    if (showDownloadKidQr) {
        val kidUrl = BuildConfig.OTA_BASE_URL.replace("ollies_app_parent", "ollies_app_kid")
        val qrBitmap = remember { QrCodeUtil.generateBitmap(kidUrl, 512) }
        AlertDialog(
            onDismissRequest = { showDownloadKidQr = false },
            title = { Text("Step 1: Download Kid App") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Download Kid App QR",
                        modifier = Modifier.size(250.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Scan with the tablet's camera to download ollies_app_kid, then tap its top-right corner 7 times to link.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showDownloadKidQr = false }) { Text("Done") }
            }
        )
    }
}
