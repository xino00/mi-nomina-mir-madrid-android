package es.sermas.nominamir.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * Formateo español de importes, porcentajes, fechas y recibo compartible en texto plano.
 */
private const val FORMAT_EPSILON = 2.220446049250313E-16

private fun groupThousands(digits: String): String {
    val sb = StringBuilder(digits.length + digits.length / 3)
    var count = 0
    for (i in digits.length - 1 downTo 0) {
        if (count > 0 && count % 3 == 0) {
            sb.append('.')
        }
        sb.append(digits[i])
        count += 1
    }
    return sb.reverse().toString()
}

private fun roundDecimalHalfUp(value: Double, decimals: Int): BigDecimal {
    require(decimals >= 0) { "Número de decimales negativo." }
    val factor = 10.0.pow(decimals)
    val scaled = abs(value) * factor
    val result = if (scaled.isFinite() && scaled < EXACT_INT_LIMIT) {
        val nudged = scaled + 4.0 * FORMAT_EPSILON * maxOf(1.0, scaled)
        val roundedUnits = roundHalfAwayFromZero(nudged)
        val bd = BigDecimal.valueOf(roundedUnits.toLong()).movePointLeft(decimals)
        val signed = if (value < 0.0 && roundedUnits > 0.0) bd.negate() else bd
        signed.setScale(decimals, RoundingMode.HALF_UP)
    } else {
        BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP)
    }
    return if (result.signum() == 0) BigDecimal.ZERO.setScale(decimals) else result
}

fun formatEur(value: Double): String {
    if (!value.isFinite()) return "—"
    val rounded = roundDecimalHalfUp(value, decimals = 2)
    val negative = rounded.signum() < 0
    val plain = rounded.abs().toPlainString()
    val dotIndex = plain.indexOf('.')
    val euros = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
    val cents = if (dotIndex >= 0) plain.substring(dotIndex + 1).padEnd(2, '0') else "00"
    val sign = if (negative) "−" else ""
    return "$sign${groupThousands(euros)},$cents\u00A0€"
}

private fun formatSignedDeduction(value: Double): String {
    if (!value.isFinite()) return "—"
    val rounded = roundDecimalHalfUp(value, decimals = 2)
    return if (rounded.signum() == 0) formatEur(0.0) else formatEur(-value)
}

fun formatNumber(value: Double): String {
    if (!value.isFinite()) return "—"
    val clean = if (value == 0.0) 0.0 else value
    val plain = BigDecimal.valueOf(clean).stripTrailingZeros().toPlainString()
    val negative = plain.startsWith('-')
    val unsigned = if (negative) plain.substring(1) else plain
    val sign = if (negative) "−" else ""
    val dotIndex = unsigned.indexOf('.')
    return if (dotIndex >= 0) {
        val intPart = unsigned.substring(0, dotIndex)
        val fracPart = unsigned.substring(dotIndex + 1)
        "$sign${groupThousands(intPart)},$fracPart"
    } else {
        "$sign${groupThousands(unsigned)}"
    }
}

fun formatPercent(value: Double, decimals: Int = 2): String {
    if (!value.isFinite()) return "—"
    val rounded = roundDecimalHalfUp(value, decimals)
    val negative = rounded.signum() < 0
    val plain = rounded.abs().toPlainString().replace('.', ',')
    val sign = if (negative) "−" else ""
    return "$sign$plain\u00A0%"
}

fun formatMonthLabel(month: String): String {
    if (month.length != 7 || month[4] != '-' ||
        !month.substring(0, 4).all { it in '0'..'9' } ||
        !month.substring(5, 7).all { it in '0'..'9' }
    ) {
        return "Mes pendiente"
    }
    val name = when (month.substring(5, 7)) {
        "01" -> "enero"
        "02" -> "febrero"
        "03" -> "marzo"
        "04" -> "abril"
        "05" -> "mayo"
        "06" -> "junio"
        "07" -> "julio"
        "08" -> "agosto"
        "09" -> "septiembre"
        "10" -> "octubre"
        "11" -> "noviembre"
        "12" -> "diciembre"
        else -> return "Mes pendiente"
    }
    return "$name de ${month.substring(0, 4)}"
}

fun formatReviewDate(iso: String): String {
    if (!validDate(iso)) return iso
    val day = iso.substring(8, 10).toInt()
    val mon = when (iso.substring(5, 7)) {
        "01" -> "ene"
        "02" -> "feb"
        "03" -> "mar"
        "04" -> "abr"
        "05" -> "may"
        "06" -> "jun"
        "07" -> "jul"
        "08" -> "ago"
        "09" -> "sep"
        "10" -> "oct"
        "11" -> "nov"
        "12" -> "dic"
        else -> return iso
    }
    return "$day $mon ${iso.substring(0, 4)}"
}

fun formatReviewDateNumeric(iso: String): String {
    if (!validDate(iso)) return iso
    return "${iso.substring(8, 10)}/${iso.substring(5, 7)}/${iso.substring(0, 4)}"
}

fun formatGradeText(state: AppState): String {
    if (!isValidMonth(state.month)) return "R—"
    val grades = activeGradesIn(state.month, state.profile).grades
    return when {
        grades.isEmpty() -> "R—"
        grades.size == 1 -> "R${grades.first()}"
        else -> "R${grades.first()} → R${grades.last()}"
    }
}

fun formatReceiptText(result: CalculationResult, state: AppState): String {
    if (!result.hasValue) {
        return "No hay un recibo calculado. Completa o revisa los datos e inténtalo de nuevo."
    }
    val lines = mutableListOf(
        "Recibo de nómina MIR Madrid — ${formatMonthLabel(state.month)} (${formatGradeText(state)})",
        "Sueldo: ${formatEur(result.fixed.salary)}",
        "Complemento formativo: ${formatEur(result.fixed.training)}",
        "Guardias: ${formatEur(result.ordinaryGuards)}",
    )
    if (result.rows.any { it.mode in SPECIAL_MODES }) {
        lines.add("Guardias de días especiales: ${formatEur(result.specialGuards)}")
    }
    if (result.extra > 0.0 || state.overrides.extra != null) {
        lines.add("Paga extra: ${formatEur(result.extra)}")
    }
    if (state.vacation.enabled) {
        lines.add("Compensación vacacional: ${formatEur(result.vacation)}")
    }
    if (state.otherGross > 0.0) {
        lines.add("Otros devengos: ${formatEur(state.otherGross)}")
    }
    lines.add("Total devengado: ${formatEur(result.gross)}")
    lines.add("IRPF (${formatNumber(result.rate)} %): ${formatSignedDeduction(result.withheld)}")
    lines.add("Cotizaciones SS: ${formatSignedDeduction(result.ss)}")
    if (state.otherDeductions > 0.0) {
        lines.add("Otros descuentos: ${formatSignedDeduction(state.otherDeductions)}")
    }
    lines.add("Líquido a percibir: ${formatEur(result.net)}")
    return lines.joinToString("\n")
}
