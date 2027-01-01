package com.reader.recallcheck

import android.Manifest
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

const val APP_VERSION = "1.0"
private val EDGE = 19.dp // gap from the phone edge, about 3 mm
var darkTheme by mutableStateOf(false)

fun loadTheme(c: Context) {
    darkTheme = c.getSharedPreferences("settings", 0).getBoolean("dark", false)
}

@Composable
fun TopMenu(onAccount: () -> Unit, onNotifications: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    fun item(action: () -> Unit) = { open = false; action() }

    Box(Modifier.statusBarsPadding().padding(start = 4.dp)) {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Account") }, onClick = item(onAccount))
            DropdownMenuItem(text = { Text("Feedback") }, onClick = item {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "RecallCheck feedback")
                context.startActivity(Intent.createChooser(send, "Send feedback"))
            })
            DropdownMenuItem(text = { Text(if (darkTheme) "Light theme" else "Dark theme") }, onClick = item {
                darkTheme = !darkTheme
                context.getSharedPreferences("settings", 0).edit().putBoolean("dark", darkTheme).apply()
            })
            DropdownMenuItem(text = { Text("Notifications") }, onClick = item(onNotifications))
            DropdownMenuItem(text = { Text("About this app") }, onClick = item { about = true })
            DropdownMenuItem(text = { Text("Version $APP_VERSION") }, enabled = false, onClick = {})
        }
    }
    if (about) AlertDialog(
        onDismissRequest = { about = false },
        title = { Text("RecallCheck $APP_VERSION") },
        text = { Text("A demo app for checking medicine batches. All records are fictional and cannot confirm that a medicine is safe.") },
        confirmButton = { TextButton(onClick = { about = false }) { Text("Close") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanChooser(onText: () -> Unit, onCode: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("What would you like to scan?", fontSize = 21.sp, fontWeight = FontWeight.Bold)
            ScanOption(Icons.Filled.DocumentScanner, "Scan text", "Read the name, batch and expiry", onText)
            ScanOption(Icons.Filled.QrCodeScanner, "Barcode / QR code", "Point at the code on the pack", onCode)
        }
    }
}

@Composable
private fun ScanOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val blue = Brush.horizontalGradient(listOf(Color(0xFF073B86), Color(0xFF1A73E8)))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(blue).clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).background(Color.White, CircleShape), Alignment.Center) {
            Icon(icon, null, Modifier.size(30.dp), tint = Color(0xFF073B86))
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xFFD6E6FF), fontSize = 12.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
    }
}

@Composable
private fun ScanTitle(text: String) {
    Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
}

/** Asks for camera permission, then shows the preview bound to one use case. */
@Composable
private fun CameraView(useCase: UseCase, modifier: Modifier, onCamera: (Camera) -> Unit = {}) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var error by remember { mutableStateOf<String?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    if (!granted) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
        }
        return
    }
    val view = remember { PreviewView(context) }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        var disposed = false
        future.addListener({
            if (!disposed) try {
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(view.surfaceProvider)
                val provider = future.get()
                provider.unbindAll()
                onCamera(provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, useCase))
            } catch (e: Exception) {
                error = "Unable to start camera: ${e.localizedMessage}"
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            if (future.isDone) future.get().unbindAll()
        }
    }
    Box(modifier) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.matchParentSize().padding(16.dp)) {
            val arm = 32.dp.toPx()
            val thick = 4.dp.toPx()
            for (x in listOf(0f, size.width)) for (y in listOf(0f, size.height)) {
                val dx = if (x == 0f) arm else -arm
                val dy = if (y == 0f) arm else -arm
                drawLine(Color.White, Offset(x, y), Offset(x + dx, y), thick)
                drawLine(Color.White, Offset(x, y), Offset(x, y + dy), thick)
            }
        }
        error?.let { Text(it, color = Color.White) }
    }
}

private data class Word(val text: String, val box: Rect)

@Composable
fun TextScanner(onBack: () -> Unit, onVerify: (String) -> Unit) {
    val context = LocalContext.current
    val capture = remember { ImageCapture.Builder().build() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var words by remember { mutableStateOf<List<Word>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    fun takePhoto() {
        busy = true
        capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                // Rotate first so the word boxes line up with the picture.
                val raw = image.toBitmap()
                val turn = Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }
                image.close()
                val upright = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, turn, true)
                val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                reader.process(InputImage.fromBitmap(upright, 0))
                    .addOnSuccessListener { result ->
                        words = result.textBlocks.flatMap { it.lines }
                            .mapNotNull { e -> e.boundingBox?.let { Word(e.text, it) } }
                        message = if (words.isEmpty()) "No text found. Retake the photo." else "Tap a highlighted text line on the image to select it."
                        selected = emptySet()
                        photo = upright
                    }
                    .addOnFailureListener { message = "Text reading failed: ${it.localizedMessage}" }
                    .addOnCompleteListener { busy = false; reader.close() }
            }
            override fun onError(e: ImageCaptureException) {
                busy = false
                message = "Capture failed: ${e.localizedMessage}"
            }
        })
    }

    val picked = selected.sorted().joinToString(" ") { words[it].text }
    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(EDGE), horizontalAlignment = Alignment.CenterHorizontally) {
        ScanTitle(if (photo == null) "Scan medicine text" else "Select the medicine or batch text")
        Text(message.ifEmpty { "Fit the label inside the corners" }, color = Color.White, fontSize = 13.sp,
            modifier = Modifier.background(Color(0xFF1C2A44), CircleShape).padding(horizontal = 16.dp, vertical = 8.dp))
        Spacer(Modifier.height(12.dp))
        val shot = photo
        if (shot == null) {
            CameraView(capture, Modifier.weight(1f).fillMaxWidth()) { camera = it }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                IconButton(onBack, Modifier.background(Color(0xFF222222), CircleShape)) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
                IconButton(modifier = Modifier.background(Color(0xFF222222), CircleShape), onClick = { torch = !torch; camera?.cameraControl?.enableTorch(torch) },
                    enabled = camera?.cameraInfo?.hasFlashUnit() == true) {
                    Icon(if (torch) Icons.Filled.FlashOn else Icons.Filled.FlashOff, "Flash", tint = Color.White)
                }
                FilledIconButton(::takePhoto, Modifier.size(78.dp).border(4.dp, Color.White, CircleShape).padding(7.dp), enabled = camera != null && !busy) {
                    if (busy) CircularProgressIndicator() else Icon(Icons.Filled.CameraAlt, "Capture")
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.aspectRatio(shot.width.toFloat() / shot.height)) {
                    Image(shot.asImageBitmap(), "Captured package", Modifier.fillMaxSize())
                    fun hit(p: Offset, width: Int): Int {
                        val s = width.toFloat() / shot.width
                        return words.indexOfFirst { it.box.contains((p.x / s).toInt(), (p.y / s).toInt()) }
                    }
                    Canvas(Modifier.matchParentSize()
                        .pointerInput(words) {
                            detectTapGestures { p ->
                                val i = hit(p, size.width)
                                if (i >= 0) selected = if (i in selected) selected - i else selected + i
                            }
                        }
                        .pointerInput(words) {
                            var start = -1
                            detectDragGestures(onDragStart = { start = hit(it, size.width) }) { change, _ ->
                                val i = hit(change.position, size.width)
                                if (start < 0) start = i
                                if (i >= 0) selected = (minOf(start, i)..maxOf(start, i)).toSet()
                            }
                        }) {
                        val s = size.width / shot.width
                        words.forEachIndexed { i, w ->
                            drawRect(
                                if (i in selected) Color(0x801A73E8) else Color(0x33FFFFFF),
                                Offset(w.box.left * s, w.box.top * s),
                                Size(w.box.width() * s, w.box.height() * s)
                            )
                        }
                    }
                }
            }
            Row {
                TextButton(onClick = { selected = words.indices.toSet() }) { Text("Select all") }
                TextButton(onClick = { clipboard.setText(AnnotatedString(picked)) }, enabled = picked.isNotEmpty()) { Text("Copy") }
                TextButton(onClick = { photo = null; camera = null; torch = false; message = "" }) { Text("Retake photo") }
            }
            Button(onClick = { onVerify(picked) }, enabled = picked.isNotEmpty()) { Text("Verify selected text") }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun CodeScanner(onBack: () -> Unit, onCode: (String) -> String) {
    val context = LocalContext.current
    var code by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Point the camera at a barcode or QR code") }
    val reader = remember { BarcodeScanning.getClient() }
    val analysis = remember {
        ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    }
    DisposableEffect(Unit) {
        analysis.setAnalyzer(ContextCompat.getMainExecutor(context)) { proxy ->
            val media = proxy.image
            if (media == null || code != null) proxy.close()
            else reader.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                .addOnSuccessListener { found ->
                    val value = found.firstNotNullOfOrNull { it.rawValue }
                    if (value != null && code == null) {
                        code = value
                        status = onCode(value)
                    }
                }
                .addOnCompleteListener { proxy.close() }
        }
        onDispose { analysis.clearAnalyzer(); reader.close() }
    }
    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(EDGE), horizontalAlignment = Alignment.CenterHorizontally) {
        ScanTitle("Scan barcode / QR code")
        CameraView(analysis, Modifier.weight(1f).fillMaxWidth())
        Text(status, color = Color.White)
        code?.let { Text(it, color = Color.White) }
        Row {
            TextButton(onClick = onBack) { Text("Back") }
            TextButton(onClick = { code = null; status = "Point the camera at a barcode or QR code" }) { Text("Scan again") }
        }
    }
}
