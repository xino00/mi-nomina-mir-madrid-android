package es.sermas.nominamir.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ContributionsTest {
    private fun month(fixed: Double, prorata: Double, year: Int): ContributionInput = ContributionInput(
        fixed = fixed,
        prorata = prorata,
        other = 0.0,
        guards = 0.0,
        year = year,
        unemploymentRate = 1.6,
        contributionDays = null,
    )

    @Test
    fun nominaOrdinariaBasesConProrrataYCuotasSeparadas() {
        val r = contributionFor(month(2000.0, 333.33, 2026))
        assertEquals(2333.33, r.raw, 0.0)
        assertEquals(2333.33, r.ccBase, 0.0)
        assertEquals(2333.33, r.atBase, 0.0)
        assertEquals(109.67, r.common, 0.0)
        assertEquals(37.33, r.unemployment, 0.0)
        assertEquals(2.33, r.training, 0.0)
        assertEquals(3.5, r.mei, 0.0)
        assertEquals(0.0, r.solidarity, 0.0)
        assertEquals(152.83, r.total, 0.0)
    }

    @Test
    fun sueloCcNoSeTrasladaADesempleoNiFormacion() {
        val r = contributionFor(month(1000.0, 0.0, 2026))
        assertEquals(1989.3, r.ccBase, 0.0)
        assertEquals(1424.4, r.atBase, 0.0)
        assertEquals(93.5, r.common, 0.0)
        assertEquals(22.79, r.unemployment, 0.0)
        assertEquals(1.42, r.training, 0.0)
        assertEquals(2.98, r.mei, 0.0)
        assertEquals(120.69, r.total, 0.0)
    }

    @Test
    fun sinRemuneracionNiProrrataNoSeFabricaCuotaMinima() {
        val r = contributionFor(month(0.0, 0.0, 2026))
        assertEquals(0.0, r.total, 0.0)
        assertEquals(0.0, r.ccBase, 0.0)
        assertEquals(0.0, r.atBase, 0.0)
    }

    @Test
    fun guardiasDebajoDelSueloCcSoloIncrementanDesempleoYFp() {
        val r = contributionIncrement(month(1800.0, 0.0, 2026).copy(guards = 100.0))
        assertEquals(0.0, r.ccBase, 0.0)
        assertEquals(100.0, r.atBase, 0.0)
        assertEquals(0.0, r.common, 0.0)
        assertEquals(0.0, r.mei, 0.0)
        assertEquals(1.7, r.total, 0.0)
    }

    @Test
    fun noSeVuelveACotizarCuotaFijaAlLiquidarGuardiasAtrasadas() {
        val input = month(2000.0, 333.33, 2026).copy(guards = 750.25)
        val fixed = contributionFor(input.copy(guards = 0.0))
        val withGuards = contributionFor(input)
        val inc = contributionIncrement(input)
        assertEquals(toCents(fixed.total + inc.total), toCents(withGuards.total))
        assertEquals(toCents(fixed.common + inc.common), toCents(withGuards.common))
        assertEquals(toCents(fixed.unemployment + inc.unemployment), toCents(withGuards.unemployment))
        assertEquals(toCents(fixed.training + inc.training), toCents(withGuards.training))
        assertEquals(toCents(fixed.mei + inc.mei), toCents(withGuards.mei))
        assertEquals(toCents(fixed.solidarity + inc.solidarity), toCents(withGuards.solidarity))
    }

    @Test
    fun todasLasGuardiasDeUnMesCompartenElMismoTope() {
        val groupedIn = month(4500.0, 500.0, 2026).copy(guards = 1000.0)
        val grouped = contributionIncrement(groupedIn)
        assertEquals(101.2, grouped.ccBase, 0.0)
        assertEquals(101.2, grouped.atBase, 0.0)
        val larger = contributionIncrement(groupedIn.copy(guards = 2000.0))
        assertEquals(grouped.common, larger.common, 0.0)
        assertTrue(larger.solidarity > grouped.solidarity)
    }

    @Test
    fun solidaridadTresTramos2026() {
        val r = contributionFor(month(8000.0, 0.0, 2026))
        assertEquals(5101.2, r.ccBase, 0.0)
        assertEquals(5101.2, r.atBase, 0.0)
        assertEquals(listOf(510.12, 2040.48, 348.2), r.solidarityBases)
        assertEquals(listOf(0.97, 4.29, 0.84), r.solidarityAmounts)
        assertEquals(6.1, r.solidarity, 0.0)
        assertEquals(0.0, contributionFor(month(5101.2, 0.0, 2026)).solidarity, 0.0)
    }

    @Test
    fun cotizaciones2027Rdl46TopeMeiYSolidaridad() {
        val r26 = contributionFor(month(8000.0, 0.0, 2026))
        val r27 = contributionFor(month(8000.0, 0.0, 2027))
        assertEquals(7.65, r26.mei, 0.0)
        assertEquals(5340.9, r27.ccBase, 0.0)
        assertEquals(9.08, r27.mei, 0.0)
        assertEquals(listOf(534.09, 2125.01, 0.0), r27.solidarityBases)
        assertEquals(listOf(1.23, 5.31, 0.0), r27.solidarityAmounts)
        assertEquals(6.54, r27.solidarity, 0.0)

        val top27 = contributionFor(month(9000.0, 0.0, 2027))
        assertEquals(listOf(534.09, 2136.36, 988.65), top27.solidarityBases)
        assertEquals(listOf(1.23, 5.34, 2.87), top27.solidarityAmounts)
        assertEquals(9.44, top27.solidarity, 0.0)

        assertEquals("publicada", r27.parameters.status.mei)
        assertEquals("publicada", r27.parameters.status.common)
        assertEquals("publicada", r27.parameters.status.training)
        assertEquals("provisional", r27.parameters.status.bases)
        assertEquals("provisional", r27.parameters.status.solidarity)
        assertTrue(r27.provisional)

        val low = contributionFor(month(1000.0, 0.0, 2027))
        assertEquals(2095.2, low.ccBase, 0.0)
        assertEquals(1500.33, low.atBase, 0.0)
        assertEquals(127.54, low.total, 0.0)
    }

    @Test
    fun ajusteDesempleo155MarcadoManual() {
        val r = contributionFor(month(2000.0, 333.33, 2026).copy(unemploymentRate = 1.55))
        assertEquals(36.17, r.unemployment, 0.0)
        assertEquals("manual", r.parameters.status.unemployment)
        assertEquals("publicada", contributionFor(month(2000.0, 333.33, 2026)).parameters.status.unemployment)
        assertEquals("publicada", contributionFor(month(2000.0, 333.33, 2027)).parameters.status.unemployment)
    }

    @Test
    fun rechazaEntradasInvalidas() {
        for (bad in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrowsIae { contributionFor(month(bad, 0.0, 2026)) }
            assertThrowsIae { contributionFor(month(0.0, bad, 2026)) }
        }
        assertThrowsIae { contributionFor(month(100.0, 0.0, 2025)) }
        assertThrowsIae { contributionFor(month(100.0, 0.0, 2028)) }
        assertThrowsIae { contributionFor(month(100.0, 0.0, 2026).copy(unemploymentRate = 1.7)) }
    }

    @Test
    fun altaDeUnDiaY15DiasConTopesParciales() {
        val oneDay = contributionFor(month(42.0, 0.0, 2026).copy(contributionDays = 1))
        assertEquals(66.31, oneDay.ccBase, 0.0)
        assertEquals(47.48, oneDay.atBase, 0.0)
        assertEquals(4.03, oneDay.total, 0.0)

        val inc = contributionIncrement(
            month(1000.0, 0.0, 2026).copy(guards = 3000.0, contributionDays = 15),
        )
        assertEquals(65.5, inc.before.total, 0.0)
        assertEquals(170.11, inc.after.total, 0.0)
        assertEquals(104.61, inc.total, 0.0)
        assertEquals(2550.6, inc.after.ccBase, 0.0)
        assertEquals(listOf(255.06, 1020.24, 174.1), inc.solidarityBases)
        assertEquals(listOf(0.48, 2.14, 0.42), inc.solidarityAmounts)
    }

    @Test
    fun altaExpresaCeroVsMesPosteriorAlCese() {
        assertEquals(
            116.67,
            contributionFor(month(0.0, 0.0, 2026).copy(contributionDays = 29)).total,
            0.0,
        )
        assertEquals(
            0.0,
            contributionFor(month(0.0, 0.0, 2026).copy(other = 100.0, contributionDays = 0)).total,
            0.0,
        )
        assertThrowsIae { contributionFor(month(0.0, 0.0, 2026).copy(contributionDays = -1)) }
        assertThrowsIae { contributionFor(month(0.0, 0.0, 2026).copy(contributionDays = 31)) }
    }

    @Test
    fun casosIndependientesAlCruzarMinimoYMaximo() {
        assertEquals(127.08, contributionFor(month(1800.0, 0.0, 2026)).total, 0.0)
        assertEquals(
            3.92,
            contributionIncrement(month(1800.0, 0.0, 2026).copy(guards = 200.0)).total,
            0.0,
        )
        val high = contributionFor(month(6000.0, 0.0, 2026))
        assertEquals(1.79, high.solidarity, 0.0)
        assertEquals(335.92, high.total, 0.0)
    }

    @Test
    fun incrementoConBaseCeroYDiasNulosNoCobraCuotaMinimaCompleta() {
        val inc = contributionIncrement(
            ContributionInput(
                fixed = 0.0,
                prorata = 0.0,
                other = 0.0,
                guards = 100.0,
                year = 2026,
                unemploymentRate = 1.6,
                contributionDays = null,
            ),
        )
        assertEquals(30, inc.before.parameters.contributionDays)
        assertEquals(30, inc.after.parameters.contributionDays)
        assertEquals(0.0, inc.total, 0.0)

        val zero = contributionIncrement(
            ContributionInput(
                fixed = 0.0,
                prorata = 0.0,
                other = 0.0,
                guards = 0.0,
                year = 2026,
                unemploymentRate = 1.6,
                contributionDays = null,
            ),
        )
        assertEquals(0, zero.before.parameters.contributionDays)
        assertEquals(0, zero.after.parameters.contributionDays)
        assertEquals(0.0, zero.total, 0.0)
    }

    private fun assertThrowsIae(block: () -> Unit) {
        try {
            block()
            fail("Se esperaba IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // esperado
        }
    }
}
