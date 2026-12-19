package es.sermas.nominamir.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.sermas.nominamir.R
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.core.FamilySituation
import es.sermas.nominamir.core.GuardTiming
import es.sermas.nominamir.core.REVIEW_DATE
import es.sermas.nominamir.core.SS_UNEMPLOYMENT_RATE_REDUCED
import es.sermas.nominamir.core.SS_UNEMPLOYMENT_RATE_STANDARD
import es.sermas.nominamir.core.formatReviewDateNumeric
import es.sermas.nominamir.ui.NominaUiState
import es.sermas.nominamir.ui.NominaViewModel
import es.sermas.nominamir.ui.StorageStatus
import es.sermas.nominamir.ui.components.ExpandableSection
import es.sermas.nominamir.ui.components.IsoDateField
import es.sermas.nominamir.ui.components.SectionCard
import es.sermas.nominamir.ui.components.SelectorDropdown
import es.sermas.nominamir.ui.components.StrictDecimalField

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    uiState: NominaUiState,
    viewModel: NominaViewModel,
    onSaved: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(16.dp)
) {
    val state = uiState.state
    val profile = state.profile

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uiState.profileValidationErrors.isNotEmpty()) {
            ReceiptErrorBox(errors = uiState.profileValidationErrors)
        }

        SectionCard(
            title = "Residencia y fechas de curso",
            subtitle = "Indica tu curso actual y cuándo empezó. Las demás fechas se proponen solas; revísalas con tu contrato."
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (1..5).forEach { grade ->
                    FilterChip(
                        selected = uiState.anchorGrade == grade,
                        onClick = { viewModel.setAnchorGrade(grade) },
                        label = { Text("R$grade") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            IsoDateField(
                label = "Inicio de R${uiState.anchorGrade}",
                value = uiState.anchorDate,
                onValueChange = viewModel::setAnchorDate,
                error = uiState.anchorDateError
            )

            OutlinedButton(
                onClick = viewModel::applySuggestedGradeDates,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_suggest_dates))
            }

            ExpandableSection(
                title = "Fechas de inicio R1–R5 y fin de residencia",
                initiallyExpanded = uiState.gradeDateErrors.any { it != null } ||
                    uiState.endDateError != null ||
                    uiState.profileValidationErrors.any { it.contains("R") || it.contains("residencia") || it.contains("cursos") }
            ) {
                (0..4).forEach { idx ->
                    IsoDateField(
                        label = "Inicio de R${idx + 1}" + if (idx == 0) " (obligatorio)" else "",
                        value = profile.gradeDates.getOrNull(idx).orEmpty(),
                        onValueChange = { viewModel.setGradeDate(idx, it) },
                        error = uiState.gradeDateErrors.getOrNull(idx)
                    )
                }
                IsoDateField(
                    label = "Fin de residencia (opcional)",
                    value = profile.endDate,
                    onValueChange = viewModel::setEndDate,
                    error = uiState.endDateError,
                    supportingHint = "Útil si terminas antes de 2027-12 para no proyectar sueldo después."
                )
            }
        }

        SectionCard(
            title = "IRPF y situación fiscal",
            subtitle = "El cálculo automático cubre el supuesto ordinario de retenciones AEAT 2026–2027."
        ) {
            val selectedSituation = FamilySituation.fromProfile(profile.situation, profile.supported)
            SelectorDropdown(
                label = "Situación familiar para IRPF",
                options = FamilySituation.entries,
                selected = selectedSituation,
                optionLabel = { it.label },
                onSelect = viewModel::setFamilySituation
            )

            Text(
                text = "Cubre: menor de 65 años, sin hijos ni ascendientes a cargo, sin discapacidad, movilidad geográfica, pensiones ni deducción de vivienda previa a 2013; residencia en territorio común (fuera de Ceuta, Melilla y La Palma). Mínimo del 15 % por relación laboral especial.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (selectedSituation == FamilySituation.OTHER) {
                Text(
                    text = "Has seleccionado «Otra situación»: introduce tu porcentaje de IRPF a mano en Mes → Sobrescrituras manuales.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            ExpandableSection(
                title = "Previsión anual de guardias (para afinar el IRPF)",
                initiallyExpanded = uiState.forecastErrors.isNotEmpty() ||
                    uiState.accumulatedGrossError != null ||
                    uiState.accumulatedWithheldError != null ||
                    uiState.profileValidationErrors.any { it.contains("acumulad") }
            ) {
                Text(
                    text = "Patrón anual repartido entre los meses activos. En 2026 añade cobros de guardias de 2025 en «Otros ingresos anuales» si corresponde.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val annualFields = listOf(
                    Triple("labour", "Horas laborables al año", "h"),
                    Triple("holiday", "Horas festivas al año", "h"),
                    Triple("locatedLabour", "Horas localizadas laborables", "h"),
                    Triple("locatedHoliday", "Horas localizadas festivas", "h"),
                    Triple("specialGross", "Importe anual especiales (€)", "€"),
                    Triple("otherGross", "Otros ingresos anuales sujetos (€)", "€")
                )
                annualFields.forEach { (keyName, label, suffix) ->
                    StrictDecimalField(
                        label = label,
                        value = uiState.forecastTexts[keyName].orEmpty(),
                        onValueChange = { viewModel.setForecastField(keyName, it) },
                        error = uiState.forecastErrors[keyName],
                        suffix = suffix
                    )
                }

                StrictDecimalField(
                    label = "Bruto anual total previsto (€)",
                    value = uiState.forecastTexts["grossOverride"].orEmpty(),
                    onValueChange = { viewModel.setForecastField("grossOverride", it) },
                    error = uiState.forecastErrors["grossOverride"],
                    placeholder = "Automático",
                    allowResetToAuto = true,
                    isManual = profile.forecast.grossOverride != null,
                    onResetToAuto = { viewModel.resetForecastOverride("grossOverride") },
                    suffix = "€"
                )
                StrictDecimalField(
                    label = "Cotizaciones anuales previstas (€)",
                    value = uiState.forecastTexts["ssOverride"].orEmpty(),
                    onValueChange = { viewModel.setForecastField("ssOverride", it) },
                    error = uiState.forecastErrors["ssOverride"],
                    placeholder = "Automático",
                    allowResetToAuto = true,
                    isManual = profile.forecast.ssOverride != null,
                    onResetToAuto = { viewModel.resetForecastOverride("ssOverride") },
                    suffix = "€"
                )

                SwitchRow(
                    title = "Afinar con acumulados previos",
                    subtitle = "Estima el tipo restante con el bruto e IRPF ya cobrados este año.",
                    checked = profile.accumulated.enabled,
                    onCheckedChange = viewModel::setAccumulatedEnabled
                )

                if (profile.accumulated.enabled) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(2026, 2027).forEachIndexed { idx, year ->
                            SegmentedButton(
                                selected = profile.accumulated.year == year,
                                onClick = { viewModel.setAccumulatedYear(year) },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = year.toString(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    StrictDecimalField(
                        label = "Bruto ya cobrado (€)",
                        value = uiState.accumulatedGrossText,
                        onValueChange = viewModel::setAccumulatedGross,
                        error = uiState.accumulatedGrossError,
                        suffix = "€"
                    )
                    StrictDecimalField(
                        label = "IRPF ya retenido (€)",
                        value = uiState.accumulatedWithheldText,
                        onValueChange = viewModel::setAccumulatedWithheld,
                        error = uiState.accumulatedWithheldError,
                        suffix = "€"
                    )
                }
            }
        }

        SectionCard(
            title = "Cotización, pagas y guardias",
            subtitle = "Ajustes generales del contrato MIR SERMAS."
        ) {
            val unemploymentOptions = listOf(
                SS_UNEMPLOYMENT_RATE_STANDARD to "1,60 % · MIR temporal ordinario",
                SS_UNEMPLOYMENT_RATE_REDUCED to "1,55 % · discapacidad ≥ 33 % o ajuste"
            )
            val selectedUnemp = unemploymentOptions.firstOrNull { it.first == profile.unemploymentRate }
                ?: unemploymentOptions.first()
            SelectorDropdown(
                label = "Tipo de desempleo",
                options = unemploymentOptions,
                selected = selectedUnemp,
                optionLabel = { it.second },
                onSelect = { viewModel.setUnemploymentRate(it.first) }
            )

            Text(
                text = "Pagas extraordinarias: en SERMAS MIR se abonan en 2 pagas semestrales (junio y diciembre, RD 1146/2006 art. 7.2) con prorrata 2/12 en cotizaciones. Puedes sobrescribir su importe en Mes → Sobrescrituras manuales.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SelectorDropdown(
                label = "Pago habitual de guardias",
                options = GuardTiming.entries,
                selected = GuardTiming.fromDelay(state.delay),
                optionLabel = { it.label },
                onSelect = { viewModel.setDelay(it.delayMonths) }
            )

            SwitchRow(
                title = "Proyectar +4,5 % en guardias de 2027",
                subtitle = "Actualización provisional pendiente de tabla definitiva SERMAS.",
                checked = state.projectGuardIncrease2027,
                onCheckedChange = viewModel::setProjectGuardIncrease2027
            )
        }

        SectionCard(
            title = "Apariencia",
            subtitle = "Elige el tema visual de la aplicación."
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AppTheme.entries.forEachIndexed { index, theme ->
                    SegmentedButton(
                        selected = state.theme == theme,
                        onClick = { viewModel.setTheme(theme) },
                        shape = SegmentedButtonDefaults.itemShape(index, AppTheme.entries.size),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = theme.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Button(
            onClick = { onSaved(viewModel.saveProfileAndCalculate()) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text("Guardar configuración y ver nómina")
        }

        val storageMessage = when (uiState.storageStatus) {
            StorageStatus.OK -> stringResource(R.string.storage_local_ok)
            StorageStatus.CORRUPT_RECOVERED -> stringResource(R.string.storage_corrupt)
            StorageStatus.WRITE_ERROR -> stringResource(R.string.storage_write_error)
        }
        Text(
            text = storageMessage,
            style = MaterialTheme.typography.bodySmall,
            color = if (uiState.storageStatus == StorageStatus.OK) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        OutlinedButton(
            onClick = viewModel::requestReset,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.action_reset_data))
        }

        Text(
            text = "Revisión normativa: ${formatReviewDateNumeric(REVIEW_DATE)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}
