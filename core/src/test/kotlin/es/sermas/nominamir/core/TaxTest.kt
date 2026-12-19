package es.sermas.nominamir.core

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.abs

class TaxTest {
    private fun assertApprox(expected: Double, actual: Double, eps: Double, msg: String = "") {
        if (abs(actual - expected) >= eps) {
            fail("$msg: expected=$expected actual=$actual (eps=$eps)")
        }
    }

    @Test
    fun algoritmoAeatSerieSinMinimo() {
        data class Case(
            val gross: Double,
            val contributions: Double,
            val situation: String,
            val reduction: Double,
            val base: Double,
            val quota: Double,
            val rate: Double,
            val annual: Double,
        )

        val cases = listOf(
            Case(30000.0, 1950.0, "3", 0.0, 26050.0, 4926.0, 16.42, 4926.0),
            Case(20000.0, 1300.0, "3", 1194.15, 15505.85, 1773.32, 8.86, 1772.0),
            Case(16000.0, 1040.0, "3", 7113.0, 5847.0, 53.32, 0.33, 52.8),
            Case(18000.0, 1170.0, "2", 3840.5, 10989.5, 345.29, 1.91, 343.8),
            Case(45000.0, 2925.0, "3", 0.0, 40075.0, 9474.75, 21.05, 9472.5),
        )
        for (c in cases) {
            val t = estimateTax(
                TaxInput(
                    gross = c.gross,
                    contributions = c.contributions,
                    situation = c.situation,
                    minimumRate = 0.0,
                ),
            )
            assertApprox(c.reduction, t.reduction, 1e-5, "reduction")
            assertApprox(c.base, t.base, 1e-5, "base")
            assertApprox(c.quota, t.quota, 1e-5, "quota")
            assertApprox(c.rate, t.rate, 1e-5, "rate")
            assertApprox(c.annual, t.annualWithheld, 1e-5, "annual")
        }
    }

    @Test
    fun minimoContractualEspecial15PorCiento() {
        assertEquals(15.0, estimateTax(TaxInput(gross = 20000.0, contributions = 1300.0)).rate, 0.0)
        assertEquals(15.0, estimateTax(TaxInput(gross = 10000.0, contributions = 650.0)).rate, 0.0)
    }

    @Test
    fun acumuladosEstimacionRestante() {
        val t = estimateTax(
            TaxInput(
                gross = 30000.0,
                contributions = 1950.0,
                regularize = true,
                accumulatedGross = 15000.0,
                accumulatedWithheld = 2000.0,
            ),
        )
        assertEquals(19.5, t.rate, 0.0)
        assertEquals(4925.0, t.annualWithheld, 0.0)
    }

    @Test
    fun truncamientoEInvalidos() {
        assertEquals(21.05, estimateTax(TaxInput(gross = 45000.0, contributions = 2925.0)).rate, 0.0)
        assertEquals(0.0, estimateTax(TaxInput()).rate, 0.0)
        try {
            estimateTax(TaxInput(gross = Double.NaN))
            fail("Se esperaba IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // esperado
        }
    }

    @Test
    fun servicioAeat2026DiecinueveSellosOficiales() {
        data class Seal(
            val gross: Double,
            val contributions: Double,
            val situation: String,
            val accumulatedGross: Double,
            val accumulatedWithheld: Double,
            val reduction: Double,
            val base: Double,
            val rate: Double,
            val annualWithheld: Double,
            val id: String,
        )

        val aeatCases = listOf(
            Seal(22245.54, 1536.28, "3", 0.0, 0.0, 0.0, 18709.26, 15.00, 3336.83, "A643AEF61E2BM"),
            Seal(30000.0, 1950.0, "3", 0.0, 0.0, 0.0, 26050.0, 16.42, 4926.0, "DB241F9643C0M"),
            Seal(20000.0, 1300.0, "3", 0.0, 0.0, 1194.15, 15505.85, 15.0, 3000.0, "9853741354B3M"),
            Seal(16000.0, 1040.0, "3", 0.0, 0.0, 7113.0, 5847.0, 15.0, 2400.0, "1EC2099B8CAEM"),
            Seal(18000.0, 1170.0, "2", 0.0, 0.0, 3840.5, 10989.5, 15.0, 2700.0, "565C75E6091DM"),
            Seal(45000.0, 2925.0, "3", 0.0, 0.0, 0.0, 40075.0, 21.05, 9472.5, "23C654B57DDAM"),
            Seal(10000.0, 650.0, "3", 0.0, 0.0, 7302.0, 48.0, 15.0, 1500.0, "F2A59E8F99D7M"),
            Seal(400000.0, 15000.0, "3", 0.0, 0.0, 0.0, 383000.0, 40.96, 163840.0, "4BB6CB38D87CM"),
            Seal(300000.0, 6000.0, "2", 0.0, 0.0, 0.0, 292000.0, 40.41, 121230.0, "B55D70B27D11M"),
            Seal(30000.0, 1950.0, "3", 15000.0, 2000.0, 0.0, 26050.0, 19.5, 4925.0, "D5CA998639EFM"),
            Seal(30000.0, 1950.0, "3", 28000.0, 1000.0, 0.0, 26050.0, 47.0, 1940.0, "72C4B83D83F9M"),
            Seal(30000.0, 1950.0, "3", 15000.0, 6000.0, 0.0, 26050.0, 15.0, 8250.0, "4509C379F35BM"),
            Seal(19747.49, 0.0, "3", 0.0, 0.0, 0.01, 17747.48, 15.0, 2962.12, "BD2A8240DE35M"),
            Seal(19747.5, 0.0, "3", 0.0, 0.0, 0.0, 17747.5, 15.0, 2962.13, "FE80580D1C14M"),
            Seal(17673.52, 0.0, "2", 0.0, 0.0, 2364.34, 13309.18, 15.0, 2651.03, "D5565A5047E4M"),
            Seal(17673.53, 0.0, "2", 0.0, 0.0, 2364.33, 13309.2, 15.0, 2651.03, "9F31D39ADF21M"),
            Seal(14852.02, 0.0, "3", 0.0, 0.0, 7301.97, 5550.05, 15.0, 2227.8, "C2850AF0533CM"),
            Seal(35200.0, 0.0, "2", 0.0, 0.0, 0.0, 33200.0, 20.08, 7068.16, "65C7F610D1FBM"),
            Seal(35200.01, 0.0, "3", 0.0, 0.0, 0.0, 33200.01, 20.08, 7068.16, "C205B7D6A1E5M"),
        )
        assertEquals(19, aeatCases.size)

        for (c in aeatCases) {
            val r = estimateTax(
                TaxInput(
                    gross = c.gross,
                    contributions = c.contributions,
                    situation = c.situation,
                    accumulatedGross = c.accumulatedGross,
                    accumulatedWithheld = c.accumulatedWithheld,
                    regularize = c.accumulatedGross > 0.0,
                ),
            )
            assertEquals("sello ${c.id} reduction", c.reduction, r.reduction, 0.0)
            assertEquals("sello ${c.id} base", c.base, toCents(r.base).toDouble() / 100.0, 0.0)
            assertEquals("sello ${c.id} rate", c.rate, r.rate, 0.0)
            assertEquals("sello ${c.id} annual", c.annualWithheld, r.annualWithheld, 0.0)
        }
    }

    @Test
    fun redusmi2027PrecedeLimite43YUmbrales() {
        val base = TaxInput(
            gross = 20000.0,
            contributions = 1300.0,
            accumulatedGross = 15000.0,
            accumulatedWithheld = 0.0,
            regularize = true,
            year = 2027,
        )
        val t27 = estimateTax(base)
        assertApprox(634.38, t27.workIncomeRelief, 1e-8, "relief")
        assertApprox(1410.024, t27.quota, 1e-8, "quota")
        assertEquals(28.20, t27.rate, 0.0)
        assertEquals(1410.0, t27.annualWithheld, 0.0)

        val t26 = estimateTax(base.copy(year = 2026))
        assertEquals(35.46, t26.rate, 0.0)

        val zeroQuota = estimateTax(
            TaxInput(
                gross = 18000.0,
                contributions = 1170.0,
                year = 2027,
            ),
        )
        assertEquals(0.0, zeroQuota.quota, 0.0)
        assertEquals(0.0, zeroQuota.rateBeforeLimits, 0.0)
        assertEquals(15.0, zeroQuota.rate, 0.0)
        assertEquals(2700.0, zeroQuota.annualWithheld, 0.0)

        for ((gross, expected) in listOf(
            18004.0 to 1033.58,
            18004.01 to 1033.578,
            23171.88 to 0.004,
            23171.89 to 0.0,
        )) {
            val t = estimateTax(TaxInput(gross = gross, year = 2027))
            assertApprox(expected, t.workIncomeRelief, 1e-8, "gross=$gross")
        }
    }

    @Test
    fun regularizacionConBrutoRestanteCeroDevuelveCero() {
        val t = estimateTax(
            TaxInput(
                gross = 30000.0,
                contributions = 1950.0,
                regularize = true,
                accumulatedGross = 30000.0,
                accumulatedWithheld = 4926.0,
            ),
        )
        assertEquals(0.0, t.remainingGross, 0.0)
        assertEquals(0.0, t.rate, 0.0)
    }
}
