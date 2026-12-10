package es.loteria.tracker

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class LoteriaApiTest {
    @Test
    fun parsearEstadoAceptaTemporadaConfigurada() {
        val estado = LoteriaApi.parsearEstado(
            Sorteo.NAVIDAD,
            """{"year":2026,"status":0,"error":0}""",
        )

        assertEquals(2026, estado.year)
        assertEquals(0, estado.status)
    }

    @Test(expected = IOException::class)
    fun parsearEstadoRechazaTemporadaAnterior() {
        LoteriaApi.parsearEstado(
            Sorteo.NAVIDAD,
            """{"year":2025,"status":4,"error":0}""",
        )
    }

    @Test
    fun parsearPremiosConvierteImportePorSerieAPorDecimo() {
        val premios = LoteriaApi.parsearPremios(
            Sorteo.NAVIDAD,
            expectedStatus = 2,
            body = """{"status":"2","year":"2026","12345":"2000","7":"4000000"}""",
        )

        assertEquals(mapOf(12345 to 200.0, 7 to 400_000.0), premios)
    }

    @Test(expected = IOException::class)
    fun parsearPremiosRechazaEstadoDesfasado() {
        LoteriaApi.parsearPremios(
            Sorteo.NAVIDAD,
            expectedStatus = 2,
            body = """{"status":"1","year":"2026","12345":"2000"}""",
        )
    }
}
