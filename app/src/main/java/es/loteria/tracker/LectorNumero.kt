package es.loteria.tracker

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

object LectorNumero {
    suspend fun reconocer(context: Context, uri: Uri, priorizarEncuadre: Boolean = false): List<Int> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val image = InputImage.fromFilePath(context, uri)
            val texto = suspendCancellableCoroutine { continuation ->
                recognizer.process(image)
                    .addOnSuccessListener { resultado ->
                        if (continuation.isActive) continuation.resume(resultado)
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
                    .addOnCanceledListener {
                        continuation.cancel()
                    }
            }
            extraerCandidatos(
                lineas = texto.textBlocks.flatMap { bloque ->
                    bloque.lines.map { linea ->
                        val caja = linea.boundingBox
                        LineaOCR(
                            texto = linea.text,
                            altura = caja?.height() ?: 0,
                            centroX = caja?.centerX()?.toFloat()?.div(image.width),
                            centroY = caja?.centerY()?.toFloat()?.div(image.height),
                        )
                    }
                },
                priorizarEncuadre = priorizarEncuadre,
            )
        } finally {
            recognizer.close()
        }
    }

    internal fun extraerCandidatos(lineas: List<LineaOCR>, priorizarEncuadre: Boolean = false): List<Int> {
        val candidatos = mutableMapOf<Int, Puntaje>()
        lineas.forEach { linea ->
            for (coincidencia in NUMERO.findAll(linea.texto)) {
                val digitos = coincidencia.groupValues[1].ifEmpty {
                    coincidencia.groupValues[2] + coincidencia.groupValues[3]
                }
                val numero = digitos.toIntOrNull() ?: continue
                val enEncuadre = priorizarEncuadre &&
                    linea.centroX?.let { it in 0.08f..0.92f } == true &&
                    linea.centroY?.let { it in 0.36f..0.64f } == true
                val puntaje = Puntaje(enEncuadre, linea.altura)
                val anterior = candidatos[numero]
                if (anterior == null || puntaje > anterior) candidatos[numero] = puntaje
            }
        }
        return candidatos.entries
            .sortedWith(
                compareByDescending<Map.Entry<Int, Puntaje>> { it.value.enEncuadre }
                    .thenByDescending { it.value.altura }
                    .thenBy { it.key },
            )
            .map { it.key }
    }

    internal data class LineaOCR(
        val texto: String,
        val altura: Int,
        val centroX: Float? = null,
        val centroY: Float? = null,
    )

    private data class Puntaje(val enEncuadre: Boolean, val altura: Int) : Comparable<Puntaje> {
        override fun compareTo(other: Puntaje): Int =
            compareValuesBy(this, other, Puntaje::enEncuadre, Puntaje::altura)
    }

    private val NUMERO = Regex("""(?<!\d)(\d{5})(?!\d)|(?<!\d)(\d{1,2})[\s.-]+(\d{3})(?!\d)""")
}
