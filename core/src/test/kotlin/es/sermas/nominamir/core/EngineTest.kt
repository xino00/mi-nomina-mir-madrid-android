package es.sermas.nominamir.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EngineTest {
    private fun scenario(grade: Int = 2): AppState {
        val base = defaultState()
        return base.copy(
            configured = true,
            profile = base.profile.copy(
                gradeDates = List(5) { i -> "${2027 - grade + i}-06-01" },
                forecast = base.profile.forecast.copy(labour = 612.0, holiday = 288.0),
            ),
        )
    }

    @Test
    fun fijosOficiales2026TodosLosCursos() {
        val trainings = listOf(138.31, 249.29, 388.01, 526.74, 665.46)
        for (g in 1..5) {
            val s = scenario(g)
            val r = calculate(s)
            assertTrue(r.errors.isEmpty())
            assertEquals(1387.24, r.fixed.salary, 0.0)
            assertEquals(trainings[g - 1], r.fixed.training, 0.0)
            assertEquals(0.0, r.guards, 0.0)
            assertEquals(round(r.gross - r.ss - r.withheld), r.net, 0.0)
        }
    }

    @Test
    fun tablasCompletasVigenciasYProyeccion() {
        data class Fixture(
            val date: String,
            val projected: Boolean,
            val labour: List<Double>,
            val holiday: List<Double>,
        )

        val fixtures = listOf(
            Fixture("2026-06-30", false, listOf(12.5, 15.0, 17.49, 19.99, 19.99), listOf(14.87, 17.36, 19.85, 22.33, 22.33)),
            Fixture("2026-07-01", false, listOf(13.13, 15.75, 18.36, 20.99, 20.99), listOf(15.61, 18.23, 20.84, 23.45, 23.45)),
            Fixture("2027-01-01", false, listOf(13.78, 16.54, 19.28, 22.04, 22.04), listOf(16.39, 19.14, 21.88, 24.62, 24.62)),
            Fixture("2027-01-01", true, listOf(14.4, 17.28, 20.15, 23.03, 23.03), listOf(17.13, 20.0, 22.86, 25.73, 25.73)),
        )
        for (f in fixtures) {
            for (g in 1..5) {
                assertEquals(f.labour[g - 1], rateFor(f.date, g, "labour", null, 0.0, f.projected).rate!!, 0.0)
                assertEquals(f.holiday[g - 1], rateFor(f.date, g, "holiday", null, 0.0, f.projected).rate!!, 0.0)
                assertEquals(f.labour[g - 1] / 2.0, rateFor(f.date, g, "locatedLabour", null, 0.0, f.projected).rate!!, 0.0)
                assertEquals(f.holiday[g - 1] / 2.0, rateFor(f.date, g, "locatedHoliday", null, 0.0, f.projected).rate!!, 0.0)
            }
        }
    }

    @Test
    fun julioAgostoDiciembreEneroY2027() {
        var s = scenario(2).copy(month = "2026-07", hours = Hours(labour = 17.0))
        assertEquals(255.0, calculate(s).guards, 0.0)
        s = s.copy(month = "2026-08")
        assertEquals(267.75, calculate(s).guards, 0.0)

        s = s.copy(month = "2027-01", overrides = s.overrides.copy(tax = 22.2))
        val r = calculate(s)
        assertTrue(r.errors.isEmpty())
        assertEquals(267.75, r.guards, 0.0)
        assertEquals(405.91, r.fixed.training, 0.0)
        assertEquals(0.17, r.parts[0].parameters.meiRate, 0.0)
        assertEquals(0.15, r.parts[1].parameters.meiRate, 0.0)
        assertEquals(r.net, calculate(s.copy(projectGuardIncrease2027 = false)).net, 0.0)

        s = s.copy(month = "2027-02", projectGuardIncrease2027 = false)
        assertEquals(281.18, calculate(s).guards, 0.0)
        s = s.copy(projectGuardIncrease2027 = true)
        assertEquals(293.76, calculate(s).guards, 0.0)

        val trainings2027 = listOf(260.94, 405.91, 550.87, 695.84, 840.81)
        val guards2027 = listOf(144.0, 172.8, 201.5, 230.3, 230.3)
        for (g in 1..5) {
            val s2 = scenario(g).copy(month = "2027-01", delay = 0, hours = Hours(labour = 10.0))
            val r2 = calculate(s2)
            assertEquals(1449.67, r2.fixed.salary, 0.0)
            assertEquals(trainings2027[g - 1], r2.fixed.training, 0.0)
            assertEquals(guards2027[g - 1], r2.guards, 0.0)
        }
    }

    @Test
    fun altaMitadMesR1VsCambioDeCurso() {
        val base = defaultState()
        val r1 = base.copy(
            configured = true,
            profile = base.profile.copy(
                gradeDates = listOf("2026-06-05", "2027-06-05", "2028-06-05", "2029-06-05", "2030-06-05"),
            ),
            month = "2026-07",
            delay = 1,
            hours = Hours(labour = 17.0),
            overrides = base.overrides.copy(tax = 15.0),
        )
        val r = calculate(r1)
        assertTrue(r.errors.isEmpty())
        assertEquals("2026-06-05", r.rows[0].date)
        assertEquals(1, r.rows[0].grade)
        assertEquals(212.5, r.guards, 0.0)

        val pBase = scenario(2)
        val newDates = pBase.profile.gradeDates.toMutableList().apply { set(1, "2026-06-15") }
        val promo = pBase.copy(
            profile = pBase.profile.copy(gradeDates = newDates),
            month = "2026-07",
            hours = Hours(labour = 20.0),
        )
        assertTrue(calculate(promo).errors.any { it.contains("cambio de curso") })

        val promoSplit = promo.copy(
            hours = Hours(labour = 0.0),
            rows = listOf(
                GuardRowInput(date = "2026-06-10", mode = "labour", hours = 10.0),
                GuardRowInput(date = "2026-06-20", mode = "labour", hours = 10.0),
            ),
        )
        val r2 = calculate(promoSplit)
        assertTrue(r2.errors.isEmpty())
        assertEquals(275.0, r2.guards, 0.0)
    }

    @Test
    fun diasEspecialesAisladosPorAnioYHorasEditables() {
        val p = scenario(2).profile
        assertEquals(listOf("2026-12-24", "2026-12-25", "2026-12-31"), specialDaysIn("2026-12", p))
        assertEquals(listOf("2027-01-01", "2027-01-06"), specialDaysIn("2027-01", p))

        val base = scenario(2)
        val sd = base.specialDays.toMutableMap()
        sd["2026-12-24"] = SpecialDayEntry(mode = "special", hours = 24.0)
        sd["2026-12-25"] = SpecialDayEntry(mode = "locatedSpecial", hours = 24.0)
        var s = base.copy(month = "2027-01", hours = Hours(holiday = 10.0), specialDays = sd)
        val r = calculate(s)
        assertTrue(r.errors.isEmpty())
        assertEquals(182.3, r.ordinaryGuards, 0.0)
        assertEquals(1312.56, r.specialGuards, 0.0)
        assertEquals(1494.86, r.guards, 0.0)

        // Aislado de diciembre 2025 y diciembre 2027
        assertEquals(0.0, calculate(s.copy(month = "2026-01")).specialGuards, 0.0)
        s = s.copy(month = "2027-12", delay = 0)
        assertEquals(0.0, calculate(s).specialGuards, 0.0)

        // 17 h por defecto desde septiembre 2027 y editable
        assertEquals(17.0, s.specialDays["2027-12-24"]!!.hours, 0.0)
        val sd27 = s.specialDays.toMutableMap()
        sd27["2027-12-24"] = sd27["2027-12-24"]!!.copy(mode = "special")
        assertEquals(777.24, calculate(s.copy(specialDays = sd27)).specialGuards, 0.0)
        sd27["2027-12-24"] = sd27["2027-12-24"]!!.copy(hours = 12.0)
        assertEquals(548.64, calculate(s.copy(specialDays = sd27)).specialGuards, 0.0)
        sd27["2027-12-24"] = sd27["2027-12-24"]!!.copy(hours = 25.0)
        assertTrue(
            calculate(s.copy(specialDays = sd27)).errors.any {
                it.contains("horas del 24 de diciembre de 2027")
            },
        )
    }

    @Test
    fun reyes2026VeinticuatroVsDoceHorasYTarifaManualDic2025() {
        val base = scenario(2)
        val sd = base.specialDays.toMutableMap()
        sd["2026-01-06"] = SpecialDayEntry(mode = "special", hours = 24.0)
        val s = base.copy(
            profile = base.profile.copy(
                gradeDates = listOf("2024-09-01", "2025-09-01", "", "", ""),
            ),
            month = "2026-02",
            overrides = base.overrides.copy(tax = 15.0),
            specialDays = sd,
        )
        val r = calculate(s)
        assertTrue(r.errors.isEmpty())
        assertEquals(833.28, r.rows[0].shiftAmount!!, 0.0)

        sd["2026-01-06"] = SpecialDayEntry(mode = "special", hours = 12.0)
        val r12 = calculate(s.copy(specialDays = sd))
        assertEquals(416.64, r12.specialGuards, 0.0)
        assertNull(r12.rows[0].shiftAmount)

        val oldSd = base.specialDays.toMutableMap()
        oldSd["2025-12-24"] = SpecialDayEntry(mode = "special", hours = 24.0)
        val old = base.copy(month = "2026-01", specialDays = oldSd)
        assertTrue(calculate(old).errors.any { it.contains("fuera de las tablas") })
        val oldManual = old.copy(overrides = old.overrides.copy(special = 30.0, ss = 150.0))
        assertEquals(720.0, calculate(oldManual).specialGuards, 0.0)
    }

    @Test
    fun extraNoTrasladaTrainingOverrideYNoDuplicaSs() {
        val s = scenario(2).copy(month = "2026-06")
        val a = calculate(s)
        assertEquals(prorataFor("2026-06", s.profile), a.prorata, 0.0)
        val b = monthlyRaw(s.copy(overrides = s.overrides.copy(extra = 9999.0)))
        assertEquals(a.ss, b.ss, 0.0)
        assertEquals(9999.0, b.extra, 0.0)

        val p = scenario(2).profile
        val auto = extraFor("2026-06", p)
        val ov = Overrides(training = 999.0)
        assertEquals(auto, extraFor("2026-06", p, ov), 0.0)

        val datesMay = p.gradeDates.toMutableList().apply { set(1, "2026-05-01") }
        val pMay = p.copy(gradeDates = datesMay)
        val expected = round((151.0 * 1525.55 + 31.0 * (1387.24 + 999.0)) / 182.0)
        assertEquals(expected, extraFor("2026-06", pMay, ov), 0.0)

        val p27Base = scenario(2).profile
        val dates27 = p27Base.gradeDates.toMutableList().apply { set(2, "2027-07-01") }
        assertEquals(1855.58, extraFor("2027-06", p27Base.copy(gradeDates = dates27)), 0.0)
    }

    @Test
    fun annualForecastAltaParcialYPre2026Cero() {
        val base = defaultState()
        val s = base.copy(
            configured = true,
            delay = 0,
            profile = base.profile.copy(
                gradeDates = listOf("2026-06-30", "", "", "", ""),
                forecast = base.profile.forecast.copy(labour = 700.0),
            ),
        )
        val withGuards = annualForecast(s).gross
        val withoutGuards = annualForecast(
            s.copy(profile = s.profile.copy(forecast = s.profile.forecast.copy(labour = 0.0))),
        ).gross
        assertTrue(abs((withGuards - withoutGuards) - 9128.0) < 0.02)

        val pre = scenario(2).copy(
            month = "2026-01",
            delay = 1,
            overrides = Overrides(tax = 15.0),
            rows = listOf(GuardRowInput(date = "2025-12-10", mode = "labour", hours = 10.0, rate = 0.0)),
        )
        val preRes = calculate(pre)
        assertTrue(preRes.errors.isEmpty())
        assertEquals(0.0, preRes.guards, 0.0)
    }

    @Test
    fun altaUnDiaJunio2026YCambioDeMes() {
        val base = scenario(2)
        val s = base.copy(
            month = "2026-06",
            profile = base.profile.copy(gradeDates = listOf("2026-06-30", "", "", "", "")),
            overrides = Overrides(tax = 15.0),
        )
        val r = calculate(s)
        assertTrue(r.errors.isEmpty())
        assertEquals(50.85, r.gross, 0.0)
        assertEquals(8.48, r.prorata, 0.0)
        assertEquals(66.31, r.parts[0].ccBase, 0.0)
        assertEquals(4.23, r.ss, 0.0)
        assertEquals(7.63, r.withheld, 0.0)
        assertEquals(38.99, r.net, 0.0)
    }

    @Test
    fun validacionRedondeoYNormativa() {
        assertFalse(validDate("2026-02-30"))
        assertTrue(validDate("2026-02-28"))
        assertEquals(
            0,
            gradeOn("2027-07-01", scenario(5).profile.copy(endDate = "2027-06-30")),
        )
        assertEquals(150.02, round(1000.10 * 0.15), 0.0)
        assertEquals(1.01, round(1.005), 0.0)
        assertEquals(-1.01, round(-1.005), 0.0)
        assertEquals(0.0, round(-0.0), 0.0)
        assertEquals("2026-12-19", REVIEW_DATE)
        assertEquals(18, SOURCES.size)
        assertEquals(24, ALL_MONTHS.size)
        assertEquals("2026-01", ALL_MONTHS.first())
        assertEquals("2027-12", ALL_MONTHS.last())
    }

    @Test
    fun parseDecimalEstricto() {
        assertEquals(DecimalParse.Empty, parseDecimal(""))
        assertEquals(DecimalParse.Empty, parseDecimal("   "))
        assertEquals(DecimalParse.Valid(12.5), parseDecimal("12,5"))
        assertEquals(DecimalParse.Valid(12.5), parseDecimal("12.50"))
        assertEquals(DecimalParse.Valid(-3.25), parseDecimal("−3,25"))
        assertEquals(DecimalParse.Valid(0.5), parseDecimal(".5"))
        assertEquals(DecimalParse.Valid(0.0), parseDecimal("-0"))
        assertEquals(DecimalParse.Invalid, parseDecimal("abc"))
        assertEquals(DecimalParse.Invalid, parseDecimal("12..3"))
        assertEquals(DecimalParse.Invalid, parseDecimal("1,2,3"))
        assertEquals(DecimalParse.Invalid, parseDecimal("12."))
        assertEquals(DecimalParse.Invalid, parseDecimal("NaN"))
        assertEquals(DecimalParse.Invalid, parseDecimal("Infinity"))
        assertEquals(DecimalParse.Invalid, parseDecimal("1e5"))

        assertNull(parseDecimalStrict("", nullable = true))
        assertTrue(parseDecimalStrict("", nullable = false)!!.isNaN())
        assertTrue(parseDecimalStrict("abc", nullable = true)!!.isNaN())
        assertTrue(parseDecimalStrict("12..3", nullable = true)!!.isNaN())
        assertEquals(17.5, parseDecimalStrict("17,5", nullable = true)!!, 0.0)
    }

    @Test
    fun migracionYNormalizacionDeEstadoYCorrupto() {
        val base = scenario(2)
        val encoded = encodeState(base, pretty = true)
        val roundtrip = decodeState(encoded)
        assertFalse(roundtrip.error)
        assertEquals(base, roundtrip.state)

        // Migración v1 con specialDays legado MM-DD
        val oldObj = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
        oldObj["month"] = JsonPrimitive("2027-01")
        oldObj["delay"] = JsonPrimitive(1)
        oldObj["specialDays"] = buildJsonObject {
            put("12-24", "special")
            put("12-25", "")
            put("12-31", "locatedSpecial")
            put("01-01", "special")
            put("01-06", "")
        }
        val migrated = decodeState(JsonObject(oldObj).toString())
        assertFalse(migrated.error)
        assertEquals("special", migrated.state.specialDays["2026-12-24"]!!.mode)
        assertEquals("locatedSpecial", migrated.state.specialDays["2026-12-31"]!!.mode)
        assertEquals("", migrated.state.specialDays["2025-12-24"]!!.mode)
        assertEquals("", migrated.state.specialDays["2027-01-01"]!!.mode)
        assertEquals(24.0, migrated.state.specialDays["2026-12-24"]!!.hours, 0.0)
        assertEquals(17.0, migrated.state.specialDays["2027-12-24"]!!.hours, 0.0)

        // Escenario v1 sin projectGuardIncrease2027 ni specialDays ni overrides.special
        val legacyObj = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
        legacyObj.remove("projectGuardIncrease2027")
        legacyObj.remove("specialDays")
        val legacyOv = legacyObj["overrides"]!!.jsonObject.toMutableMap()
        legacyOv.remove("special")
        legacyOv.remove("locatedSpecial")
        legacyObj["overrides"] = JsonObject(legacyOv)
        val loadedLegacy = decodeState(JsonObject(legacyObj).toString())
        assertFalse(loadedLegacy.error)
        assertTrue(loadedLegacy.state.projectGuardIncrease2027)
        assertEquals(SPECIAL_DATES.toSet(), loadedLegacy.state.specialDays.keys)
        assertNull(loadedLegacy.state.overrides.special)
        assertNull(loadedLegacy.state.overrides.locatedSpecial)

        // Corrupto / incompleto devuelve defaultState() con error = true
        val corrupt = decodeState("{broken")
        assertTrue(corrupt.error)
        assertEquals(defaultState(), corrupt.state)

        val missingOv = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
        missingOv["overrides"] = buildJsonObject {}
        assertTrue(decodeState(JsonObject(missingOv).toString()).error)

        // normalizeState rellena días especiales ausentes
        val stripped = base.copy(specialDays = mapOf("2026-12-24" to SpecialDayEntry("special", 12.0)))
        val normalized = normalizeState(stripped)
        assertEquals("special", normalized.specialDays["2026-12-24"]!!.mode)
        assertEquals(12.0, normalized.specialDays["2026-12-24"]!!.hours, 0.0)
        assertEquals(17.0, normalized.specialDays["2027-12-24"]!!.hours, 0.0)
    }

    @Test
    fun suggestTypicalDatesYFormateo() {
        val base = scenario(2)
        val dates = base.profile.gradeDates.toMutableList().apply { set(1, "2026-06-15") }
        val promo = base.profile.copy(gradeDates = dates)
        assertEquals(listOf("2026-06-14", "2026-06-15"), suggestTypicalDates("2026-06", promo))

        val normal = suggestTypicalDates("2026-11", base.profile)
        assertEquals(2, normal.size)
        assertTrue(normal.all { validDate(it) && it.startsWith("2026-11") })

        assertEquals("1.387,24\u00A0€", formatEur(1387.24))
        assertEquals("−50,00\u00A0€", formatEur(-50.0))
        assertEquals("0,00\u00A0€", formatEur(-0.0))
        assertEquals("15,00\u00A0%", formatPercent(15.0))
        assertEquals("15", formatNumber(15.0))
        assertEquals("1.387,24", formatNumber(1387.24))
        assertEquals("noviembre de 2026", formatMonthLabel("2026-11"))
        assertEquals("19 dic 2026", formatReviewDate(REVIEW_DATE))
        assertEquals("19/12/2026", formatReviewDateNumeric(REVIEW_DATE))

        val r = calculate(base)
        val text = formatReceiptText(r, base)
        assertTrue(text.contains("Recibo de nómina MIR Madrid — noviembre de 2026 (R2)"))
        assertTrue(text.contains("Líquido a percibir: ${formatEur(r.net)}"))
    }

    @Test
    fun edgeCasesAdicionalesEngineJs() {
        // Localizadas mantienen media céntima hasta el importe
        val loc = scenario(2).copy(
            rows = listOf(GuardRowInput(date = "2026-10-12", mode = "locatedLabour", hours = 3.5)),
        )
        val locRes = calculate(loc)
        assertTrue(locRes.errors.isEmpty())
        assertEquals(27.56, locRes.guards, 0.0)
        assertEquals(7.875, locRes.rows[0].rate!!, 0.0)

        // Septiembre 2027 avisa sin recortar horas
        val aug = calculate(scenario(2).copy(month = "2027-08", hours = Hours(labour = 120.0)))
        val sep = calculate(scenario(2).copy(month = "2027-09", hours = Hours(labour = 120.0)))
        assertEquals(aug.guards, sep.guards, 0.0)
        assertTrue(sep.warnings.any { it.contains("no se recortan") })

        // Ajustes manuales reversibles, cero conservado
        val before = calculate(scenario(2))
        val manual = scenario(2).copy(
            overrides = Overrides(tax = 0.0, ss = 0.0, salary = 1000.0, training = 0.0, extra = 0.0, prorata = 0.0),
            otherGross = 250.0,
            otherDeductions = 30.0,
        )
        val manualRes = calculate(manual)
        assertTrue(manualRes.errors.isEmpty())
        assertEquals(1220.0, manualRes.net, 0.0)
        assertEquals(0.0, manualRes.ss, 0.0)
        assertEquals(0.0, manualRes.rate, 0.0)
        assertEquals(before.net, calculate(scenario(2)).net, 0.0)

        // Situación no cubierta, acumulados de otro año y ajustes no expresados a céntimos
        val unsupported = scenario(2).copy(profile = scenario(2).profile.copy(supported = false))
        assertTrue(calculate(unsupported).errors.any { it.contains("no está cubierta") })
        assertTrue(calculate(unsupported.copy(overrides = Overrides(tax = 20.0))).errors.isEmpty())

        val wrongYearAcc = scenario(2).copy(
            profile = scenario(2).profile.copy(
                accumulated = Accumulated(enabled = true, year = 2027, gross = 0.0, withheld = 0.0),
            ),
        )
        assertTrue(calculate(wrongYearAcc).errors.any { it.contains("otro año") })
        assertTrue(calculate(wrongYearAcc.copy(overrides = Overrides(tax = 20.0))).errors.isEmpty())

        assertFalse(calculate(scenario(2).copy(otherDeductions = 0.005)).hasValue)
        assertTrue(calculate(scenario(2).copy(otherDeductions = 0.005)).errors.any { it.contains("dos decimales") })
        assertFalse(calculate(scenario(2).copy(overrides = Overrides(tax = 15.001))).hasValue)

        // Cobro posterior al cese con tarifa manual y exigencia de SS si hay otherGross
        val ended = scenario(2).copy(
            month = "2026-11",
            profile = scenario(2).profile.copy(endDate = "2026-10-14"),
            overrides = Overrides(tax = 15.0),
            rows = listOf(GuardRowInput(date = "2026-10-14", mode = "labour", hours = 10.0, rate = 20.0)),
        )
        val endedRes = calculate(ended)
        assertTrue(endedRes.errors.isEmpty())
        assertEquals(14, endedRes.parts[1].parameters.contributionDays)
        assertFalse(calculate(ended.copy(otherGross = 50.0)).hasValue)
        assertEquals(202.5, calculate(ended.copy(otherGross = 50.0, overrides = Overrides(tax = 15.0, ss = 10.0))).net, 0.0)

        // Tramo especial antiguo sigue calculando y avisa de no duplicar
        val oldRow = calculate(
            scenario(2).copy(
                month = "2027-01",
                rows = listOf(GuardRowInput(date = "2026-12-24", mode = "special", hours = 4.0)),
            ),
        )
        assertTrue(oldRow.errors.isEmpty())
        assertEquals(145.84, oldRow.specialGuards, 0.0)
        assertTrue(oldRow.warnings.any { it.contains("versión anterior") })

        // Última nómina concilia al céntimo con previsión y acumulados
        val lastPay = scenario(2).copy(
            overrides = Overrides(salary = 3051.11, training = 0.0),
            profile = scenario(2).profile.copy(
                forecast = scenario(2).profile.forecast.copy(grossOverride = 27051.17),
                accumulated = Accumulated(enabled = true, year = 2026, gross = 24000.06, withheld = 3000.0),
            ),
        )
        assertTrue(calculate(lastPay).errors.isEmpty())
        assertFalse(
            calculate(
                lastPay.copy(
                    profile = lastPay.profile.copy(
                        forecast = lastPay.profile.forecast.copy(grossOverride = 27051.16),
                    ),
                ),
            ).hasValue,
        )
    }

    @Test
    fun regresionesAuditoriaAdversarial() {
        // 1. round / roundChecked / toCents: desbordamiento, deriva >= 2^52 y epsilon
        assertNull(roundChecked(1e307))
        var threw = false
        try {
            round(1e307)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(45035996273704.96, round(45035996273704.96), 0.0)
        assertEquals(1e15, round(1e15), 0.0)
        assertEquals(101L, toCents(1.005))
        assertEquals(15002L, toCents(1000.10 * 0.15))
        assertEquals("1,01\u00A0€", formatEur(1.005))
        assertEquals("150,02\u00A0€", formatEur(1000.10 * 0.15))
        assertEquals("0,15\u00A0€", formatEur(0.145))
        assertEquals("—", formatEur(Double.NaN))
        assertEquals("−1.000.000.000.000.000.000,00\u00A0€", formatEur(-1e18))
        assertEquals("1.000.000.000.000.000.000,00\u00A0€", formatEur(1e18))

        // 2. formatPercent decimal half-up simétrico y sin −0,00 %
        assertEquals("1,01\u00A0%", formatPercent(1.005, 2))
        assertEquals("0,02\u00A0%", formatPercent(0.015, 2))
        assertEquals("−0,01\u00A0%", formatPercent(-0.005, 2))
        assertEquals("0,01\u00A0%", formatPercent(0.005, 2))
        assertEquals("0,00\u00A0%", formatPercent(-0.001, 2))

        // 3. formatReceiptText sin −0,00 € y con hasValue = false
        val unconfigured = defaultState()
        val unconfiguredRes = calculate(unconfigured)
        assertFalse(unconfiguredRes.hasValue)
        assertTrue(formatReceiptText(unconfiguredRes, unconfigured).contains("No hay un recibo calculado"))

        val zeroDeductions = scenario(2).copy(overrides = Overrides(tax = 0.0, ss = 0.0))
        val zeroText = formatReceiptText(calculate(zeroDeductions), zeroDeductions)
        assertTrue(zeroText.contains("IRPF (0 %): 0,00\u00A0€"))
        assertTrue(zeroText.contains("Cotizaciones SS: 0,00\u00A0€"))
        assertFalse(zeroText.contains("−0,00\u00A0€"))

        // 4. formatReviewDate / formatReviewDateNumeric validan ISO real
        assertEquals("2026-13-01", formatReviewDate("2026-13-01"))
        assertEquals("2026-12-xx", formatReviewDate("2026-12-xx"))
        assertEquals("not-a-date-at-all", formatReviewDateNumeric("not-a-date-at-all"))

        // 5. rows.size > 100 rechazado en validate()
        val tooManyRows = scenario(2).copy(
            rows = List(101) { GuardRowInput("2026-10-01", "labour", 1.0) },
        )
        assertTrue(validate(tooManyRows).any { it.contains("100") })
        assertFalse(calculate(tooManyRows).hasValue)

        // 6. Secciones desactivadas omiten validación numérica y no rompen estimateTax
        val base = scenario(2)
        val disabledSd = base.specialDays.toMutableMap()
        disabledSd["2026-12-24"] = SpecialDayEntry(mode = "", hours = Double.NaN)
        val disabledSections = base.copy(
            specialDays = disabledSd,
            vacation = Vacation(enabled = false, average = Double.NaN, fraction = 5.0),
            profile = base.profile.copy(
                accumulated = Accumulated(enabled = false, year = 2020, gross = -1.0, withheld = Double.NaN),
            ),
        )
        val disabledRes = calculate(disabledSections)
        assertTrue("Errors: ${disabledRes.errors}", disabledRes.errors.isEmpty())
        assertTrue(disabledRes.hasValue)

        // 7. Etiquetas de validación 100 % en español
        val badValidation = validate(
            base.copy(
                hours = Hours(labour = -1.0, holiday = -1.0),
                overrides = Overrides(tax = -1.0, ss = -1.0, locatedSpecial = -1.0),
                profile = base.profile.copy(
                    forecast = base.profile.forecast.copy(grossOverride = -1.0, ssOverride = -1.0),
                    accumulated = Accumulated(enabled = true, year = 2026, gross = -1.0, withheld = -1.0),
                ),
            ),
        )
        val joined = badValidation.joinToString(" | ")
        assertTrue(joined.contains("guardias laborables"))
        assertTrue(joined.contains("guardias festivas"))
        assertTrue(joined.contains("IRPF manual"))
        assertTrue(joined.contains("Seguridad Social manual"))
        assertTrue(joined.contains("guardia especial localizada"))
        assertTrue(joined.contains("bruto anual previsto"))
        assertTrue(joined.contains("Seguridad Social anual prevista"))
        assertTrue(joined.contains("bruto acumulado"))
        assertTrue(joined.contains("IRPF retenido acumulado"))
        assertFalse(joined.contains("grossOverride"))
        assertFalse(joined.contains("locatedSpecial"))

        // 8. specialDayLabel, rateFor modo inválido, addMonth y extraFor seguros, aviso legacy hours = 0
        assertEquals("4 de julio", specialDayLabel("2026-07-04"))
        assertEquals("12345", specialDayLabel("12345"))
        val badMode = rateFor("2026-06-01", 2, "invalidMode", null, 0.0, true)
        assertNull(badMode.rate)
        assertEquals("error", badMode.status)
        assertEquals("-0001-12", addMonth("0000-01", -1))
        assertEquals("202", addMonth("202", 0))
        assertEquals(0.0, extraFor("202", base.profile), 0.0)
        val zeroLegacy = calculate(
            base.copy(
                month = "2027-01",
                rows = listOf(GuardRowInput("2026-10-01", "special", 0.0)),
            ),
        )
        assertFalse(zeroLegacy.warnings.any { it.contains("versión anterior") })

        // 9. Migración v1 mixta, fuera de 2026–2027 y rechazo de claves no canónicas
        val mixedObj = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
        mixedObj["month"] = JsonPrimitive("2027-01")
        mixedObj["delay"] = JsonPrimitive(1)
        mixedObj["specialDays"] = buildJsonObject {
            put("12-24", "special")
            put("2026-12-25", buildJsonObject {
                put("mode", "locatedSpecial")
                put("hours", 12)
            })
        }
        val mixedLoaded = decodeState(JsonObject(mixedObj).toString())
        assertFalse(mixedLoaded.error)
        assertEquals("special", mixedLoaded.state.specialDays["2026-12-24"]!!.mode)
        assertEquals("locatedSpecial", mixedLoaded.state.specialDays["2026-12-25"]!!.mode)
        assertEquals(12.0, mixedLoaded.state.specialDays["2026-12-25"]!!.hours, 0.0)

        val jan26Obj = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
        jan26Obj["month"] = JsonPrimitive("2026-01")
        jan26Obj["delay"] = JsonPrimitive(1)
        jan26Obj["specialDays"] = buildJsonObject {
            put("12-24", "special")
            put("01-01", "special")
        }
        val jan26Loaded = decodeState(JsonObject(jan26Obj).toString())
        assertFalse(jan26Loaded.error)
        assertEquals("special", jan26Loaded.state.specialDays["2025-12-24"]!!.mode)
        assertEquals("special", jan26Loaded.state.specialDays["2026-01-01"]!!.mode)

        val jan28Obj = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
        jan28Obj["month"] = JsonPrimitive("2028-01")
        jan28Obj["delay"] = JsonPrimitive(1)
        jan28Obj["specialDays"] = buildJsonObject { put("12-24", "special") }
        val jan28Loaded = decodeState(JsonObject(jan28Obj).toString())
        assertFalse(jan28Loaded.error)
        assertEquals("special", jan28Loaded.state.specialDays["2027-12-24"]!!.mode)

        for (badKey in listOf("2026-07-04", "", "foo")) {
            val badSdObj = nominaJson.parseToJsonElement(encodeState(base)).jsonObject.toMutableMap()
            badSdObj["specialDays"] = buildJsonObject {
                put(badKey, buildJsonObject {
                    put("mode", "special")
                    put("hours", 24)
                })
            }
            assertTrue("Should reject key '$badKey'", decodeState(JsonObject(badSdObj).toString()).error)
        }
    }
}
