package es.loteria.tracker

import java.util.Locale

private val ES = Locale("es", "ES")

fun eur(v: Double): String = String.format(ES, "%,.2f €", v)

fun num5(n: Int): String = String.format(Locale.ROOT, "%05d", n)

fun estadoTexto(status: Int): String = when (status) {
    0 -> "Aún no ha empezado"
    1 -> "En curso"
    2 -> "Terminado (lista provisional)"
    3 -> "Terminado (lista semioficial)"
    4 -> "Terminado (lista oficial)"
    else -> "Estado desconocido"
}
