package es.loteria.tracker

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageCapture.OutputFileOptions
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import java.io.File

@Composable
fun LectorCamaraDialog(
    onCapturada: (File) -> Unit,
    onCerrar: () -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        }
    }
    var capturando by remember { mutableStateOf(false) }
    var errorCamara by remember { mutableStateOf<String?>(null) }
    val reportarError by rememberUpdatedState(onCameraError)

    DisposableEffect(controller, lifecycleOwner) {
        try {
            controller.bindToLifecycle(lifecycleOwner)
        } catch (exception: Exception) {
            val mensaje = exception.message ?: "No se pudo iniciar la cámara."
            errorCamara = mensaje
            reportarError(mensaje)
        }
        onDispose { controller.unbind() }
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Enfoca el número grande", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Coloca las cinco cifras dentro del recuadro. La lectura se procesa en este dispositivo.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Box(
                    Modifier.fillMaxWidth().height(380.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            PreviewView(viewContext).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                this.controller = controller
                            }
                        },
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        val frameWidth = size.width * 0.84f
                        val frameHeight = size.height * 0.28f
                        val left = (size.width - frameWidth) / 2f
                        val top = (size.height - frameHeight) / 2f
                        val right = left + frameWidth
                        val bottom = top + frameHeight
                        val shade = Color.Black.copy(alpha = 0.52f)
                        drawRect(shade, size = Size(size.width, top))
                        drawRect(shade, topLeft = Offset(0f, top), size = Size(left, frameHeight))
                        drawRect(shade, topLeft = Offset(right, top), size = Size(size.width - right, frameHeight))
                        drawRect(shade, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(left, top),
                            size = Size(frameWidth, frameHeight),
                            cornerRadius = CornerRadius(14.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    if (capturando) CircularProgressIndicator()
                }
                errorCamara?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCerrar, enabled = !capturando) { Text("Cancelar") }
                    Button(
                        enabled = !capturando,
                        onClick = {
                            capturando = true
                            val archivo = try {
                                File.createTempFile("decimo-", ".jpg", context.cacheDir)
                            } catch (exception: Exception) {
                                capturando = false
                                val mensaje = exception.message ?: "No se pudo preparar la captura."
                                errorCamara = mensaje
                                reportarError(mensaje)
                                return@Button
                            }
                            val opciones = OutputFileOptions.Builder(archivo).build()
                            controller.takePicture(
                                opciones,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                        capturando = false
                                        onCapturada(archivo)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        capturando = false
                                        archivo.delete()
                                        val mensaje = exception.message ?: "No se pudo capturar la imagen."
                                        errorCamara = mensaje
                                        onCameraError(mensaje)
                                    }
                                },
                            )
                        },
                    ) { Text("Capturar") }
                }
            }
        }
    }
}
