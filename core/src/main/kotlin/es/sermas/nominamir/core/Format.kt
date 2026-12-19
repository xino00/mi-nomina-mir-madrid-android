package es.sermas.nominamir.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Formateo español de importes, porcentajes, fechas y recibo compartible en texto plano.
 */
private val ES_LOCALE: Locale = Locale.forLanguageTag("es-ES")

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

fun formatEur(value: Double): String {
    if (!value.isFinite()) return "—"
    val cents = toCents(value)
    val negative = cents < 0L
    val absCents = abs(cents)
    val euros = absCents / 100L
    val rem = absCents % 100L
    val sign = if (negative) "−" else ""
    return "$sign${groupThousands(euros.toString())},${rem.toString().padStart(2, '0')}\u00A0€"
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
    val clean = if (value == 0.0) 0.0 else value
    val symbols = DecimalFormatSymbols.getInstance(ES_LOCALE)
    val pattern = if (decimals > 0) "0." + "0".repeat(decimals) else "0"
    val df = DecimalFormat(pattern, symbols)
    df.roundingMode = RoundingMode.HALF_UP
    val formatted = df.format(abs(clean))
    val sign = if (clean < 0.0 && formatted != "0" && !formatted.all { it == '0' || it == ',' }) "−" else ""
    return "$sign$formatted\u00A0%"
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
    if (iso.length < 10) return iso
    val day = iso.substring(8, 10).toIntOrNull() ?: 0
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
        else -> ""
    }
    return "$day $mon ${iso.substring(0, 4)}"
}

fun formatReviewDateNumeric(iso: String): String {
    if (iso.length < 10) return iso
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
    lines.add("IRPF (${formatNumber(result.rate)} %): −${formatEur(result.withheld)}")
    lines.add("Cotizaciones SS: −${formatEur(result.ss)}")
    if (state.otherDeductions > 0.0) {
        lines.add("Otros descuentos: −${formatEur(state.otherDeductions)}")
    }
    lines.add("Líquido a percibir: ${formatEur(result.net)}")
    return lines.joinToString("\n")
}
