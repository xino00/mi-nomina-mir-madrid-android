package es.sermas.nominamir

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import es.sermas.nominamir.core.AppMode
import es.sermas.nominamir.core.AppTheme
import es.sermas.nominamir.core.GuardRowInput
import es.sermas.nominamir.core.SpecialDayEntry
import es.sermas.nominamir.core.defaultState
import es.sermas.nominamir.data.DataStoreStateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import androidx.datastore.preferences.core.edit
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class StateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createDataStore(scope: CoroutineScope, fileName: String) =
        PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.newFolder(), "$fileName.preferences_pb") }
        )

    @Test
    fun roundTrip_preservesConfiguredStateAndPreferences() = runTest {
        val ds = createDataStore(backgroundScope, "roundtrip")
        val repo = DataStoreStateRepository(ds)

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

        assertTrue(repo.save(custom))
        val loaded = repo.load()
        assertFalse(loaded.error)
        assertTrue(loaded.state.configured)
        assertEquals("2027-03", loaded.state.month)
        assertEquals(0, loaded.state.delay)
        assertEquals(AppTheme.DARK, loaded.state.theme)
        assertEquals(AppMode.RECONCILE, loaded.state.mode)
        assertEquals(1, loaded.state.rows.size)
        assertEquals(17.5, loaded.state.rows[0].hours, 0.0)
        assertEquals(17.0, loaded.state.specialDays["2026-12-24"]?.hours ?: -1.0, 0.0)
    }

    @Test
    fun corruptJson_fallsBackSafelyToDefaultState() = runTest {
        val ds = createDataStore(backgroundScope, "corrupt")
        ds.edit { prefs ->
            prefs[DataStoreStateRepository.STATE_JSON_KEY] = "{ esto no es json válido"
        }

        val repo = DataStoreStateRepository(ds)
        val loaded = repo.load()
        assertTrue(loaded.error)
        assertEquals(defaultState(), loaded.state)
    }

    @Test
    fun migration_normalizesLegacyV1SpecialDaysAndUnknownKeys() = runTest {
        val ds = createDataStore(backgroundScope, "migrate")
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
        val ds = createDataStore(backgroundScope, "missing_version")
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
        val ds = createDataStore(backgroundScope, "reset")
        val repo = DataStoreStateRepository(ds)
        assertTrue(repo.save(defaultState().copy(configured = true, month = "2027-06")))
        assertTrue(repo.reset())

        val loaded = repo.load()
        assertFalse(loaded.error)
        assertFalse(loaded.state.configured)
        assertEquals(defaultState().month, loaded.state.month)
    }
}
