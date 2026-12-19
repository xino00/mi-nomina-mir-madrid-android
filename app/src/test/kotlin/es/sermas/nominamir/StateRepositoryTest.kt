package es.sermas.nominamir

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.core.GuardRowInput
import es.sermas.nominamir.core.SpecialDayEntry
import es.sermas.nominamir.core.defaultState
import es.sermas.nominamir.core.normalizeState
import es.sermas.nominamir.data.DataStoreStateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

private class ThrowingDataStore(private val error: Throwable) : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow { throw error }
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        throw error
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class StateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createDataStore(scope: CoroutineScope, file: File) =
        PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )

    @Test
    fun roundTrip_reopensFreshDataStoreFromDiskAndPreservesAllFields() = runTest {
        val file = File(tempFolder.newFolder(), "roundtrip.preferences_pb")
        val scope1 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val ds1 = createDataStore(scope1, file)
        val repo1 = DataStoreStateRepository(ds1)

        val custom = defaultState().copy(
            configured = true,
            month = "2027-03",
            delay = 0,
            theme = AppTheme.DARK,
            mode = AppMode.RECONCILE,
            rows = listOf(
                GuardRowInput(date = "2027-03-04", mode = "locatedHoliday", hours = 17.5, rate = 22.0)
            ),
            specialDays = defaultState().specialDays + (
                "2026-12-24" to SpecialDayEntry(mode = "special", hours = 17.0)
                )
        )

        assertTrue(repo1.save(custom))
        scope1.coroutineContext[Job]?.cancel()

        val ds2 = createDataStore(backgroundScope, file)
        val repo2 = DataStoreStateRepository(ds2)
        val loaded = repo2.load()
        assertFalse(loaded.error)
        assertEquals(normalizeState(custom), loaded.state)
        assertEquals(22.0, loaded.state.rows[0].rate ?: -1.0, 0.0)
    }

    @Test
    fun corruptJson_fallsBackSafelyToDefaultState() = runTest {
        val file = File(tempFolder.newFolder(), "corrupt.preferences_pb")
        val ds = createDataStore(backgroundScope, file)
        ds.edit { prefs ->
            prefs[DataStoreStateRepository.STATE_JSON_KEY] = "{ esto no es json válido"
        }

        val repo = DataStoreStateRepository(ds)
        val loaded = repo.load()
        assertTrue(loaded.error)
        assertEquals(defaultState(), loaded.state)
    }

    @Test
    fun ioExceptionOnLoad_returnsErrorInsteadOfFreshState() = runTest {
        val repo = DataStoreStateRepository(ThrowingDataStore(IOException("disk failure")))
        val loaded = repo.load()
        assertTrue(loaded.error)
        assertEquals(defaultState(), loaded.state)
    }

    @Test(expected = CancellationException::class)
    fun load_rethrowsCancellationException() = runTest {
        val repo = DataStoreStateRepository(ThrowingDataStore(CancellationException("cancelled")))
        repo.load()
    }

    @Test(expected = CancellationException::class)
    fun save_rethrowsCancellationException() = runTest {
        val repo = DataStoreStateRepository(ThrowingDataStore(CancellationException("cancelled")))
        repo.save(defaultState())
    }

    @Test(expected = CancellationException::class)
    fun reset_rethrowsCancellationException() = runTest {
        val repo = DataStoreStateRepository(ThrowingDataStore(CancellationException("cancelled")))
        repo.reset()
    }

    @Test
    fun migration_normalizesLegacyV1SpecialDaysAndUnknownKeys() = runTest {
        val file = File(tempFolder.newFolder(), "migrate.preferences_pb")
        val ds = createDataStore(backgroundScope, file)
        ds.edit { prefs ->
            prefs[DataStoreStateRepository.STATE_JSON_KEY] = """
                {
                  "version": 1,
                  "configured": true,
                  "profile": {
                    "endDate": "",
                    "gradeDates": ["2026-01-01","2027-01-01","2028-01-01","2029-01-01","2030-01-01"],
                    "situation": "3",
                    "supported": true,
                    "unemploymentRate": 1.6,
                    "forecast": {"labour":0,"holiday":0,"locatedLabour":0,"locatedHoliday":0,"specialGross":0,"otherGross":0,"grossOverride":null,"ssOverride":null},
                    "accumulated": {"enabled":false,"year":2026,"gross":0,"withheld":0}
                  },
                  "month": "2027-01",
                  "delay": 1,
                  "projectGuardIncrease2027": true,
                  "hours": {"labour": 10, "holiday": 0},
                  "rows": [],
                  "specialDays": {"12-24": "special"},
                  "overrides": {"tax":null,"ss":null,"salary":null,"training":null,"extra":null,"prorata":null,"labour":null,"holiday":null,"special":null,"locatedSpecial":null},
                  "vacation": {"enabled":false,"average":0,"fraction":1},
                  "otherGross": 0,
                  "otherDeductions": 0,
                  "campoDesconocidoFuturo": 123
                }
            """.trimIndent()
        }

        val repo = DataStoreStateRepository(ds)
        val loaded = repo.load()
        assertFalse(loaded.error)
        assertTrue(loaded.state.configured)
        assertEquals("2027-01", loaded.state.month)
        assertEquals(10.0, loaded.state.hours.labour, 0.0)
        assertEquals("special", loaded.state.specialDays["2026-12-24"]?.mode)
        assertEquals(24.0, loaded.state.specialDays["2026-12-24"]?.hours ?: -1.0, 0.0)
        assertEquals(AppTheme.SYSTEM, loaded.state.theme)
    }

    @Test
    fun missingVersion_fallsBackSafelyToDefaultState() = runTest {
        val file = File(tempFolder.newFolder(), "missing_version.preferences_pb")
        val ds = createDataStore(backgroundScope, file)
        ds.edit { prefs ->
            prefs[DataStoreStateRepository.STATE_JSON_KEY] = """{"configured": true, "month": "2027-01"}"""
        }
        val repo = DataStoreStateRepository(ds)
        val loaded = repo.load()
        assertTrue(loaded.error)
        assertEquals(defaultState(), loaded.state)
    }

    @Test
    fun reset_removesStoredStateAndReturnsDefault() = runTest {
        val file = File(tempFolder.newFolder(), "reset.preferences_pb")
        val ds = createDataStore(backgroundScope, file)
        val repo = DataStoreStateRepository(ds)
        assertTrue(repo.save(defaultState().copy(configured = true, month = "2027-06")))
        assertTrue(repo.reset())

        val loaded = repo.load()
        assertFalse(loaded.error)
        assertFalse(loaded.state.configured)
        assertEquals(defaultState().month, loaded.state.month)
    }
}
