package es.sermas.nominamir.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetoOracleTest {
    private val rates = listOf(
        listOf(1250L, 1500L, 1749L, 1999L, 1999L) to listOf(1487L, 1736L, 1985L, 2233L, 2233L),
        listOf(1313L, 1575L, 1836L, 2099L, 2099L) to listOf(1561L, 1823L, 2084L, 2345L, 2345L),
        listOf(1378L, 1654L, 1928L, 2204L, 2204L) to listOf(1639L, 1914L, 2188L, 2462L, 2462L),
    )

    private fun divRound(num: Long, den: Long): Long = (num + den / 2L) / den

    private fun fixedPay(month: String, index: Int): Long {
        val training = if (month < "2027") {
            longArrayOf(13831L, 24929L, 38801L, 52674L, 66546L)[index]
        } else {
            divRound(144967L * longArrayOf(18L, 28L, 38L, 48L, 58L)[index], 100L)
        }
        return (if (month < "2027") 138724L else 144967L) + training
    }

    private fun employeeQuota(month: String, index: Int, variables: Long): Long {
        val fixed = fixedPay(month, index)
        val base = fixed + divRound(fixed, 6L) + variables
        val cc = maxOf(base, if (month < "2027") 198930L else 209520L)
        val cp = maxOf(base, if (month < "2027") 142440L else 150033L)
        assertTrue(base <= if (month < "2027") 510120L else 534090L)
        return divRound(cc * 470L, 10000L) +
            divRound(cp * 160L, 10000L) +
            divRound(cp * 10L, 10000L) +
            divRound(cc * (if (month < "2027") 15L else 17L), 10000L)
    }

    private fun monthAt(offset: Int): String {
        val total = 2026 * 12 + offset
        val y = Math.floorDiv(total, 12)
        val m = Math.floorMod(total, 12) + 1
        return "${y.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}"
    }

    @Test
    fun matriz720RecibosAlCentimo() {
        var count = 0
        for (index in 0..4) {
            for (offset in 0..23) {
                for (delay in listOf(0, 1, 2)) {
                    for (projected in listOf(false, true)) {
                        count += 1
                        val month = monthAt(offset)
                        val worked = monthAt(offset - delay)
                        val prior = worked < "2026"
                        val era = when {
                            worked < "2026-07" -> 0
                            worked < "2027" -> 1
                            else -> 2
                        }
                        fun applyUpdate(cents: Long): Long =
                            if (era == 2 && projected) divRound(cents * 1045L, 1000L) else cents

                        val labour = if (prior) 1400L else applyUpdate(rates[era].first[index])
                        val holiday = if (prior) 1800L else applyUpdate(rates[era].second[index])

                        val gradeDates = List(5) { i ->
                            if (i <= index) "${2019 + i}-01-01" else ""
                        }
                        val baseState = defaultState()
                        val s = baseState.copy(
                            configured = true,
                            month = month,
                            delay = delay,
                            projectGuardIncrease2027 = projected,
                            profile = baseState.profile.copy(
                                gradeDates = gradeDates,
                                forecast = baseState.profile.forecast.copy(
                                    grossOverride = 30000.0,
                                    ssOverride = 1950.0,
                                ),
                            ),
                            hours = Hours(labour = 17.0, holiday = 24.0),
                            overrides = if (prior) {
                                baseState.overrides.copy(labour = 14.0, holiday = 18.0, ss = 150.0)
                            } else {
                                baseState.overrides
                            },
                            rows = listOf(
                                GuardRowInput(
                                    date = "$worked-03",
                                    mode = "locatedLabour",
                                    hours = 3.5,
                                    rate = if (prior) 7.0 else null,
                                ),
                                GuardRowInput(
                                    date = "$worked-04",
                                    mode = "locatedHoliday",
                                    hours = 2.0,
                                    rate = if (prior) 9.0 else null,
                                ),
                                GuardRowInput(
                                    date = "$worked-05",
                                    mode = "special",
                                    hours = 2.0,
                                    rate = 30.0,
                                ),
                                GuardRowInput(
                                    date = "$worked-06",
                                    mode = "locatedSpecial",
                                    hours = 2.0,
                                    rate = 12.0,
                                ),
                            ),
                            vacation = Vacation(enabled = true, average = 851.5, fraction = 0.5),
                            otherGross = 50.01,
                            otherDeductions = 13.47,
                        )

                        val variables = 42575L + 5001L
                        val guards = labour * 17L + holiday * 24L + divRound(labour * 7L, 4L) + holiday + 8400L
                        val extra = if (month.substring(5, 7) == "06" || month.substring(5, 7) == "12") {
                            fixedPay(month, index)
                        } else {
                            0L
                        }
                        val gross = fixedPay(month, index) + guards + extra + variables
                        val ss = when {
                            prior -> 15000L
                            delay > 0 -> {
                                employeeQuota(month, index, variables) +
                                    employeeQuota(worked, index, guards) -
                                    employeeQuota(worked, index, 0L)
                            }
                            else -> employeeQuota(month, index, variables + guards)
                        }
                        val withheld = divRound(gross * 1642L, 10000L)
                        val net = gross - ss - withheld - 1347L

                        val r = calculate(s)
                        val label = "$month · R${index + 1} · delay $delay · proj $projected"
                        assertTrue("$label: ${r.errors}", r.errors.isEmpty())
                        assertEquals("$label guards", guards.toDouble() / 100.0, r.guards, 0.0)
                        assertEquals("$label gross", gross.toDouble() / 100.0, r.gross, 0.0)
                        assertEquals("$label ss", ss.toDouble() / 100.0, r.ss, 0.0)
                        assertEquals("$label rate", 16.42, r.rate, 0.0)
                        assertEquals("$label withheld", withheld.toDouble() / 100.0, r.withheld, 0.0)
                        assertEquals("$label net", net.toDouble() / 100.0, r.net, 0.0)
                    }
                }
            }
        }
        assertEquals(720, count)
    }

    @Test
    fun recibosNoviembre2026YSensibilidadConciliacion() {
        data class Example(
            val netWithout: Double,
            val gross: Double,
            val ss: Double,
            val withheld: Double,
            val net: Double,
        )

        val examples = listOf(
            Example(1148.31, 2123.40, 155.74, 348.66, 1619.00),
            Example(1238.87, 2341.80, 171.24, 384.52, 1786.04),
            Example(1348.09, 2587.53, 188.86, 424.87, 1973.80),
            Example(1453.44, 2833.61, 206.49, 465.28, 2161.84),
            Example(1558.79, 2972.33, 217.09, 488.06, 2267.18),
        )
        for ((index, ex) in examples.withIndex()) {
            val baseState = defaultState()
            val s = baseState.copy(
                configured = true,
                profile = baseState.profile.copy(
                    gradeDates = List(5) { i -> "${2026 - index + i}-06-01" },
                    forecast = baseState.profile.forecast.copy(
                        grossOverride = 30000.0,
                        ssOverride = 1950.0,
                    ),
                ),
            )
            val noGuards = calculate(s)
            assertTrue(noGuards.errors.isEmpty())
            assertEquals(ex.netWithout, noGuards.net, 0.0)

            val sWithGuards = s.copy(hours = Hours(labour = 17.0, holiday = 24.0))
            val r = calculate(sWithGuards)
            assertTrue(r.errors.isEmpty())
            assertEquals(ex.gross, r.gross, 0.0)
            assertEquals(ex.ss, r.ss, 0.0)
            assertEquals(ex.withheld, r.withheld, 0.0)
            assertEquals(ex.net, r.net, 0.0)
            assertTrue(receiptBalances(r, sWithGuards))
            assertFalse(receiptBalances(r.copy(net = r.net + 0.01), sWithGuards))
        }

        val baseState = defaultState()
        val s = baseState.copy(
            configured = true,
            profile = baseState.profile.copy(
                gradeDates = listOf("2025-06-01", "2026-06-01", "2027-06-01", "2028-06-01", "2029-06-01"),
            ),
        )
        val r = calculate(s)
        assertTrue(r.errors.isEmpty())
        val annual = r.annual!!
        val tax = r.tax!!
        assertEquals(22245.54, annual.gross, 0.0)
        assertEquals(1536.28, annual.ss, 0.0)
        assertEquals(18709.26, toCents(tax.base).toDouble() / 100.0, 0.0)
        assertEquals(15.0, r.rate, 0.0)
        assertEquals(3336.83, tax.annualWithheld, 0.0)
        assertEquals(1636.53, r.gross, 0.0)
        assertEquals(128.94, r.ss, 0.0)
        assertEquals(245.48, r.withheld, 0.0)
        assertEquals(1262.11, r.net, 0.0)
    }
}
