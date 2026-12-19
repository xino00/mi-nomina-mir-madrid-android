package es.sermas.nominamir.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptTest {
    @Test
    fun conciliacionEjemplosSinteticos() {
        data class Case(
            val gross: Double,
            val ss: Double,
            val withheld: Double,
            val otherDeductions: Double,
            val declaredNet: Double?,
            val net: Double,
            val difference: Double?,
        )

        val cases = listOf(
            Case(1844.51, 115.92, 171.06, 0.0, 1557.53, 1557.53, 0.0),
            Case(800.0, 54.37, 40.0, 200.0, null, 505.63, null),
            Case(5300.0, 114.23, 157.67, 0.0, 5028.09, 5028.10, 0.01),
            Case(71.05, 4.68, 10.66, 0.0, 55.72, 55.71, -0.01),
            Case(-500.0, -32.50, -75.0, 0.0, -392.50, -392.50, 0.0),
            Case(0.0, 0.0, 0.0, -24.09, 24.09, 24.09, 0.0),
            Case(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        )
        for (c in cases) {
            val r = reconcileReceipt(
                ReceiptInput(
                    gross = c.gross,
                    ss = c.ss,
                    withheld = c.withheld,
                    otherDeductions = c.otherDeductions,
                    declaredNet = c.declaredNet,
                ),
            )
            assertTrue(r.errors.isEmpty())
            assertEquals(c.net, r.net!!, 0.0)
            assertEquals(c.difference, r.difference)
        }
    }

    @Test
    fun campoObligatorioVacioBloqueaLiquido() {
        val base = ReceiptInput(
            gross = 10.0,
            ss = 0.0,
            withheld = 0.0,
            otherDeductions = 0.0,
            declaredNet = null,
        )
        assertEquals(10.0, reconcileReceipt(base).net!!, 0.0)
        for (missing in listOf(
            base.copy(gross = null),
            base.copy(ss = null),
            base.copy(withheld = null),
            base.copy(otherDeductions = null),
        )) {
            val r = reconcileReceipt(missing)
            assertTrue(r.errors.isNotEmpty())
            assertNull(r.net)
        }
    }

    @Test
    fun rechazaDecimalesExcesivosYNoFinitos() {
        for (bad in listOf(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            0.001,
            1.005,
            1_000_000.01,
            -1_000_000.01,
        )) {
            val r = reconcileReceipt(
                ReceiptInput(
                    gross = bad,
                    ss = 0.0,
                    withheld = 0.0,
                    otherDeductions = 0.0,
                    declaredNet = null,
                ),
            )
            assertTrue(r.errors.isNotEmpty())
        }
    }

    @Test
    fun compareWithIssuedCalculaDiferencias() {
        val s = defaultState().copy(
            configured = true,
            profile = defaultState().profile.copy(
                gradeDates = listOf("2025-06-01", "2026-06-01", "2027-06-01", "2028-06-01", "2029-06-01"),
            ),
        )
        val est = calculate(s)
        val cmp = compareWithIssued(
            est,
            ReceiptInput(
                gross = est.gross + 10.0,
                ss = est.ss + 1.0,
                withheld = est.withheld + 2.0,
                otherDeductions = 0.0,
                declaredNet = est.net + 7.0,
            ),
        )
        assertTrue(cmp.reconciliation.errors.isEmpty())
        assertEquals(0.0, cmp.reconciliation.difference!!, 0.0)
        assertEquals(10.0, cmp.grossDiff!!, 0.0)
        assertEquals(1.0, cmp.ssDiff!!, 0.0)
        assertEquals(2.0, cmp.withheldDiff!!, 0.0)
        assertEquals(0.0, cmp.otherDeductionsDiff!!, 0.0)
        assertEquals(7.0, cmp.netDiff!!, 0.0)
    }

    @Test
    fun buildReceiptModelConcilia() {
        val s = defaultState().copy(
            configured = true,
            profile = defaultState().profile.copy(
                gradeDates = listOf("2025-06-01", "2026-06-01", "2027-06-01", "2028-06-01", "2029-06-01"),
            ),
        )
        val est = calculate(s)
        val model = buildReceiptModel(est, s)
        assertTrue(model.balances)
        assertEquals("noviembre de 2026", model.monthLabel)
        assertEquals("R2", model.gradeLabel)
        assertEquals(est.net, model.net, 0.0)
        assertEquals(est.gross, model.gross, 0.0)
        assertTrue(model.badges.contains("Normativa publicada"))
        assertTrue(model.earnings.all { !it.note.isNullOrBlank() })
        assertTrue(model.deductions.all { !it.note.isNullOrBlank() })
    }

    @Test
    fun declaredNetAdmiteHastaCuatroMillonesYBadgeManualSs() {
        val rec = reconcileReceipt(
            ReceiptInput(
                gross = 1_000_000.0,
                ss = 0.0,
                withheld = 0.0,
                otherDeductions = -1_000_000.0,
                declaredNet = 2_000_000.0,
            ),
        )
        assertTrue(rec.errors.isEmpty())
        assertEquals(2_000_000.0, rec.net!!, 0.0)
        assertEquals(0.0, rec.difference!!, 0.0)

        val overLimit = reconcileReceipt(
            ReceiptInput(
                gross = 1_000_000.0,
                ss = 0.0,
                withheld = 0.0,
                otherDeductions = -1_000_000.0,
                declaredNet = 4_000_000.01,
            ),
        )
        assertTrue(overLimit.errors.isNotEmpty())

        val s27Manual = defaultState().copy(
            configured = true,
            month = "2027-01",
            overrides = Overrides(ss = 200.0),
            profile = defaultState().profile.copy(
                gradeDates = listOf("2025-06-01", "2026-06-01", "2027-06-01", "2028-06-01", "2029-06-01"),
            ),
        )
        val model = buildReceiptModel(calculate(s27Manual), s27Manual)
        assertTrue("Provisional 2027" in model.badges)
        assertTrue("Ajustes manuales" in model.badges)
        assertTrue("SS provisional" !in model.badges)
        assertEquals("Manual · cuota total", model.deductions.first().note)
    }
}
