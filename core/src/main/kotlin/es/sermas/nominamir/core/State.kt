package es.sermas.nominamir.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

@Serializable
enum class AppTheme(val label: String) {
    @SerialName("system")
    SYSTEM("Sistema"),

    @SerialName("light")
    LIGHT("Claro"),

    @SerialName("dark")
    DARK("Oscuro"),
}

@Serializable
enum class AppMode(val label: String) {
    @SerialName("estimate")
    ESTIMATE("Estimar nómina"),

    @SerialName("reconcile")
    RECONCILE("Comprobar nómina emitida"),
}

enum class GuardTiming(val delayMonths: Int, val label: String) {
    SAME_MONTH(0, "Mismo mes"),
    NEXT_MONTH(1, "Mes siguiente"),
    TWO_MONTHS(2, "Dos meses después"),
    ;

    companion object {
        fun fromDelay(delay: Int): GuardTiming =
            entries.firstOrNull { it.delayMonths == delay } ?: NEXT_MONTH
    }
}

enum class FamilySituation(val code: String, val supported: Boolean, val label: String) {
    SITUATION_3("3", true, "Situación 3 · soltero o resto de casos"),
    SITUATION_2("2", true, "Situación 2 · casado (cónyuge < 1.500 €)"),
    OTHER("3", false, "Otra situación (IRPF manual)"),
    ;

    companion object {
        fun fromProfile(situation: String, supported: Boolean): FamilySituation = when {
            !supported -> OTHER
            situation == "2" -> SITUATION_2
            else -> SITUATION_3
        }
    }
}

@Serializable
data class Forecast(
    val labour: Double = 0.0,
    val holiday: Double = 0.0,
    val locatedLabour: Double = 0.0,
    val locatedHoliday: Double = 0.0,
    val specialGross: Double = 0.0,
    val otherGross: Double = 0.0,
    val grossOverride: Double? = null,
    val ssOverride: Double? = null,
)

@Serializable
data class Accumulated(
    val enabled: Boolean = false,
    val year: Int = 2026,
    val gross: Double = 0.0,
    val withheld: Double = 0.0,
)

@Serializable
data class Profile(
    val endDate: String = "",
    val gradeDates: List<String> = listOf(
        "2026-01-01",
        "2027-01-01",
        "2028-01-01",
        "2029-01-01",
        "2030-01-01",
    ),
    val situation: String = "3",
    val supported: Boolean = true,
    val unemploymentRate: Double = 1.6,
    val forecast: Forecast = Forecast(),
    val accumulated: Accumulated = Accumulated(),
)

@Serializable
data class Hours(
    val labour: Double = 0.0,
    val holiday: Double = 0.0,
)

@Serializable
data class GuardRowInput(
    val date: String,
    val mode: String,
    val hours: Double,
    val rate: Double? = null,
)

@Serializable
data class SpecialDayEntry(
    val mode: String = "",
    val hours: Double = SPECIAL_GUARD_HOURS,
)

@Serializable
data class Overrides(
    val tax: Double? = null,
    val ss: Double? = null,
    val salary: Double? = null,
    val training: Double? = null,
    val extra: Double? = null,
    val prorata: Double? = null,
    val labour: Double? = null,
    val holiday: Double? = null,
    val special: Double? = null,
    val locatedSpecial: Double? = null,
) {
    fun byMode(mode: String): Double? = when (mode) {
        "labour" -> labour
        "holiday" -> holiday
        "special" -> special
        "locatedSpecial" -> locatedSpecial
        else -> null
    }

    fun anySome(): Boolean = listOf(
        tax,
        ss,
        salary,
        training,
        extra,
        prorata,
        labour,
        holiday,
        special,
        locatedSpecial,
    ).any { it != null }
}

@Serializable
data class Vacation(
    val enabled: Boolean = false,
    val average: Double = 0.0,
    val fraction: Double = 1.0,
)

@Serializable
data class ReconcileState(
    val gross: String = "",
    val ss: String = "",
    val withheld: String = "",
    val otherDeductions: String = "",
    val declaredNet: String = "",
)

/**
 * Estado persistible completo. Conserva exactamente los campos camelCase de
 * `mi-nomina-mir-madrid-lite` y `mi-nomina-mir-madrid-rs`, añadiendo preferencias
 * de interfaz opcionales (`theme`, `mode`, `reconcile`) con valores por defecto.
 */
@Serializable
data class AppState(
    val version: Int = 1,
    val configured: Boolean = false,
    val profile: Profile = Profile(),
    val month: String = "2026-11",
    val delay: Int = 1,
    val projectGuardIncrease2027: Boolean = true,
    val hours: Hours = Hours(),
    val rows: List<GuardRowInput> = emptyList(),
    val specialDays: Map<String, SpecialDayEntry> = defaultSpecialDays(),
    val overrides: Overrides = Overrides(),
    val vacation: Vacation = Vacation(),
    val otherGross: Double = 0.0,
    val otherDeductions: Double = 0.0,
    val theme: AppTheme = AppTheme.SYSTEM,
    val mode: AppMode = AppMode.ESTIMATE,
    val reconcile: ReconcileState = ReconcileState(),
)

data class LoadedState(
    val state: AppState,
    val error: Boolean,
)

val nominaJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

val nominaPrettyJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

fun defaultSpecialDays(): Map<String, SpecialDayEntry> =
    SPECIAL_DATES.associateWith { date ->
        SpecialDayEntry(mode = "", hours = defaultSpecialHours(date))
    }

fun defaultState(): AppState = AppState(
    version = 1,
    configured = false,
    profile = Profile(),
    month = "2026-11",
    delay = 1,
    projectGuardIncrease2027 = true,
    hours = Hours(),
    rows = emptyList(),
    specialDays = defaultSpecialDays(),
    overrides = Overrides(),
    vacation = Vacation(),
    otherGross = 0.0,
    otherDeductions = 0.0,
    theme = AppTheme.SYSTEM,
    mode = AppMode.ESTIMATE,
    reconcile = ReconcileState(),
)

/**
 * Normaliza un estado ya deserializado asegurando que todas las fechas especiales
 * `YYYY-MM-DD` existan con sus horas por defecto (`24 h` / `17 h` desde sep 2027).
 */
fun normalizeState(state: AppState): AppState {
    val mergedSpecial = LinkedHashMap<String, SpecialDayEntry>()
    for (date in SPECIAL_DATES) {
        mergedSpecial[date] = state.specialDays[date]
            ?: SpecialDayEntry(mode = "", hours = defaultSpecialHours(date))
    }
    for ((date, entry) in state.specialDays) {
        if (!mergedSpecial.containsKey(date)) {
            mergedSpecial[date] = entry
        }
    }
    return state.copy(specialDays = mergedSpecial)
}

/**
 * Migra un estado en memoria (completa claves de fechas especiales que falten).
 * Para migración desde JSON v1 legado (`specialDays` con claves `MM-DD`), usar [decodeState].
 */
fun migrateState(state: AppState): AppState = normalizeState(state)

fun encodeState(state: AppState, pretty: Boolean = false): String =
    if (pretty) nominaPrettyJson.encodeToString(state) else nominaJson.encodeToString(state)

private fun isJsonFiniteNumber(element: JsonElement): Boolean {
    if (element !is JsonPrimitive || element.isString) return false
    val content = element.contentOrNull ?: return false
    if (content == "true" || content == "false" || content == "null") return false
    val value = content.toDoubleOrNull() ?: return false
    return value.isFinite()
}

private fun isJsonBoolean(element: JsonElement): Boolean =
    element is JsonPrimitive && !element.isString && element.booleanOrNull != null

private fun isJsonString(element: JsonElement): Boolean =
    element is JsonPrimitive && element.isString

private fun checkShape(actual: JsonElement, expected: JsonElement, key: String? = null): Boolean {
    return when (expected) {
        is JsonNull -> actual is JsonNull || isJsonFiniteNumber(actual)
        is JsonPrimitive -> when {
            expected.isString -> isJsonString(actual)
            expected.booleanOrNull != null -> isJsonBoolean(actual)
            else -> isJsonFiniteNumber(actual)
        }
        is JsonArray -> {
            if (actual !is JsonArray) return false
            if (key == "gradeDates") {
                return actual.size == 5 && actual.all(::isJsonString)
            }
            if (key == "rows") {
                if (actual.size > 100) return false
                val rowShape = buildJsonObject {
                    put("date", "")
                    put("mode", "")
                    put("hours", 0.0)
                    put("rate", JsonNull)
                }
                return actual.all { checkShape(it, rowShape) }
            }
            true
        }
        is JsonObject -> {
            if (actual !is JsonObject) return false
            expected.entries.all { (childKey, childExpected) ->
                val childActual = actual[childKey] ?: return@all false
                checkShape(childActual, childExpected, childKey)
            }
        }
    }
}

private val CORE_EXPECTED_SHAPE: JsonObject by lazy {
    val d = defaultState()
    buildJsonObject {
        put("version", d.version)
        put("configured", d.configured)
        put("profile", buildJsonObject {
            put("endDate", d.profile.endDate)
            put("gradeDates", JsonArray(d.profile.gradeDates.map(::JsonPrimitive)))
            put("situation", d.profile.situation)
            put("supported", d.profile.supported)
            put("unemploymentRate", d.profile.unemploymentRate)
            put("forecast", buildJsonObject {
                put("labour", d.profile.forecast.labour)
                put("holiday", d.profile.forecast.holiday)
                put("locatedLabour", d.profile.forecast.locatedLabour)
                put("locatedHoliday", d.profile.forecast.locatedHoliday)
                put("specialGross", d.profile.forecast.specialGross)
                put("otherGross", d.profile.forecast.otherGross)
                put("grossOverride", JsonNull)
                put("ssOverride", JsonNull)
            })
            put("accumulated", buildJsonObject {
                put("enabled", d.profile.accumulated.enabled)
                put("year", d.profile.accumulated.year)
                put("gross", d.profile.accumulated.gross)
                put("withheld", d.profile.accumulated.withheld)
            })
        })
        put("month", d.month)
        put("delay", d.delay)
        put("projectGuardIncrease2027", d.projectGuardIncrease2027)
        put("hours", buildJsonObject {
            put("labour", d.hours.labour)
            put("holiday", d.hours.holiday)
        })
        put("rows", JsonArray(emptyList()))
        put("specialDays", buildJsonObject {
            for ((date, entry) in d.specialDays) {
                put(date, buildJsonObject {
                    put("mode", entry.mode)
                    put("hours", entry.hours)
                })
            }
        })
        put("overrides", buildJsonObject {
            put("tax", JsonNull)
            put("ss", JsonNull)
            put("salary", JsonNull)
            put("training", JsonNull)
            put("extra", JsonNull)
            put("prorata", JsonNull)
            put("labour", JsonNull)
            put("holiday", JsonNull)
            put("special", JsonNull)
            put("locatedSpecial", JsonNull)
        })
        put("vacation", buildJsonObject {
            put("enabled", d.vacation.enabled)
            put("average", d.vacation.average)
            put("fraction", d.vacation.fraction)
        })
        put("otherGross", d.otherGross)
        put("otherDeductions", d.otherDeductions)
    }
}

private val ALLOWED_SPECIAL_DATES: Set<String> = SPECIAL_DATES.toSet()
private val ANY_MONTH_REGEX = Regex("^(\\d{4})-(0[1-9]|1[0-2])$")

private fun migrateV1Json(root: JsonObject): JsonObject? {
    val versionPrimitive = root["version"] as? JsonPrimitive ?: return null
    if (versionPrimitive.isString || versionPrimitive.longOrNull != 1L) return null

    val mutable = root.toMutableMap()
    if (!mutable.containsKey("projectGuardIncrease2027")) {
        mutable["projectGuardIncrease2027"] = JsonPrimitive(true)
    }

    val overridesRaw = mutable["overrides"]
    if (overridesRaw is JsonObject) {
        val overridesMutable = overridesRaw.toMutableMap()
        for (mode in SPECIAL_MODES) {
            if (!overridesMutable.containsKey(mode)) {
                overridesMutable[mode] = JsonNull
            }
        }
        mutable["overrides"] = JsonObject(overridesMutable)
    }

    when (val sd = mutable["specialDays"]) {
        null -> {
            mutable["specialDays"] = CORE_EXPECTED_SHAPE.getValue("specialDays")
        }
        is JsonObject -> {
            val migrated = LinkedHashMap<String, JsonElement>()
            for (date in SPECIAL_DATES) {
                migrated[date] = buildJsonObject {
                    put("mode", "")
                    put("hours", defaultSpecialHours(date))
                }
            }
            val explicitDates = HashSet<String>()
            val legacyEntries = mutableListOf<Pair<String, String>>()

            // Aceptar solo claves canónicas YYYY-MM-DD (SPECIAL_DATES) o legadas MM-DD (SPECIAL_DAYS).
            for ((key, value) in sd) {
                when {
                    key in ALLOWED_SPECIAL_DATES -> {
                        if (value !is JsonObject) return null
                        val modeEl = value["mode"] ?: return null
                        val hoursEl = value["hours"] ?: return null
                        if (!isJsonString(modeEl) || !isJsonFiniteNumber(hoursEl)) return null
                        migrated[key] = value
                        explicitDates.add(key)
                    }
                    isSpecialDayKey(key) -> {
                        if (!isJsonString(value)) return null
                        legacyEntries.add(key to value.jsonPrimitive.content)
                    }
                    else -> return null
                }
            }

            if (legacyEntries.isNotEmpty()) {
                val month = (mutable["month"] as? JsonPrimitive)
                    ?.takeIf { it.isString }
                    ?.content
                    ?.takeIf { ANY_MONTH_REGEX.matches(it) }
                val delay = (mutable["delay"] as? JsonPrimitive)
                    ?.takeIf { !it.isString }
                    ?.intOrNull
                val worked = if (month != null && delay != null && delay in 0..2) {
                    addMonth(month, -delay)
                } else {
                    null
                }
                for ((day, mode) in legacyEntries) {
                    if (mode.isEmpty()) continue
                    val workedYear = worked?.substring(0, 4)?.toIntOrNull()
                    val targetDate = when {
                        worked != null && day.substring(0, 2) == worked.substring(5, 7) ->
                            "${worked.substring(0, 4)}-$day"
                        month != null && (workedYear == null || workedYear !in 2026..2027) ->
                            "${month.substring(0, 4)}-$day"
                        else -> null
                    }
                    if (targetDate != null && targetDate !in ALLOWED_SPECIAL_DATES) {
                        return null
                    }
                    if (targetDate != null && targetDate !in explicitDates) {
                        migrated[targetDate] = buildJsonObject {
                            put("mode", mode)
                            put("hours", defaultSpecialHours(targetDate))
                        }
                    }
                }
            }
            mutable["specialDays"] = JsonObject(migrated)
        }
        else -> return null
    }

    return JsonObject(mutable)
}

/**
 * Deserializa, migra y valida un JSON de estado con fallback seguro a [defaultState].
 * Rechaza objetos corruptos, incompletos o con tipos erróneos devolviendo `error = true`,
 * para que ningún dato manipulado se convierta silenciosamente en «automático».
 */
fun decodeState(raw: String): LoadedState {
    val parsed = try {
        nominaJson.parseToJsonElement(raw)
    } catch (_: Exception) {
        return LoadedState(state = defaultState(), error = true)
    }
    val root = try {
        parsed.jsonObject
    } catch (_: Exception) {
        return LoadedState(state = defaultState(), error = true)
    }
    val migrated = migrateV1Json(root)
        ?: return LoadedState(state = defaultState(), error = true)
    if (!checkShape(migrated, CORE_EXPECTED_SHAPE)) {
        return LoadedState(state = defaultState(), error = true)
    }
    return try {
        val state = nominaJson.decodeFromJsonElement(AppState.serializer(), migrated)
        // Reject non-finite values if any somehow slipped through
        val numbersOk = state.otherGross.isFinite() &&
            state.otherDeductions.isFinite() &&
            state.profile.unemploymentRate.isFinite() &&
            state.hours.labour.isFinite() &&
            state.hours.holiday.isFinite() &&
            state.specialDays.values.all { it.hours.isFinite() } &&
            state.rows.all { it.hours.isFinite() && (it.rate == null || it.rate.isFinite()) }
        if (!numbersOk) {
            LoadedState(state = defaultState(), error = true)
        } else {
            LoadedState(state = normalizeState(state), error = false)
        }
    } catch (_: Exception) {
        LoadedState(state = defaultState(), error = true)
    }
}
