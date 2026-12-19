package es.sermas.nominamir

import androidx.lifecycle.SavedStateHandle
import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.AppState
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.core.LoadedState
import es.sermas.nominamir.core.defaultState
import es.sermas.nominamir.core.rateFor
import es.sermas.nominamir.data.StateRepository
import es.sermas.nominamir.ui.MainTab
import es.sermas.nominamir.ui.NominaViewModel
import es.sermas.nominamir.ui.StorageStatus
import es.sermas.nominamir.ui.components.toggleNumericSign
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeStateRepository(
    var stored: AppState? = null,
    var loadError: Boolean = false,
    var saveResult: Boolean = true,
    var resetResult: Boolean = true,
    var loadGate: CompletableDeferred<Unit>? = null,
    var saveGate: CompletableDeferred<Unit>? = null,
    var resetGate: CompletableDeferred<Unit>? = null
) : StateRepository {
    var saveCount: Int = 0
    var resetCount: Int = 0
    val events = mutableListOf<String>()

    override suspend fun load(): LoadedState {
        loadGate?.await()
        events.add("load")
        val current = stored ?: return LoadedState(defaultState(), loadError)
        return LoadedState(current, loadError)
    }

    override suspend fun save(state: AppState): Boolean {
        saveGate?.await()
        events.add("save:${state.month}")
        if (saveResult) stored = state
        saveCount += 1
        return saveResult
    }

    override suspend fun reset(): Boolean {
        resetGate?.await()
        events.add("reset")
        if (resetResult) stored = null
        resetCount += 1
        return resetResult
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NominaViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun strictDecimalValidation_keepsRawInvalidOverrideAndNeverRevertsToAuto() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()
        val savesBefore = repo.saveCount

        vm.setOverride("tax", "abc")
        advanceUntilIdle()
        var ui = vm.uiState.value
        assertEquals("abc", ui.overrideTexts["tax"])
        assertNotNull(ui.overrideErrors["tax"])
        assertTrue(ui.hasEstimateInputErrors)
        assertNotNull(ui.state.overrides.tax)
        assertTrue(ui.state.overrides.tax!!.isNaN())
        assertFalse(ui.calculation.hasValue)
        assertEquals(savesBefore, repo.saveCount)

        vm.setOverride("tax", "12..3")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("12..3", ui.overrideTexts["tax"])
        assertNotNull(ui.overrideErrors["tax"])
        assertTrue(ui.state.overrides.tax!!.isNaN())

        vm.setOverride("tax", "0")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("0", ui.overrideTexts["tax"])
        assertNull(ui.overrideErrors["tax"])
        assertEquals(0.0, ui.state.overrides.tax!!, 0.0)
        assertTrue(ui.calculation.hasValue)

        vm.resetOverride("tax")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("", ui.overrideTexts["tax"])
        assertNull(ui.state.overrides.tax)
    }

    @Test
    fun invalidSpecialOverride_staysNaNAndDoesNotCrashRateLookupOrCalculation() = runTest {
        val repo = FakeStateRepository(
            defaultState().copy(configured = true, month = "2027-01", delay = 1)
        )
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        vm.setSpecialDayMode("2026-12-24", "special")
        vm.setOverride("special", "abc")
        advanceUntilIdle()

        val ui = vm.uiState.value
        assertEquals("abc", ui.overrideTexts["special"])
        assertNotNull(ui.overrideErrors["special"])
        assertTrue(ui.state.overrides.special!!.isNaN())
        val rateInfo = rateFor("2026-12-24", 1, "special", ui.state.overrides.special, 24.0, true)
        assertTrue(rateInfo.rate == null || !rateInfo.rate!!.isFinite())
        assertFalse(ui.calculation.hasValue)
    }

    @Test
    fun strictDecimalValidation_keepsInvalidHoursAndRejectsSave() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()
        val savesBefore = repo.saveCount

        vm.setHoursLabour("12..5")
        advanceUntilIdle()
        val ui = vm.uiState.value
        assertEquals("12..5", ui.hoursLabourText)
        assertNotNull(ui.hoursLabourError)
        assertTrue(ui.state.hours.labour.isNaN())
        assertFalse(ui.calculation.hasValue)
        assertEquals(savesBefore, repo.saveCount)
    }

    @Test
    fun reconcileErrors_doNotFreezeEstimatePersistenceOrProfileSave() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = false, month = "2026-06"))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        vm.setMode(AppMode.RECONCILE)
        advanceUntilIdle()
        val savesBefore = repo.saveCount

        vm.setReconcileField("gross", "abc")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.hasReconcileInputErrors)
        assertEquals(savesBefore, repo.saveCount)

        // Volver a Estimar y cambiar mes sí debe persistir, sin guardar "abc" en conciliación.
        vm.setMode(AppMode.ESTIMATE)
        vm.selectMonth("2026-07")
        advanceUntilIdle()
        assertTrue(repo.saveCount > savesBefore)
        assertEquals("2026-07", repo.stored?.month)
        assertEquals("", repo.stored?.reconcile?.gross)
        assertEquals("abc", vm.uiState.value.state.reconcile.gross)

        // Guardar perfil no debe quedar bloqueado por errores ocultos de Comprobar.
        assertTrue(vm.saveProfileAndCalculate())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.state.configured)
    }

    @Test
    fun disablingSectionsOrHidingSpecialDay_clearsInvalidHiddenInputs() = runTest {
        val repo = FakeStateRepository(
            defaultState().copy(configured = true, month = "2027-01", delay = 1)
        )
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        // Día especial con horas inválidas -> desactivar limpia error y restaura 24 h.
        vm.setSpecialDayMode("2026-12-24", "special")
        vm.setSpecialDayHours("2026-12-24", "25")
        assertFalse(vm.uiState.value.calculation.hasValue)
        vm.setSpecialDayMode("2026-12-24", "")
        advanceUntilIdle()
        assertNull(vm.uiState.value.specialDayDrafts["2026-12-24"]?.hoursError)
        assertEquals(24.0, vm.uiState.value.state.specialDays["2026-12-24"]?.hours ?: -1.0, 0.0)
        assertTrue(vm.uiState.value.calculation.hasValue)

        // Día especial activo inválido ocultado al cambiar de mes -> se limpia automáticamente.
        vm.setSpecialDayMode("2026-12-24", "special")
        vm.setSpecialDayHours("2026-12-24", "abc")
        vm.selectMonth("2027-03")
        advanceUntilIdle()
        assertNull(vm.uiState.value.specialDayDrafts["2026-12-24"]?.hoursError)
        assertTrue(vm.uiState.value.calculation.hasValue)

        // Vacaciones inválidas -> apagar switch limpia error y recupera recibo.
        vm.setVacationEnabled(true)
        vm.setVacationFraction("2")
        assertFalse(vm.uiState.value.calculation.hasValue)
        vm.setVacationEnabled(false)
        advanceUntilIdle()
        assertNull(vm.uiState.value.vacationFractionError)
        assertEquals(1.0, vm.uiState.value.state.vacation.fraction, 0.0)
        assertTrue(vm.uiState.value.calculation.hasValue)

        // Acumulados inválidos -> apagar switch limpia error y recupera recibo.
        vm.setAccumulatedEnabled(true)
        vm.setAccumulatedGross("")
        assertFalse(vm.uiState.value.calculation.hasValue)
        vm.setAccumulatedEnabled(false)
        advanceUntilIdle()
        assertNull(vm.uiState.value.accumulatedGrossError)
        assertEquals(0.0, vm.uiState.value.state.profile.accumulated.gross, 0.0)
        assertTrue(vm.uiState.value.calculation.hasValue)
    }

    @Test
    fun selectMonth_revalidatesGuardRowDateErrors() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true, month = "2026-11", delay = 1))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        vm.addGuardRow(date = "2026-12-01")
        assertNotNull(vm.uiState.value.rowDrafts[0].dateError)

        // Avanzar a 2026-12 debe limpiar dateError y permitir guardar.
        vm.selectMonth("2026-12")
        advanceUntilIdle()
        assertNull(vm.uiState.value.rowDrafts[0].dateError)
        assertFalse(vm.uiState.value.hasEstimateInputErrors)

        // Retroceder a 2026-11 debe volver a marcar dateError.
        vm.previousMonth()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.rowDrafts[0].dateError)
        assertTrue(vm.uiState.value.hasEstimateInputErrors)
    }

    @Test
    fun deleteGuardRow_preservesInvalidDraftOfRemainingRow() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true, month = "2026-11", delay = 1))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        vm.addGuardRow(date = "2026-10-01")
        vm.addGuardRow(date = "2026-10-10")
        val id0 = vm.uiState.value.rowDrafts[0].id
        val id1 = vm.uiState.value.rowDrafts[1].id

        vm.updateGuardRow(id = id1, hoursText = "abc")
        vm.deleteGuardRow(id0)
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.rowDrafts.size)
        assertEquals(id1, vm.uiState.value.rowDrafts[0].id)
        assertEquals("abc", vm.uiState.value.rowDrafts[0].hoursText)
        assertNotNull(vm.uiState.value.rowDrafts[0].hoursError)
        assertTrue(vm.uiState.value.state.rows[0].hours.isNaN())
    }

    @Test
    fun specialDays_editableHoursRangeAndPostSep2027Default() = runTest {
        val repo = FakeStateRepository(
            defaultState().copy(configured = true, month = "2027-01", delay = 1)
        )
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        val date = "2026-12-24"
        assertTrue(vm.uiState.value.visibleSpecialDates.contains(date))

        vm.setSpecialDayMode(date, "special")
        vm.setSpecialDayHours(date, "17")
        advanceUntilIdle()
        var ui = vm.uiState.value
        assertEquals("17", ui.specialDayDrafts[date]?.hoursText)
        assertNull(ui.specialDayDrafts[date]?.hoursError)
        assertEquals(17.0, ui.state.specialDays[date]?.hours ?: -1.0, 0.0)
        assertTrue(ui.calculation.hasValue)

        vm.setSpecialDayHours(date, "0")
        assertNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)
        vm.setSpecialDayHours(date, "24")
        assertNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)

        vm.setSpecialDayHours(date, "25")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("25", ui.specialDayDrafts[date]?.hoursText)
        assertNotNull(ui.specialDayDrafts[date]?.hoursError)
        assertFalse(ui.calculation.hasValue)

        vm.setSpecialDayHours(date, "-1")
        assertNotNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)
        vm.setSpecialDayHours(date, "abc")
        assertNotNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)

        vm.selectMonth("2027-12")
        vm.setDelay(0)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.visibleSpecialDates.contains("2027-12-24"))
        assertEquals("17", vm.uiState.value.specialDayDrafts["2027-12-24"]?.hoursText)
    }

    @Test
    fun modeSwitch_estimateAndReconcileSupportCommaAndNegativeRefunds() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true, month = "2026-06", delay = 1))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        val estimated = vm.uiState.value.calculation
        assertTrue(estimated.hasValue)

        vm.setMode(AppMode.RECONCILE)
        vm.setReconcileField("gross", "2000,50")
        vm.setReconcileField("ss", "100,25")
        vm.setReconcileField("withheld", "300,00")
        vm.setReconcileField("otherDeductions", toggleNumericSign("50,00"))
        vm.setReconcileField("declaredNet", "1650,25")
        advanceUntilIdle()

        val ui = vm.uiState.value
        assertEquals("-50,00", ui.state.reconcile.otherDeductions)
        assertEquals(0.0, ui.issuedComparison?.reconciliation?.difference ?: -1.0, 0.0)
        assertEquals(1650.25, ui.issuedComparison?.reconciliation?.net ?: 0.0, 0.0)
        assertTrue(ui.receiptText.contains("Conciliación"))

        vm.setReconcileField("gross", "xyz")
        advanceUntilIdle()
        assertEquals("xyz", vm.uiState.value.state.reconcile.gross)
        assertNotNull(vm.uiState.value.reconcileErrors["gross"])
        assertEquals("", toggleNumericSign("-"))
        assertEquals("50", toggleNumericSign("−50"))
    }

    @Test
    fun profileValidation_suggestDatesGradeDatesEndDateAndResetAdjustments() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = false, month = "2026-06", delay = 1))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        vm.setAnchorGrade(2)
        vm.setAnchorDate("2026-05-15")
        vm.applySuggestedGradeDates()
        advanceUntilIdle()
        assertEquals("2025-05-15", vm.uiState.value.state.profile.gradeDates[0])
        assertEquals("2026-05-15", vm.uiState.value.state.profile.gradeDates[1])

        // Fecha no monótona debe bloquear perfil con mensaje visible.
        vm.setGradeDate(1, "2024-01-01")
        assertFalse(vm.saveProfileAndCalculate())
        assertTrue(vm.uiState.value.profileValidationErrors.any { it.contains("R2") })

        // Corregir R2 y poner endDate anterior a R1.
        vm.setGradeDate(1, "2026-05-15")
        vm.setEndDate("2020-01-01")
        assertFalse(vm.saveProfileAndCalculate())
        assertTrue(vm.uiState.value.profileValidationErrors.any { it.contains("fin de residencia") })

        vm.setEndDate("")
        assertTrue(vm.saveProfileAndCalculate())
        assertTrue(vm.uiState.value.state.configured)

        // setAnchorGrade no debe borrar anchorDateError si la fecha sigue inválida.
        vm.setGradeDate(2, "")
        vm.setAnchorDate("no-es-fecha")
        assertNotNull(vm.uiState.value.anchorDateError)
        vm.setAnchorGrade(3)
        assertNotNull(vm.uiState.value.anchorDateError)

        // resetMonthAdjustments limpia overrides, ajustes y tarifas de tramos.
        vm.addGuardRow(date = "2026-05-10")
        val rowId = vm.uiState.value.rowDrafts[0].id
        vm.updateGuardRow(id = rowId, rateText = "25")
        vm.setOverride("tax", "18")
        vm.setOtherGross("100")
        vm.setOtherDeductions("20")
        vm.setVacationEnabled(true)
        vm.resetMonthAdjustments()
        advanceUntilIdle()
        val ui = vm.uiState.value
        assertNull(ui.state.overrides.tax)
        assertEquals(0.0, ui.state.otherGross, 0.0)
        assertEquals(0.0, ui.state.otherDeductions, 0.0)
        assertFalse(ui.state.vacation.enabled)
        assertNull(ui.state.rows[0].rate)
    }

    @Test
    fun storageRaces_loadDoesNotOverwriteEditsAndResetFailureIsReported() = runTest {
        val loadGate = CompletableDeferred<Unit>()
        val repo = FakeStateRepository(
            stored = defaultState().copy(configured = true, month = "2026-02"),
            loadGate = loadGate
        )
        val vm = NominaViewModel(repo)
        vm.selectMonth("2026-08")
        loadGate.complete(Unit)
        advanceUntilIdle()
        assertEquals("2026-08", vm.uiState.value.state.month)
        assertTrue(vm.uiState.value.isLoaded)

        // Fallo de escritura actualiza StorageStatus.WRITE_ERROR.
        repo.saveResult = false
        vm.setTheme(AppTheme.DARK)
        advanceUntilIdle()
        assertEquals(StorageStatus.WRITE_ERROR, vm.uiState.value.storageStatus)

        // Fallo de reset se reporta fielmente al callback y en StorageStatus.
        repo.resetResult = false
        var resetCallback: Boolean? = null
        vm.confirmReset { ok -> resetCallback = ok }
        advanceUntilIdle()
        assertEquals(false, resetCallback)
        assertEquals(StorageStatus.WRITE_ERROR, vm.uiState.value.storageStatus)
    }

    @Test
    fun storageCorruptionAndResetSerialization_andSavedStateHandle() = runTest {
        val handle = SavedStateHandle()
        val repo = FakeStateRepository(
            stored = defaultState().copy(configured = true),
            loadError = true
        )
        val vm = NominaViewModel(repo, handle)
        advanceUntilIdle()
        assertEquals(StorageStatus.CORRUPT_RECOVERED, vm.uiState.value.storageStatus)

        // Escritura en cola seguida de reset inmediato: se omite el guardado obsoleto.
        vm.selectMonth("2026-09")
        vm.confirmReset()
        advanceUntilIdle()
        assertEquals(listOf("load", "reset"), repo.events)
        assertNull(repo.stored)

        // Escritura ya en vuelo + reset concurrente: Mutex serializa save ANTES que reset.
        repo.events.clear()
        val saveGate = CompletableDeferred<Unit>()
        repo.saveGate = saveGate
        vm.selectMonth("2026-10")
        runCurrent()
        vm.confirmReset()
        saveGate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("save:2026-10", "reset"), repo.events)
        assertNull(repo.stored)

        // SavedStateHandle conserva la pestaña seleccionada tras recreación.
        vm.selectTab(MainTab.MONTH)
        val vmRestored = NominaViewModel(repo, handle)
        advanceUntilIdle()
        assertEquals(MainTab.MONTH, vmRestored.uiState.value.selectedTab)
    }
}
