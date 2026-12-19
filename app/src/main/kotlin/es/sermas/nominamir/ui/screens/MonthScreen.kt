package es.sermas.nominamir.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.sermas.nominamir.R
import es.sermas.nominamir.core.ALL_MONTHS
import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.DecimalParse
import es.sermas.nominamir.core.GuardTiming
import es.sermas.nominamir.core.ROW_MODES
import es.sermas.nominamir.core.SPECIAL_MODES
import es.sermas.nominamir.core.activeGradesIn
import es.sermas.nominamir.core.defaultSpecialHours
import es.sermas.nominamir.core.formatEur
import es.sermas.nominamir.core.formatMonthLabel
import es.sermas.nominamir.core.formatNumber
import es.sermas.nominamir.core.gradeOn
import es.sermas.nominamir.core.modeLabel
import es.sermas.nominamir.core.parseDecimal
import es.sermas.nominamir.core.rateFor
import es.sermas.nominamir.core.round
import es.sermas.nominamir.core.specialDayLabel
import es.sermas.nominamir.core.specialDayName
import es.sermas.nominamir.core.weekdayEs
import es.sermas.nominamir.ui.GuardRowDraft
import es.sermas.nominamir.ui.NominaUiState
import es.sermas.nominamir.ui.NominaViewModel
import es.sermas.nominamir.ui.components.ExpandableSection
import es.sermas.nominamir.ui.components.IsoDateField
import es.sermas.nominamir.ui.components.SectionCard
import es.sermas.nominamir.ui.components.SelectorDropdown
import es.sermas.nominamir.ui.components.StrictDecimalField
import es.sermas.nominamir.ui.formatDraftDouble

@Composable
fun MonthScreen(
    uiState: NominaUiState,
    viewModel: NominaViewModel,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(16.dp)
) {
    val state = uiState.state

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionCard(
            title = "Modo y mes de cobro",
            subtitle = "Selecciona el mes (enero 2026 – diciembre 2027) y si deseas estimar o comprobar una nómina emitida."
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AppMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.mode == mode,
                        onClick = { viewModel.setMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, AppMode.entries.size),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (mode == AppMode.ESTIMATE) "Estimar" else "Comprobar",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = viewModel::previousMonth,
                    enabled = uiState.canGoPreviousMonth,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_prev_month)
                    )
                }
                SelectorDropdown(
                    label = "Mes de cobro",
                    options = ALL_MONTHS,
                    selected = state.month,
                    optionLabel = { formatMonthLabel(it).replaceFirstChar { c -> c.uppercaseChar() } },
                    onSelect = viewModel::selectMonth,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = viewModel::nextMonth,
                    enabled = uiState.canGoNextMonth,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.action_next_month)
                    )
                }
            }

            if (state.mode == AppMode.ESTIMATE) {
                val worked = uiState.workedMonth
                Text(
                    text = if (worked != null) {
                        "Cobras las guardias trabajadas en ${formatMonthLabel(worked)}."
                    } else {
                        "Selecciona un mes válido."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SelectorDropdown(
                    label = "Pago de guardias",
                    options = GuardTiming.entries,
                    selected = GuardTiming.fromDelay(state.delay),
                    optionLabel = { it.label },
                    onSelect = { viewModel.setDelay(it.delayMonths) }
                )

                SwitchRow(
                    title = "Proyectar +4,5 % en guardias de 2027",
                    subtitle = "Estimación pendiente de tabla definitiva SERMAS; no afecta a 2026 ni a tarifas manuales.",
                    checked = state.projectGuardIncrease2027,
                    onCheckedChange = viewModel::setProjectGuardIncrease2027
                )
            }
        }

        if (state.mode == AppMode.RECONCILE) {
            ReconcileInputsCard(uiState = uiState, viewModel = viewModel)
        } else {
            OrdinaryHoursCard(uiState = uiState, viewModel = viewModel)

            if (uiState.visibleSpecialDates.isNotEmpty()) {
                SpecialDaysCard(uiState = uiState, viewModel = viewModel)
            }

            DatedGuardRowsCard(uiState = uiState, viewModel = viewModel)

            AdjustmentsCard(uiState = uiState, viewModel = viewModel)

            OverridesCard(uiState = uiState, viewModel = viewModel)
        }
    }
}

@Composable
private fun OrdinaryHoursCard(
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    val state = uiState.state
    val worked = uiState.workedMonth
    val activeWorked = worked?.let { activeGradesIn(it, state.profile) }
    val effDate = activeWorked?.firstActiveDate ?: worked?.let { "$it-01" }
    val grade = effDate?.let { gradeOn(it, state.profile) } ?: 0

    fun rateHint(mode: String): String {
        if (activeWorked == null || effDate == null) return "Tarifa pendiente"
        if (activeWorked.grades.size > 1) return "Cambio de curso: usa guardias por fecha"
        val manual = state.overrides.byMode(mode)
        if (manual != null && !manual.isFinite()) return "Tarifa manual no válida"
        val info = rateFor(
            date = effDate,
            grade = grade,
            mode = mode,
            manual = manual,
            hours = 0.0,
            projectGuardIncrease2027 = state.projectGuardIncrease2027
        )
        val rate = info.rate
        return if (rate != null && rate.isFinite()) {
            "${formatNumber(rate)} €/h · R$grade · ${info.status}"
        } else {
            "Tarifa pendiente"
        }
    }

    SectionCard(
        title = "Horas de guardia presencial",
        subtitle = "Solo presencia física (admite decimales con coma o punto). Si cambia tu curso a mitad de mes, usa «Guardias por fecha» y deja estas casillas a 0."
    ) {
        StrictDecimalField(
            label = "Horas laborables",
            value = uiState.hoursLabourText,
            onValueChange = viewModel::setHoursLabour,
            error = uiState.hoursLabourError,
            supportingHint = rateHint("labour"),
            suffix = "h"
        )
        StrictDecimalField(
            label = "Horas sábados, domingos y festivos",
            value = uiState.hoursHolidayText,
            onValueChange = viewModel::setHoursHoliday,
            error = uiState.hoursHolidayError,
            supportingHint = rateHint("holiday"),
            suffix = "h"
        )
    }
}

@Composable
private fun SpecialDaysCard(
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    val state = uiState.state
    val worked = uiState.workedMonth ?: return
    val tableMissing = uiState.visibleSpecialDates.any { date ->
        SPECIAL_MODES.all { mode ->
            val manual = state.overrides.byMode(mode)
            if (manual != null && !manual.isFinite()) {
                false
            } else {
                rateFor(
                    date = date,
                    grade = gradeOn(date, state.profile),
                    mode = mode,
                    manual = manual,
                    hours = defaultSpecialHours(date),
                    projectGuardIncrease2027 = state.projectGuardIncrease2027
                ).rate == null
            }
        }
    }
    val chosenMissing = uiState.visibleSpecialDates.any { date ->
        val mode = uiState.specialDayDrafts[date]?.mode.orEmpty()
        if (mode.isEmpty()) {
            false
        } else {
            val manual = state.overrides.byMode(mode)
            if (manual != null && !manual.isFinite()) {
                true
            } else {
                rateFor(
                    date = date,
                    grade = gradeOn(date, state.profile),
                    mode = mode,
                    manual = manual,
                    hours = defaultSpecialHours(date),
                    projectGuardIncrease2027 = state.projectGuardIncrease2027
                ).rate == null
            }
        }
    }
    var ratesExpanded by rememberSaveable {
        mutableStateOf(
            tableMissing ||
                chosenMissing ||
                state.overrides.special != null ||
                state.overrides.locatedSpecial != null
        )
    }
    LaunchedEffect(worked, tableMissing, chosenMissing) {
        if (tableMissing || chosenMissing) {
            ratesExpanded = true
        }
    }

    SectionCard(
        title = "Días especiales de ${formatMonthLabel(worked)}",
        subtitle = "Al doble de la hora festiva (localizada a la mitad). Por defecto 24 h (17 h desde septiembre de 2027 por el RD 951/2026), editable de 0 a 24 h. No sumes estas horas a las casillas anteriores."
    ) {
        uiState.visibleSpecialDates.forEachIndexed { index, date ->
            key(date) {
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val draft = uiState.specialDayDrafts[date]
                val mode = draft?.mode.orEmpty()
                val enabled = mode.isNotEmpty()
                val defaultHours = defaultSpecialHours(date)
                val mmdd = date.substring(5)
                val name = specialDayName(mmdd) ?: "Día especial"
                val grade = gradeOn(date, state.profile)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${weekdayEs(date).replaceFirstChar { it.uppercaseChar() }}, ${specialDayLabel(date)} de ${date.take(4)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                viewModel.setSpecialDayMode(
                                    date = date,
                                    mode = if (checked) "special" else ""
                                )
                            },
                            modifier = Modifier.semantics {
                                contentDescription = "Activar guardia en $name"
                            }
                        )
                    }

                    if (enabled) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            listOf("special" to "Presencial", "locatedSpecial" to "Localizada")
                                .forEachIndexed { btnIndex, (keyMode, label) ->
                                    SegmentedButton(
                                        selected = mode == keyMode,
                                        onClick = { viewModel.setSpecialDayMode(date, keyMode) },
                                        shape = SegmentedButtonDefaults.itemShape(btnIndex, 2),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                        }

                        val hoursText = draft?.hoursText ?: formatDraftDouble(defaultHours)
                        StrictDecimalField(
                            label = "Horas en $name",
                            value = hoursText,
                            onValueChange = { viewModel.setSpecialDayHours(date, it) },
                            error = draft?.hoursError,
                            supportingHint = "Por defecto: ${formatDraftDouble(defaultHours)} h (rango 0–24 h)",
                            suffix = "h"
                        )

                        val parsedHours = (parseDecimal(hoursText) as? DecimalParse.Valid)?.value
                        val manualRate = state.overrides.byMode(mode)
                        val summaryText = when {
                            manualRate != null && !manualRate.isFinite() ->
                                "Tarifa especial manual no válida."
                            parsedHours == null || !parsedHours.isFinite() || parsedHours < 0.0 || parsedHours > 24.0 ->
                                "Revisa las horas (0–24 h)."
                            else -> {
                                val info = rateFor(
                                    date = date,
                                    grade = grade,
                                    mode = mode,
                                    manual = manualRate,
                                    hours = parsedHours,
                                    projectGuardIncrease2027 = state.projectGuardIncrease2027
                                )
                                val shift = info.shiftAmount
                                val rate = info.rate
                                when {
                                    rate == null -> info.reason ?: "Tarifa pendiente: indica tarifa de tu centro."
                                    !rate.isFinite() -> "Tarifa especial manual no válida."
                                    shift != null && shift.isFinite() -> "Guardia completa de 24 h = ${formatEur(shift)} · R$grade"
                                    else -> {
                                        val product = parsedHours * rate
                                        if (product.isFinite()) {
                                            "${formatNumber(parsedHours)} h × ${formatNumber(rate)} €/h = ${formatEur(round(product))} · R$grade · ${info.status}"
                                        } else {
                                            "Revisa las horas o la tarifa introducida."
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = specialDayPreviewText(
                                date = date,
                                grade = grade,
                                defaultHours = defaultHours,
                                uiState = uiState
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        ExpandableSection(
            title = "Tarifa especial de tu centro",
            expanded = ratesExpanded,
            onExpandedChange = { ratesExpanded = it }
        ) {
            Text(
                text = "Sustituye la tarifa derivada en todos los días especiales de este mes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StrictDecimalField(
                label = "Presencial especial (€/h)",
                value = uiState.overrideTexts["special"].orEmpty(),
                onValueChange = { viewModel.setOverride("special", it) },
                error = uiState.overrideErrors["special"],
                placeholder = "Automático",
                allowResetToAuto = true,
                isManual = state.overrides.special != null,
                onResetToAuto = { viewModel.resetOverride("special") },
                suffix = "€/h"
            )
            StrictDecimalField(
                label = "Localizada especial (€/h)",
                value = uiState.overrideTexts["locatedSpecial"].orEmpty(),
                onValueChange = { viewModel.setOverride("locatedSpecial", it) },
                error = uiState.overrideErrors["locatedSpecial"],
                placeholder = "Automático",
                allowResetToAuto = true,
                isManual = state.overrides.locatedSpecial != null,
                onResetToAuto = { viewModel.resetOverride("locatedSpecial") },
                suffix = "€/h"
            )
        }
    }
}

private fun specialDayPreviewText(
    date: String,
    grade: Int,
    defaultHours: Double,
    uiState: NominaUiState
): String {
    val state = uiState.state
    val parts = SPECIAL_MODES.map { mode ->
        val label = if (mode == "special") "Presencial" else "Localizada"
        val manual = state.overrides.byMode(mode)
        if (manual != null && !manual.isFinite()) {
            "$label: tarifa manual no válida"
        } else {
            val info = rateFor(
                date = date,
                grade = grade,
                mode = mode,
                manual = manual,
                hours = defaultHours,
                projectGuardIncrease2027 = state.projectGuardIncrease2027
            )
            val rate = info.rate
            val shift = info.shiftAmount
            when {
                rate == null -> "$label sin tarifa"
                !rate.isFinite() -> "$label: tarifa no válida"
                shift != null && shift.isFinite() -> "$label ${formatEur(shift)}"
                else -> {
                    val product = defaultHours * rate
                    if (product.isFinite()) {
                        "$label ${formatEur(round(product))}"
                    } else {
                        "$label: revisa la tarifa"
                    }
                }
            }
        }
    }
    return "Sin guardia · referencia ${formatDraftDouble(defaultHours)} h: ${parts.joinToString(" · ")} (R$grade)."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatedGuardRowsCard(
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    SectionCard(
        title = "Guardias por fecha",
        subtitle = "Para guardias localizadas, cambios de curso a mitad de mes o tarifas distintas por fecha. Se suman a las horas generales."
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.addGuardRow() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_add_row))
            }
            OutlinedButton(
                onClick = viewModel::suggestTypicalGuardDates,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sugerir fechas típicas")
            }
        }

        if (uiState.rowDrafts.isEmpty()) {
            Text(
                text = "Sin tramos añadidos. Pulsa «Añadir tramo» o «Sugerir fechas típicas».",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            uiState.rowDrafts.forEachIndexed { index, draft ->
                key(draft.id) {
                    GuardRowItemCard(
                        index = index,
                        draft = draft,
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun GuardRowItemCard(
    index: Int,
    draft: GuardRowDraft,
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    val state = uiState.state
    val modes = if (draft.mode in ROW_MODES) ROW_MODES else ROW_MODES + draft.mode
    val rowModel = state.rows.getOrNull(index)
    val grade = gradeOn(draft.date, state.profile)
    val summary = if (rowModel != null && draft.dateError == null && draft.hoursError == null && draft.rateError == null) {
        val manual = rowModel.rate
        if (manual != null && !manual.isFinite()) {
            "Tarifa manual no válida."
        } else {
            val info = rateFor(
                date = draft.date,
                grade = grade,
                mode = draft.mode,
                manual = manual,
                hours = rowModel.hours,
                projectGuardIncrease2027 = state.projectGuardIncrease2027
            )
            val rate = info.rate
            val shift = info.shiftAmount
            when {
                shift != null && shift.isFinite() -> "${formatEur(shift)} · guardia 24 h · R$grade"
                rate != null && rate.isFinite() -> "${formatNumber(rate)} €/h × ${formatNumber(rowModel.hours)} h · R$grade · ${info.status}"
                else -> info.reason ?: "Tarifa pendiente"
            }
        }
    } else {
        "Revisa los datos de este tramo."
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tramo ${index + 1}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                IconButton(
                    onClick = { viewModel.deleteGuardRow(draft.id) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar tramo ${index + 1}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            SelectorDropdown(
                label = "Modalidad",
                options = modes,
                selected = draft.mode,
                optionLabel = { modeLabel(it) ?: it },
                onSelect = { viewModel.updateGuardRow(id = draft.id, mode = it) }
            )

            IsoDateField(
                label = "Fecha trabajada",
                value = draft.date,
                onValueChange = { viewModel.updateGuardRow(id = draft.id, date = it) },
                error = draft.dateError
            )

            StrictDecimalField(
                label = "Horas",
                value = draft.hoursText,
                onValueChange = { viewModel.updateGuardRow(id = draft.id, hoursText = it) },
                error = draft.hoursError,
                suffix = "h"
            )

            StrictDecimalField(
                label = "Tarifa final del centro (opcional)",
                value = draft.rateText,
                onValueChange = { viewModel.updateGuardRow(id = draft.id, rateText = it) },
                error = draft.rateError,
                placeholder = "Automática si hay tabla",
                allowResetToAuto = true,
                isManual = rowModel?.rate != null,
                onResetToAuto = { viewModel.resetGuardRowRate(draft.id) },
                suffix = "€/h"
            )

            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdjustmentsCard(
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    val state = uiState.state
    SectionCard(
        title = "Ajustes del mes",
        subtitle = "Otros conceptos sujetos a cotización/IRPF, descuentos tras IRPF y compensación vacacional."
    ) {
        StrictDecimalField(
            label = "Otros devengos sujetos (€)",
            value = uiState.otherGrossText,
            onValueChange = viewModel::setOtherGross,
            error = uiState.otherGrossError,
            suffix = "€"
        )
        StrictDecimalField(
            label = "Otros descuentos tras IRPF (€)",
            value = uiState.otherDeductionsText,
            onValueChange = viewModel::setOtherDeductions,
            error = uiState.otherDeductionsError,
            suffix = "€"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SwitchRow(
            title = "Añadir compensación vacacional",
            subtitle = "Se suma a las guardias usando la media y fracción que indiques (no aplica divisores ocultos).",
            checked = state.vacation.enabled,
            onCheckedChange = viewModel::setVacationEnabled
        )

        if (state.vacation.enabled) {
            StrictDecimalField(
                label = "Media de guardias (6 meses anteriores)",
                value = uiState.vacationAverageText,
                onValueChange = viewModel::setVacationAverage,
                error = uiState.vacationAverageError,
                suffix = "€"
            )
            StrictDecimalField(
                label = "Fracción del mes de vacaciones (0–1)",
                value = uiState.vacationFractionText,
                onValueChange = viewModel::setVacationFraction,
                error = uiState.vacationFractionError,
                supportingHint = "Un mes completo equivale a 1."
            )
        }

        OutlinedButton(
            onClick = viewModel::resetMonthAdjustments,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.action_reset_month))
        }
    }
}

@Composable
private fun OverridesCard(
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    val o = uiState.state.overrides
    val fields = listOf(
        Triple("tax", "IRPF manual (%)", "%") to (o.tax != null),
        Triple("ss", "Cotizaciones totales (€)", "€") to (o.ss != null),
        Triple("salary", "Sueldo mensual (€)", "€") to (o.salary != null),
        Triple("training", "Complemento formativo (€)", "€") to (o.training != null),
        Triple("extra", "Paga extra (€)", "€") to (o.extra != null),
        Triple("prorata", "Prorrata de extras para SS (€)", "€") to (o.prorata != null),
        Triple("labour", "Tarifa presencial laborable (€/h)", "€/h") to (o.labour != null),
        Triple("holiday", "Tarifa presencial festiva (€/h)", "€/h") to (o.holiday != null)
    )

    SectionCard(
        title = "Sobrescrituras manuales",
        subtitle = "Vacío significa automático. Un cero escrito es un ajuste manual válido. Si introduces un valor no válido, nunca vuelve a automático."
    ) {
        ExpandableSection(
            title = "Editar sobrescrituras",
            summary = if (o.anySome()) "Activas" else "Automático",
            initiallyExpanded = o.anySome() || uiState.overrideErrors.isNotEmpty()
        ) {
            fields.forEach { (meta, isManual) ->
                val (keyName, label, suffix) = meta
                StrictDecimalField(
                    label = label,
                    value = uiState.overrideTexts[keyName].orEmpty(),
                    onValueChange = { viewModel.setOverride(keyName, it) },
                    error = uiState.overrideErrors[keyName],
                    placeholder = "Automático",
                    allowResetToAuto = true,
                    isManual = isManual,
                    onResetToAuto = { viewModel.resetOverride(keyName) },
                    suffix = suffix
                )
            }
        }
    }
}

@Composable
private fun ReconcileInputsCard(
    uiState: NominaUiState,
    viewModel: NominaViewModel
) {
    val r = uiState.state.reconcile
    SectionCard(
        title = "Totales de la nómina emitida",
        subtitle = "Copia los totales del recibo. Escribe las deducciones en positivo y las devoluciones en negativo (usa el botón ± si tu teclado no muestra el signo). Si un concepto no figura, escribe 0."
    ) {
        StrictDecimalField(
            label = "Total devengado",
            value = r.gross,
            onValueChange = { viewModel.setReconcileField("gross", it) },
            error = uiState.reconcileErrors["gross"],
            allowNegative = true,
            suffix = "€"
        )
        StrictDecimalField(
            label = "Cuotas del trabajador a la SS",
            value = r.ss,
            onValueChange = { viewModel.setReconcileField("ss", it) },
            error = uiState.reconcileErrors["ss"],
            allowNegative = true,
            suffix = "€"
        )
        StrictDecimalField(
            label = "IRPF retenido",
            value = r.withheld,
            onValueChange = { viewModel.setReconcileField("withheld", it) },
            error = uiState.reconcileErrors["withheld"],
            allowNegative = true,
            suffix = "€"
        )
        StrictDecimalField(
            label = "Demás descuentos",
            value = r.otherDeductions,
            onValueChange = { viewModel.setReconcileField("otherDeductions", it) },
            error = uiState.reconcileErrors["otherDeductions"],
            allowNegative = true,
            suffix = "€"
        )
        StrictDecimalField(
            label = "Líquido declarado (opcional)",
            value = r.declaredNet,
            onValueChange = { viewModel.setReconcileField("declaredNet", it) },
            error = uiState.reconcileErrors["declaredNet"],
            allowNegative = true,
            supportingHint = "Si lo introduces, comprobaremos si el recibo cuadra al céntimo.",
            suffix = "€"
        )
        TextButton(
            onClick = viewModel::clearReconcileFields,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("Limpiar importes")
        }
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}
