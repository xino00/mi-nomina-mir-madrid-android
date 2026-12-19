package es.sermas.nominamir.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.sermas.nominamir.R
import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.CalculationResult
import es.sermas.nominamir.core.DecimalParse
import es.sermas.nominamir.core.IssuedComparison
import es.sermas.nominamir.core.Overrides
import es.sermas.nominamir.core.Profile
import es.sermas.nominamir.core.REVIEW_DATE
import es.sermas.nominamir.core.ReceiptLineItem
import es.sermas.nominamir.core.ReceiptModel
import es.sermas.nominamir.core.SOURCES
import es.sermas.nominamir.core.addMonth
import es.sermas.nominamir.core.fixedAt
import es.sermas.nominamir.core.formatEur
import es.sermas.nominamir.core.formatMonthLabel
import es.sermas.nominamir.core.formatNumber
import es.sermas.nominamir.core.formatReviewDateNumeric
import es.sermas.nominamir.core.gradeOn
import es.sermas.nominamir.core.modeLabel
import es.sermas.nominamir.core.monthDays
import es.sermas.nominamir.core.parseDecimal
import es.sermas.nominamir.core.sourceByKey
import es.sermas.nominamir.core.validDate
import es.sermas.nominamir.ui.NominaUiState
import es.sermas.nominamir.ui.components.ExpandableSection
import es.sermas.nominamir.ui.components.PaperStamp
import es.sermas.nominamir.ui.components.StatusTag
import es.sermas.nominamir.ui.components.TagStyle
import es.sermas.nominamir.ui.components.copyReceiptToClipboard
import es.sermas.nominamir.ui.components.openExternalUrl
import es.sermas.nominamir.ui.components.shareReceiptText
import es.sermas.nominamir.ui.theme.AmountHeroStyle
import es.sermas.nominamir.ui.theme.AmountRowStyle
import es.sermas.nominamir.ui.theme.LocalNominaColors

@Composable
fun ReceiptScreen(
    uiState: NominaUiState,
    onGoToProfile: () -> Unit,
    onQuickConfigure: () -> Unit,
    onGoToMonth: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(16.dp)
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!uiState.state.configured && uiState.state.mode == AppMode.ESTIMATE) {
            OnboardingBanner(
                onGoToProfile = onGoToProfile,
                onQuickConfigure = onQuickConfigure
            )
        }

        PaperReceiptCard(
            uiState = uiState,
            onGoToMonth = onGoToMonth,
            onCopy = {
                val msg = copyReceiptToClipboard(context, uiState.receiptText)
                onMessage(msg)
            },
            onShare = {
                shareReceiptText(context, uiState.receiptText)?.let(onMessage)
            },
            onOpenUrl = { url ->
                openExternalUrl(context, url)?.let(onMessage)
            }
        )

        if (uiState.state.mode == AppMode.RECONCILE) {
            uiState.issuedComparison?.let { comparison ->
                IssuedComparisonCard(
                    uiState = uiState,
                    comparison = comparison
                )
            }
        }

        NoticesAndSourcesCard(
            warnings = uiState.calculation.warnings,
            onOpenUrl = { url ->
                openExternalUrl(context, url)?.let(onMessage)
            }
        )

        Text(
            text = "Revisión normativa: ${formatReviewDateNumeric(REVIEW_DATE)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingBanner(
    onGoToProfile: () -> Unit,
    onQuickConfigure: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Configura tu residencia para calcular",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Revisa tu curso (R1–R5), fechas y situación fiscal en Perfil, o inicia el cálculo con los valores por defecto (R1 desde enero de 2026).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onGoToProfile,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Ir a Perfil")
                }
                OutlinedButton(
                    onClick = onQuickConfigure,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Usar por defecto")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaperReceiptCard(
    uiState: NominaUiState,
    onGoToMonth: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val extendedColors = LocalNominaColors.current
    val isReconcile = uiState.state.mode == AppMode.RECONCILE
    val model = uiState.receiptModel
    val calc = uiState.calculation

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = extendedColors.receiptPaper,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.receipt_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    val meta = if (isReconcile) {
                        "Importes transcritos de tu recibo"
                    } else if (model != null) {
                        "${model.monthLabel.replaceFirstChar { it.uppercaseChar() }} · ${model.gradeLabel}"
                    } else {
                        formatMonthLabel(uiState.state.month).replaceFirstChar { it.uppercaseChar() }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                PaperStamp(
                    text = stringResource(
                        if (isReconcile) R.string.badge_reconcile else R.string.badge_estimate
                    )
                )
            }

            if (!isReconcile && model != null && model.badges.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    model.badges.forEach { badge ->
                        val style = when {
                            badge.contains("Manual", ignoreCase = true) -> TagStyle.MANUAL
                            badge.contains("Provisional", ignoreCase = true) ||
                                badge.contains("+4,5", ignoreCase = true) -> TagStyle.PROVISIONAL
                            else -> TagStyle.NEUTRAL
                        }
                        StatusTag(text = badge, style = style)
                    }
                }
            }

            if (isReconcile) {
                ReconcileReceiptBody(
                    uiState = uiState,
                    onGoToMonth = onGoToMonth
                )
            } else {
                val activeErrors = if (uiState.state.configured) calc.errors else emptyList()
                if (activeErrors.isNotEmpty()) {
                    ReceiptErrorBox(
                        errors = activeErrors,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                if (model != null && calc.hasValue && calc.errors.isEmpty()) {
                    EstimateReceiptBody(
                        model = model,
                        calc = calc,
                        is2027 = uiState.state.month >= "2027-01"
                    )

                    ExpandableSection(
                        title = stringResource(R.string.receipt_full_calc),
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        FullCalculationDetails(
                            uiState = uiState,
                            calc = calc,
                            onOpenUrl = onOpenUrl
                        )
                    }
                } else {
                    NetSummaryBlock(
                        label = stringResource(R.string.receipt_net_label),
                        amount = "—",
                        note = if (!uiState.state.configured) {
                            "Guarda tu configuración en Perfil para ver el desglose."
                        } else {
                            "Corrige los avisos indicados para calcular el líquido."
                        }
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    enabled = uiState.receiptText.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_copy_receipt))
                }
                Button(
                    onClick = onShare,
                    enabled = uiState.receiptText.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share_receipt))
                }
            }
        }
    }
}

@Composable
private fun EstimateReceiptBody(
    model: ReceiptModel,
    calc: CalculationResult,
    is2027: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeaderBar(title = "Devengos")
        model.earnings.forEachIndexed { index, item ->
            ReceiptRow(item = item, shaded = index % 2 == 0, negative = false)
        }
        TotalSubRow(label = "Total devengado", amount = formatEur(model.gross))

        Spacer(modifier = Modifier.height(10.dp))

        SectionHeaderBar(title = "Deducciones (SS e IRPF)")
        model.deductions.forEachIndexed { index, item ->
            ReceiptRow(item = item, shaded = index % 2 == 0, negative = true)
        }
        TotalSubRow(label = "Total deducciones", amount = "−${formatEur(model.totalDeductions)}")

        Spacer(modifier = Modifier.height(12.dp))

        val note = when {
            !model.balances -> "Atención: revisa los importes introducidos."
            is2027 -> "Estimación 2027 con sueldo y bases mínimas provisionales; tope máximo (${formatEur(5340.90)}) y algoritmo AEAT 2027 publicados."
            else -> "Estimación con normativa publicada en 2026 y retención mínima del 15 % por relación laboral especial."
        }
        NetSummaryBlock(
            label = stringResource(R.string.receipt_net_label),
            amount = formatEur(calc.net),
            note = note
        )
    }
}

@Composable
private fun ReconcileReceiptBody(
    uiState: NominaUiState,
    onGoToMonth: () -> Unit
) {
    val comparison = uiState.issuedComparison
    val rec = comparison?.reconciliation
    val errors = rec?.errors.orEmpty()

    if (errors.isNotEmpty()) {
        ReceiptErrorBox(
            errors = errors,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        TextButton(
            onClick = onGoToMonth,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .heightIn(min = 48.dp)
        ) {
            Text("Introducir importes en Mes")
        }
    }

    val net = rec?.net
    if (net != null) {
        val r = uiState.state.reconcile
        val grossVal = (parseDecimal(r.gross) as? DecimalParse.Valid)?.value ?: 0.0
        val ssVal = (parseDecimal(r.ss) as? DecimalParse.Valid)?.value ?: 0.0
        val withheldVal = (parseDecimal(r.withheld) as? DecimalParse.Valid)?.value ?: 0.0
        val otherVal = (parseDecimal(r.otherDeductions) as? DecimalParse.Valid)?.value ?: 0.0
        val totalDed = ssVal + withheldVal + otherVal

        Column(modifier = Modifier.fillMaxWidth()) {
            SectionHeaderBar(title = "Conceptos transcritos")
            ReceiptRow(
                item = ReceiptLineItem(label = "Total devengado", amount = grossVal, badge = "Manual"),
                shaded = true,
                negative = false
            )
            ReceiptRow(
                item = ReceiptLineItem(label = "Seguridad Social", amount = ssVal, note = "Deducción (negativo si es devolución)", badge = "Manual"),
                shaded = false,
                negative = false
            )
            ReceiptRow(
                item = ReceiptLineItem(label = "IRPF retenido", amount = withheldVal, note = "Deducción (negativo si es devolución)", badge = "Manual"),
                shaded = true,
                negative = false
            )
            ReceiptRow(
                item = ReceiptLineItem(label = "Demás descuentos", amount = otherVal, note = "Deducción (negativo si es devolución)", badge = "Manual"),
                shaded = false,
                negative = false
            )
            TotalSubRow(label = "Total deducciones", amount = formatEur(totalDed))
            Spacer(modifier = Modifier.height(10.dp))

            val diff = rec.difference
            val note = when {
                diff == null -> "Comprobación: ${formatEur(grossVal)} − (${formatEur(ssVal)}) − (${formatEur(withheldVal)}) − (${formatEur(otherVal)}) = ${formatEur(net)}."
                diff == 0.0 -> "Coincide al céntimo con el líquido declarado. ${formatEur(grossVal)} − (${formatEur(ssVal)}) − (${formatEur(withheldVal)}) − (${formatEur(otherVal)}) = ${formatEur(net)}."
                else -> "Diferencia (calculado menos declarado): ${formatEur(diff)}. Ecuación: ${formatEur(grossVal)} − (${formatEur(ssVal)}) − (${formatEur(withheldVal)}) − (${formatEur(otherVal)}) = ${formatEur(net)}."
            }
            NetSummaryBlock(
                label = "Líquido calculado",
                amount = formatEur(net),
                note = note
            )
        }
    } else {
        NetSummaryBlock(
            label = "Líquido calculado",
            amount = "—",
            note = "Introduce los cuatro totales en la pestaña Mes para comprobar la nómina."
        )
    }
}

@Composable
private fun IssuedComparisonCard(
    uiState: NominaUiState,
    comparison: IssuedComparison
) {
    val extendedColors = LocalNominaColors.current
    val calc = uiState.calculation
    val rec = comparison.reconciliation
    val netDiff = comparison.netDiff

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Tabla de diferencias (emitida − estimada)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            if (netDiff == null || !calc.hasValue || rec.errors.isNotEmpty()) {
                Text(
                    text = if (!calc.hasValue) {
                        "Para comparar con la estimación, completa primero tu perfil y evita errores en el mes."
                    } else {
                        "Completa los cuatro totales de la nómina emitida en la pestaña Mes."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val compactTable = maxWidth < 330.dp || fontScale > 1.25f
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!compactTable) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Concepto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1.2f)
                                )
                                Text(
                                    text = "Estimada",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Diferencia",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        DiffTableRow("Total devengado", calc.gross, comparison.grossDiff, compact = compactTable)
                        DiffTableRow("Seguridad Social", calc.ss, comparison.ssDiff, compact = compactTable)
                        DiffTableRow("IRPF retenido", calc.withheld, comparison.withheldDiff, compact = compactTable)
                        DiffTableRow("Otros descuentos", calc.otherDeductions, comparison.otherDeductionsDiff, compact = compactTable)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        DiffTableRow("Líquido a percibir", calc.net, netDiff, bold = true, compact = compactTable)
                    }
                }
                StatusTag(
                    text = if (netDiff == 0.0) "Conciliación exacta" else "Revisa las diferencias",
                    style = if (netDiff == 0.0) TagStyle.SUCCESS else TagStyle.PROVISIONAL,
                    modifier = Modifier.padding(top = 4.dp)
                )
                val recDiff = rec.difference
                if (recDiff != null && recDiff != 0.0) {
                    Text(
                        text = "Aviso: el líquido declarado en el papel difiere en ${formatEur(recDiff)} respecto a la suma de sus columnas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (netDiff == 0.0) {
                    Text(
                        text = "La nómina emitida coincide con la estimación al céntimo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extendedColors.success
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiffTableRow(
    label: String,
    estimated: Double,
    diff: Double?,
    bold: Boolean = false,
    compact: Boolean = false
) {
    val weight = if (bold) FontWeight.SemiBold else FontWeight.Normal
    val diffText = diff?.let { if (it > 0.0) "+${formatEur(it)}" else formatEur(it) } ?: "—"
    val diffColor = if (diff == null || diff == 0.0) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.primary
    }

    if (compact) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = weight)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Est.: ${formatEur(estimated)}",
                    style = AmountRowStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = weight),
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Dif.: $diffText",
                    style = AmountRowStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = weight),
                    color = diffColor,
                    softWrap = false
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = weight),
                modifier = Modifier.weight(1.2f)
            )
            Text(
                text = formatEur(estimated),
                style = AmountRowStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = weight),
                textAlign = TextAlign.End,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = diffText,
                style = AmountRowStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = weight),
                color = diffColor,
                textAlign = TextAlign.End,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SectionHeaderBar(title: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReceiptRow(
    item: ReceiptLineItem,
    shaded: Boolean,
    negative: Boolean
) {
    val extendedColors = LocalNominaColors.current
    val bg = if (shaded) extendedColors.pijama else extendedColors.receiptPaper
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                item.badge?.let { badge ->
                    StatusTag(
                        text = badge,
                        style = if (badge == "Manual") TagStyle.MANUAL else TagStyle.PROVISIONAL
                    )
                }
            }
            if (!item.note.isNullOrBlank()) {
                Text(
                    text = item.note.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = if (negative && item.amount != 0.0) "−${formatEur(item.amount)}" else formatEur(item.amount),
            style = AmountRowStyle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            softWrap = false
        )
    }
}

@Composable
private fun TotalSubRow(label: String, amount: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = amount,
                style = AmountRowStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NetSummaryBlock(
    label: String,
    amount: String,
    note: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(modifier = Modifier.height(1.dp))
        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .alignByBaseline()
                    .padding(end = 12.dp)
            )
            Text(
                text = amount,
                style = AmountHeroStyle,
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = false,
                modifier = Modifier.alignByBaseline()
            )
        }
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun ReceiptErrorBox(
    errors: List<String>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            errors.forEach { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun FullCalculationDetails(
    uiState: NominaUiState,
    calc: CalculationResult,
    onOpenUrl: (String) -> Unit
) {
    val state = uiState.state
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DetailBlockTitle("Del bruto al líquido")
        Text(
            text = "${formatEur(calc.gross)} × ${formatNumber(calc.rate)} % = ${formatEur(calc.withheld)} de IRPF.\n" +
                "${formatEur(calc.gross)} − ${formatEur(calc.ss)} (SS) − ${formatEur(calc.withheld)} (IRPF) − ${formatEur(calc.otherDeductions)} (otros) = ${formatEur(calc.net)}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Retribuciones por días de alta (mes parcial o cambio de curso)
        val hasMidMonthChange = state.profile.gradeDates.any {
            it.startsWith(state.month) && it.length == 10 && !it.endsWith("-01")
        }
        if (calc.fixed.activeDays > 0 && (calc.fixed.activeDays != calc.fixed.days || hasMidMonthChange)) {
            DetailBlockTitle("Retribuciones por días de alta")
            payPeriodsLines(listOf(state.month), state.month, state.profile, state.overrides).forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Paga extra ponderada
        if (calc.extra > 0.0 && state.overrides.extra == null) {
            val accrualMonths = List(6) { i -> addMonth(state.month, i - 6) }
            DetailBlockTitle("Paga extra estimada")
            Text(
                text = "De ${formatMonthLabel(accrualMonths.first())} a ${formatMonthLabel(accrualMonths.last())}, valorada al mes de cobro.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            payPeriodsLines(accrualMonths, state.month, state.profile, state.overrides).forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Compensación vacacional
        if (state.vacation.enabled) {
            DetailBlockTitle("Compensación vacacional")
            Text(
                text = "Media introducida ${formatEur(state.vacation.average)} × fracción ${formatNumber(state.vacation.fraction)} = ${formatEur(calc.vacation)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        calc.annual?.let { annual ->
            DetailBlockTitle("Previsión anual (${state.month.take(4)})")
            DetailLine("Meses activos en el año", "${annual.activeMonths}")
            DetailLine(
                "Bruto anual previsto",
                "${formatEur(annual.gross)} (${if (state.profile.forecast.grossOverride != null) "manual" else "estimado"})"
            )
            DetailLine(
                "Cotizaciones anuales previstas",
                "${formatEur(annual.ss)} (${if (state.profile.forecast.ssOverride != null) "manual" else "estimadas"})"
            )
        }

        if (state.overrides.tax == null) {
            calc.tax?.let { tax ->
                DetailBlockTitle("Cálculo de retención IRPF")
                DetailLine("Rendimiento neto del trabajo", formatEur(tax.rnt))
                DetailLine("Gastos generales", formatEur(tax.expenses))
                DetailLine("Reducción por rendimientos", formatEur(tax.reduction))
                DetailLine("Base liquidable", formatEur(tax.base))
                DetailLine("Mínimo personal", formatEur(5550.0))
                if (tax.workIncomeRelief > 0.0) {
                    DetailLine("Deducción REDUSMI (RDL 38/2026)", formatEur(tax.workIncomeRelief))
                }
                DetailLine("Cuota íntegra / límite", formatEur(tax.quota))
                DetailLine("Umbral exento (sit. ${state.profile.situation})", formatEur(tax.threshold))
                if (tax.regularize) {
                    DetailLine("Bruto pendiente", formatEur(tax.remainingGross))
                    DetailLine("Retenciones acumuladas", formatEur(tax.previousWithholding))
                }
                DetailLine("Tipo antes de límites", "${formatNumber(tax.rateBeforeLimits)} %")
                DetailLine("Tipo aplicado (mín. 15 %)", "${formatNumber(tax.rate)} %")
            }
        } else {
            DetailBlockTitle("Retención IRPF")
            Text(
                text = "Se ha aplicado el tipo manual del ${formatNumber(state.overrides.tax ?: 0.0)} %.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.overrides.ss == null) {
            DetailBlockTitle("Cotizaciones a la Seguridad Social")
            val c = calc.contributions
            DetailLine("Contingencias comunes (4,70 %)", formatEur(c.common))
            DetailLine("Desempleo (${formatNumber(state.profile.unemploymentRate)} %)", formatEur(c.unemployment))
            DetailLine("Formación profesional (0,10 %)", formatEur(c.training))
            DetailLine("MEI", formatEur(c.mei))
            DetailLine("Solidaridad", formatEur(c.solidarity))
            DetailLine("Prorrata de pagas extras", formatEur(calc.prorata))

            calc.parts.forEach { part ->
                val p = part.parameters
                val isInc = part.beforeTotal != null
                Text(
                    text = "${part.kind} · ${formatMonthLabel(part.month)} (${p.contributionDays} días)\n" +
                        "Base CC${if (isInc) " adic." else ""}: ${formatEur(part.ccBase)} · Base CP: ${formatEur(part.atBase)}\n" +
                        "Mín. CC ${formatEur(p.minimumCc)} · Mín. CP ${formatEur(p.minimumAt)} · Tope ${formatEur(p.maximum)}\n" +
                        "MEI ${formatNumber(p.meiRate)} % · Cuota: ${formatEur(part.total)}" +
                        if (isInc) " (antes ${formatEur(part.beforeTotal ?: 0.0)} → después ${formatEur(part.afterTotal ?: 0.0)})" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                part.solidarityAmounts.forEachIndexed { idx, amount ->
                    if (amount > 0.0) {
                        val base = part.solidarityBases.getOrNull(idx) ?: 0.0
                        val rate = p.solidarityRates.getOrNull(idx) ?: 0.0
                        Text(
                            text = "  · Solidaridad tramo ${idx + 1}: base ${formatEur(base)} × ${formatNumber(rate)} % = ${formatEur(amount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            DetailBlockTitle("Cotizaciones a la Seguridad Social")
            Text(
                text = "Se ha descontado la cuota manual total de ${formatEur(calc.ss)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (calc.rows.isNotEmpty()) {
            DetailBlockTitle("Guardias incluidas en esta nómina")
            calc.rows.forEach { row ->
                val detail = if (row.shiftAmount != null) {
                    "Guardia completa de 24 h"
                } else {
                    "${formatNumber(row.hours)} h × ${formatNumber(row.rate ?: 0.0)} €/h"
                }
                Text(
                    text = "• ${row.date} · R${row.grade} · ${modeLabel(row.mode) ?: row.mode}: $detail = ${formatEur(row.gross ?: 0.0)} (${row.status})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOfNotNull(
                    row.source?.let { it to "Tabla vigente" },
                    row.specialRule?.let { it to "Regla días especiales" },
                    row.projectionRule?.let { it to "Proyección +4,5 %" }
                ).forEach { (key, prefix) ->
                    sourceByKey(key)?.let { src ->
                        TextButton(
                            onClick = { onOpenUrl(src.url) },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "$prefix: ${src.title}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        val appliedRefs = collectAppliedSourceKeys(uiState, calc)
        if (appliedRefs.isNotEmpty()) {
            DetailBlockTitle("Fuentes aplicadas al recibo")
            appliedRefs.forEach { key ->
                sourceByKey(key)?.let { src ->
                    TextButton(
                        onClick = { onOpenUrl(src.url) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = src.title,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

private fun payPeriodsLines(
    months: List<String>,
    payMonth: String,
    profile: Profile,
    overrides: Overrides
): List<String> {
    val daysByGrade = LinkedHashMap<Int, Int>()
    var totalDays = 0
    for (m in months) {
        val count = monthDays(m)
        totalDays += count
        for (day in 1..count) {
            val date = "$m-${day.toString().padStart(2, '0')}"
            if (!validDate(date)) continue
            val g = gradeOn(date, profile)
            if (g > 0) {
                daysByGrade[g] = (daysByGrade[g] ?: 0) + 1
            }
        }
    }
    return daysByGrade.map { (grade, active) ->
        val f = fixedAt("$payMonth-01", grade, overrides)
        "R$grade: $active/$totalDays días × (${formatEur(f.salary)} sueldo + ${formatEur(f.training)} complemento)"
    }
}

private fun collectAppliedSourceKeys(uiState: NominaUiState, calc: CalculationResult): Set<String> {
    val state = uiState.state
    val o = state.overrides
    val refs = LinkedHashSet<String>()
    if (calc.fixed.activeDays > 0) {
        if (o.salary == null) {
            refs.add("salary")
            if (state.month >= "2027-01") {
                refs.add("salary2027")
                refs.add("estatutario")
            }
        }
        if (o.training == null) {
            refs.add(if (state.month >= "2027-01") "training" else "salary")
        }
    }
    if (calc.extra > 0.0 && o.extra == null) {
        refs.add("salary")
        refs.add("residence")
    }
    if (state.vacation.enabled) {
        refs.add("salary")
    }
    for (row in calc.rows) {
        row.source?.let(refs::add)
        row.specialRule?.let(refs::add)
        row.projectionRule?.let {
            refs.add(it)
            refs.add("salary2027")
        }
    }
    if (o.ss == null) {
        refs.add("mirContract")
        if (calc.parts.any { it.parameters.year == 2026 }) refs.add("ss")
        if (calc.parts.any { it.parameters.year == 2027 }) {
            refs.add("ss2027")
            refs.add("ss")
            refs.add("lgss")
            refs.add("smi2027")
        }
        if (calc.parts.any { it.parameters.contributionDays < 30 }) {
            refs.add("partialBases")
        }
    }
    if (o.tax == null) {
        refs.add(if (state.month >= "2027-01") "aeat2027" else "aeat")
        refs.add("irpf")
        if (state.month >= "2027-01") refs.add("tax2027")
    }
    return refs
}

@Composable
private fun DetailBlockTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = AmountRowStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = false
        )
    }
}

@Composable
private fun NoticesAndSourcesCard(
    warnings: List<String>,
    onOpenUrl: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ExpandableSection(
                title = stringResource(R.string.receipt_warnings_title),
                summary = if (warnings.isEmpty()) "Alcance" else "${warnings.size} avisos"
            ) {
                warnings.forEach { w ->
                    Text(
                        text = "• $w",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(R.string.receipt_limits_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ExpandableSection(
                title = stringResource(R.string.receipt_sources_title),
                summary = "${SOURCES.size} referencias"
            ) {
                SOURCES.forEachIndexed { index, source ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = source.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusTag(
                                text = stringResource(
                                    if (source.status == "provisional") {
                                        R.string.badge_provisional
                                    } else {
                                        R.string.badge_published
                                    }
                                ),
                                style = if (source.status == "provisional") TagStyle.PROVISIONAL else TagStyle.NEUTRAL
                            )
                        }
                        Text(
                            text = "${source.location} · Efectos desde ${source.from}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                onClick = { onOpenUrl(source.url) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Abrir fuente oficial",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
