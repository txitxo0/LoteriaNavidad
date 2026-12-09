package es.loteria.tracker

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * API de El País: la respuesta es JSON con un prefijo (`busqueda=`, `info=`, `premios=`),
 * por eso se recorta desde la primera llave.
 *
 *   ?s=1         -> {"status":N,"error":0}
 *   ?n=NUMERO    -> {"numero":N,"premio":EUROS_POR_DECIMO,"timestamp":..,"status":..,"error":0}
 *   ?n=resumen   -> {"numero1": GORDO, ...}
 */
object ElPaisApi {
    private const val BASE = "https://api.elpais.com/ws/"
    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    suspend fun raw(sorteo: Sorteo, query: String): String = withContext(Dispatchers.IO) {
        val conn = URL("$BASE${sorteo.endpoint}?$query").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.useCaches = false
            conn.setRequestProperty("User-Agent", "LoteriaTracker/1.0 (uso personal)")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(body: String): JsonObject {
        val ini = body.indexOf('{')
        val fin = body.lastIndexOf('}')
        if (ini < 0 || fin < ini) throw IOException("Respuesta inesperada")
        val obj = json.parseToJsonElement(body.substring(ini, fin + 1)).jsonObject
        if (obj["error"]?.jsonPrimitive?.intOrNull == 1) throw IOException("La API devolvió error")
        return obj
    }

    suspend fun estado(sorteo: Sorteo): Int =
        parse(raw(sorteo, "s=1"))["status"]?.jsonPrimitive?.intOrNull
            ?: throw IOException("Sin estado en la respuesta")

    /** Premio en euros por décimo de 20 €; 0 si no está premiado. */
    suspend fun premio(sorteo: Sorteo, numero: Int): Double =
        (parse(raw(sorteo, "n=$numero"))["premio"]?.jsonPrimitive?.doubleOrNull ?: 0.0).coerceAtLeast(0.0)

    suspend fun primerPremio(sorteo: Sorteo): Int? =
        parse(raw(sorteo, "n=resumen"))["numero1"]?.jsonPrimitive?.intOrNull
}
