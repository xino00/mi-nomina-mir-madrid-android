package es.sermas.nominamir

import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.AppState
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.core.LoadedState
import es.sermas.nominamir.core.defaultState
import es.sermas.nominamir.data.StateRepository
import es.sermas.nominamir.ui.MainTab
import es.sermas.nominamir.ui.NominaViewModel
import es.sermas.nominamir.ui.StorageStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
    var loadError: Boolean = false
) : StateRepository {
    var saveCount: Int = 0
    var resetCount: Int = 0

    override suspend fun load(): LoadedState {
        val current = stored ?: return LoadedState(defaultState(), loadError)
        return LoadedState(current, loadError)
    }

    override suspend fun save(state: AppState): Boolean {
        stored = state
        saveCount += 1
        return true
    }

    override suspend fun reset(): Boolean {
        stored = null
        resetCount += 1
        return true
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
        assertTrue(ui.hasInputErrors)
        assertNotNull(ui.state.overrides.tax)
        assertTrue(ui.state.overrides.tax!!.isNaN())
        assertFalse(ui.calculation.hasValue)
        assertEquals(savesBefore, repo.saveCount)

        vm.setOverride("tax", "12..3")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("12..3", ui.overrideTexts["tax"])
        assertNotNull(ui.overrideErrors["tax"])
        assertNotNull(ui.state.overrides.tax)
        assertTrue(ui.state.overrides.tax!!.isNaN())

        // Un cero explícito es un ajuste manual válido, distinto de automático.
        vm.setOverride("tax", "0")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("0", ui.overrideTexts["tax"])
        assertNull(ui.overrideErrors["tax"])
        assertEquals(0.0, ui.state.overrides.tax!!, 0.0)
        assertTrue(ui.calculation.hasValue)

        // Vaciar explícitamente vuelve a automático.
        vm.resetOverride("tax")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("", ui.overrideTexts["tax"])
        assertNull(ui.state.overrides.tax)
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
    fun specialDays_editableHoursRangeAndPostSep2027Default() = runTest {
        val repo = FakeStateRepository(
            defaultState().copy(
                configured = true,
                month = "2027-01",
                delay = 1
            )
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

        // 0 h y 24 h son válidos.
        vm.setSpecialDayHours(date, "0")
        assertNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)
        vm.setSpecialDayHours(date, "24")
        assertNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)

        // 25 h o -1 h o texto no numérico conservan el valor y muestran error.
        vm.setSpecialDayHours(date, "25")
        advanceUntilIdle()
        ui = vm.uiState.value
        assertEquals("25", ui.specialDayDrafts[date]?.hoursText)
        assertNotNull(ui.specialDayDrafts[date]?.hoursError)
        assertFalse(ui.calculation.hasValue)

        vm.setSpecialDayHours(date, "-1")
        assertEquals("-1", vm.uiState.value.specialDayDrafts[date]?.hoursText)
        assertNotNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)

        vm.setSpecialDayHours(date, "abc")
        assertEquals("abc", vm.uiState.value.specialDayDrafts[date]?.hoursText)
        assertNotNull(vm.uiState.value.specialDayDrafts[date]?.hoursError)

        // Desde septiembre de 2027, el valor por defecto es 17 h (RD 951/2026).
        vm.selectMonth("2027-12")
        vm.setDelay(0)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.visibleSpecialDates.contains("2027-12-24"))
        assertEquals("17", vm.uiState.value.specialDayDrafts["2027-12-24"]?.hoursText)
    }

    @Test
    fun modeSwitch_estimateAndReconcileCompareIssued() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true, month = "2026-06", delay = 1))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        val estimated = vm.uiState.value.calculation
        assertTrue(estimated.hasValue)

        vm.setMode(AppMode.RECONCILE)
        vm.setReconcileField("gross", estimated.gross.toString())
        vm.setReconcileField("ss", estimated.ss.toString())
        vm.setReconcileField("withheld", estimated.withheld.toString())
        vm.setReconcileField("otherDeductions", estimated.otherDeductions.toString())
        vm.setReconcileField("declaredNet", estimated.net.toString())
        advanceUntilIdle()

        val ui = vm.uiState.value
        assertEquals(AppMode.RECONCILE, ui.state.mode)
        assertNotNull(ui.issuedComparison)
        assertEquals(0.0, ui.issuedComparison?.reconciliation?.difference ?: -1.0, 0.0)
        assertEquals(0.0, ui.issuedComparison?.netDiff ?: -1.0, 0.0)
        assertTrue(ui.receiptText.contains("Conciliación"))

        // Un campo inválido conserva el texto sin volver a 0.
        vm.setReconcileField("gross", "xyz")
        advanceUntilIdle()
        assertEquals("xyz", vm.uiState.value.state.reconcile.gross)
        assertNotNull(vm.uiState.value.reconcileErrors["gross"])
    }

    @Test
    fun suggestTypicalGuardDates_addsRowsInsideWorkedMonth() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true, month = "2026-05", delay = 1))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.rowDrafts.isEmpty())
        vm.suggestTypicalGuardDates()
        advanceUntilIdle()

        val rows = vm.uiState.value.rowDrafts
        assertTrue(rows.isNotEmpty())
        assertTrue(rows.all { it.date.startsWith("2026-04-") })

        // Repetir no duplica fechas existentes.
        val count = rows.size
        vm.suggestTypicalGuardDates()
        assertEquals(count, vm.uiState.value.rowDrafts.size)
    }

    @Test
    fun themeChange_andResetConfirmationFlow() = runTest {
        val repo = FakeStateRepository(defaultState().copy(configured = true, theme = AppTheme.SYSTEM))
        val vm = NominaViewModel(repo)
        advanceUntilIdle()

        vm.setTheme(AppTheme.DARK)
        advanceUntilIdle()
        assertEquals(AppTheme.DARK, vm.uiState.value.state.theme)
        assertEquals(AppTheme.DARK, repo.stored?.theme)

        vm.requestReset()
        assertTrue(vm.uiState.value.showResetDialog)
        vm.dismissReset()
        assertFalse(vm.uiState.value.showResetDialog)
        assertEquals(0, repo.resetCount)

        vm.requestReset()
        vm.confirmReset()
        advanceUntilIdle()

        val ui = vm.uiState.value
        assertEquals(1, repo.resetCount)
        assertFalse(ui.showResetDialog)
        assertFalse(ui.state.configured)
        assertEquals(AppTheme.SYSTEM, ui.state.theme)
        assertEquals(MainTab.PROFILE, ui.selectedTab)
        assertEquals(StorageStatus.OK, ui.storageStatus)
    }
}
