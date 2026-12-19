package es.loteria.tracker

import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.util.UUID

/** Precio de un décimo de lotería. */
const val DECIMO = 20.0

/**
 * Fechas de inicio en hora de Madrid. Son las de la temporada 2026-27:
 * si cambian (o llega otro año) basta con tocar aquí.
 */
enum class Sorteo(val etiqueta: String, val apiPrefix: String, val inicio: LocalDateTime) {
    NAVIDAD("Navidad", "LoteriaNavidad", LocalDateTime.of(2026, 12, 22, 9, 0)),
    NINO("El Niño", "LoteriaElNino", LocalDateTime.of(2027, 1, 6, 12, 0)),
}

@Serializable
data class Participante(val nombre: String, val importe: Double)

@Serializable
data class Grupo(val id: String = UUID.randomUUID().toString(), val nombre: String)

@Serializable
data class Boleto(
    val id: String = UUID.randomUUID().toString(),
    val sorteo: Sorteo,
    val numero: Int,
    /** Euros jugados en total a este número (20 = un décimo). */
    val importeTotal: Double = DECIMO,
    /** Otras personas que juegan parte de este número y cuánto ponen. */
    val participantes: List<Participante> = emptyList(),
    /** Quién guarda el décimo. null = yo. */
    val custodio: String? = null,
    val nota: String = "",
    /** Grupo al que pertenece el décimo. null conserva la compatibilidad con datos anteriores. */
    val grupoId: String? = null,
) {
    val miImporte: Double get() = (importeTotal - participantes.sumOf { it.importe }).coerceAtLeast(0.0)
}

/** Premio por décimo (20 €) y el máximo ya notificado. */
@Serializable
data class Resultado(val premioDecimo: Double = 0.0, val notificado: Double = 0.0)

@Serializable
data class EstadoSorteo(
    /** 0 no empezado, 1 en curso, 2 provisional, 3 semioficial, 4 oficial. */
    val status: Int = 0,
    val year: Int = 0,
    val ultimaComprobacion: Long = 0,
    val gordo: Int? = null,
    val gordoNotificado: Boolean = false,
    val error: String? = null,
)

@Serializable
data class Ajustes(
    val retencion: Boolean = true,
    val avisarGordo: Boolean = true,
    val vigilanciaAuto: Boolean = true,
)

@Serializable
data class Datos(
    val grupos: List<Grupo> = emptyList(),
    val boletos: List<Boleto> = emptyList(),
    val resultados: Map<String, Resultado> = emptyMap(),
    val estados: Map<String, EstadoSorteo> = emptyMap(),
    val ajustes: Ajustes = Ajustes(),
)

fun clave(s: Sorteo, numero: Int) = "${s.name}:$numero"
