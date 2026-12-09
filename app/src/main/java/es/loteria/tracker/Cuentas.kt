package es.loteria.tracker

import kotlin.math.round

/** Lógica pura (sin Android) de ganancias y deudas. */
object Cuentas {
    /** Hacienda retiene el 20 % de la parte de cada décimo que supera 40.000 €. */
    const val EXENTO = 40_000.0
    const val RETENCION = 0.20

    data class Linea(
        val boleto: Boleto,
        val premioDecimo: Double,
        val bruto: Double,
        val neto: Double,
        val miParte: Double,
    )

    /** teDebe: lo que esa persona te debe a ti. leDebes: lo que le debes tú. */
    data class SaldoPersona(val nombre: String, val teDebe: Double, val leDebes: Double) {
        val neto: Double get() = teDebe - leDebes
    }

    data class Resumen(
        val jugadoTotal: Double,
        val miJugado: Double,
        val brutoTotal: Double,
        val netoTotal: Double,
        val miPremio: Double,
        val miBalance: Double,
        val saldos: List<SaldoPersona>,
        val lineas: List<Linea>,
    )

    fun netoDecimo(premio: Double, aplicarRetencion: Boolean): Double =
        if (aplicarRetencion && premio > EXENTO) premio - (premio - EXENTO) * RETENCION else premio

    fun redondear(v: Double): Double = round(v * 100.0) / 100.0

    fun calcular(
        boletos: List<Boleto>,
        resultados: Map<String, Resultado>,
        retencion: Boolean,
    ): Resumen {
        val teDebe = LinkedHashMap<String, Double>()
        val leDebes = LinkedHashMap<String, Double>()
        val nombres = LinkedHashMap<String, String>()
        fun k(nombre: String): String {
            val key = nombre.trim().lowercase()
            nombres.getOrPut(key) { nombre.trim() }
            return key
        }

        val lineas = boletos.map { b ->
            val p = resultados[clave(b.sorteo, b.numero)]?.premioDecimo ?: 0.0
            val decimos = b.importeTotal / DECIMO
            val bruto = p * decimos
            val neto = netoDecimo(p, retencion) * decimos
            val miParte = if (b.importeTotal > 0) neto * b.miImporte / b.importeTotal else 0.0

            if (neto > 0 && b.importeTotal > 0) {
                val custodio = b.custodio?.trim().orEmpty()
                if (custodio.isEmpty()) {
                    // El décimo lo tengo yo: debo a cada persona su parte.
                    b.participantes.forEach { part ->
                        val key = k(part.nombre)
                        leDebes[key] = (leDebes[key] ?: 0.0) + neto * part.importe / b.importeTotal
                    }
                } else {
                    // Lo guarda otra persona: me debe mi parte.
                    val key = k(custodio)
                    teDebe[key] = (teDebe[key] ?: 0.0) + miParte
                }
            }
            Linea(b, p, bruto, neto, miParte)
        }

        val saldos = (teDebe.keys + leDebes.keys).distinct().map { key ->
            SaldoPersona(nombres[key] ?: key, teDebe[key] ?: 0.0, leDebes[key] ?: 0.0)
        }.sortedBy { it.nombre.lowercase() }

        val miJugado = boletos.sumOf { it.miImporte }
        val miPremio = lineas.sumOf { it.miParte }
        return Resumen(
            jugadoTotal = boletos.sumOf { it.importeTotal },
            miJugado = miJugado,
            brutoTotal = lineas.sumOf { it.bruto },
            netoTotal = lineas.sumOf { it.neto },
            miPremio = miPremio,
            miBalance = miPremio - miJugado,
            saldos = saldos,
            lineas = lineas,
        )
    }
}
