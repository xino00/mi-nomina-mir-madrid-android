package es.sermas.nominamir.core

/**
 * Cuotas del trabajador, Régimen General, alta ordinaria MIR (grupo 1).
 * 2026: Orden PJC/297/2026, arts. 1–4, 16, 17 y 33.
 * 2027: RDL 46/2026 (BOE 16/12/2026), arts. 2.1, 3.1–3.3 y DA 2.ª, y LGSS DT 42/43.
 */
private const val SS_SOURCE_2026 = "https://www.boe.es/eli/es/o/2026/03/30/pjc297"
private const val SS_SOURCE_2027 = "https://www.boe.es/eli/es/rdl/2026/12/15/46"
private const val SS_SOURCE_SMI_2027 = "https://www.boe.es/eli/es/rd/2026/11/18/1013"
private const val SS_SOURCE_LGSS = "https://www.boe.es/buscar/act.php?id=BOE-A-2015-11724"
private const val SS_SOURCE_MIR =
    "https://www.seg-social.es/wps/wcm/connect/wss/599102f2-371f-421b-8160-acebd76029a2/2012-11_V1.pdf?MOD=AJPERES"
private const val SS_SOURCE_DAYS =
    "https://www.seg-social.es/wps/wcm/connect/wss/b86a3dba-9bce-4c87-9d0c-f357d382a76b/Reglas%2Bpara%2Bdeterminar%2Bel%2Bcontrol%2Bde%2Bbases%2Bcon%2Bajuste%2Bmensual.pdf?MOD=AJPERES"

data class ContributionInput(
    val fixed: Double,
    val prorata: Double,
    val other: Double = 0.0,
    val guards: Double = 0.0,
    val year: Int,
    val unemploymentRate: Double = SS_UNEMPLOYMENT_RATE_STANDARD,
    val contributionDays: Int? = null,
)

data class ContributionStatus(
    val bases: String,
    val common: String,
    val training: String,
    val unemployment: String,
    val mei: String,
    val solidarity: String,
) {
    fun hasProvisional(): Boolean = listOf(
        bases,
        common,
        training,
        unemployment,
        mei,
        solidarity,
    ).any { it == "provisional" }
}

data class ContributionSources(
    val bases: String,
    val contributionDays: String,
    val common: String,
    val unemployment: String,
    val training: String,
    val mei: String,
    val solidarity: String,
)

data class ContributionParameters(
    val year: Int,
    val effectiveFrom: String,
    val contributionDays: Int,
    val minimumCc: Double,
    val minimumAt: Double,
    val maximum: Double,
    val commonRate: Double,
    val unemploymentRate: Double,
    val trainingRate: Double,
    val meiRate: Double,
    val solidarityRates: List<Double>,
    val status: ContributionStatus,
    val sources: ContributionSources,
)

data class ContributionResult(
    val raw: Double,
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
    val provisional: Boolean,
    val parameters: ContributionParameters,
)

data class ContributionIncrement(
    val raw: Double,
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
    val provisional: Boolean,
    val parameters: ContributionParameters,
    val before: ContributionResult,
    val after: ContributionResult,
)

private fun requirePositiveAmount(name: String, value: Double) {
    require(value.isFinite() && value >= 0.0) { "$name debe ser un número finito no negativo." }
}

private fun parametersFor(
    year: Int,
    unemploymentRate: Double,
    contributionDays: Int,
): ContributionParameters {
    require(year == 2026 || year == 2027) {
        "Las cotizaciones automáticas solo admiten 2026 y 2027."
    }
    require(unemploymentRate == SS_UNEMPLOYMENT_RATE_STANDARD || unemploymentRate == SS_UNEMPLOYMENT_RATE_REDUCED) {
        "El tipo de desempleo debe ser 1,60 % o 1,55 %."
    }
    require(contributionDays in 0..30) {
        "Los días de cotización mensual deben ser un entero entre 0 y 30."
    }

    val monthlyMinimumCc = if (year == 2026) SS_MIN_CC_2026 else round(SS_MIN_CC_2026 * SS_SMI_2027 / SS_SMI_2026)
    val monthlyMinimumAt = if (year == 2026) SS_MIN_AT_2026 else round(SS_SMI_2027 * 14.0 / 12.0)
    val monthlyMaximum = if (year == 2026) SS_MAX_2026 else SS_MAX_2027
    val daysDouble = contributionDays.toDouble()

    val status = ContributionStatus(
        bases = if (year == 2026) "publicada" else "provisional",
        common = "publicada",
        training = "publicada",
        unemployment = if (unemploymentRate == SS_UNEMPLOYMENT_RATE_REDUCED) "manual" else "publicada",
        mei = "publicada",
        solidarity = if (year == 2026) "publicada" else "provisional",
    )

    val sources = ContributionSources(
        bases = if (year == 2026) {
            "$SS_SOURCE_2026 (arts. 1–3)"
        } else {
            "$SS_SOURCE_2027 (arts. 2.1 y 3.1; tope máximo 5.340,90 €); $SS_SOURCE_SMI_2027 (art. 1); $SS_SOURCE_LGSS (arts. 19.2–3 y DT 38.ª): mínimo general derivado y grupo 1 proyectado por variación del SMI."
        },
        contributionDays = "$SS_SOURCE_DAYS (§§ 1 y 6, control de bases con ajuste mensual)",
        common = if (year == 2026) {
            "$SS_SOURCE_2026 (art. 4)"
        } else {
            "$SS_SOURCE_2027 (DA 2.ª); $SS_SOURCE_2026 (art. 4 prorrogado)"
        },
        unemployment = if (year == 2026) {
            "$SS_SOURCE_2026 (art. 33.2.a); $SS_SOURCE_MIR (TGSS, MIR 408/508)"
        } else {
            "$SS_SOURCE_2027 (DA 2.ª); $SS_SOURCE_2026 (art. 33.2.a prorrogado); $SS_SOURCE_MIR (TGSS, MIR 408/508)"
        },
        training = if (year == 2026) {
            "$SS_SOURCE_2026 (art. 33)"
        } else {
            "$SS_SOURCE_2027 (DA 2.ª); $SS_SOURCE_2026 (art. 33 prorrogado)"
        },
        mei = if (year == 2026) {
            "$SS_SOURCE_2026 (art. 16)"
        } else {
            "$SS_SOURCE_2027 (art. 3.2); $SS_SOURCE_LGSS (DT 43)"
        },
        solidarity = if (year == 2026) {
            "$SS_SOURCE_2026 (art. 17)"
        } else {
            "$SS_SOURCE_2027 (art. 3.3); $SS_SOURCE_LGSS (DT 42; reparto derivado)"
        },
    )

    return ContributionParameters(
        year = year,
        effectiveFrom = "$year-01-01",
        contributionDays = contributionDays,
        minimumCc = round(monthlyMinimumCc / 30.0 * daysDouble),
        minimumAt = round(monthlyMinimumAt / 30.0 * daysDouble),
        maximum = round(monthlyMaximum / 30.0 * daysDouble),
        commonRate = SS_COMMON_RATE,
        unemploymentRate = unemploymentRate,
        trainingRate = SS_TRAINING_RATE,
        meiRate = if (year == 2026) SS_MEI_RATE_2026 else SS_MEI_RATE_2027,
        solidarityRates = if (year == 2026) SS_SOLIDARITY_RATES_2026 else SS_SOLIDARITY_RATES_2027,
        status = status,
        sources = sources,
    )
}

private data class SolidarityResult(
    val bases: List<Double>,
    val amounts: List<Double>,
    val total: Double,
)

private fun solidarityFor(raw: Double, parameters: ContributionParameters): SolidarityResult {
    val maximum = parameters.maximum
    val firstLimit = round(maximum * 1.1)
    val secondLimit = round(maximum * 1.5)
    val bases = listOf(
        round(maxOf(0.0, minOf(raw, firstLimit) - maximum)),
        round(maxOf(0.0, minOf(raw, secondLimit) - firstLimit)),
        round(maxOf(0.0, raw - secondLimit)),
    )
    val amounts = List(3) { i ->
        round(bases[i] * parameters.solidarityRates[i] / 100.0)
    }
    val total = round(amounts[0] + amounts[1] + amounts[2])
    return SolidarityResult(bases = bases, amounts = amounts, total = total)
}

/**
 * Cuota completa de un único mes de devengo; importes en euros y tipos en %.
 */
fun contributionFor(input: ContributionInput): ContributionResult {
    requirePositiveAmount("fixed", input.fixed)
    requirePositiveAmount("prorata", input.prorata)
    requirePositiveAmount("other", input.other)
    requirePositiveAmount("guards", input.guards)

    val raw = round(input.fixed + input.prorata + input.other + input.guards)
    requirePositiveAmount("Base sin topes", raw)

    val days = input.contributionDays ?: if (raw == 0.0) 0 else 30
    val parameters = parametersFor(input.year, input.unemploymentRate, days)
    val ccBase = minOf(parameters.maximum, maxOf(parameters.minimumCc, raw))
    val atBase = minOf(parameters.maximum, maxOf(parameters.minimumAt, raw))
    val solidarity = solidarityFor(if (days == 0) 0.0 else raw, parameters)

    val common = round(ccBase * parameters.commonRate / 100.0)
    val unemployment = round(atBase * parameters.unemploymentRate / 100.0)
    val training = round(atBase * parameters.trainingRate / 100.0)
    val mei = round(ccBase * parameters.meiRate / 100.0)
    val total = round(common + unemployment + training + mei + solidarity.total)
    val provisional = parameters.status.hasProvisional()

    return ContributionResult(
        raw = raw,
        ccBase = ccBase,
        atBase = atBase,
        common = common,
        unemployment = unemployment,
        training = training,
        mei = mei,
        solidarity = solidarity.total,
        solidarityBases = solidarity.bases,
        solidarityAmounts = solidarity.amounts,
        total = total,
        provisional = provisional,
        parameters = parameters,
    )
}

/**
 * Cuota adicional de las guardias de un mes ya cotizado sin ellas.
 */
fun contributionIncrement(input: ContributionInput): ContributionIncrement {
    requirePositiveAmount("fixed", input.fixed)
    requirePositiveAmount("prorata", input.prorata)
    requirePositiveAmount("other", input.other)
    requirePositiveAmount("guards", input.guards)
    val afterRaw = round(input.fixed + input.prorata + input.other + input.guards)
    requirePositiveAmount("Base sin topes", afterRaw)
    val effectiveDays = input.contributionDays ?: if (afterRaw > 0.0) 30 else 0
    val normalized = input.copy(contributionDays = effectiveDays)
    val before = contributionFor(normalized.copy(guards = 0.0))
    val after = contributionFor(normalized)
    val common = round(after.common - before.common)
    val unemployment = round(after.unemployment - before.unemployment)
    val training = round(after.training - before.training)
    val mei = round(after.mei - before.mei)
    val solidarity = round(after.solidarity - before.solidarity)
    val total = round(common + unemployment + training + mei + solidarity)

    return ContributionIncrement(
        raw = round(after.raw - before.raw),
        ccBase = round(after.ccBase - before.ccBase),
        atBase = round(after.atBase - before.atBase),
        common = common,
        unemployment = unemployment,
        training = training,
        mei = mei,
        solidarity = solidarity,
        solidarityBases = List(3) { i -> round(after.solidarityBases[i] - before.solidarityBases[i]) },
        solidarityAmounts = List(3) { i -> round(after.solidarityAmounts[i] - before.solidarityAmounts[i]) },
        total = total,
        provisional = after.provisional,
        parameters = after.parameters,
        before = before,
        after = after,
    )
}
