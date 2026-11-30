package io.github.sebasgl1.divisorcuentas.ui

import io.github.sebasgl1.divisorcuentas.data.Lang
import io.github.sebasgl1.divisorcuentas.data.tr
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.sebasgl1.divisorcuentas.core.ParsedReceipt
import io.github.sebasgl1.divisorcuentas.core.ReceiptParser
import io.github.sebasgl1.divisorcuentas.core.TextLine
import java.io.File

/** Lee el texto de la foto en el mismo teléfono (sin internet) y lo convierte en productos. */
object Scanner {

    fun photoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "fotos").apply { mkdirs() }
        val file = File(dir, "cuenta.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }

    fun read(context: Context, uri: Uri, onResult: (ParsedReceipt) -> Unit, onError: (String) -> Unit) {
        val image = try {
            InputImage.fromFilePath(context, uri)
        } catch (e: Exception) {
            onError(tr("No se pudo abrir la foto.", "The photo could not be opened."))
            return
        }
        // El lector se libera al terminar (no queda ocupando memoria entre escaneos).
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { text ->
                val lines = text.textBlocks.flatMap { block ->
                    block.lines.mapNotNull { line ->
                        line.boundingBox?.let { r -> TextLine(line.text, r.left, r.top, r.right, r.bottom) }
                    }
                }
                onResult(ReceiptParser.parse(lines))
            }
            .addOnFailureListener { onError(tr("No se pudo leer la cuenta. Intenta con más luz y la cuenta derecha.", "The bill could not be read. Try more light and a straight receipt.")) }
            .addOnCompleteListener { recognizer.close() }
    }
}
