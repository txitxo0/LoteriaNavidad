package es.loteria.tracker

import org.junit.Assert.assertEquals
import org.junit.Test

class LectorNumeroTest {
    @Test
    fun extraeSoloNumerosDeCincoCifrasYAdmiteSeparador() {
        val candidatos = LectorNumero.extraerCandidatos(
            listOf(
                LectorNumero.LineaOCR("Número 12345", altura = 20),
                LectorNumero.LineaOCR("12 345", altura = 30),
                LectorNumero.LineaOCR("1234 y 123456", altura = 40),
            ),
        )

        assertEquals(listOf(12345), candidatos)
    }

    @Test
    fun priorizaCandidatosDentroDeLaGuiaYTextoGrande() {
        val candidatos = LectorNumero.extraerCandidatos(
            listOf(
                LectorNumero.LineaOCR("11111", altura = 100, centroX = 0.5f, centroY = 0.2f),
                LectorNumero.LineaOCR("22222", altura = 20, centroX = 0.5f, centroY = 0.5f),
                LectorNumero.LineaOCR("33333", altura = 40, centroX = 0.5f, centroY = 0.5f),
            ),
            priorizarEncuadre = true,
        )

        assertEquals(listOf(33333, 22222, 11111), candidatos)
    }

    @Test
    fun combinaCandidatosDuplicadosYOrdenaPorTamano() {
        val candidatos = LectorNumero.extraerCandidatos(
            listOf(
                LectorNumero.LineaOCR("54321", altura = 10),
                LectorNumero.LineaOCR("12345", altura = 15),
                LectorNumero.LineaOCR("54321", altura = 30),
            ),
        )

        assertEquals(listOf(54321, 12345), candidatos)
    }
}
