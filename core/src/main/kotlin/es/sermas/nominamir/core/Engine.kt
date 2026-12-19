package es.sermas.nominamir.core

import java.util.TreeMap
import java.util.TreeSet

/**
 * Motor de cálculo mensual y anual MIR Madrid (2026–2027).
 * Paridad exacta con `mi-nomina-mir-madrid-lite/src/engine.js` (ea8f0a8) y
 * `mi-nomina-mir-madrid-rs/crates/nomina-core/src/engine.rs` (0a2e6a2).
 */
fun isLeapYear(year: Int): Boolean =
    (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

fun daysInYearMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if (isLeapYear(year)) 29 else 28
    else -> 0
}

fun monthDays(month: String): Int {
    if (month.length < 7) return 0
    val y = month.substring(0, 4).toIntOrNull() ?: return 0
    val m = month.substring(5, 7).toIntOrNull() ?: return 0
    return daysInYearMonth(y, m)
}

private val MONTH_STRING_REGEX = Regex("^(\\d{4})-(0[1-9]|1[0-2])$")

fun addMonth(month: String, delta: Int): String {
    val match = MONTH_STRING_REGEX.matchEntire(month) ?: return month
    val y = match.groupValues[1].toIntOrNull() ?: return month
    val m = match.groupValues[2].toIntOrNull() ?: return month
    val total = y * 12 + (m - 1) + delta
    val newY = Math.floorDiv(total, 12)
    val newM = Math.floorMod(total, 12) + 1
    val yearStr = if (newY < 0) {
        "-${(-newY).toString().padStart(4, '0')}"
    } else {
        newY.toString().padStart(4, '0')
    }
    return "$yearStr-${newM.toString().padStart(2, '0')}"
}

fun isValidMonth(month: String): Boolean {
    if (month.length != 7) return false
    if (!month.startsWith("2026-") && !month.startsWith("2027-")) return false
    return month.substring(5, 7) in VALID_MONTH_NUMBERS
}

private val VALID_MONTH_NUMBERS = setOf(
    "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12",
)

fun validDate(date: String): Boolean {
    if (date.length != 10 || date[4] != '-' || date[7] != '-') return false
    for (i in intArrayOf(0, 1, 2, 3, 5, 6, 8, 9)) {
        if (!date[i].isDigit() || date[i] > '9') return false
    }
    val y = date.substring(0, 4).toIntOrNull() ?: return false
    val m = date.substring(5, 7).toIntOrNull() ?: return false
    val d = date.substring(8, 10).toIntOrNull() ?: return false
    return m in 1..12 && d in 1..daysInYearMonth(y, m)
}

private val SAKAMOTO_T = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)

/**
 * Día de la semana en español usando congruencia de Sakamoto.
 */
fun weekdayEs(date: String): String {
    if (!validDate(date)) return ""
    val y = date.substring(0, 4).toInt()
    val m = date.substring(5, 7).toInt()
    val d = date.substring(8, 10).toInt()
    val yAdj = if (m < 3) y - 1 else y
    val dow = Math.floorMod(yAdj + yAdj / 4 - yAdj / 100 + yAdj / 400 + SAKAMOTO_T[m - 1] + d, 7)
    return when (dow) {
        0 -> "domingo"
        1 -> "lunes"
        2 -> "martes"
        3 -> "miércoles"
        4 -> "jueves"
        5 -> "viernes"
        else -> "sábado"
    }
}

fun gradeOn(date: String, profile: Profile): Int {
    if (profile.endDate.isNotEmpty() && date > profile.endDate) return 0
    var grade = 0
    for (i in profile.gradeDates.indices) {
        val from = profile.gradeDates[i]
        if (from.isNotEmpty() && from <= date) {
            grade = i + 1
        }
    }
    return grade
}

data class ActiveGrades(
    val grades: List<Int>,
    val firstActiveDate: String?,
)

fun activeGradesIn(month: String, profile: Profile): ActiveGrades {
    val seen = TreeSet<Int>()
    var firstActiveDate: String? = null
    val days = monthDays(month)
    for (d in 1..days) {
        val date = "$month-${d.toString().padStart(2, '0')}"
        val grade = gradeOn(date, profile)
        if (grade > 0) {
            if (firstActiveDate == null) firstActiveDate = date
            seen.add(grade)
        }
    }
    return ActiveGrades(grades = seen.toList(), firstActiveDate = firstActiveDate)
}

/**
 * Días especiales que admite un mes trabajado: 24, 25 y 31 de diciembre o 1 y 6
 * de enero, y solo dentro de la residencia.
 */
fun specialDaysIn(month: String, profile: Profile): List<String> {
    if (month.length < 7) return emptyList()
    val year = month.substring(0, 4)
    val mm = month.substring(5, 7)
    return SPECIAL_DAYS
        .filter { it.first.substring(0, 2) == mm }
        .map { "$year-${it.first}" }
        .filter { gradeOn(it, profile) > 0 }
}

private val SPANISH_MONTH_NAMES = arrayOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)

fun specialDayLabel(date: String): String {
    if (!validDate(date)) return date
    val mm = date.substring(5, 7).toInt()
    val dd = date.substring(8, 10).toInt()
    return "$dd de ${SPANISH_MONTH_NAMES[mm - 1]}"
}

/**
 * Sugiere fechas típicas dentro del mes trabajado (respetando la residencia) para
 * crear rápidamente tramos fechados — especialmente útil si hay cambio de curso a mitad de mes.
 */
fun suggestTypicalDates(month: String, profile: Profile): List<String> {
    val days = monthDays(month)
    if (days == 0) return emptyList()
    val result = LinkedHashSet<String>()
    var previousGrade = 0
    var firstWeekday: String? = null
    var firstWeekend: String? = null
    for (d in 1..days) {
        val date = "$month-${d.toString().padStart(2, '0')}"
        val grade = gradeOn(date, profile)
        if (grade <= 0) {
            previousGrade = 0
            continue
        }
        if (previousGrade > 0 && grade != previousGrade) {
            val prevDay = "$month-${(d - 1).toString().padStart(2, '0')}"
            result.add(prevDay)
            result.add(date)
        }
        val dow = weekdayEs(date)
        if (firstWeekday == null && dow !in setOf("sábado", "domingo")) {
            firstWeekday = date
        }
        if (firstWeekend == null && dow in setOf("sábado", "domingo")) {
            firstWeekend = date
        }
        previousGrade = grade
    }
    if (result.isEmpty()) {
        firstWeekday?.let(result::add)
        firstWeekend?.let(result::add)
    }
    if (result.isEmpty()) {
        activeGradesIn(month, profile).firstActiveDate?.let(result::add)
    }
    return result.toList().sorted()
}

data class FixedAmount(
    val salary: Double,
    val training: Double,
    val total: Double,
)

fun fixedAt(date: String, grade: Int, overrides: Overrides = Overrides()): FixedAmount {
    if (grade == 0) return FixedAmount(0.0, 0.0, 0.0)
    val salary = overrides.salary ?: if (date >= "2027-01-01") SALARY_2027 else SALARY_2026
    val idx = grade - 1
    val training = overrides.training ?: if (date >= "2027-01-01") {
        round(salary * TRAINING_2027[idx])
    } else {
        TRAINING_2026[idx]
    }
    return FixedAmount(salary = salary, training = training, total = round(salary + training))
}

data class FixedForMonth(
    val salary: Double,
    val training: Double,
    val total: Double,
    val activeDays: Int,
    val days: Int,
    val contributionDays: Int,
)

fun fixedFor(month: String, profile: Profile, overrides: Overrides = Overrides()): FixedForMonth {
    val days = monthDays(month)
    if (days == 0) return FixedForMonth(0.0, 0.0, 0.0, 0, 0, 0)
    var salaryCents = 0L
    var trainingCents = 0L
    var activeDays = 0
    for (d in 1..days) {
        val date = "$month-${d.toString().padStart(2, '0')}"
        val grade = gradeOn(date, profile)
        val f = fixedAt(date, grade, overrides)
        salaryCents += toCents(f.salary)
        trainingCents += toCents(f.training)
        if (grade > 0) activeDays += 1
    }
    val salary = round(salaryCents.toDouble() / (100.0 * days.toDouble()))
    val training = round(trainingCents.toDouble() / (100.0 * days.toDouble()))
    return FixedForMonth(
        salary = salary,
        training = training,
        total = round(salary + training),
        activeDays = activeDays,
        days = days,
        contributionDays = if (activeDays == days) 30 else activeDays,
    )
}

/**
 * Supuesto explícito: dic–may / jun–nov, ponderado por días y grados.
 * Se valoran los grados a la fecha de la paga. Un `overrides.training` manual
 * del mes de cobro solo aplica a días del mismo curso, no a cursos anteriores.
 */
fun extraFor(month: String, profile: Profile, overrides: Overrides = Overrides()): Double {
    if (!MONTH_STRING_REGEX.matches(month)) return 0.0
    val mm = month.substring(5, 7)
    val payDate = "$month-01"
    if ((mm != "06" && mm != "12") || (profile.endDate.isNotEmpty() && payDate > profile.endDate)) {
        return 0.0
    }
    val currentGrade = gradeOn(payDate, profile)
    val priorOverrides = Overrides(salary = overrides.salary)
    var total = 0.0
    var days = 0
    for (k in -6 until 0) {
        val m = addMonth(month, k)
        for (d in 1..monthDays(m)) {
            val date = "$m-${d.toString().padStart(2, '0')}"
            val grade = gradeOn(date, profile)
            val dayOverrides = if (grade == currentGrade) overrides else priorOverrides
            total += fixedAt(payDate, grade, dayOverrides).total
            days += 1
        }
    }
    return if (days == 0) 0.0 else round(total / days.toDouble())
}

fun prorataFor(month: String, profile: Profile, overrides: Overrides = Overrides()): Double =
    round(fixedFor(month, profile, overrides).total * 2.0 / 12.0)

data class RateInfo(
    val rate: Double?,
    val shiftAmount: Double?,
    val status: String,
    val source: String?,
    val specialRule: String?,
    val projectionRule: String?,
    val from: String?,
    val reason: String?,
)

fun rateFor(
    date: String,
    grade: Int,
    mode: String,
    manual: Double? = null,
    hours: Double = 0.0,
    projectGuardIncrease2027: Boolean = true,
): RateInfo {
    if (grade == 0) {
        return RateInfo(
            rate = null,
            shiftAmount = null,
            status = "manual",
            source = null,
            specialRule = null,
            projectionRule = null,
            from = null,
            reason = "La fecha trabajada queda fuera del período de residencia. Revisa la fecha o el perfil.",
        )
    }
    if (modeLabel(mode) == null) {
        return RateInfo(
            rate = null,
            shiftAmount = null,
            status = "error",
            source = null,
            specialRule = null,
            projectionRule = null,
            from = null,
            reason = "Modalidad de guardia no válida.",
        )
    }
    if (manual != null) {
        return RateInfo(
            rate = manual,
            shiftAmount = null,
            status = "manual",
            source = null,
            specialRule = null,
            projectionRule = null,
            from = date,
            reason = null,
        )
    }
    val table = GUARD_TABLES.lastOrNull { it.from <= date }
    if (table == null || date > "2027-12-31") {
        return RateInfo(
            rate = null,
            shiftAmount = null,
            status = "manual",
            source = null,
            specialRule = null,
            projectionRule = null,
            from = null,
            reason = "Fecha fuera de las tablas 2026–2027: introduce tarifa manual.",
        )
    }

    val idx = grade - 1
    val projected = table.from == "2027-01-01" && projectGuardIncrease2027
    fun hourly(isHoliday: Boolean): Double {
        val base = if (isHoliday) table.holiday[idx] else table.labour[idx]
        return if (projected) round(base * (1.0 + GENERAL_INCREASE_2027)) else base
    }
    val projectionRule = if (projected) "guardUpdate2027" else null

    if (isSpecialMode(mode)) {
        if (date.length < 10 || !isSpecialDayKey(date.substring(5))) {
            return RateInfo(
                rate = null,
                shiftAmount = null,
                status = "manual",
                source = null,
                specialRule = null,
                projectionRule = null,
                from = null,
                reason = "Para esta fecha no consta tarifa MIR especial automática. Revisa el día o introduce una tarifa contrastada.",
            )
        }
        if (hours == SPECIAL_GUARD_HOURS && (date == "2026-01-01" || date == "2026-01-06")) {
            val factor = if (mode == "special") 1.0 else 0.5
            val shiftAmount = round(SPECIAL_SHIFT_JAN_2026[idx] * factor)
            return RateInfo(
                rate = shiftAmount / 24.0,
                shiftAmount = shiftAmount,
                status = "publicada",
                source = "salary",
                specialRule = null,
                projectionRule = null,
                from = "2026-01-01",
                reason = null,
            )
        }
        val mult = if (mode == "special") 2.0 else 1.0
        return RateInfo(
            rate = hourly(true) * mult,
            shiftAmount = null,
            status = if (projected) "provisional" else "derivada",
            source = table.source,
            specialRule = "specialGuards",
            projectionRule = projectionRule,
            from = table.from,
            reason = null,
        )
    }

    val located = mode.startsWith("located")
    val isHoliday = mode.lowercase().contains("holiday")
    val rate = hourly(isHoliday) * if (located) 0.5 else 1.0
    return RateInfo(
        rate = rate,
        shiftAmount = null,
        status = if (projected) "provisional" else table.status,
        source = table.source,
        specialRule = null,
        projectionRule = projectionRule,
        from = table.from,
        reason = null,
    )
}

private fun pushUnique(list: MutableList<String>, message: String) {
    if (message !in list) list.add(message)
}

private fun formatMaxBound(max: Double): String =
    if (max == max.toLong().toDouble()) max.toLong().toString() else max.toString()

fun validate(state: AppState): List<String> {
    val errors = mutableListOf<String>()
    if (state.version != 1 || state.profile.gradeDates.size != 5) {
        return listOf("La configuración está incompleta o contiene datos no válidos.")
    }
    if (!isValidMonth(state.month)) {
        pushUnique(errors, "Elige un mes entre enero de 2026 y diciembre de 2027.")
    }
    val dates = state.profile.gradeDates
    if (state.profile.endDate.isNotEmpty() &&
        (!validDate(state.profile.endDate) || state.profile.endDate < dates[0])
    ) {
        pushUnique(errors, "Revisa la fecha de fin de residencia.")
    }
    if (dates[0].isEmpty() || dates.any { it.isNotEmpty() && !validDate(it) }) {
        pushUnique(errors, "Revisa las fechas de inicio de cada curso.")
    }
    var previous = ""
    var gap = false
    for (date in dates) {
        if (date.isEmpty()) {
            gap = true
            continue
        }
        if (gap || date <= previous) {
            pushUnique(errors, "Los cursos deben tener fechas consecutivas y crecientes, sin huecos.")
        }
        previous = date
    }
    if (state.delay !in 0..2) {
        pushUnique(errors, "El retraso de pago debe ser 0, 1 o 2 meses.")
    }

    fun check(value: Double, label: String, max: Double) {
        if (!value.isFinite() || value < 0.0 || value > max) {
            pushUnique(errors, "Revisa $label: debe ser un número entre 0 y ${formatMaxBound(max)}.")
        }
    }

    fun checkCents(value: Double?, label: String) {
        if (value != null && value.isFinite() && round(value) != value) {
            pushUnique(errors, "Revisa $label: admite hasta dos decimales.")
        }
    }

    for ((date, entry) in state.specialDays) {
        val label = if (validDate(date)) {
            "${specialDayLabel(date)} de ${date.substring(0, 4)}"
        } else {
            date.ifEmpty { "día especial" }
        }
        if (date !in SPECIAL_DATES) {
            pushUnique(errors, "Fecha especial no admitida: $label.")
        }
        if (entry.mode.isNotEmpty() && !isSpecialMode(entry.mode)) {
            pushUnique(errors, "Revisa la guardia del $label.")
        }
        if (entry.mode.isNotEmpty()) {
            check(entry.hours, "horas del $label", 24.0)
        }
    }

    check(state.hours.labour, "guardias laborables", 744.0)
    check(state.hours.holiday, "guardias festivas", 744.0)

    val o = state.overrides
    for ((label, value, max) in listOf(
        Triple("IRPF manual", o.tax, 100.0),
        Triple("Seguridad Social manual", o.ss, 1_000_000.0),
        Triple("sueldo base", o.salary, 1_000_000.0),
        Triple("complemento de formación", o.training, 1_000_000.0),
        Triple("paga extra", o.extra, 1_000_000.0),
        Triple("prorrata de pagas extra", o.prorata, 1_000_000.0),
        Triple("guardias laborables", o.labour, 1_000_000.0),
        Triple("guardias festivas", o.holiday, 1_000_000.0),
        Triple("guardia especial presencial", o.special, 1_000_000.0),
        Triple("guardia especial localizada", o.locatedSpecial, 1_000_000.0),
    )) {
        if (value != null) check(value, label, max)
    }

    val f = state.profile.forecast
    for ((label, value) in listOf(
        "guardias laborables" to f.labour,
        "guardias festivas" to f.holiday,
        "guardias localizadas laborables" to f.locatedLabour,
        "guardias localizadas festivas" to f.locatedHoliday,
        "bruto de días especiales" to f.specialGross,
        "otros devengos" to f.otherGross,
    )) {
        check(value, "previsión de $label", 1_000_000.0)
    }
    for ((label, value) in listOf(
        "bruto anual previsto" to f.grossOverride,
        "Seguridad Social anual prevista" to f.ssOverride,
    )) {
        if (value != null) check(value, label, 1_000_000.0)
    }

    val acc = state.profile.accumulated
    if (acc.enabled) {
        check(acc.gross, "bruto acumulado", 1_000_000.0)
        check(acc.withheld, "IRPF retenido acumulado", 1_000_000.0)
        if (o.tax == null &&
            isValidMonth(state.month) &&
            acc.year != (state.month.substring(0, 4).toIntOrNull() ?: 0)
        ) {
            pushUnique(errors, "Los acumulados pertenecen a otro año. Cámbialos o desactívalos.")
        }
    }

    if (state.vacation.enabled) {
        check(state.vacation.average, "media vacacional", 1_000_000.0)
        check(state.vacation.fraction, "fracción de vacaciones", 1.0)
    }
    check(state.otherGross, "otros devengos", 1_000_000.0)
    check(state.otherDeductions, "otros descuentos", 1_000_000.0)

    for ((label, value) in listOf(
        "IRPF manual" to o.tax,
        "Seguridad Social manual" to o.ss,
        "sueldo base" to o.salary,
        "complemento de formación" to o.training,
        "paga extra" to o.extra,
        "prorrata de pagas extra" to o.prorata,
    )) {
        checkCents(value, label)
    }
    for ((label, value) in listOf(
        "bruto de días especiales" to f.specialGross,
        "otros devengos" to f.otherGross,
        "bruto anual previsto" to f.grossOverride,
        "Seguridad Social anual prevista" to f.ssOverride,
    )) {
        checkCents(value, label)
    }
    if (acc.enabled) {
        checkCents(acc.gross, "bruto acumulado")
        checkCents(acc.withheld, "IRPF retenido acumulado")
    }
    if (state.vacation.enabled) {
        checkCents(state.vacation.average, "media vacacional")
    }
    checkCents(state.otherGross, "otros devengos")
    checkCents(state.otherDeductions, "otros descuentos")

    if (state.profile.unemploymentRate != SS_UNEMPLOYMENT_RATE_REDUCED &&
        state.profile.unemploymentRate != SS_UNEMPLOYMENT_RATE_STANDARD
    ) {
        pushUnique(errors, "Revisa el tipo de desempleo.")
    }
    if (state.profile.situation != "2" && state.profile.situation != "3") {
        pushUnique(errors, "Selecciona una situación fiscal admitida.")
    }

    if (state.rows.size > 100) {
        pushUnique(errors, "Puedes añadir como máximo 100 tramos de guardia.")
    }
    for (row in state.rows) {
        if (!validDate(row.date) || row.date.substring(0, 7) > state.month) {
            pushUnique(
                errors,
                "Cada tramo debe tener una fecha trabajada válida, anterior o igual al mes de cobro.",
            )
        }
        if (modeLabel(row.mode) == null) {
            pushUnique(errors, "Modalidad de guardia no válida.")
        }
        check(row.hours, "horas del tramo", 744.0)
        if (row.rate != null) {
            check(row.rate, "tarifa del tramo", 1_000_000.0)
        }
    }

    return errors
}

data class GuardRowComputed(
    val date: String,
    val mode: String,
    val hours: Double,
    val grade: Int,
    val rate: Double?,
    val shiftAmount: Double?,
    val gross: Double?,
    val status: String,
    val source: String?,
    val specialRule: String?,
    val projectionRule: String?,
    val from: String?,
    val reason: String?,
    val aggregate: Boolean,
    val specialDay: Boolean,
)

private data class PendingGuardRow(
    val date: String,
    val mode: String,
    val hours: Double,
    val manualRate: Double?,
    val aggregate: Boolean,
    val specialDay: Boolean,
)

fun guardRows(state: AppState): List<GuardRowComputed> {
    val worked = addMonth(state.month, -state.delay)
    val active = activeGradesIn(worked, state.profile)
    val defaultDate = active.firstActiveDate ?: "$worked-01"

    val pending = mutableListOf<PendingGuardRow>()
    for (mode in listOf("labour", "holiday")) {
        val hours = if (mode == "labour") state.hours.labour else state.hours.holiday
        pending.add(
            PendingGuardRow(
                date = defaultDate,
                mode = mode,
                hours = hours,
                manualRate = state.overrides.byMode(mode),
                aggregate = true,
                specialDay = false,
            ),
        )
    }

    for (day in specialDaysIn(worked, state.profile)) {
        val entry = state.specialDays[day]
        if (entry != null && entry.mode.isNotEmpty()) {
            pending.add(
                PendingGuardRow(
                    date = day,
                    mode = entry.mode,
                    hours = entry.hours,
                    manualRate = state.overrides.byMode(entry.mode),
                    aggregate = false,
                    specialDay = true,
                ),
            )
        }
    }

    for (row in state.rows) {
        pending.add(
            PendingGuardRow(
                date = row.date,
                mode = row.mode,
                hours = row.hours,
                manualRate = row.rate,
                aggregate = false,
                specialDay = false,
            ),
        )
    }

    return pending
        .filter { it.hours > 0.0 }
        .map { item ->
            val grade = gradeOn(item.date, state.profile)
            val info = rateFor(
                date = item.date,
                grade = grade,
                mode = item.mode,
                manual = item.manualRate,
                hours = item.hours,
                projectGuardIncrease2027 = state.projectGuardIncrease2027,
            )
            val gross = info.shiftAmount ?: info.rate?.let { round(item.hours * it) }
            GuardRowComputed(
                date = item.date,
                mode = item.mode,
                hours = item.hours,
                grade = grade,
                rate = info.rate,
                shiftAmount = info.shiftAmount,
                gross = gross,
                status = info.status,
                source = info.source,
                specialRule = info.specialRule,
                projectionRule = info.projectionRule,
                from = info.from,
                reason = info.reason,
                aggregate = item.aggregate,
                specialDay = item.specialDay,
            )
        }
}

data class ContributionTotals(
    val common: Double = 0.0,
    val unemployment: Double = 0.0,
    val training: Double = 0.0,
    val mei: Double = 0.0,
    val solidarity: Double = 0.0,
    val total: Double = 0.0,
)

data class ContributionPart(
    val month: String,
    val kind: String,
    val ccBase: Double,
    val atBase: Double,
    val common: Double,
    val unemployment: Double,
    val training: Double,
    val mei: Double,
    val solidarity: Double,
    val solidarityBases: List<Double>,
    val solidarityAmounts: List<Double>,
    val total: Double,
    val parameters: ContributionParameters,
    val beforeTotal: Double?,
    val afterTotal: Double?,
)

data class MonthlyRaw(
    val fixed: FixedForMonth,
    val rows: List<GuardRowComputed>,
    val guards: Double,
    val ordinaryGuards: Double,
    val specialGuards: Double,
    val extra: Double,
    val vacation: Double,
    val prorata: Double,
    val parts: List<ContributionPart>,
    val contributions: ContributionTotals,
    val ss: Double,
    val gross: Double,
    val warnings: List<String>,
    val errors: List<String>,
)

fun monthlyRaw(state: AppState): MonthlyRaw {
    val year = state.month.substring(0, 4).toIntOrNull() ?: 2026
    val p = state.profile
    val o = state.overrides
    val fixed = fixedFor(state.month, p, o)
    val rows = guardRows(state)
    val warnings = mutableListOf<String>()
    val errors = mutableListOf<String>()

    for (r in rows) {
        if (r.gross == null && r.reason != null) {
            errors.add(r.reason)
        }
    }

    val guards = round(rows.sumOf { it.gross ?: 0.0 })
    val specialGuards = round(rows.filter { it.mode in SPECIAL_MODES }.sumOf { it.gross ?: 0.0 })
    val ordinaryGuards = round(guards - specialGuards)
    val extra = o.extra ?: extraFor(state.month, p, o)
    val vacation = if (state.vacation.enabled) {
        round(state.vacation.average * state.vacation.fraction)
    } else {
        0.0
    }
    val prorata = o.prorata ?: if (fixed.activeDays > 0) prorataFor(state.month, p, o) else 0.0

    val grouped = TreeMap<String, Double>()
    for (row in rows) {
        val m = row.date.substring(0, 7)
        grouped[m] = round((grouped[m] ?: 0.0) + (row.gross ?: 0.0))
    }

    val current = contributionFor(
        ContributionInput(
            fixed = fixed.total,
            prorata = prorata,
            other = vacation + state.otherGross,
            guards = grouped[state.month] ?: 0.0,
            year = year,
            unemploymentRate = p.unemploymentRate,
            contributionDays = fixed.contributionDays,
        ),
    )

    val parts = mutableListOf(
        ContributionPart(
            month = state.month,
            kind = "Mes actual",
            ccBase = current.ccBase,
            atBase = current.atBase,
            common = current.common,
            unemployment = current.unemployment,
            training = current.training,
            mei = current.mei,
            solidarity = current.solidarity,
            solidarityBases = current.solidarityBases,
            solidarityAmounts = current.solidarityAmounts,
            total = current.total,
            parameters = current.parameters,
            beforeTotal = null,
            afterTotal = null,
        ),
    )

    val defaultO = Overrides()
    for ((month, monthGross) in grouped) {
        if (month == state.month) continue
        if (month < "2026-01") {
            if (monthGross > 0.0) {
                if (o.ss == null) {
                    errors.add(
                        "Guardias anteriores a 2026: introduce las cotizaciones totales manuales de esta nómina.",
                    )
                }
                warnings.add(
                    "La cotización de las guardias anteriores a 2026 requiere datos del período original.",
                )
            }
            continue
        }
        val previous = fixedFor(month, p, defaultO)
        val priorProrata = prorataFor(month, p, defaultO)
        val inc = contributionIncrement(
            ContributionInput(
                fixed = previous.total,
                prorata = priorProrata,
                other = 0.0,
                guards = monthGross,
                year = month.substring(0, 4).toIntOrNull() ?: 2026,
                unemploymentRate = p.unemploymentRate,
                contributionDays = previous.contributionDays,
            ),
        )
        parts.add(
            ContributionPart(
                month = month,
                kind = "Incremento por guardias",
                ccBase = inc.ccBase,
                atBase = inc.atBase,
                common = inc.common,
                unemployment = inc.unemployment,
                training = inc.training,
                mei = inc.mei,
                solidarity = inc.solidarity,
                solidarityBases = inc.solidarityBases,
                solidarityAmounts = inc.solidarityAmounts,
                total = inc.total,
                parameters = inc.parameters,
                beforeTotal = inc.before.total,
                afterTotal = inc.after.total,
            ),
        )
    }

    var common = 0.0
    var unemployment = 0.0
    var training = 0.0
    var mei = 0.0
    var solidarity = 0.0
    var total = 0.0
    for (part in parts) {
        common = round(common + part.common)
        unemployment = round(unemployment + part.unemployment)
        training = round(training + part.training)
        mei = round(mei + part.mei)
        solidarity = round(solidarity + part.solidarity)
        total = round(total + part.total)
    }
    val contributions = ContributionTotals(
        common = common,
        unemployment = unemployment,
        training = training,
        mei = mei,
        solidarity = solidarity,
        total = total,
    )

    val ss = o.ss ?: contributions.total
    val gross = round(fixed.total + guards + extra + vacation + state.otherGross)

    if (fixed.activeDays > 0 && fixed.activeDays < fixed.days) {
        warnings.add(
            "Alta o cese durante el mes: fijo proporcional a los días naturales de alta y topes de cotización ajustados a esos días.",
        )
    }
    if (fixed.activeDays == 0 && (vacation + state.otherGross + prorata) > 0.0 && o.ss == null) {
        errors.add(
            "Hay devengos sin período de alta en el mes de cobro. Introduce las cotizaciones totales de la nómina.",
        )
    }
    if (p.endDate.isNotEmpty() && state.month == p.endDate.substring(0, 7)) {
        warnings.add(
            "Mes de cese. Añade la parte pendiente de paga extra y los demás conceptos del finiquito según la liquidación de tu centro.",
        )
    }
    if (rows.any { it.aggregate && activeGradesIn(it.date.substring(0, 7), p).grades.size > 1 }) {
        errors.add(
            "Hay un cambio de curso en el mes trabajado. Pon las horas generales a cero y reparte las horas en tramos con fecha antes y después del cambio.",
        )
    }
    if (extra > 0.0 && o.extra == null) {
        warnings.add(
            "Paga extra provisional: se ponderan los cursos de diciembre–mayo o junio–noviembre por días, a importes de la fecha de paga. Confirma el período con tu centro o ajusta el importe.",
        )
    }
    if (o.ss == null) {
        warnings.add(
            "Cotización estimada: prorrata provisional = dos mensualidades del fijo vigente / 12 (devengo anualizado). Los incrementos de guardias se imputan a su mes trabajado; otros devengos previos pueden cambiar sus topes.",
        )
    }
    if (p.unemploymentRate == SS_UNEMPLOYMENT_RATE_REDUCED && o.ss == null) {
        warnings.add(
            "Desempleo: aplicas el 1,55 % de trabajador por un supuesto específico, como discapacidad reconocida de al menos el 33 %. El contrato MIR temporal ordinario tiene el 1,60 % en 2026.",
        )
    }
    if (year == 2027) {
        warnings.add(
            "Proyección 2027: sueldo base estimado con el incremento estatal del 4,5 % sobre la tabla de 2026, pendiente del cierre del IPC y de la tabla SERMAS. Tope máximo de cotización publicado en el RDL 46/2026 (5.340,90 €) y tipos prorrogados; bases mínimas y reparto de solidaridad pendientes de orden anual. IRPF según algoritmo AEAT 2027 publicado (16/12/2026). MEI y mínimos formativos tienen reglas publicadas.",
        )
    }
    if (state.rows.any { isSpecialMode(it.mode) && it.hours > 0.0 }) {
        warnings.add(
            "Hay tramos con modalidad especial de una versión anterior. Los días especiales tienen ahora su propio bloque cuando el mes trabajado es diciembre o enero: no repitas esas guardias.",
        )
    }
    if (rows.any { it.projectionRule != null }) {
        warnings.add(
            "Guardias 2027: estimación con un 4,5 % sobre la tabla de julio del BOCM, pendiente de la tabla definitiva del SERMAS. Puedes comparar sin esta actualización en el selector de guardias.",
        )
    }
    if (state.month >= "2027-09") {
        warnings.add(
            "Desde septiembre de 2027 cambia la normativa de jornada. Estas horas mensuales no certifican descansos ni límites por guardia y no se recortan automáticamente.",
        )
    }

    return MonthlyRaw(
        fixed = fixed,
        rows = rows,
        guards = guards,
        ordinaryGuards = ordinaryGuards,
        specialGuards = specialGuards,
        extra = extra,
        vacation = vacation,
        prorata = prorata,
        parts = parts,
        contributions = contributions,
        ss = ss,
        gross = gross,
        warnings = warnings,
        errors = errors,
    )
}

data class AnnualForecast(
    val activeMonths: Int,
    val gross: Double,
    val ss: Double,
    val automaticGross: Double,
    val automaticSs: Double,
)

/**
 * Previsión anual fiel a `annualForecast()` de `mi-nomina-mir-madrid-lite` y `nomina-core`.
 */
fun annualForecast(state: AppState): AnnualForecast {
    val year = state.month.substring(0, 4).toIntOrNull() ?: 2026
    val p = state.profile
    val f = p.forecast
    val endCmp = p.endDate.ifEmpty { "9999-12-31" }

    fun activeIn(calYear: Int): List<String> = (1..12)
        .map { i -> "${calYear.toString().padStart(4, '0')}-${i.toString().padStart(2, '0')}" }
        .filter { month ->
            val first = "$month-01"
            val last = "$month-${monthDays(month).toString().padStart(2, '0')}"
            first <= endCmp && last >= p.gradeDates[0]
        }

    val active = activeIn(year)
    val previousActive = activeIn(year - 1)
    val defaultO = Overrides()
    var gross = 0.0
    var ss = 0.0

    for (i in 1..12) {
        val month = "${year.toString().padStart(4, '0')}-${i.toString().padStart(2, '0')}"
        val fixed = fixedFor(month, p, defaultO)
        val worked = addMonth(month, -state.delay)
        val workedMonths = if (worked.substring(0, 4) == month.substring(0, 4)) active else previousActive
        val workedDaysCount = monthDays(worked)
        val activeDays = (1..workedDaysCount).count { d ->
            gradeOn("$worked-${d.toString().padStart(2, '0')}", p) > 0
        }

        var guards = 0.0
        if (worked >= "2026-01" && activeDays > 0) {
            val wmLen = workedMonths.size.toDouble()
            val modes = listOf(
                "labour" to f.labour,
                "holiday" to f.holiday,
                "locatedLabour" to f.locatedLabour,
                "locatedHoliday" to f.locatedHoliday,
            )
            for ((mode, annualHours) in modes) {
                val hours = annualHours / wmLen
                for (day in 1..workedDaysCount) {
                    val date = "$worked-${day.toString().padStart(2, '0')}"
                    val grade = gradeOn(date, p)
                    if (grade > 0) {
                        val r = rateFor(
                            date = date,
                            grade = grade,
                            mode = mode,
                            manual = null,
                            hours = 0.0,
                            projectGuardIncrease2027 = state.projectGuardIncrease2027,
                        )
                        guards += (hours / activeDays.toDouble()) * (r.rate ?: 0.0)
                    }
                }
            }
        }
        guards = round(guards)

        val other = if (month in active) {
            (f.specialGross + f.otherGross) / maxOf(active.size, 1).toDouble()
        } else {
            0.0
        }
        val extra = extraFor(month, p, defaultO)
        gross += fixed.total + extra + guards + other

        if (fixed.activeDays > 0) {
            val cur = contributionFor(
                ContributionInput(
                    fixed = fixed.total,
                    prorata = prorataFor(month, p, defaultO),
                    other = other,
                    guards = if (state.delay == 0) guards else 0.0,
                    year = year,
                    unemploymentRate = p.unemploymentRate,
                    contributionDays = fixed.contributionDays,
                ),
            )
            ss += cur.total
        }
        if (state.delay > 0 && guards > 0.0) {
            val prior = fixedFor(worked, p, defaultO)
            val inc = contributionIncrement(
                ContributionInput(
                    fixed = prior.total,
                    prorata = prorataFor(worked, p, defaultO),
                    other = (f.specialGross + f.otherGross) / workedMonths.size.toDouble(),
                    guards = guards,
                    year = worked.substring(0, 4).toIntOrNull() ?: 2026,
                    unemploymentRate = p.unemploymentRate,
                    contributionDays = prior.contributionDays,
                ),
            )
            ss += inc.total
        }
    }

    if (active.isEmpty()) {
        gross += f.specialGross + f.otherGross
    }

    val automaticGross = round(gross)
    val automaticSs = round(ss)
    return AnnualForecast(
        activeMonths = active.size,
        gross = f.grossOverride ?: automaticGross,
        ss = f.ssOverride ?: automaticSs,
        automaticGross = automaticGross,
        automaticSs = automaticSs,
    )
}

data class CalculationResult(
    val fixed: FixedForMonth,
    val rows: List<GuardRowComputed>,
    val guards: Double,
    val ordinaryGuards: Double,
    val specialGuards: Double,
    val extra: Double,
    val vacation: Double,
    val prorata: Double,
    val parts: List<ContributionPart>,
    val contributions: ContributionTotals,
    val ss: Double,
    val gross: Double,
    val annual: AnnualForecast?,
    val tax: TaxResult?,
    val rate: Double,
    val withheld: Double,
    val net: Double,
    val otherDeductions: Double,
    val warnings: List<String>,
    val errors: List<String>,
    val hasValue: Boolean,
) {
    companion object {
        internal fun fromErrors(errors: List<String>): CalculationResult = CalculationResult(
            fixed = FixedForMonth(0.0, 0.0, 0.0, 0, 0, 0),
            rows = emptyList(),
            guards = 0.0,
            ordinaryGuards = 0.0,
            specialGuards = 0.0,
            extra = 0.0,
            vacation = 0.0,
            prorata = 0.0,
            parts = emptyList(),
            contributions = ContributionTotals(),
            ss = 0.0,
            gross = 0.0,
            annual = null,
            tax = null,
            rate = 0.0,
            withheld = 0.0,
            net = 0.0,
            otherDeductions = 0.0,
            warnings = emptyList(),
            errors = errors,
            hasValue = false,
        )
    }
}

fun calculate(state: AppState): CalculationResult {
    val errors = validate(state).toMutableList()
    if (errors.isNotEmpty()) {
        return CalculationResult.fromErrors(errors)
    }
    if (!state.configured) {
        return CalculationResult.fromErrors(listOf("Completa y guarda tu configuración para calcular."))
    }

    val raw = monthlyRaw(state)
    val annual = annualForecast(state)
    val warnings = raw.warnings.toMutableList()
    for (e in raw.errors) {
        pushUnique(errors, e)
    }

    val accum = state.profile.accumulated
    if (state.overrides.tax == null && !state.profile.supported) {
        pushUnique(
            errors,
            "Tu situación fiscal no está cubierta. Introduce un porcentaje de IRPF manual.",
        )
    }
    val minAnnual = round(raw.gross + if (accum.enabled) accum.gross else 0.0)
    if (state.overrides.tax == null && annual.gross < minAnnual) {
        pushUnique(
            errors,
            "La previsión anual debe cubrir esta nómina y el bruto ya acumulado. Corrige la previsión o introduce un IRPF manual.",
        )
    }
    if (state.overrides.tax == null && annual.ss > annual.gross) {
        pushUnique(errors, "Las cotizaciones anuales no pueden superar el bruto anual.")
    }
    if (annual.activeMonths == 0 &&
        (state.profile.forecast.specialGross + state.profile.forecast.otherGross) > 0.0 &&
        state.profile.forecast.ssOverride == null &&
        state.overrides.tax == null
    ) {
        pushUnique(
            errors,
            "Sin meses activos, introduce las cotizaciones anuales manuales de los ingresos previstos.",
        )
    }
    if (state.overrides.tax == null &&
        accum.enabled &&
        (accum.gross >= annual.gross || accum.withheld > accum.gross)
    ) {
        pushUnique(
            errors,
            "Revisa los acumulados: debe quedar bruto pendiente y las retenciones no pueden superar lo cobrado.",
        )
    }

    if (errors.isNotEmpty()) {
        return CalculationResult(
            fixed = raw.fixed,
            rows = raw.rows,
            guards = raw.guards,
            ordinaryGuards = raw.ordinaryGuards,
            specialGuards = raw.specialGuards,
            extra = raw.extra,
            vacation = raw.vacation,
            prorata = raw.prorata,
            parts = raw.parts,
            contributions = raw.contributions,
            ss = raw.ss,
            gross = raw.gross,
            annual = annual,
            tax = null,
            rate = 0.0,
            withheld = 0.0,
            net = 0.0,
            otherDeductions = state.otherDeductions,
            warnings = warnings,
            errors = errors,
            hasValue = false,
        )
    }

    val year = state.month.substring(0, 4).toIntOrNull() ?: 2026
    val tax = estimateTax(
        TaxInput(
            year = year,
            gross = annual.gross,
            contributions = annual.ss,
            situation = state.profile.situation,
            minimumRate = TAX_MIN_SPECIAL_RATE,
            accumulatedGross = if (accum.enabled) accum.gross else 0.0,
            accumulatedWithheld = if (accum.enabled) accum.withheld else 0.0,
            regularize = accum.enabled,
        ),
    )

    val rate = state.overrides.tax ?: tax.rate
    val withheld = round(raw.gross * rate / 100.0)
    val net = round(raw.gross - raw.ss - withheld - state.otherDeductions)

    if (accum.enabled && state.overrides.tax == null) {
        pushUnique(
            warnings,
            "IRPF con acumulados: estimación del porcentaje restante. No reproduce todas las causas y límites de una regularización legal de la AEAT.",
        )
    }
    if (state.overrides.tax == null) {
        pushUnique(
            warnings,
            "IRPF: estimación según el algoritmo de retenciones AEAT para el supuesto admitido, con mínimo del 15 % por relación laboral especial.",
        )
    }
    if (year == 2026 && state.delay > 0) {
        pushUnique(
            warnings,
            "Previsión fiscal 2026: incorpora los cobros de guardias de 2025 en «Otros ingresos anuales», o ajusta el bruto y cotizaciones anuales. No se inventan tarifas anteriores.",
        )
    }
    if (state.month.startsWith("2027") && state.delay > 0) {
        pushUnique(
            warnings,
            "Previsión fiscal 2027: para las guardias cobradas con retraso desde 2026 se utiliza el mismo patrón anual, distribuido entre los meses activos de 2026. Si difiere, ajusta la previsión.",
        )
    }
    if (raw.rows.isNotEmpty() ||
        state.otherGross > 0.0 ||
        state.vacation.enabled ||
        state.overrides.anySome()
    ) {
        pushUnique(
            warnings,
            "Las horas y los ajustes de esta nómina se aplican al mes seleccionado. Actualiza también el patrón anual si cambian tus ingresos o cotizaciones previstos.",
        )
    }
    if (annual.gross < raw.gross) {
        pushUnique(
            warnings,
            "El bruto de este mes supera la previsión anual: revisa tu previsión fiscal.",
        )
    }

    val result = CalculationResult(
        fixed = raw.fixed,
        rows = raw.rows,
        guards = raw.guards,
        ordinaryGuards = raw.ordinaryGuards,
        specialGuards = raw.specialGuards,
        extra = raw.extra,
        vacation = raw.vacation,
        prorata = raw.prorata,
        parts = raw.parts,
        contributions = raw.contributions,
        ss = raw.ss,
        gross = raw.gross,
        annual = annual,
        tax = tax,
        rate = rate,
        withheld = withheld,
        net = net,
        otherDeductions = state.otherDeductions,
        warnings = warnings,
        errors = emptyList(),
        hasValue = true,
    )

    if (!receiptBalances(result, state)) {
        return CalculationResult.fromErrors(
            listOf("Los conceptos y las deducciones no concilian al céntimo. Revisa los datos."),
        )
    }
    return result
}
