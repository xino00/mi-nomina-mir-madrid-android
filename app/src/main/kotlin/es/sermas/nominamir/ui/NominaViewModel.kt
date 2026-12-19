package es.sermas.nominamir.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import es.sermas.nominamir.core.ALL_MONTHS
import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.AppState
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.core.CalculationResult
import es.sermas.nominamir.core.DecimalParse
import es.sermas.nominamir.core.FamilySituation
import es.sermas.nominamir.core.GuardRowInput
import es.sermas.nominamir.core.IssuedComparison
import es.sermas.nominamir.core.ReceiptInput
import es.sermas.nominamir.core.ReceiptModel
import es.sermas.nominamir.core.ReconcileState
import es.sermas.nominamir.core.SpecialDayEntry
import es.sermas.nominamir.core.addMonth
import es.sermas.nominamir.core.annualForecast
import es.sermas.nominamir.core.buildReceiptModel
import es.sermas.nominamir.core.calculate
import es.sermas.nominamir.core.compareWithIssued
import es.sermas.nominamir.core.daysInYearMonth
import es.sermas.nominamir.core.defaultSpecialHours
import es.sermas.nominamir.core.defaultState
import es.sermas.nominamir.core.formatEur
import es.sermas.nominamir.core.formatReceiptText
import es.sermas.nominamir.core.gradeOn
import es.sermas.nominamir.core.isValidMonth
import es.sermas.nominamir.core.modeLabel
import es.sermas.nominamir.core.parseDecimal
import es.sermas.nominamir.core.reconcileReceipt
import es.sermas.nominamir.core.round
import es.sermas.nominamir.core.specialDaysIn
import es.sermas.nominamir.core.suggestTypicalDates
import es.sermas.nominamir.core.validDate
import es.sermas.nominamir.core.validate
import es.sermas.nominamir.data.StateRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigDecimal
import kotlin.math.abs

enum class MainTab {
    RECEIPT,
    MONTH,
    PROFILE
}

enum class StorageStatus {
    OK,
    CORRUPT_RECOVERED,
    WRITE_ERROR
}

data class GuardRowDraft(
    val id: Long,
    val date: String,
    val mode: String,
    val hoursText: String,
    val rateText: String,
    val dateError: String? = null,
    val hoursError: String? = null,
    val rateError: String? = null
)

data class SpecialDayDraft(
    val date: String,
    val mode: String,
    val hoursText: String,
    val hoursError: String? = null
)

data class NominaUiState(
    val state: AppState = defaultState(),
    val calculation: CalculationResult = calculate(defaultState()),
    val receiptModel: ReceiptModel? = null,
    val issuedComparison: IssuedComparison? = null,
    val receiptText: String = "",
    val selectedTab: MainTab = MainTab.RECEIPT,
    val storageStatus: StorageStatus = StorageStatus.OK,
    val showResetDialog: Boolean = false,
    val isLoaded: Boolean = false,
    val hoursLabourText: String = "0",
    val hoursLabourError: String? = null,
    val hoursHolidayText: String = "0",
    val hoursHolidayError: String? = null,
    val otherGrossText: String = "0",
    val otherGrossError: String? = null,
    val otherDeductionsText: String = "0",
    val otherDeductionsError: String? = null,
    val vacationAverageText: String = "0",
    val vacationAverageError: String? = null,
    val vacationFractionText: String = "1",
    val vacationFractionError: String? = null,
    val overrideTexts: Map<String, String> = defaultOverrideTexts(defaultState()),
    val overrideErrors: Map<String, String> = emptyMap(),
    val forecastTexts: Map<String, String> = defaultForecastTexts(defaultState()),
    val forecastErrors: Map<String, String> = emptyMap(),
    val accumulatedGrossText: String = "0",
    val accumulatedGrossError: String? = null,
    val accumulatedWithheldText: String = "0",
    val accumulatedWithheldError: String? = null,
    val specialDayDrafts: Map<String, SpecialDayDraft> = defaultSpecialDayDrafts(defaultState()),
    val rowDrafts: List<GuardRowDraft> = emptyList(),
    val reconcileErrors: Map<String, String> = emptyMap(),
    val profileValidationErrors: List<String> = emptyList(),
    val anchorGrade: Int = 1,
    val anchorDate: String = "2026-01-01",
    val anchorDateError: String? = null,
    val gradeDateErrors: List<String?> = List(5) { null },
    val endDateError: String? = null
) {
    val workedMonth: String?
        get() = if (isValidMonth(state.month)) addMonth(state.month, -state.delay) else null

    val visibleSpecialDates: List<String>
        get() = workedMonth?.let { specialDaysIn(it, state.profile) } ?: emptyList()

    val hasEstimateInputErrors: Boolean
        get() {
            val visible = visibleSpecialDates.toSet()
            val specialInvalid = specialDayDrafts.any { (date, draft) ->
                date in visible && draft.mode.isNotEmpty() && draft.hoursError != null
            }
            val vacationInvalid = state.vacation.enabled &&
                (vacationAverageError != null || vacationFractionError != null)
            val accumulatedInvalid = state.profile.accumulated.enabled &&
                (accumulatedGrossError != null || accumulatedWithheldError != null)
            return hoursLabourError != null ||
                hoursHolidayError != null ||
                otherGrossError != null ||
                otherDeductionsError != null ||
                vacationInvalid ||
                overrideErrors.isNotEmpty() ||
                forecastErrors.isNotEmpty() ||
                accumulatedInvalid ||
                specialInvalid ||
                rowDrafts.any { it.dateError != null || it.hoursError != null || it.rateError != null } ||
                gradeDateErrors.any { it != null } ||
                endDateError != null
        }

    val hasReconcileInputErrors: Boolean
        get() = reconcileErrors.isNotEmpty()

    val hasProfileInputErrors: Boolean
        get() {
            val accumulatedInvalid = state.profile.accumulated.enabled &&
                (accumulatedGrossError != null || accumulatedWithheldError != null)
            return gradeDateErrors.any { it != null } ||
                endDateError != null ||
                forecastErrors.isNotEmpty() ||
                accumulatedInvalid ||
                profileValidationErrors.isNotEmpty()
        }

    val hasInputErrors: Boolean
        get() = hasEstimateInputErrors || hasReconcileInputErrors

    val canGoPreviousMonth: Boolean
        get() = ALL_MONTHS.indexOf(state.month) > 0

    val canGoNextMonth: Boolean
        get() = ALL_MONTHS.indexOf(state.month).let { it >= 0 && it < ALL_MONTHS.lastIndex }
}

class NominaViewModel(
    private val repository: StateRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private var nextRowId: Long = 1L
    private val storageMutex = Mutex()
    private var mutationVersion: Long = 0L
    private var latestSaveVersion: Long = 0L
    private var latestResetVersion: Long = 0L
    private var lastValidReconcile: ReconcileState = defaultState().reconcile

    private val _uiState = MutableStateFlow(
        buildUiStateFromAppState(
            appState = defaultState(),
            selectedTab = savedTab(),
            showResetDialog = savedStateHandle[KEY_SHOW_RESET_DIALOG] ?: false,
            isLoaded = false
        ).let { base ->
            val savedAnchorGrade = savedStateHandle.get<Int>(KEY_ANCHOR_GRADE)?.coerceIn(1, 5)
            val savedAnchorDate = savedStateHandle.get<String>(KEY_ANCHOR_DATE)
            base.copy(
                anchorGrade = savedAnchorGrade ?: base.anchorGrade,
                anchorDate = savedAnchorDate ?: base.anchorDate,
                anchorDateError = validateOptionalDate(savedAnchorDate ?: base.anchorDate)
            )
        }
    )
    val uiState: StateFlow<NominaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = storageMutex.withLock {
                repository.load()
            }
            // No pisar cambios que el usuario (o un test) ya haya hecho antes de terminar load().
            if (mutationVersion == 0L) {
                lastValidReconcile = loaded.state.reconcile
                val status = if (loaded.error) StorageStatus.CORRUPT_RECOVERED else StorageStatus.OK
                val rebuilt = buildUiStateFromAppState(
                    appState = loaded.state,
                    storageStatus = status,
                    selectedTab = _uiState.value.selectedTab,
                    showResetDialog = _uiState.value.showResetDialog,
                    isLoaded = true
                )
                val savedAnchorGrade = savedStateHandle.get<Int>(KEY_ANCHOR_GRADE)?.coerceIn(1, 5)
                val savedAnchorDate = savedStateHandle.get<String>(KEY_ANCHOR_DATE)
                val restored = if (savedAnchorGrade != null || savedAnchorDate != null) {
                    val date = savedAnchorDate ?: rebuilt.anchorDate
                    rebuilt.copy(
                        anchorGrade = savedAnchorGrade ?: rebuilt.anchorGrade,
                        anchorDate = date,
                        anchorDateError = validateOptionalDate(date)
                    )
                } else {
                    rebuilt
                }
                _uiState.value = restored
            } else {
                _uiState.value = _uiState.value.copy(isLoaded = true)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        savedStateHandle[KEY_SELECTED_TAB] = tab.name
        _uiState.value = _uiState.value.copy(selectedTab = tab)
    }

    fun selectMonth(month: String) {
        if (month !in ALL_MONTHS) return
        val current = _uiState.value
        val updatedStateBase = current.state.copy(month = month)
        val (cleanState, cleanDrafts) = sanitizeHiddenSpecialDays(updatedStateBase, current.specialDayDrafts)
        val revalidatedRows = revalidateRowDrafts(cleanState.rows, current.rowDrafts, month)
        commit(
            current.copy(
                state = cleanState,
                specialDayDrafts = cleanDrafts,
                rowDrafts = revalidatedRows
            ),
            persist = true
        )
    }

    fun previousMonth() {
        val idx = ALL_MONTHS.indexOf(_uiState.value.state.month)
        if (idx > 0) selectMonth(ALL_MONTHS[idx - 1])
    }

    fun nextMonth() {
        val idx = ALL_MONTHS.indexOf(_uiState.value.state.month)
        if (idx >= 0 && idx < ALL_MONTHS.lastIndex) selectMonth(ALL_MONTHS[idx + 1])
    }

    fun setMode(mode: AppMode) {
        val current = _uiState.value
        commit(current.copy(state = current.state.copy(mode = mode)), persist = true)
    }

    fun setDelay(delay: Int) {
        val coerced = delay.coerceIn(0, 2)
        val current = _uiState.value
        val updatedStateBase = current.state.copy(delay = coerced)
        val (cleanState, cleanDrafts) = sanitizeHiddenSpecialDays(updatedStateBase, current.specialDayDrafts)
        val revalidatedRows = revalidateRowDrafts(cleanState.rows, current.rowDrafts, cleanState.month)
        commit(
            current.copy(
                state = cleanState,
                specialDayDrafts = cleanDrafts,
                rowDrafts = revalidatedRows
            ),
            persist = true
        )
    }

    fun setProjectGuardIncrease2027(enabled: Boolean) {
        val current = _uiState.value
        commit(
            current.copy(state = current.state.copy(projectGuardIncrease2027 = enabled)),
            persist = true
        )
    }

    fun setHoursLabour(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 744.0, checkCents = false)
        commit(
            current.copy(
                hoursLabourText = text,
                hoursLabourError = parsed.error,
                state = current.state.copy(
                    hours = current.state.hours.copy(labour = parsed.value ?: Double.NaN)
                )
            ),
            persist = parsed.error == null
        )
    }

    fun setHoursHoliday(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 744.0, checkCents = false)
        commit(
            current.copy(
                hoursHolidayText = text,
                hoursHolidayError = parsed.error,
                state = current.state.copy(
                    hours = current.state.hours.copy(holiday = parsed.value ?: Double.NaN)
                )
            ),
            persist = parsed.error == null
        )
    }

    fun setSpecialDayMode(date: String, mode: String) {
        val current = _uiState.value
        val defaultHours = defaultSpecialHours(date)
        val existingDraft = current.specialDayDrafts[date]
            ?: SpecialDayDraft(
                date = date,
                mode = "",
                hoursText = formatDraftDouble(defaultHours)
            )
        val existingEntry = current.state.specialDays[date]
            ?: SpecialDayEntry(mode = "", hours = defaultHours)

        val disabling = mode.isEmpty()
        val hasInvalidHours = existingDraft.hoursError != null ||
            !existingEntry.hours.isFinite() ||
            existingEntry.hours < 0.0 ||
            existingEntry.hours > 24.0
        val nextHours = if (disabling && hasInvalidHours) defaultHours else existingEntry.hours
        val nextHoursText = if (disabling && hasInvalidHours) formatDraftDouble(defaultHours) else existingDraft.hoursText
        val nextHoursError = if (disabling) null else existingDraft.hoursError

        val updatedDraft = existingDraft.copy(
            mode = mode,
            hoursText = nextHoursText,
            hoursError = nextHoursError
        )
        val updatedEntry = existingEntry.copy(mode = mode, hours = nextHours)
        val nextDrafts = current.specialDayDrafts + (date to updatedDraft)
        val nextEntries = current.state.specialDays + (date to updatedEntry)
        commit(
            current.copy(
                specialDayDrafts = nextDrafts,
                state = current.state.copy(specialDays = nextEntries)
            ),
            persist = nextHoursError == null
        )
    }

    fun setSpecialDayHours(date: String, text: String) {
        val current = _uiState.value
        val existingDraft = current.specialDayDrafts[date]
            ?: SpecialDayDraft(
                date = date,
                mode = current.state.specialDays[date]?.mode.orEmpty(),
                hoursText = text
            )
        val parsed = parseBoundedDecimal(
            text = text,
            nullable = false,
            min = 0.0,
            max = 24.0,
            checkCents = false,
            rangeHint = "Entre 0 y 24 horas."
        )
        val updatedDraft = existingDraft.copy(hoursText = text, hoursError = parsed.error)
        val existingEntry = current.state.specialDays[date]
            ?: SpecialDayEntry(mode = existingDraft.mode, hours = defaultSpecialHours(date))
        val updatedEntry = existingEntry.copy(hours = parsed.value ?: Double.NaN)
        val nextDrafts = current.specialDayDrafts + (date to updatedDraft)
        val nextEntries = current.state.specialDays + (date to updatedEntry)
        commit(
            current.copy(
                specialDayDrafts = nextDrafts,
                state = current.state.copy(specialDays = nextEntries)
            ),
            persist = parsed.error == null
        )
    }

    fun addGuardRow(date: String? = null, mode: String = "locatedLabour") {
        val current = _uiState.value
        if (current.rowDrafts.size >= 100 || !isValidMonth(current.state.month)) return
        val defaultWorked = addMonth(current.state.month, -current.state.delay)
        val rowDate = date ?: "$defaultWorked-01"
        val dateErr = validateGuardRowDate(rowDate, current.state.month)
        val draft = GuardRowDraft(
            id = nextRowId++,
            date = rowDate,
            mode = mode,
            hoursText = "0",
            rateText = "",
            dateError = dateErr
        )
        val input = GuardRowInput(date = rowDate, mode = mode, hours = 0.0, rate = null)
        commit(
            current.copy(
                rowDrafts = current.rowDrafts + draft,
                state = current.state.copy(rows = current.state.rows + input)
            ),
            persist = dateErr == null
        )
    }

    fun suggestTypicalGuardDates() {
        val current = _uiState.value
        val worked = current.workedMonth ?: return
        val dates = suggestTypicalDates(worked, current.state.profile)
        if (dates.isEmpty()) return
        val existingDates = current.rowDrafts.map { it.date }.toSet()
        val newDrafts = mutableListOf<GuardRowDraft>()
        val newInputs = mutableListOf<GuardRowInput>()
        for (date in dates) {
            if (date in existingDates || current.rowDrafts.size + newDrafts.size >= 100) continue
            newDrafts.add(
                GuardRowDraft(
                    id = nextRowId++,
                    date = date,
                    mode = "locatedLabour",
                    hoursText = "0",
                    rateText = "",
                    dateError = validateGuardRowDate(date, current.state.month)
                )
            )
            newInputs.add(
                GuardRowInput(date = date, mode = "locatedLabour", hours = 0.0, rate = null)
            )
        }
        if (newDrafts.isEmpty()) return
        commit(
            current.copy(
                rowDrafts = current.rowDrafts + newDrafts,
                state = current.state.copy(rows = current.state.rows + newInputs)
            ),
            persist = true
        )
    }

    fun updateGuardRow(
        id: Long,
        date: String? = null,
        mode: String? = null,
        hoursText: String? = null,
        rateText: String? = null
    ) {
        val current = _uiState.value
        val idx = current.rowDrafts.indexOfFirst { it.id == id }
        if (idx < 0) return
        val draft = current.rowDrafts[idx]
        val row = current.state.rows[idx]

        val nextDate = date ?: draft.date
        val nextDateError = validateGuardRowDate(nextDate, current.state.month)
        val nextMode = mode ?: draft.mode
        val nextHoursText = hoursText ?: draft.hoursText
        val parsedHours = parseBoundedDecimal(nextHoursText, nullable = false, min = 0.0, max = 744.0, checkCents = false)
        val nextRateText = rateText ?: draft.rateText
        val parsedRate = parseBoundedDecimal(nextRateText, nullable = true, min = 0.0, max = 1_000_000.0, checkCents = false)

        val updatedDraft = draft.copy(
            date = nextDate,
            mode = nextMode,
            hoursText = nextHoursText,
            rateText = nextRateText,
            dateError = nextDateError,
            hoursError = parsedHours.error,
            rateError = parsedRate.error
        )
        val updatedRow = row.copy(
            date = nextDate,
            mode = nextMode,
            hours = parsedHours.value ?: Double.NaN,
            rate = if (parsedRate.error != null) Double.NaN else parsedRate.value
        )
        val nextDrafts = current.rowDrafts.toMutableList().apply { set(idx, updatedDraft) }
        val nextRows = current.state.rows.toMutableList().apply { set(idx, updatedRow) }
        val rowHasError = nextDateError != null ||
            parsedHours.error != null ||
            parsedRate.error != null ||
            modeLabel(nextMode) == null
        commit(
            current.copy(
                rowDrafts = nextDrafts,
                state = current.state.copy(rows = nextRows)
            ),
            persist = !rowHasError
        )
    }

    fun resetGuardRowRate(id: Long) {
        updateGuardRow(id = id, rateText = "")
    }

    fun deleteGuardRow(id: Long) {
        val current = _uiState.value
        val idx = current.rowDrafts.indexOfFirst { it.id == id }
        if (idx < 0) return
        val nextDrafts = current.rowDrafts.toMutableList().apply { removeAt(idx) }
        val nextRows = current.state.rows.toMutableList().apply { removeAt(idx) }
        commit(
            current.copy(
                rowDrafts = nextDrafts,
                state = current.state.copy(rows = nextRows)
            ),
            persist = true
        )
    }

    fun setOverride(key: String, text: String) {
        if (key !in OVERRIDE_KEYS) return
        val current = _uiState.value
        val max = if (key == "tax") 100.0 else 1_000_000.0
        val checkCents = key in CENTS_OVERRIDE_KEYS
        val parsed = parseBoundedDecimal(text, nullable = true, min = 0.0, max = max, checkCents = checkCents)
        val nextTexts = current.overrideTexts + (key to text)
        val nextErrors = current.overrideErrors.toMutableMap().apply {
            if (parsed.error != null) put(key, parsed.error) else remove(key)
        }
        // Si el texto es inválido, nunca revertimos a automático (null): guardamos NaN.
        val valueToStore = if (parsed.error != null) Double.NaN else parsed.value
        val o = current.state.overrides
        val nextOverrides = when (key) {
            "tax" -> o.copy(tax = valueToStore)
            "ss" -> o.copy(ss = valueToStore)
            "salary" -> o.copy(salary = valueToStore)
            "training" -> o.copy(training = valueToStore)
            "extra" -> o.copy(extra = valueToStore)
            "prorata" -> o.copy(prorata = valueToStore)
            "labour" -> o.copy(labour = valueToStore)
            "holiday" -> o.copy(holiday = valueToStore)
            "special" -> o.copy(special = valueToStore)
            "locatedSpecial" -> o.copy(locatedSpecial = valueToStore)
            else -> o
        }
        commit(
            current.copy(
                overrideTexts = nextTexts,
                overrideErrors = nextErrors,
                state = current.state.copy(overrides = nextOverrides)
            ),
            persist = parsed.error == null
        )
    }

    fun resetOverride(key: String) {
        setOverride(key, "")
    }

    fun setOtherGross(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 1_000_000.0, checkCents = true)
        commit(
            current.copy(
                otherGrossText = text,
                otherGrossError = parsed.error,
                state = current.state.copy(otherGross = parsed.value ?: Double.NaN)
            ),
            persist = parsed.error == null
        )
    }

    fun setOtherDeductions(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 1_000_000.0, checkCents = true)
        commit(
            current.copy(
                otherDeductionsText = text,
                otherDeductionsError = parsed.error,
                state = current.state.copy(otherDeductions = parsed.value ?: Double.NaN)
            ),
            persist = parsed.error == null
        )
    }

    fun setVacationEnabled(enabled: Boolean) {
        val current = _uiState.value
        val v = current.state.vacation
        if (!enabled) {
            val badAvg = current.vacationAverageError != null || !v.average.isFinite() || v.average < 0.0 || v.average > 1_000_000.0
            val badFrac = current.vacationFractionError != null || !v.fraction.isFinite() || v.fraction < 0.0 || v.fraction > 1.0
            commit(
                current.copy(
                    vacationAverageText = if (badAvg) "0" else current.vacationAverageText,
                    vacationAverageError = null,
                    vacationFractionText = if (badFrac) "1" else current.vacationFractionText,
                    vacationFractionError = null,
                    state = current.state.copy(
                        vacation = v.copy(
                            enabled = false,
                            average = if (badAvg) 0.0 else v.average,
                            fraction = if (badFrac) 1.0 else v.fraction
                        )
                    )
                ),
                persist = true
            )
        } else {
            commit(
                current.copy(
                    state = current.state.copy(vacation = v.copy(enabled = true))
                ),
                persist = true
            )
        }
    }

    fun setVacationAverage(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 1_000_000.0, checkCents = true)
        commit(
            current.copy(
                vacationAverageText = text,
                vacationAverageError = parsed.error,
                state = current.state.copy(
                    vacation = current.state.vacation.copy(average = parsed.value ?: Double.NaN)
                )
            ),
            persist = parsed.error == null
        )
    }

    fun setVacationFraction(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(
            text = text,
            nullable = false,
            min = 0.0,
            max = 1.0,
            checkCents = false,
            rangeHint = "Entre 0 y 1."
        )
        commit(
            current.copy(
                vacationFractionText = text,
                vacationFractionError = parsed.error,
                state = current.state.copy(
                    vacation = current.state.vacation.copy(fraction = parsed.value ?: Double.NaN)
                )
            ),
            persist = parsed.error == null
        )
    }

    fun resetMonthAdjustments() {
        val current = _uiState.value
        val def = defaultState()
        val clearedRows = current.state.rows.map { it.copy(rate = null) }
        val clearedDrafts = current.rowDrafts.map { it.copy(rateText = "", rateError = null) }
        val nextState = current.state.copy(
            overrides = def.overrides,
            rows = clearedRows,
            vacation = def.vacation,
            otherGross = 0.0,
            otherDeductions = 0.0
        )
        commit(
            current.copy(
                state = nextState,
                overrideTexts = defaultOverrideTexts(nextState),
                overrideErrors = emptyMap(),
                otherGrossText = "0",
                otherGrossError = null,
                otherDeductionsText = "0",
                otherDeductionsError = null,
                vacationAverageText = "0",
                vacationAverageError = null,
                vacationFractionText = "1",
                vacationFractionError = null,
                rowDrafts = clearedDrafts
            ),
            persist = true
        )
    }

    fun setReconcileField(field: String, text: String) {
        val current = _uiState.value
        val r = current.state.reconcile
        val maxAbs = if (field == "declaredNet") 4_000_000.0 else 1_000_000.0
        val error = validateReconcileText(text, maxAbs = maxAbs)
        val nextReconcile = when (field) {
            "gross" -> r.copy(gross = text)
            "ss" -> r.copy(ss = text)
            "withheld" -> r.copy(withheld = text)
            "otherDeductions" -> r.copy(otherDeductions = text)
            "declaredNet" -> r.copy(declaredNet = text)
            else -> return
        }
        val nextErrors = current.reconcileErrors.toMutableMap().apply {
            if (error != null) put(field, error) else remove(field)
        }
        if (nextErrors.isEmpty()) {
            lastValidReconcile = nextReconcile
        }
        commit(
            current.copy(
                state = current.state.copy(reconcile = nextReconcile),
                reconcileErrors = nextErrors
            ),
            persist = nextErrors.isEmpty()
        )
    }

    fun clearReconcileFields() {
        val current = _uiState.value
        val empty = defaultState().reconcile
        lastValidReconcile = empty
        commit(
            current.copy(
                state = current.state.copy(reconcile = empty),
                reconcileErrors = emptyMap()
            ),
            persist = true
        )
    }

    fun setAnchorGrade(grade: Int) {
        val g = grade.coerceIn(1, 5)
        val current = _uiState.value
        val existingDate = current.state.profile.gradeDates.getOrNull(g - 1).orEmpty()
        val nextAnchorDate = existingDate.ifEmpty { current.anchorDate }
        savedStateHandle[KEY_ANCHOR_GRADE] = g
        savedStateHandle[KEY_ANCHOR_DATE] = nextAnchorDate
        _uiState.value = current.copy(
            anchorGrade = g,
            anchorDate = nextAnchorDate,
            anchorDateError = validateOptionalDate(nextAnchorDate)
        )
    }

    fun setAnchorDate(date: String) {
        savedStateHandle[KEY_ANCHOR_DATE] = date
        _uiState.value = _uiState.value.copy(
            anchorDate = date,
            anchorDateError = validateOptionalDate(date)
        )
    }

    fun applySuggestedGradeDates() {
        val current = _uiState.value
        val date = current.anchorDate.trim()
        if (!validDate(date)) {
            _uiState.value = current.copy(anchorDateError = "Introduce una fecha válida (AAAA-MM-DD).")
            return
        }
        val y = date.substring(0, 4).toInt()
        val m = date.substring(5, 7).toInt()
        val d = date.substring(8, 10).toInt()
        val proposed = List(5) { i ->
            val targetYear = y + i - current.anchorGrade + 1
            val day = minOf(d, daysInYearMonth(targetYear, m))
            "${targetYear.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
        }
        commit(
            current.copy(
                anchorDateError = null,
                gradeDateErrors = List(5) { null },
                state = current.state.copy(
                    profile = current.state.profile.copy(gradeDates = proposed)
                )
            ),
            persist = true
        )
    }

    fun setGradeDate(index: Int, date: String) {
        if (index !in 0..4) return
        val current = _uiState.value
        val error = when {
            index == 0 && !validDate(date) -> "Inicio de R1 obligatorio (AAAA-MM-DD)."
            date.isNotEmpty() && !validDate(date) -> "Fecha inválida (AAAA-MM-DD)."
            else -> null
        }
        val nextDates = current.state.profile.gradeDates.toMutableList().apply { set(index, date) }
        val nextErrors = current.gradeDateErrors.toMutableList().apply { set(index, error) }
        commit(
            current.copy(
                gradeDateErrors = nextErrors,
                state = current.state.copy(profile = current.state.profile.copy(gradeDates = nextDates))
            ),
            persist = error == null
        )
    }

    fun setEndDate(date: String) {
        val current = _uiState.value
        val error = validateOptionalDate(date)
        commit(
            current.copy(
                endDateError = error,
                state = current.state.copy(profile = current.state.profile.copy(endDate = date))
            ),
            persist = error == null
        )
    }

    fun setFamilySituation(familySituation: FamilySituation) {
        val current = _uiState.value
        commit(
            current.copy(
                state = current.state.copy(
                    profile = current.state.profile.copy(
                        situation = familySituation.code,
                        supported = familySituation.supported
                    )
                )
            ),
            persist = true
        )
    }

    fun setUnemploymentRate(rate: Double) {
        val current = _uiState.value
        commit(
            current.copy(
                state = current.state.copy(
                    profile = current.state.profile.copy(unemploymentRate = rate)
                )
            ),
            persist = true
        )
    }

    fun setForecastField(key: String, text: String) {
        if (key !in FORECAST_KEYS) return
        val current = _uiState.value
        val nullable = key == "grossOverride" || key == "ssOverride"
        val checkCents = key in CENTS_FORECAST_KEYS
        val parsed = parseBoundedDecimal(text, nullable = nullable, min = 0.0, max = 1_000_000.0, checkCents = checkCents)
        val nextTexts = current.forecastTexts + (key to text)
        val nextErrors = current.forecastErrors.toMutableMap().apply {
            if (parsed.error != null) put(key, parsed.error) else remove(key)
        }
        val f = current.state.profile.forecast
        val valueNonNull = parsed.value ?: Double.NaN
        val valueNullable = if (parsed.error != null) Double.NaN else parsed.value
        val nextForecast = when (key) {
            "labour" -> f.copy(labour = valueNonNull)
            "holiday" -> f.copy(holiday = valueNonNull)
            "locatedLabour" -> f.copy(locatedLabour = valueNonNull)
            "locatedHoliday" -> f.copy(locatedHoliday = valueNonNull)
            "specialGross" -> f.copy(specialGross = valueNonNull)
            "otherGross" -> f.copy(otherGross = valueNonNull)
            "grossOverride" -> f.copy(grossOverride = valueNullable)
            "ssOverride" -> f.copy(ssOverride = valueNullable)
            else -> f
        }
        commit(
            current.copy(
                forecastTexts = nextTexts,
                forecastErrors = nextErrors,
                state = current.state.copy(
                    profile = current.state.profile.copy(forecast = nextForecast)
                )
            ),
            persist = parsed.error == null
        )
    }

    fun resetForecastOverride(key: String) {
        setForecastField(key, "")
    }

    fun setAccumulatedEnabled(enabled: Boolean) {
        val current = _uiState.value
        val acc = current.state.profile.accumulated
        if (!enabled) {
            val badGross = current.accumulatedGrossError != null || !acc.gross.isFinite() || acc.gross < 0.0 || acc.gross > 1_000_000.0
            val badWithheld = current.accumulatedWithheldError != null || !acc.withheld.isFinite() || acc.withheld < 0.0 || acc.withheld > 1_000_000.0
            commit(
                current.copy(
                    accumulatedGrossText = if (badGross) "0" else current.accumulatedGrossText,
                    accumulatedGrossError = null,
                    accumulatedWithheldText = if (badWithheld) "0" else current.accumulatedWithheldText,
                    accumulatedWithheldError = null,
                    state = current.state.copy(
                        profile = current.state.profile.copy(
                            accumulated = acc.copy(
                                enabled = false,
                                gross = if (badGross) 0.0 else acc.gross,
                                withheld = if (badWithheld) 0.0 else acc.withheld
                            )
                        )
                    )
                ),
                persist = true
            )
        } else {
            commit(
                current.copy(
                    state = current.state.copy(
                        profile = current.state.profile.copy(
                            accumulated = acc.copy(enabled = true)
                        )
                    )
                ),
                persist = true
            )
        }
    }

    fun setAccumulatedYear(year: Int) {
        val y = if (year == 2027) 2027 else 2026
        val current = _uiState.value
        commit(
            current.copy(
                state = current.state.copy(
                    profile = current.state.profile.copy(
                        accumulated = current.state.profile.accumulated.copy(year = y)
                    )
                )
            ),
            persist = true
        )
    }

    fun setAccumulatedGross(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 1_000_000.0, checkCents = true)
        commit(
            current.copy(
                accumulatedGrossText = text,
                accumulatedGrossError = parsed.error,
                state = current.state.copy(
                    profile = current.state.profile.copy(
                        accumulated = current.state.profile.accumulated.copy(
                            gross = parsed.value ?: Double.NaN
                        )
                    )
                )
            ),
            persist = parsed.error == null
        )
    }

    fun setAccumulatedWithheld(text: String) {
        val current = _uiState.value
        val parsed = parseBoundedDecimal(text, nullable = false, min = 0.0, max = 1_000_000.0, checkCents = true)
        commit(
            current.copy(
                accumulatedWithheldText = text,
                accumulatedWithheldError = parsed.error,
                state = current.state.copy(
                    profile = current.state.profile.copy(
                        accumulated = current.state.profile.accumulated.copy(
                            withheld = parsed.value ?: Double.NaN
                        )
                    )
                )
            ),
            persist = parsed.error == null
        )
    }

    fun saveProfileAndCalculate(): Boolean {
        val current = evaluate(_uiState.value)
        // Errores ocultos de la pestaña Comprobar nunca bloquean guardar el Perfil.
        if (current.hasProfileInputErrors) {
            _uiState.value = current
            return false
        }
        val nextState = current.state.copy(configured = true)
        savedStateHandle[KEY_SELECTED_TAB] = MainTab.RECEIPT.name
        commit(
            current.copy(
                state = nextState,
                selectedTab = MainTab.RECEIPT
            ),
            persist = !current.hasEstimateInputErrors
        )
        return true
    }

    fun setTheme(theme: AppTheme) {
        val current = _uiState.value
        commit(current.copy(state = current.state.copy(theme = theme)), persist = true)
    }

    fun requestReset() {
        savedStateHandle[KEY_SHOW_RESET_DIALOG] = true
        _uiState.value = _uiState.value.copy(showResetDialog = true)
    }

    fun dismissReset() {
        savedStateHandle[KEY_SHOW_RESET_DIALOG] = false
        _uiState.value = _uiState.value.copy(showResetDialog = false)
    }

    fun confirmReset(onComplete: ((Boolean) -> Unit)? = null) {
        savedStateHandle[KEY_SHOW_RESET_DIALOG] = false
        savedStateHandle[KEY_SELECTED_TAB] = MainTab.PROFILE.name
        savedStateHandle.remove<Int>(KEY_ANCHOR_GRADE)
        savedStateHandle.remove<String>(KEY_ANCHOR_DATE)

        val resetVersion = ++mutationVersion
        latestResetVersion = resetVersion
        latestSaveVersion = resetVersion
        val fresh = defaultState()
        lastValidReconcile = fresh.reconcile
        _uiState.value = buildUiStateFromAppState(
            appState = fresh,
            storageStatus = _uiState.value.storageStatus,
            selectedTab = MainTab.PROFILE,
            showResetDialog = false,
            isLoaded = true
        )

        viewModelScope.launch {
            val ok = storageMutex.withLock {
                repository.reset()
            }
            if (resetVersion >= latestResetVersion && mutationVersion == resetVersion) {
                _uiState.value = _uiState.value.copy(
                    storageStatus = if (ok) StorageStatus.OK else StorageStatus.WRITE_ERROR
                )
            }
            onComplete?.invoke(ok)
        }
    }

    private fun commit(draft: NominaUiState, persist: Boolean) {
        val evaluated = evaluate(draft)
        _uiState.value = evaluated

        if (!persist) return

        // Sanitizar estado a persistir: nunca escribir Double.NaN ni campos de conciliación inválidos.
        val stateToSave = if (evaluated.hasReconcileInputErrors) {
            evaluated.state.copy(reconcile = lastValidReconcile)
        } else {
            evaluated.state
        }

        if (evaluated.hasEstimateInputErrors || validate(stateToSave).isNotEmpty()) {
            return
        }

        val saveVersion = ++mutationVersion
        latestSaveVersion = saveVersion
        viewModelScope.launch {
            val ok = storageMutex.withLock {
                if (saveVersion < latestSaveVersion || saveVersion < latestResetVersion) {
                    return@withLock null
                }
                repository.save(stateToSave)
            } ?: return@launch

            if (saveVersion == latestSaveVersion && saveVersion >= latestResetVersion) {
                val nextStatus = if (ok) StorageStatus.OK else StorageStatus.WRITE_ERROR
                if (_uiState.value.storageStatus != nextStatus) {
                    _uiState.value = _uiState.value.copy(storageStatus = nextStatus)
                }
            }
        }
    }

    private fun sanitizeHiddenSpecialDays(
        state: AppState,
        drafts: Map<String, SpecialDayDraft>
    ): Pair<AppState, Map<String, SpecialDayDraft>> {
        val visible = if (isValidMonth(state.month)) {
            specialDaysIn(addMonth(state.month, -state.delay), state.profile).toSet()
        } else {
            emptySet()
        }
        val nextEntries = state.specialDays.toMutableMap()
        val nextDrafts = drafts.toMutableMap()
        for ((date, entry) in state.specialDays) {
            if (date in visible) continue
            val draft = nextDrafts[date]
            val invalid = draft?.hoursError != null ||
                !entry.hours.isFinite() ||
                entry.hours < 0.0 ||
                entry.hours > 24.0
            if (invalid) {
                val defHours = defaultSpecialHours(date)
                nextEntries[date] = entry.copy(hours = defHours)
                nextDrafts[date] = (draft ?: SpecialDayDraft(date, entry.mode, "")).copy(
                    hoursText = formatDraftDouble(defHours),
                    hoursError = null
                )
            }
        }
        return state.copy(specialDays = nextEntries) to nextDrafts
    }

    private fun revalidateRowDrafts(
        rows: List<GuardRowInput>,
        drafts: List<GuardRowDraft>,
        month: String
    ): List<GuardRowDraft> = drafts.mapIndexed { idx, draft ->
        val date = rows.getOrNull(idx)?.date ?: draft.date
        draft.copy(dateError = validateGuardRowDate(date, month))
    }

    private fun savedTab(): MainTab {
        val raw = savedStateHandle.get<String>(KEY_SELECTED_TAB) ?: return MainTab.RECEIPT
        return MainTab.entries.firstOrNull { it.name == raw } ?: MainTab.RECEIPT
    }

    private fun buildUiStateFromAppState(
        appState: AppState,
        storageStatus: StorageStatus = StorageStatus.OK,
        selectedTab: MainTab = MainTab.RECEIPT,
        showResetDialog: Boolean = false,
        isLoaded: Boolean
    ): NominaUiState {
        val anchorGrade = if (isValidMonth(appState.month)) {
            gradeOn("${appState.month}-01", appState.profile).coerceIn(1, 5)
        } else {
            1
        }
        val anchorDate = appState.profile.gradeDates.getOrNull(anchorGrade - 1).orEmpty()

        val hoursLabourText = formatDraftDouble(appState.hours.labour)
        val hoursHolidayText = formatDraftDouble(appState.hours.holiday)
        val otherGrossText = formatDraftDouble(appState.otherGross)
        val otherDeductionsText = formatDraftDouble(appState.otherDeductions)
        val vacationAverageText = formatDraftDouble(appState.vacation.average)
        val vacationFractionText = formatDraftDouble(appState.vacation.fraction)
        val accGrossText = formatDraftDouble(appState.profile.accumulated.gross)
        val accWithheldText = formatDraftDouble(appState.profile.accumulated.withheld)

        val overrideTexts = defaultOverrideTexts(appState)
        val overrideErrors = buildMap {
            for (key in OVERRIDE_KEYS) {
                val text = overrideTexts[key].orEmpty()
                val max = if (key == "tax") 100.0 else 1_000_000.0
                parseBoundedDecimal(text, nullable = true, min = 0.0, max = max, checkCents = key in CENTS_OVERRIDE_KEYS)
                    .error?.let { put(key, it) }
            }
        }

        val forecastTexts = defaultForecastTexts(appState)
        val forecastErrors = buildMap {
            for (key in FORECAST_KEYS) {
                val text = forecastTexts[key].orEmpty()
                val nullable = key == "grossOverride" || key == "ssOverride"
                parseBoundedDecimal(text, nullable = nullable, min = 0.0, max = 1_000_000.0, checkCents = key in CENTS_FORECAST_KEYS)
                    .error?.let { put(key, it) }
            }
        }

        val specialDayDrafts = appState.specialDays.mapValues { (date, entry) ->
            val hText = formatDraftDouble(entry.hours)
            val err = if (entry.mode.isNotEmpty()) {
                parseBoundedDecimal(
                    text = hText,
                    nullable = false,
                    min = 0.0,
                    max = 24.0,
                    checkCents = false,
                    rangeHint = "Entre 0 y 24 horas."
                ).error
            } else {
                null
            }
            SpecialDayDraft(date = date, mode = entry.mode, hoursText = hText, hoursError = err)
        }

        val rowDrafts = appState.rows.map { row ->
            val hText = formatDraftDouble(row.hours)
            val rText = row.rate?.let(::formatDraftDouble).orEmpty()
            GuardRowDraft(
                id = nextRowId++,
                date = row.date,
                mode = row.mode,
                hoursText = hText,
                rateText = rText,
                dateError = validateGuardRowDate(row.date, appState.month),
                hoursError = parseBoundedDecimal(hText, nullable = false, min = 0.0, max = 744.0, checkCents = false).error,
                rateError = parseBoundedDecimal(rText, nullable = true, min = 0.0, max = 1_000_000.0, checkCents = false).error
            )
        }

        val reconcileErrors = buildMap {
            val r = appState.reconcile
            validateReconcileText(r.gross, maxAbs = 1_000_000.0)?.let { put("gross", it) }
            validateReconcileText(r.ss, maxAbs = 1_000_000.0)?.let { put("ss", it) }
            validateReconcileText(r.withheld, maxAbs = 1_000_000.0)?.let { put("withheld", it) }
            validateReconcileText(r.otherDeductions, maxAbs = 1_000_000.0)?.let { put("otherDeductions", it) }
            validateReconcileText(r.declaredNet, maxAbs = 4_000_000.0)?.let { put("declaredNet", it) }
        }

        val gradeDateErrors = List(5) { idx ->
            val date = appState.profile.gradeDates.getOrNull(idx).orEmpty()
            when {
                idx == 0 && !validDate(date) -> "Inicio de R1 obligatorio (AAAA-MM-DD)."
                date.isNotEmpty() && !validDate(date) -> "Fecha inválida (AAAA-MM-DD)."
                else -> null
            }
        }

        val base = NominaUiState(
            state = appState,
            selectedTab = selectedTab,
            storageStatus = storageStatus,
            showResetDialog = showResetDialog,
            isLoaded = isLoaded,
            hoursLabourText = hoursLabourText,
            hoursLabourError = parseBoundedDecimal(hoursLabourText, false, 0.0, 744.0, false).error,
            hoursHolidayText = hoursHolidayText,
            hoursHolidayError = parseBoundedDecimal(hoursHolidayText, false, 0.0, 744.0, false).error,
            otherGrossText = otherGrossText,
            otherGrossError = parseBoundedDecimal(otherGrossText, false, 0.0, 1_000_000.0, true).error,
            otherDeductionsText = otherDeductionsText,
            otherDeductionsError = parseBoundedDecimal(otherDeductionsText, false, 0.0, 1_000_000.0, true).error,
            vacationAverageText = vacationAverageText,
            vacationAverageError = if (appState.vacation.enabled) {
                parseBoundedDecimal(vacationAverageText, false, 0.0, 1_000_000.0, true).error
            } else {
                null
            },
            vacationFractionText = vacationFractionText,
            vacationFractionError = if (appState.vacation.enabled) {
                parseBoundedDecimal(vacationFractionText, false, 0.0, 1.0, false, "Entre 0 y 1.").error
            } else {
                null
            },
            overrideTexts = overrideTexts,
            overrideErrors = overrideErrors,
            forecastTexts = forecastTexts,
            forecastErrors = forecastErrors,
            accumulatedGrossText = accGrossText,
            accumulatedGrossError = if (appState.profile.accumulated.enabled) {
                parseBoundedDecimal(accGrossText, false, 0.0, 1_000_000.0, true).error
            } else {
                null
            },
            accumulatedWithheldText = accWithheldText,
            accumulatedWithheldError = if (appState.profile.accumulated.enabled) {
                parseBoundedDecimal(accWithheldText, false, 0.0, 1_000_000.0, true).error
            } else {
                null
            },
            specialDayDrafts = specialDayDrafts,
            rowDrafts = rowDrafts,
            reconcileErrors = reconcileErrors,
            anchorGrade = anchorGrade,
            anchorDate = anchorDate,
            anchorDateError = validateOptionalDate(anchorDate),
            gradeDateErrors = gradeDateErrors,
            endDateError = validateOptionalDate(appState.profile.endDate)
        )
        return evaluate(base)
    }

    private fun evaluate(ui: NominaUiState): NominaUiState {
        val calc = calculate(ui.state)
        val model = if (calc.hasValue && calc.errors.isEmpty()) {
            buildReceiptModel(calc, ui.state)
        } else {
            null
        }
        val receiptInput = toReceiptInput(ui.state)
        val comparison = if (ui.state.mode == AppMode.RECONCILE) {
            compareWithIssued(calc, receiptInput)
        } else {
            null
        }
        val text = when (ui.state.mode) {
            AppMode.ESTIMATE -> if (calc.hasValue && calc.errors.isEmpty()) {
                formatReceiptText(calc, ui.state)
            } else {
                ""
            }
            AppMode.RECONCILE -> buildReconcileText(receiptInput)
        }
        val profileErrors = validateProfile(ui.state)
        return ui.copy(
            calculation = calc,
            receiptModel = model,
            issuedComparison = comparison,
            receiptText = text,
            profileValidationErrors = profileErrors
        )
    }

    class Factory(private val repository: StateRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            require(modelClass.isAssignableFrom(NominaViewModel::class.java)) {
                "Clase ViewModel no admitida: ${modelClass.name}"
            }
            val handle = try {
                extras.createSavedStateHandle()
            } catch (_: Exception) {
                SavedStateHandle()
            }
            return NominaViewModel(repository, handle) as T
        }
    }

    companion object {
        private const val KEY_SELECTED_TAB = "selected_tab"
        private const val KEY_SHOW_RESET_DIALOG = "show_reset_dialog"
        private const val KEY_ANCHOR_GRADE = "anchor_grade"
        private const val KEY_ANCHOR_DATE = "anchor_date"

        val OVERRIDE_KEYS = listOf(
            "tax", "ss", "salary", "training", "extra", "prorata",
            "labour", "holiday", "special", "locatedSpecial"
        )
        val CENTS_OVERRIDE_KEYS = setOf("tax", "ss", "salary", "training", "extra", "prorata")
        val FORECAST_KEYS = listOf(
            "labour", "holiday", "locatedLabour", "locatedHoliday",
            "specialGross", "otherGross", "grossOverride", "ssOverride"
        )
        val CENTS_FORECAST_KEYS = setOf("specialGross", "otherGross", "grossOverride", "ssOverride")
    }
}

private data class ParsedDecimal(val value: Double?, val error: String?)

private fun parseBoundedDecimal(
    text: String,
    nullable: Boolean,
    min: Double,
    max: Double,
    checkCents: Boolean,
    rangeHint: String? = null
): ParsedDecimal {
    return when (val parsed = parseDecimal(text)) {
        DecimalParse.Empty -> {
            if (nullable) {
                ParsedDecimal(value = null, error = null)
            } else {
                ParsedDecimal(value = null, error = "Introduce un número (0 si no aplica).")
            }
        }
        DecimalParse.Invalid -> {
            ParsedDecimal(value = null, error = "Número no válido. Usa coma o punto decimal.")
        }
        is DecimalParse.Valid -> {
            val v = parsed.value
            when {
                !v.isFinite() || v < min || v > max -> ParsedDecimal(
                    value = v,
                    error = rangeHint ?: "Debe estar entre ${formatDraftDouble(min)} y ${formatDraftDouble(max)}."
                )
                checkCents && round(v) != v -> ParsedDecimal(
                    value = v,
                    error = "Admite hasta dos decimales."
                )
                else -> ParsedDecimal(value = v, error = null)
            }
        }
    }
}

private fun validateOptionalDate(date: String): String? =
    if (date.isNotEmpty() && !validDate(date)) "Fecha inválida (AAAA-MM-DD)." else null

private fun validateGuardRowDate(date: String, payMonth: String): String? = when {
    !validDate(date) -> "Fecha inválida (AAAA-MM-DD)."
    isValidMonth(payMonth) && date.substring(0, 7) > payMonth -> "No puede ser posterior al mes de cobro."
    else -> null
}

private fun validateProfile(state: AppState): List<String> {
    val errors = mutableListOf<String>()
    val dates = state.profile.gradeDates
    if (dates.size != 5 || !validDate(dates[0])) {
        errors.add("La fecha de inicio de R1 es obligatoria (AAAA-MM-DD).")
    } else {
        var previous = dates[0]
        var sawEmpty = false
        for (i in 1..4) {
            val d = dates[i]
            if (d.isEmpty()) {
                sawEmpty = true
                continue
            }
            if (!validDate(d)) {
                errors.add("La fecha de inicio de R${i + 1} no es válida (AAAA-MM-DD).")
                continue
            }
            if (sawEmpty) {
                errors.add("No dejes huecos intermedios entre cursos (R1–R5).")
            }
            if (d <= previous) {
                errors.add("La fecha de inicio de R${i + 1} debe ser posterior a la del curso anterior.")
            }
            previous = d
        }
        val end = state.profile.endDate
        if (end.isNotEmpty()) {
            if (!validDate(end)) {
                errors.add("La fecha de fin de residencia no es válida (AAAA-MM-DD).")
            } else if (end < dates[0]) {
                errors.add("El fin de residencia no puede ser anterior al inicio de R1.")
            }
        }
    }

    val acc = state.profile.accumulated
    if (acc.enabled) {
        if (isValidMonth(state.month) && acc.year != (state.month.substring(0, 4).toIntOrNull() ?: 0)) {
            errors.add("Los acumulados pertenecen a otro año distinto del mes seleccionado.")
        }
        if (acc.gross.isFinite() && acc.withheld.isFinite() && acc.withheld > acc.gross) {
            errors.add("El IRPF retenido acumulado no puede superar el bruto ya cobrado.")
        }
        if (dates.size == 5 && validDate(dates[0]) && acc.gross.isFinite()) {
            val annual = try {
                annualForecast(state)
            } catch (_: Exception) {
                null
            }
            if (annual != null && annual.gross.isFinite() && acc.gross >= annual.gross) {
                errors.add("El bruto acumulado iguala o supera la previsión anual de bruto.")
            }
        }
    }
    return errors.distinct()
}

private fun validateReconcileText(text: String, maxAbs: Double): String? {
    return when (val parsed = parseDecimal(text)) {
        DecimalParse.Empty -> null
        DecimalParse.Invalid -> "Número no válido. Usa coma o punto decimal."
        is DecimalParse.Valid -> {
            val v = parsed.value
            when {
                !v.isFinite() || abs(v) > maxAbs -> {
                    val limit = if (maxAbs >= 4_000_000.0) "4.000.000" else "1.000.000"
                    "Admite importes entre −$limit y $limit €."
                }
                round(v) != v -> "Admite hasta dos decimales."
                else -> null
            }
        }
    }
}

private fun parseReconcileValue(text: String): Double? {
    return when (val parsed = parseDecimal(text)) {
        DecimalParse.Empty -> null
        DecimalParse.Invalid -> Double.NaN
        is DecimalParse.Valid -> parsed.value
    }
}

private fun toReceiptInput(state: AppState): ReceiptInput {
    val r = state.reconcile
    return ReceiptInput(
        gross = parseReconcileValue(r.gross),
        ss = parseReconcileValue(r.ss),
        withheld = parseReconcileValue(r.withheld),
        otherDeductions = parseReconcileValue(r.otherDeductions),
        declaredNet = parseReconcileValue(r.declaredNet)
    )
}

private fun buildReconcileText(input: ReceiptInput): String {
    val res = reconcileReceipt(input)
    val net = res.net ?: return ""
    val g = input.gross ?: return ""
    val ss = input.ss ?: return ""
    val w = input.withheld ?: return ""
    val o = input.otherDeductions ?: return ""
    return buildString {
        appendLine("Conciliación de nómina emitida — Mi nómina MIR Madrid")
        appendLine("Total devengado: ${formatEur(g)}")
        appendLine("Seguridad Social (deducción): ${formatEur(ss)}")
        appendLine("IRPF retenido (deducción): ${formatEur(w)}")
        appendLine("Otros descuentos (deducción): ${formatEur(o)}")
        append("Líquido calculado: ${formatEur(net)}")
    }
}

private fun defaultOverrideTexts(state: AppState): Map<String, String> {
    val o = state.overrides
    return mapOf(
        "tax" to o.tax?.let(::formatDraftDouble).orEmpty(),
        "ss" to o.ss?.let(::formatDraftDouble).orEmpty(),
        "salary" to o.salary?.let(::formatDraftDouble).orEmpty(),
        "training" to o.training?.let(::formatDraftDouble).orEmpty(),
        "extra" to o.extra?.let(::formatDraftDouble).orEmpty(),
        "prorata" to o.prorata?.let(::formatDraftDouble).orEmpty(),
        "labour" to o.labour?.let(::formatDraftDouble).orEmpty(),
        "holiday" to o.holiday?.let(::formatDraftDouble).orEmpty(),
        "special" to o.special?.let(::formatDraftDouble).orEmpty(),
        "locatedSpecial" to o.locatedSpecial?.let(::formatDraftDouble).orEmpty()
    )
}

private fun defaultForecastTexts(state: AppState): Map<String, String> {
    val f = state.profile.forecast
    return mapOf(
        "labour" to formatDraftDouble(f.labour),
        "holiday" to formatDraftDouble(f.holiday),
        "locatedLabour" to formatDraftDouble(f.locatedLabour),
        "locatedHoliday" to formatDraftDouble(f.locatedHoliday),
        "specialGross" to formatDraftDouble(f.specialGross),
        "otherGross" to formatDraftDouble(f.otherGross),
        "grossOverride" to f.grossOverride?.let(::formatDraftDouble).orEmpty(),
        "ssOverride" to f.ssOverride?.let(::formatDraftDouble).orEmpty()
    )
}

private fun defaultSpecialDayDrafts(state: AppState): Map<String, SpecialDayDraft> =
    state.specialDays.mapValues { (date, entry) ->
        SpecialDayDraft(
            date = date,
            mode = entry.mode,
            hoursText = formatDraftDouble(entry.hours)
        )
    }

internal fun formatDraftDouble(value: Double): String {
    if (!value.isFinite()) return ""
    val clean = if (value == 0.0) 0.0 else value
    return BigDecimal.valueOf(clean).stripTrailingZeros().toPlainString().replace('.', ',')
}
