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
    errors: MutableList<String>,
): Long? {
    if (value == null) {
        if (!optional) {
            errors.add("Introduce el importe de «$label», también si es cero.")
        }
        return null
    }
    if (!value.isFinite() || abs(value) > 1_000_000.0) {
        errors.add("Revisa «$label». Admite importes entre −1.000.000 y 1.000.000 €.")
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
 * en la columna de descuentos. El líquido declarado es opcional.
 */
fun reconcileReceipt(receipt: ReceiptInput): ReceiptReconciliation {
    val errors = mutableListOf<String>()
    val gross = checkField(receipt.gross, "total devengado", false, errors)
    val ss = checkField(receipt.ss, "cotizaciones del trabajador", false, errors)
    val withheld = checkField(receipt.withheld, "IRPF retenido", false, errors)
    val otherDeductions = checkField(receipt.otherDeductions, "otros descuentos", false, errors)
    val declaredNet = checkField(receipt.declaredNet, "líquido declarado", true, errors)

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
    val badges = mutableListOf<String>()
    if (state.month.startsWith("2027")) badges.add("Provisional 2027")
    if (result.parts.any { it.parameters.status.hasProvisional() }) badges.add("SS provisional")
    if (state.overrides.anySome()) badges.add("Ajustes manuales")
    if (result.rows.any { it.projectionRule != null }) badges.add("+4,5 % guardias")
    if (badges.isEmpty()) badges.add("Normativa publicada")

    val earnings = mutableListOf(
        ReceiptLineItem(
            label = "Sueldo base",
            amount = result.fixed.salary,
            badge = if (state.overrides.salary != null) "Manual" else null,
        ),
        ReceiptLineItem(
            label = "Complemento de grado formativo",
            amount = result.fixed.training,
            badge = if (state.overrides.training != null) "Manual" else null,
        ),
        ReceiptLineItem(
            label = "Guardias ordinarias",
            amount = result.ordinaryGuards,
        ),
    )
    if (result.rows.any { isSpecialMode(it.mode) }) {
        earnings.add(
            ReceiptLineItem(
                label = "Guardias de días especiales",
                amount = result.specialGuards,
            ),
        )
    }
    if (result.extra > 0.0 || state.overrides.extra != null) {
        earnings.add(
            ReceiptLineItem(
                label = "Paga extraordinaria",
                amount = result.extra,
                badge = if (state.overrides.extra != null) "Manual" else "Provisional",
            ),
        )
    }
    if (state.vacation.enabled) {
        earnings.add(
            ReceiptLineItem(
                label = "Compensación vacacional",
                amount = result.vacation,
            ),
        )
    }
    if (state.otherGross > 0.0) {
        earnings.add(
            ReceiptLineItem(
                label = "Otros devengos",
                amount = state.otherGross,
            ),
        )
    }

    val deductions = mutableListOf<ReceiptLineItem>()
    if (state.overrides.ss != null) {
        deductions.add(
            ReceiptLineItem(
                label = "Cotizaciones Seguridad Social",
                amount = result.ss,
                badge = "Manual",
            ),
        )
    } else {
        deductions.add(ReceiptLineItem("Contingencias comunes (4,70 %)", result.contributions.common))
        val unempPct = formatNumber(state.profile.unemploymentRate)
        deductions.add(
            ReceiptLineItem(
                label = "Desempleo ($unempPct %)",
                amount = result.contributions.unemployment,
                badge = if (state.profile.unemploymentRate == SS_UNEMPLOYMENT_RATE_REDUCED) "Manual" else null,
            ),
        )
        deductions.add(ReceiptLineItem("Formación profesional (0,10 %)", result.contributions.training))
        deductions.add(ReceiptLineItem("MEI", result.contributions.mei))
        if (result.contributions.solidarity > 0.0) {
            deductions.add(ReceiptLineItem("Cotización de solidaridad", result.contributions.solidarity))
        }
    }
    deductions.add(
        ReceiptLineItem(
            label = "IRPF (${formatNumber(result.rate)} %)",
            amount = result.withheld,
            badge = if (state.overrides.tax != null) "Manual" else null,
        ),
    )
    if (state.otherDeductions > 0.0) {
        deductions.add(ReceiptLineItem("Otros descuentos", state.otherDeductions))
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
