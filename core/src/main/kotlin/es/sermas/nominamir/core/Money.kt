package es.sermas.nominamir.core

import kotlin.math.abs
import kotlin.math.floor

private const val F64_EPSILON = 2.220446049250313E-16
internal const val EXACT_INT_LIMIT: Double = 4_503_599_627_370_496.0 // 2^52

/**
 * Resultado estricto al interpretar una entrada decimal introducida por el usuario.
 * Permite distinguir explícitamente vacío, válido e inválido sin recurrir a 0 ni automático.
 */
sealed interface DecimalParse {
    data object Empty : DecimalParse
    data class Valid(val value: Double) : DecimalParse
    data object Invalid : DecimalParse
}

private val STRICT_DECIMAL_REGEX = Regex("^[+-]?(\\d+(\\.\\d+)?|\\.\\d+)$")

/**
 * Interpreta un texto decimal de forma estricta.
 * Acepta coma o punto decimal y signo menos Unicode (−), pero rechaza cadenas no numéricas,
 * separadores duplicados ("12..3", "1,2,3"), notación científica, NaN o Infinity.
 */
fun parseDecimal(text: String): DecimalParse {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return DecimalParse.Empty
    val normalized = trimmed
        .replace('\u2212', '-')
        .replace(',', '.')
    if (!STRICT_DECIMAL_REGEX.matches(normalized)) return DecimalParse.Invalid
    val value = normalized.toDoubleOrNull() ?: return DecimalParse.Invalid
    if (!value.isFinite()) return DecimalParse.Invalid
    return DecimalParse.Valid(if (value == 0.0) 0.0 else value)
}

/**
 * Versión compatible con la interfaz de `nomina-core::format::parse_decimal_strict`:
 * devuelve `null` si está vacío y `nullable == true`; `Double.NaN` si es inválido
 * o está vacío cuando `nullable == false`; o el número finito en otro caso.
 */
fun parseDecimalStrict(text: String, nullable: Boolean = false): Double? = when (val parsed = parseDecimal(text)) {
    DecimalParse.Empty -> if (nullable) null else Double.NaN
    DecimalParse.Invalid -> Double.NaN
    is DecimalParse.Valid -> parsed.value
}

/**
 * Half-up simétrico compatible con `f64::round` de Rust y `Math.round` de JS para x >= 0.
 * Evita el redondeo bancario (half-to-even) de `kotlin.math.round`.
 */
internal fun roundHalfAwayFromZero(value: Double): Double {
    if (value >= 0.0) {
        val f = floor(value)
        return if (value - f >= 0.5) f + 1.0 else f
    }
    val positive = -value
    val f = floor(positive)
    return -(if (positive - f >= 0.5) f + 1.0 else f)
}

internal fun roundScaledUnits(value: Double): Double {
    val scaled = abs(value) * 100.0
    require(scaled.isFinite()) { "Importe no finito." }
    val nudged = if (scaled < EXACT_INT_LIMIT) {
        scaled + 4.0 * F64_EPSILON * maxOf(1.0, scaled)
    } else {
        scaled
    }
    return roundHalfAwayFromZero(nudged)
}

/**
 * Half-up simétrico a céntimos con paridad IEEE-754 respecto a `money.js` y `money.rs`.
 * La tolerancia relativa de 4 ULP corrige únicamente ruido binario alrededor de x.xx5
 * (p. ej. 1000.10 * 0.15 = 150.01499999999999 -> 150.02), aplicándose solo por debajo
 * de `2^52` para evitar deriva en magnitudes grandes.
 * No usar para la cuota fiscal intermedia: AEAT exige conservar su precisión.
 */
fun round(value: Double): Double {
    require(value.isFinite()) { "Importe no finito." }
    val rounded = roundScaledUnits(value) / 100.0
    val signed = if (value < 0.0) -rounded else rounded
    return if (signed == 0.0) 0.0 else signed
}

/**
 * Versión sin excepción de [round]: devuelve `null` si el valor o su escalado no son finitos.
 */
fun roundChecked(value: Double): Double? {
    if (!value.isFinite()) return null
    val scaled = abs(value) * 100.0
    if (!scaled.isFinite()) return null
    return round(value)
}

/**
 * Convierte un importe en euros a céntimos enteros mediante half-up simétrico
 * con la misma tolerancia IEEE-754 que [round].
 */
fun toCents(value: Double): Long {
    require(value.isFinite()) { "Importe no finito." }
    val rounded = roundScaledUnits(value)
    val signed = if (value < 0.0) -rounded else rounded
    return signed.toLong()
}

/**
 * Comprueba que las partidas presentadas en el recibo, ya liquidadas a céntimos, concilian.
 * Una cuota manual sustituye a la cuota automática entera.
 */
fun receiptBalances(result: CalculationResult, state: AppState): Boolean {
    val guards = result.rows.sumOf { toCents(it.gross ?: 0.0) }
    val earnings = toCents(result.fixed.salary) +
        toCents(result.fixed.training) +
        toCents(result.guards) +
        toCents(result.extra) +
        toCents(result.vacation) +
        toCents(state.otherGross)
    val deductions = toCents(result.ss) + toCents(result.withheld) + toCents(result.otherDeductions)
    val manualSs = state.overrides.ss
    val contribution = if (manualSs == null) {
        toCents(result.contributions.common) +
            toCents(result.contributions.unemployment) +
            toCents(result.contributions.training) +
            toCents(result.contributions.mei) +
            toCents(result.contributions.solidarity)
    } else {
        toCents(manualSs)
    }

    return guards == toCents(result.guards) &&
        earnings == toCents(result.gross) &&
        contribution == toCents(result.ss) &&
        toCents(round(result.gross * result.rate / 100.0)) == toCents(result.withheld) &&
        earnings - deductions == toCents(result.net)
}
