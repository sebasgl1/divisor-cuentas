package io.github.sebasgl1.divisorcuentas.ui

import io.github.sebasgl1.divisorcuentas.data.Lang
import io.github.sebasgl1.divisorcuentas.data.tr
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Muestra la foto de la cuenta a pantalla completa. Se acerca con dos dedos; "Volver" o atrás la cierra. */
@Composable
fun PhotoViewer(uri: Uri, version: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    // null = cargando; Result vacío = la foto ya no existe (el teléfono la borró o se reemplazó).
    val loaded by produceState<Result<Bitmap>?>(null, uri, version) {
        value = withContext(Dispatchers.IO) { decode(context, uri)?.let { Result.success(it) } ?: Result.failure(Exception()) }
    }
    val bitmap = loaded?.getOrNull()
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            val b = bitmap
            if (loaded?.isFailure == true) {
                Text(
                    tr("Ya no encuentro esta foto en el teléfono. Los productos de la cuenta siguen guardados.", "I can no longer find this photo on the phone. The products of the bill are still saved."),
                    color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            } else if (b == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = tr("Foto de la cuenta", "Photo of the bill"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 6f)
                                offset = if (scale == 1f) Offset.Zero else offset + pan
                            }
                        }
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                )
            }
            Row(Modifier.fillMaxWidth().padding(16.dp).align(Alignment.BottomCenter)) {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(tr("Volver a la cuenta", "Back to the bill")) }
            }
        }
    }
}

/** Carga la foto reducida (para no gastar memoria) y respetando la rotación de la cámara. */
private fun decode(context: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > 2400) decoder.setTargetSampleSize(longest / 2400 + 1)
        }
    } else {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
} catch (e: Exception) {
    null
}
