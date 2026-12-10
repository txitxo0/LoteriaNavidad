package es.loteria.tracker

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Resumen en texto plano con el formato de WhatsApp (*negrita*). */
fun textoResumen(
    sorteo: Sorteo,
    estado: EstadoSorteo,
    r: Cuentas.Resumen,
    retencion: Boolean,
    ahora: LocalDateTime = LocalDateTime.now(),
): String = buildString {
    val fecha = ahora.format(DateTimeFormatter.ofPattern("d MMM HH:mm", Locale("es", "ES")))
    appendLine("🎄 *Lotería de ${sorteo.etiqueta} ${sorteo.inicio.year}*")
    appendLine("${estadoTexto(estado.status, sorteo)} · $fecha")
    appendLine()

    val premiados = r.lineas.filter { it.neto > 0 }
    if (premiados.isEmpty()) {
        appendLine("De momento no ha tocado nada.")
    } else {
        appendLine("*Premios*")
        premiados.forEach { l ->
            appendLine("• ${num5(l.boleto.numero)}: ${eur(l.premioDecimo)} por décimo → ${eur(l.neto)} (mi parte ${eur(l.miParte)})")
        }
        if (retencion) appendLine("_Importes netos de la retención de Hacienda._")
    }

    val saldos = r.saldos.filter { abs(it.neto) >= 0.005 }
    if (saldos.isNotEmpty()) {
        appendLine()
        appendLine("*Cuentas*")
        saldos.forEach { s ->
            if (s.neto > 0) appendLine("• ${s.nombre}: me debe ${eur(s.neto)}")
            else appendLine("• ${s.nombre}: le debo ${eur(-s.neto)}")
        }
    }

    appendLine()
    appendLine("*Mi balance*")
    appendLine("Jugado: ${eur(r.miJugado)}")
    appendLine("Premio: ${eur(r.miPremio)}")
    append("Balance: ${eur(r.miBalance)}")
}
