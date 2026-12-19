package es.sermas.nominamir.core

import kotlin.math.truncate

/**
 * AEAT ALGORITMO_2026.pdf, Algoritmo Retenciones-2026_10sept.pdf y ALGORITMO_2027.pdf (16/12/2026).
 * Subconjunto peninsular descrito en la interfaz.
 * Retención del trabajo, no cuota de la declaración de renta.
 */
private fun truncCents(n: Double): Double = truncate((n + 1e-10) * 100.0) / 100.0

fun taxScale(base: Double): Double {
    val caps = doubleArrayOf(12450.0, 20200.0, 35200.0, 60000.0, 300000.0, Double.POSITIVE_INFINITY)
    val rates = doubleArrayOf(0.19, 0.24, 0.30, 0.37, 0.45, 0.47)
    var previous = 0.0
    var total = 0.0
    for (i in caps.indices) {
        total += maxOf(0.0, minOf(base, caps[i]) - previous) * rates[i]
        previous = caps[i]
    }
    return total
}

data class TaxInput(
    val gross: Double = 0.0,
    val contributions: Double = 0.0,
    val situation: String = "3",
    val minimumRate: Double = TAX_MIN_SPECIAL_RATE,
    val accumulatedGross: Double = 0.0,
    val accumulatedWithheld: Double = 0.0,
    val regularize: Boolean = false,
    val year: Int = 2026,
)

data class TaxResult(
    val gross: Double,
    val contributions: Double,
    val rnt: Double,
    val expenses: Double,
    val reduction: Double,
    val base: Double,
    val workIncomeRelief: Double,
    val quota: Double,
    val threshold: Double,
    val remainingGross: Double,
    val previousWithholding: Double,
    val rateBeforeLimits: Double,
    val rate: Double,
    val annualWithheld: Double,
    val regularize: Boolean,
)

fun estimateTax(input: TaxInput): TaxResult {
    for (n in doubleArrayOf(
        input.gross,
        input.contributions,
        input.minimumRate,
        input.accumulatedGross,
        input.accumulatedWithheld,
    )) {
        require(n.isFinite() && n >= 0.0) { "Dato fiscal no válido." }
    }
    require(
        (input.situation == "2" || input.situation == "3") &&
            input.minimumRate <= TAX_MAX_RATE &&
            (input.year == 2026 || input.year == 2027),
    ) {
        "Situación fiscal no admitida."
    }

    val rnt = maxOf(0.0, input.gross - input.contributions)
    val expenses = minOf(2000.0, rnt)
    // RNT en céntimos evita perder el half-up en 7301.965 por ruido binario IEEE-754.
    val cents = toCents(rnt)
    val reductionCents = when {
        cents <= 1_485_200L -> 730_200L
        cents <= 1_767_352L -> Math.floorDiv(73_020_000L - 175L * (cents - 1_485_200L) + 50L, 100L)
        cents < 1_974_750L -> Math.floorDiv(23_643_400L - 114L * (cents - 1_767_352L) + 50L, 100L)
        else -> 0L
    }
    val reduction = reductionCents.toDouble() / 100.0
    val base = maxOf(0.0, rnt - expenses - reduction)
    val threshold = if (input.situation == "2") TAX_THRESHOLD_SITUATION_2 else TAX_THRESHOLD_SITUATION_3
    var quota = maxOf(0.0, taxScale(base) - taxScale(5550.0))

    // RIRPF art. 85.3 desde 2027 (REDUSMI, RDL 38/2026). Precede al límite del 43 % (art. 85.4).
    val workIncomeRelief = if (
        input.year == 2027 &&
        input.gross > threshold &&
        input.gross < TAX_REDUSMI_LIMIT
    ) {
        minOf(quota, TAX_REDUSMI_BASE - TAX_REDUSMI_SLOPE * maxOf(0.0, input.gross - TAX_REDUSMI_START))
    } else {
        0.0
    }
    quota -= workIncomeRelief
    if (input.gross <= threshold) {
        quota = 0.0
    } else if (input.gross <= 35200.0) {
        quota = minOf(quota, 0.43 * (input.gross - threshold))
    }

    val remainingGross = if (input.regularize) round(input.gross - input.accumulatedGross) else input.gross
    val previousWithholding = if (input.regularize) input.accumulatedWithheld else 0.0
    val rateBeforeLimits = if (remainingGross > 0.0) {
        truncCents(maxOf(0.0, quota - previousWithholding) / remainingGross * 100.0)
    } else {
        0.0
    }
    val rate = if (input.gross == 0.0 || remainingGross <= 0.0) {
        0.0
    } else {
        minOf(TAX_MAX_RATE, maxOf(input.minimumRate, rateBeforeLimits))
    }
    val annualWithheld = round(maxOf(0.0, remainingGross) * rate / 100.0 + previousWithholding)

    return TaxResult(
        gross = input.gross,
        contributions = input.contributions,
        rnt = rnt,
        expenses = expenses,
        reduction = reduction,
        base = base,
        workIncomeRelief = workIncomeRelief,
        quota = quota,
        threshold = threshold,
        remainingGross = remainingGross,
        previousWithholding = previousWithholding,
        rateBeforeLimits = rateBeforeLimits,
        rate = rate,
        annualWithheld = annualWithheld,
        regularize = input.regularize,
    )
}
