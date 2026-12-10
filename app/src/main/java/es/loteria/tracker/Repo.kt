package es.loteria.tracker

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** Estado persistido en un único JSON dentro de filesDir. */
object Repo {
    private lateinit var archivo: File
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val _datos = MutableStateFlow(Datos())
    val datos: StateFlow<Datos> = _datos

    @Synchronized
    fun init(ctx: Context) {
        if (::archivo.isInitialized) return
        archivo = File(ctx.applicationContext.filesDir, "datos.json")
        if (archivo.exists()) {
            runCatching { _datos.value = json.decodeFromString<Datos>(archivo.readText()) }
        }
    }

    @Synchronized
    private fun cambiar(f: (Datos) -> Datos) {
        val nuevo = f(_datos.value)
        _datos.value = nuevo
        val tmp = File(archivo.parentFile, "datos.json.tmp")
        tmp.writeText(json.encodeToString(Datos.serializer(), nuevo))
        tmp.renameTo(archivo)
    }

    fun guardarBoleto(b: Boleto) = cambiar { d ->
        val i = d.boletos.indexOfFirst { it.id == b.id }
        d.copy(boletos = if (i >= 0) d.boletos.toMutableList().also { it[i] = b } else d.boletos + b)
    }

    fun borrarBoleto(id: String) = cambiar { d -> d.copy(boletos = d.boletos.filterNot { it.id == id }) }

    fun guardarPremio(s: Sorteo, numero: Int, premio: Double) = cambiar { d ->
        val k = clave(s, numero)
        val prev = d.resultados[k] ?: Resultado()
        d.copy(resultados = d.resultados + (k to prev.copy(premioDecimo = premio)))
    }

    fun marcarNotificado(s: Sorteo, numero: Int, premio: Double) = cambiar { d ->
        val k = clave(s, numero)
        val prev = d.resultados[k] ?: Resultado()
        d.copy(resultados = d.resultados + (k to prev.copy(notificado = premio)))
    }

    fun actualizarEstado(s: Sorteo, f: (EstadoSorteo) -> EstadoSorteo) = cambiar { d ->
        d.copy(estados = d.estados + (s.name to f(d.estados[s.name] ?: EstadoSorteo())))
    }

    /** Evita mezclar los resultados persistidos de la temporada anterior con los de la actual. */
    @Synchronized
    fun prepararTemporada(s: Sorteo, year: Int) {
        if (_datos.value.estados[s.name]?.year == year) return
        cambiar { d ->
            d.copy(
                resultados = d.resultados.filterKeys { !it.startsWith("${s.name}:") },
                estados = d.estados + (s.name to EstadoSorteo(year = year)),
            )
        }
    }

    fun ajustes(f: (Ajustes) -> Ajustes) = cambiar { d -> d.copy(ajustes = f(d.ajustes)) }

    /** Borra resultados y estados guardados de un sorteo (para empezar de cero, p. ej. un año nuevo). */
    fun reiniciarResultados(s: Sorteo) = cambiar { d ->
        d.copy(
            resultados = d.resultados.filterKeys { !it.startsWith("${s.name}:") },
            estados = d.estados - s.name,
        )
    }

    fun exportar(): String = json.encodeToString(Datos.serializer(), _datos.value)

    /** Fusiona los boletos de un respaldo por id. Devuelve cuántos ha incorporado. */
    fun importar(texto: String): Int {
        val otro = json.decodeFromString<Datos>(texto)
        var n = 0
        cambiar { d ->
            val ids = d.boletos.map { it.id }.toSet()
            val nuevos = otro.boletos.filter { it.id !in ids }
            n = nuevos.size
            d.copy(boletos = d.boletos + nuevos)
        }
        return n
    }
}
