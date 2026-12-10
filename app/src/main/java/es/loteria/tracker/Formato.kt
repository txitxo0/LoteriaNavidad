package es.loteria.tracker

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

private val ES = Locale("es", "ES")

fun eur(v: Double): String = String.format(ES, "%,.2f €", v)

fun num5(n: Int): String = String.format(Locale.ROOT, "%05d", n)

fun estadoTexto(status: Int, sorteo: Sorteo? = null): String = when {
    status == 0 && sorteo != null &&
        !LocalDateTime.now(ZoneId.of("Europe/Madrid")).isBefore(sorteo.inicio) ->
        "Esperando publicación de resultados"
    status == 0 -> "Aún no ha empezado"
    status == 1 -> "En curso"
    status == 2 -> "Terminado (lista provisional)"
    status == 3 -> "Terminado (lista semioficial)"
    status == 4 -> "Terminado (lista oficial)"
    else -> "Estado desconocido"
}
