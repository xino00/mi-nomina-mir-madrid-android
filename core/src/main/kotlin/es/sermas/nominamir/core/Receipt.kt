package es.sermas.nominamir.core

import kotlin.math.abs

/**
 * Conciliación aritmética de una nómina ya emitida y modelo visual del recibo.
 */
data class ReceiptInput(
    val gross: Double? = null,
    val ss: Double? = null,
    val withheld: Double? = null,
    val otherDeductions: Double? = null,
    val declaredNet: Double? = null,
)

data class ReceiptReconciliation(
    val errors: List<String>,
    val net: Double?,
    val difference: Double?,
)

data class IssuedComparison(
    val reconciliation: ReceiptReconciliation,
    val grossDiff: Double?,
    val ssDiff: Double?,
    val withheldDiff: Double?,
    val otherDeductionsDiff: Double?,
    val netDiff: Double?,
)

data class ReceiptLineItem(
    val label: String,
    val amount: Double,
    val note: String? = null,
    val badge: String? = null,
)

data class ReceiptModel(
    val title: String,
    val monthLabel: String,
    val gradeLabel: String,
    val badges: List<String>,
    val earnings: List<ReceiptLineItem>,
    val deductions: List<ReceiptLineItem>,
    val gross: Double,
    val totalDeductions: Double,
    val net: Double,
    val balances: Boolean,
)

private fun checkField(
    value: Double?,
    label: String,
    optional: Boolean,
    maxAbs: Double,
    limitLabel: String,
    errors: MutableList<String>,
): Long? {
    if (value == null) {
        if (!optional) {
            errors.add("Introduce el importe de «$label», también si es cero.")
        }
        return null
    }
    if (!value.isFinite() || abs(value) > maxAbs) {
        errors.add("Revisa «$label». Admite importes entre −$limitLabel y $limitLabel €.")
        return null
    }
    val cents = toCents(value)
    if (cents.toDouble() / 100.0 != value) {
        errors.add("Revisa «$label». Admite hasta dos decimales.")
        return null
    }
    return cents
}

/**
 * Los cuatro totales se copian del recibo. Una devolución lleva signo negativo
 * en la columna de descuentos. El líquido declarado es opcional y admite hasta ±4.000.000 €.
 */
fun reconcileReceipt(receipt: ReceiptInput): ReceiptReconciliation {
    val errors = mutableListOf<String>()
    val gross = checkField(receipt.gross, "total devengado", false, 1_000_000.0, "1.000.000", errors)
    val ss = checkField(receipt.ss, "cotizaciones del trabajador", false, 1_000_000.0, "1.000.000", errors)
    val withheld = checkField(receipt.withheld, "IRPF retenido", false, 1_000_000.0, "1.000.000", errors)
    val otherDeductions = checkField(receipt.otherDeductions, "otros descuentos", false, 1_000_000.0, "1.000.000", errors)
    val declaredNet = checkField(receipt.declaredNet, "líquido declarado", true, 4_000_000.0, "4.000.000", errors)

    if (errors.isNotEmpty()) {
        return ReceiptReconciliation(errors = errors, net = null, difference = null)
    }

    val netCents = gross!! - ss!! - withheld!! - otherDeductions!!
    val difference = declaredNet?.let { (netCents - it).toDouble() / 100.0 }
    return ReceiptReconciliation(
        errors = errors,
        net = netCents.toDouble() / 100.0,
        difference = difference,
    )
}

/**
 * Compara la nómina estimada frente a una nómina ya emitida (emitida − estimada).
 */
fun compareWithIssued(estimated: CalculationResult, issued: ReceiptInput): IssuedComparison {
    val reconciliation = reconcileReceipt(issued)
    if (reconciliation.errors.isNotEmpty() || !estimated.hasValue) {
        return IssuedComparison(
            reconciliation = reconciliation,
            grossDiff = null,
            ssDiff = null,
            withheldDiff = null,
            otherDeductionsDiff = null,
            netDiff = null,
        )
    }
    return IssuedComparison(
        reconciliation = reconciliation,
        grossDiff = issued.gross?.let { round(it - estimated.gross) },
        ssDiff = issued.ss?.let { round(it - estimated.ss) },
        withheldDiff = issued.withheld?.let { round(it - estimated.withheld) },
        otherDeductionsDiff = issued.otherDeductions?.let { round(it - estimated.otherDeductions) },
        netDiff = reconciliation.net?.let { round(it - estimated.net) },
    )
}

/**
 * Construye el modelo estructurado de líneas y etiquetas para representar el recibo en pantalla.
 */
fun buildReceiptModel(result: CalculationResult, state: AppState): ReceiptModel {
    val is2027 = state.month >= "2027-01"
    val o = state.overrides
    val badges = mutableListOf<String>()
    if (state.month.startsWith("2027")) badges.add("Provisional 2027")
    if (o.ss == null && result.parts.any { it.parameters.status.hasProvisional() }) badges.add("SS provisional")
    if (o.anySome()) badges.add("Ajustes manuales")
    if (result.rows.any { it.projectionRule != null }) badges.add("+4,5 % guardias")
    if (badges.isEmpty()) badges.add("Normativa publicada")

    val salaryNote = when {
        o.salary != null -> "Manual"
        is2027 -> "Provisional · sueldo 2026 × 1,045"
        else -> "Publicado · tabla SERMAS 2026"
    }
    val trainingNote = when {
        o.training != null -> "Manual"
        is2027 && o.salary == null -> "Provisional · mínimo 2027 × sueldo estimado"
        is2027 -> "Publicado · mínimo 2027 × sueldo manual"
        else -> "Publicado · tabla SERMAS 2026"
    }
    val ordinaryRows = result.rows.filter { !isSpecialMode(it.mode) }
    val ordinaryNote = when {
        ordinaryRows.any { it.status == "manual" } -> "Manual · incluye tarifas manuales"
        ordinaryRows.any { it.status == "provisional" } -> "Provisional · proyección +4,5 % sobre tabla 2027"
        else -> "Tarifa y curso según fecha trabajada"
    }

    val earnings = mutableListOf(
        ReceiptLineItem(
            label = "Sueldo base",
            amount = result.fixed.salary,
            note = salaryNote,
            badge = if (o.salary != null) "Manual" else null,
        ),
        ReceiptLineItem(
            label = "Complemento de grado formativo",
            amount = result.fixed.training,
            note = trainingNote,
            badge = if (o.training != null) "Manual" else null,
        ),
        ReceiptLineItem(
            label = "Guardias ordinarias",
            amount = result.ordinaryGuards,
            note = ordinaryNote,
        ),
    )
    val specialRows = result.rows.filter { isSpecialMode(it.mode) }
    if (specialRows.isNotEmpty()) {
        val specialNote = when {
            specialRows.any { it.status == "manual" } -> "Incluye tarifa del centro"
            specialRows.all { it.status == "publicada" } -> "Publicado · guardia completa de 24 h"
            specialRows.any { it.status == "provisional" } -> "Provisional · doble de la hora festiva"
            else -> "Derivada · doble de la hora festiva"
        }
        earnings.add(
            ReceiptLineItem(
                label = "Guardias de días especiales",
                amount = result.specialGuards,
                note = specialNote,
            ),
        )
    }
    if (result.extra > 0.0 || o.extra != null) {
        earnings.add(
            ReceiptLineItem(
                label = "Paga extraordinaria",
                amount = result.extra,
                note = if (o.extra != null) "Manual" else "Provisional · ponderada por curso",
                badge = if (o.extra != null) "Manual" else "Provisional",
            ),
        )
    }
    if (state.vacation.enabled) {
        earnings.add(
            ReceiptLineItem(
                label = "Compensación vacacional",
                amount = result.vacation,
                note = "Manual · media y fracción introducidas",
            ),
        )
    }
    if (state.otherGross > 0.0) {
        earnings.add(
            ReceiptLineItem(
                label = "Otros devengos",
                amount = state.otherGross,
                note = "Manual · sujetos a IRPF y cotización",
            ),
        )
    }

    val deductions = mutableListOf<ReceiptLineItem>()
    if (o.ss != null) {
        deductions.add(
            ReceiptLineItem(
                label = "Cotizaciones Seguridad Social",
                amount = result.ss,
                note = "Manual · cuota total",
                badge = "Manual",
            ),
        )
    } else {
        deductions.add(
            ReceiptLineItem(
                label = "Contingencias comunes (4,70 %)",
                amount = result.contributions.common,
                note = "Estimadas · bases por mes de devengo",
            ),
        )
        val unempPct = formatNumber(state.profile.unemploymentRate)
        deductions.add(
            ReceiptLineItem(
                label = "Desempleo ($unempPct %)",
                amount = result.contributions.unemployment,
                note = if (state.profile.unemploymentRate == SS_UNEMPLOYMENT_RATE_REDUCED) {
                    "Supuesto específico"
                } else {
                    "MIR temporal ordinario"
                },
                badge = if (state.profile.unemploymentRate == SS_UNEMPLOYMENT_RATE_REDUCED) "Manual" else null,
            ),
        )
        deductions.add(
            ReceiptLineItem(
                label = "Formación profesional (0,10 %)",
                amount = result.contributions.training,
                note = "Estimadas · base AT/EP",
            ),
        )
        deductions.add(
            ReceiptLineItem(
                label = "MEI",
                amount = result.contributions.mei,
                note = if (is2027) "Publicado · RDL 46/2026 (0,17 %)" else "Publicado · Orden PJC/297/2026 (0,15 %)",
            ),
        )
        if (result.contributions.solidarity > 0.0) {
            deductions.add(
                ReceiptLineItem(
                    label = "Cotización de solidaridad",
                    amount = result.contributions.solidarity,
                    note = if (is2027) "Provisional · reparto derivado" else "Publicado · Orden PJC/297/2026",
                ),
            )
        }
    }
    deductions.add(
        ReceiptLineItem(
            label = "IRPF (${formatNumber(result.rate)} %)",
            amount = result.withheld,
            note = if (o.tax != null) "Manual" else "Estimación · algoritmo AEAT ${state.month.take(4)}",
            badge = if (o.tax != null) "Manual" else null,
        ),
    )
    if (state.otherDeductions > 0.0) {
        deductions.add(
            ReceiptLineItem(
                label = "Otros descuentos",
                amount = state.otherDeductions,
                note = "Manual",
            ),
        )
    }

    val totalDeductions = round(result.ss + result.withheld + result.otherDeductions)
    return ReceiptModel(
        title = "Recibo de nómina MIR Madrid",
        monthLabel = formatMonthLabel(state.month),
        gradeLabel = formatGradeText(state),
        badges = badges,
        earnings = earnings,
        deductions = deductions,
        gross = result.gross,
        totalDeductions = totalDeductions,
        net = result.net,
        balances = receiptBalances(result, state),
    )
}
