package es.loteria.tracker

import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/** Un ciclo de comprobación: estado del sorteo, Gordo y cada número guardado. */
object Checker {
    /**
     * El Gordo se confirma consultando su número: antes de salir, `numero1` podría traer un
     * valor por defecto (0, -1...) y no queremos avisar en falso. Solo el primer premio llega
     * a este importe por décimo (Navidad 400.000 €, Niño 200.000 €).
     */
    private const val UMBRAL_PRIMER_PREMIO = 190_000.0

    private val mutex = Mutex()

    /** Devuelve el estado del sorteo (0..4) o -1 si no se pudo consultar. */
    suspend fun ciclo(ctx: Context, sorteo: Sorteo): Int = mutex.withLock { cicloInterno(ctx.applicationContext, sorteo) }

    private suspend fun <T> intentar(bloque: suspend () -> T): T? =
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private suspend fun cicloInterno(ctx: Context, sorteo: Sorteo): Int {
        val status = try {
            ElPaisApi.estado(sorteo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Repo.actualizarEstado(sorteo) { it.copy(error = e.message ?: e.javaClass.simpleName) }
            return -1
        }
        Repo.actualizarEstado(sorteo) {
            it.copy(status = status, ultimaComprobacion = System.currentTimeMillis(), error = null)
        }
        if (status == 0) return 0

        if (Repo.datos.value.ajustes.avisarGordo) comprobarGordo(ctx, sorteo)

        val numeros = Repo.datos.value.boletos.filter { it.sorteo == sorteo }.map { it.numero }.distinct()
        for (n in numeros) {
            val premio = intentar { ElPaisApi.premio(sorteo, n) } ?: continue
            delay(120)
            val previo = Repo.datos.value.resultados[clave(sorteo, n)]
            Repo.guardarPremio(sorteo, n, premio)
            if (premio > (previo?.notificado ?: 0.0)) {
                notificarPremio(ctx, sorteo, n, premio)
                Repo.marcarNotificado(sorteo, n, premio)
            }
        }
        return status
    }

    private fun notificarPremio(ctx: Context, sorteo: Sorteo, numero: Int, premio: Double) {
        val datos = Repo.datos.value
        val boletos = datos.boletos.filter { it.sorteo == sorteo && it.numero == numero }
        val resumen = Cuentas.calcular(boletos, mapOf(clave(sorteo, numero) to Resultado(premio)), datos.ajustes.retencion)
        val titulo = if (premio == DECIMO) "Reintegro en el ${num5(numero)}" else "¡Premio en el ${num5(numero)}!"
        val retenido = datos.ajustes.retencion && premio > Cuentas.EXENTO
        val texto = buildString {
            append("${eur(premio)} por décimo (${sorteo.etiqueta}). ")
            append("Tu parte: ${eur(resumen.miPremio)}")
            if (retenido) append(" tras retención")
            append(".")
            if (resumen.saldos.isNotEmpty()) append(" Hay cuentas con otras personas: mira el resumen.")
        }
        Notifier.publicar(ctx, Notifier.CH_PREMIOS, 2000 + numero % 90000, titulo, texto)
    }

    private suspend fun comprobarGordo(ctx: Context, sorteo: Sorteo) {
        val estado = Repo.datos.value.estados[sorteo.name] ?: EstadoSorteo()
        if (estado.gordoNotificado) return
        val n = intentar { ElPaisApi.primerPremio(sorteo) } ?: return
        if (n !in 0..99999) return
        val premio = intentar { ElPaisApi.premio(sorteo, n) } ?: return
        if (premio < UMBRAL_PRIMER_PREMIO) return

        Repo.actualizarEstado(sorteo) { it.copy(gordo = n, gordoNotificado = true) }
        val loTengo = Repo.datos.value.boletos.any { it.sorteo == sorteo && it.numero == n }
        val titulo = if (sorteo == Sorteo.NAVIDAD) "¡Ha salido el Gordo!" else "¡Ha salido el primer premio!"
        val texto = "Es el ${num5(n)}. " + if (loTengo) "¡Y lo tienes en tu lista!" else "No está entre tus números."
        Notifier.publicar(ctx, Notifier.CH_GORDO, 1000 + sorteo.ordinal, titulo, texto)
    }
}
