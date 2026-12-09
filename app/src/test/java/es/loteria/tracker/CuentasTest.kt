package es.loteria.tracker

import org.junit.Assert.assertEquals
import org.junit.Test

class CuentasTest {
    private val delta = 0.005

    private fun boleto(custodio: String? = null) = Boleto(
        id = "x", sorteo = Sorteo.NAVIDAD, numero = 12345, importeTotal = 20.0,
        participantes = listOf(Participante("María", 5.0)), custodio = custodio,
    )

    private fun premio(p: Double) = mapOf(clave(Sorteo.NAVIDAD, 12345) to Resultado(p))

    @Test
    fun premioPequenoSinRetencion_loTengoYo() {
        val r = Cuentas.calcular(listOf(boleto()), premio(100.0), retencion = true)
        assertEquals(100.0, r.netoTotal, delta)
        assertEquals(75.0, r.miPremio, delta)          // 15 de 20 €
        assertEquals(15.0, r.miJugado, delta)
        assertEquals(60.0, r.miBalance, delta)
        val maria = r.saldos.single()
        assertEquals(25.0, maria.leDebes, delta)
        assertEquals(0.0, maria.teDebe, delta)
    }

    @Test
    fun premioGrande_aplicaRetencionSoloAlExceso() {
        val r = Cuentas.calcular(listOf(boleto()), premio(400_000.0), retencion = true)
        assertEquals(328_000.0, r.netoTotal, delta)    // 400.000 - 20 % de 360.000
        assertEquals(246_000.0, r.miPremio, delta)
        assertEquals(82_000.0, r.saldos.single().leDebes, delta)
    }

    @Test
    fun custodioEsOtraPersona_meDebeMiParte() {
        val r = Cuentas.calcular(listOf(boleto(custodio = "maría")), premio(100.0), retencion = true)
        val maria = r.saldos.single()
        assertEquals(75.0, maria.teDebe, delta)
        assertEquals(0.0, maria.leDebes, delta)
    }

    @Test
    fun sinPremio_sinDeudas() {
        val r = Cuentas.calcular(listOf(boleto()), emptyMap(), retencion = true)
        assertEquals(0.0, r.miPremio, delta)
        assertEquals(-15.0, r.miBalance, delta)
        assertEquals(0, r.saldos.size)
    }
}
