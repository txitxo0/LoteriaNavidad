package es.loteria.tracker

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class LoteriaSnapshot(
    val year: Int,
    val status: Int,
    val premiosPorDecimo: Map<Int, Double>,
)

internal data class EstadoFuente(val year: Int, val status: Int)

/** JSON estático publicado por NumerosLoteriaNavidad a partir de los resultados de RTVE. */
object LoteriaApi {
    private const val BASE = "https://api-loteria.pabloclementeperez.com/output/"
    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    internal suspend fun consultar(sorteo: Sorteo): LoteriaSnapshot {
        val estado = parsearEstado(sorteo, descargar("${sorteo.apiPrefix}CurrentStatus.json"))
        if (estado.status == 0) return LoteriaSnapshot(estado.year, estado.status, emptyMap())

        val premios = parsearPremios(
            sorteo = sorteo,
            expectedStatus = estado.status,
            body = descargar("${sorteo.apiPrefix}.json"),
        )
        return LoteriaSnapshot(estado.year, estado.status, premios)
    }

    suspend fun probar(sorteo: Sorteo): String {
        val estadoBody = descargar("${sorteo.apiPrefix}CurrentStatus.json")
        val estado = parsearEstado(sorteo, estadoBody)
        if (estado.status == 0) {
            return "CurrentStatus:\n$estadoBody\n\nLa fuente responde correctamente. " +
                "Los resultados se descargarán cuando el sorteo tenga datos publicados."
        }

        val premiosBody = descargar("${sorteo.apiPrefix}.json")
        val premios = parsearPremios(sorteo, estado.status, premiosBody)
        return buildString {
            appendLine("CurrentStatus:")
            appendLine(estadoBody)
            appendLine("Resultados: ${premios.size} números premiados.")
            append("Año ${estado.year}, estado ${estado.status}; premios expresados por décimo.")
        }
    }

    private suspend fun descargar(nombre: String): String = withContext(Dispatchers.IO) {
        val conn = URL("$BASE$nombre").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.useCaches = false
            conn.setRequestProperty("User-Agent", "LoteriaTracker/1.0 (uso personal)")
            conn.setRequestProperty("Cache-Control", "no-cache")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parsearEstado(sorteo: Sorteo, body: String): EstadoFuente {
        val obj = parsearObjeto(body, "estado")
        if (obj["error"]?.jsonPrimitive?.intOrNull != 0) {
            throw IOException("La fuente devolvió error al consultar el estado")
        }
        val year = obj["year"]?.jsonPrimitive?.intOrNull
            ?: throw IOException("Sin año en el estado de la fuente")
        if (year != sorteo.inicio.year) {
            throw IOException("La fuente anuncia el año $year; se esperaba ${sorteo.inicio.year}")
        }
        val status = obj["status"]?.jsonPrimitive?.intOrNull
            ?: throw IOException("Sin estado en la respuesta")
        if (status !in 0..4) throw IOException("Estado desconocido en la respuesta: $status")
        return EstadoFuente(year, status)
    }

    internal fun parsearPremios(sorteo: Sorteo, expectedStatus: Int, body: String): Map<Int, Double> {
        val obj = parsearObjeto(body, "resultados")
        val year = obj["year"]?.jsonPrimitive?.content?.toIntOrNull()
            ?: throw IOException("Sin año en los resultados")
        if (year != sorteo.inicio.year) {
            throw IOException("Los resultados son del año $year; se esperaba ${sorteo.inicio.year}")
        }
        val status = obj["status"]?.jsonPrimitive?.intOrNull
            ?: throw IOException("Sin estado en los resultados")
        if (status != expectedStatus) {
            throw IOException("El estado de los resultados ($status) no coincide con el estado actual ($expectedStatus)")
        }

        return obj.entries.asSequence()
            .filterNot { it.key == "status" || it.key == "year" }
            .associate { (numeroTexto, valor) ->
                val numero = numeroTexto.toIntOrNull()
                    ?: throw IOException("Campo inesperado en los resultados: $numeroTexto")
                if (numero !in 0..99999) throw IOException("Número fuera de rango: $numeroTexto")
                val premioPorSerie = valor.jsonPrimitive.content.toDoubleOrNull()
                    ?: throw IOException("Premio no válido para el número $numeroTexto")
                if (!premioPorSerie.isFinite() || premioPorSerie <= 0.0) {
                    throw IOException("Premio no válido para el número $numeroTexto")
                }
                numero to premioPorSerie / 10.0
            }
    }

    private fun parsearObjeto(body: String, tipo: String): JsonObject {
        val obj = try {
            json.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            throw IOException("Respuesta JSON de $tipo no válida", e)
        }
        return obj
    }
}
