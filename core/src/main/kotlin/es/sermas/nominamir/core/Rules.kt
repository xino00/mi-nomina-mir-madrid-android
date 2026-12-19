package es.sermas.nominamir.core

/**
 * Constantes legales 2026–2027 y fuentes oficiales para MIR SERMAS (Comunidad de Madrid).
 * Paridad exacta con `mi-nomina-mir-madrid-lite/src/rules.js` (ea8f0a8) y
 * `mi-nomina-mir-madrid-rs/crates/nomina-core/src/rules.rs` (0a2e6a2).
 */
const val REVIEW_DATE: String = "2026-12-19"

data class NormativeSource(
    val key: String,
    val title: String,
    val url: String,
    val location: String,
    val from: String,
    val status: String,
)

val SOURCES: List<NormativeSource> = listOf(
    NormativeSource(
        key = "salary",
        title = "Orden de nóminas SERMAS 2026",
        url = "https://www.bocm.es/boletin/CM_Orden_BOCM/2026/02/09/BOCM-20260209-6.PDF",
        location = "Arts. 13.2–3 y 28, págs. 35 y 43; anexo V.6, pág. 78 del boletín",
        from = "2026-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "salary2027",
        title = "RDL 37/2026 · incremento retributivo 2027",
        url = "https://www.boe.es/eli/es/rdl/2026/11/17/37",
        location = "Art. 1.1 y 1.6, incremento del 4,5 % sobre la referencia de cierre de 2026",
        from = "2027-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "estatutario",
        title = "Estatuto Marco del personal estatutario",
        url = "https://www.boe.es/eli/es/l/2003/12/16/55/con#a42",
        location = "Art. 42.2, equivalencia del sueldo base estatutario con los Presupuestos Generales del Estado",
        from = "2003-12-18",
        status = "publicada",
    ),
    NormativeSource(
        key = "guards",
        title = "Acuerdo de guardias 2026–2027",
        url = "https://www.bocm.es/boletin/CM_Orden_BOCM/2026/07/30/BOCM-20260730-9.PDF",
        location = "Apartados 1.1, 2, 3 y 4; págs. 52, 55 y 56",
        from = "2026-07-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "guardUpdate2027",
        title = "SERMAS · acta de la Mesa Sectorial (22/05/2026)",
        url = "https://www.comunidad.madrid/docs/2026-12/rrhh-actas_de_la_mesa_sectorial-acta-5-reunion-ext-22-mayo-2.pdf#page=8",
        location = "Págs. 2 y 8: actualización retributiva sobre las cuantías de atención continuada de 2027; no es una tabla definitiva",
        from = "2027-01-01",
        status = "provisional",
    ),
    NormativeSource(
        key = "specialGuards",
        title = "SERMAS · guardias MIR en fechas especiales",
        url = "https://www.comunidad.madrid/docs/assets/2022/03/21/rrhh-carrera_profesional-acuerdo_25_enero_2007.pdf",
        location = "BOCM 7/2/2007, pág. 16, anexo III, primero.5, último párrafo: doble valor por hora",
        from = "2007-02-07",
        status = "publicada",
    ),
    NormativeSource(
        key = "training",
        title = "RD 951/2026 · formación y jornada",
        url = "https://www.boe.es/eli/es/rd/2026/11/04/951/dof/spa/pdf",
        location = "Art. único.4–5 y disposición final única",
        from = "2027-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "residence",
        title = "RD 1146/2006 · relación de residencia",
        url = "https://www.boe.es/eli/es/rd/2006/10/06/1146/con",
        location = "Art. 7.2: dos extras semestrales",
        from = "2006-10-08",
        status = "publicada",
    ),
    NormativeSource(
        key = "ss",
        title = "Orden de cotización 2026",
        url = "https://www.boe.es/eli/es/o/2026/03/30/pjc297",
        location = "Arts. 1–4, 7, 16, 17 y 33.2",
        from = "2026-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "ss2027",
        title = "RDL 46/2026 · cotización 2027",
        url = "https://www.boe.es/eli/es/rdl/2026/12/15/46",
        location = "Arts. 2.1, 3.1–3.3 y DA 2.ª: tope máximo 5.340,90 € (+4,7 %), bases mínimas ligadas al SMI, MEI, solidaridad y prórroga de tipos",
        from = "2027-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "mirContract",
        title = "TGSS · contrato de residencia",
        url = "https://www.seg-social.es/wps/wcm/connect/wss/599102f2-371f-421b-8160-acebd76029a2/2012-11_V1.pdf?MOD=AJPERES",
        location = "Noticias RED 2012/11, pág. 1, Médicos internos residentes (408/508)",
        from = "2006-10-08",
        status = "publicada",
    ),
    NormativeSource(
        key = "partialBases",
        title = "TGSS · ajuste mensual de las bases",
        url = "https://www.seg-social.es/wps/wcm/connect/wss/b86a3dba-9bce-4c87-9d0c-f357d382a76b/Reglas%2Bpara%2Bdeterminar%2Bel%2Bcontrol%2Bde%2Bbases%2Bcon%2Bajuste%2Bmensual.pdf?MOD=AJPERES",
        location = "Sistema de Liquidación Directa, págs. 4 y 12, apartados 1, 6.1 y 6.2",
        from = "2024-12",
        status = "publicada",
    ),
    NormativeSource(
        key = "smi2027",
        title = "RD 1013/2026 · salario mínimo 2027",
        url = "https://www.boe.es/eli/es/rd/2026/11/18/1013",
        location = "Art. 1, SMI mensual de 1.286 €; referencia para la estimación de bases mínimas",
        from = "2027-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "lgss",
        title = "Ley General de la Seguridad Social",
        url = "https://www.boe.es/eli/es/rdlg/2015/10/30/8/con",
        location = "Art. 19 bis; disposiciones transitorias 42 y 43",
        from = "2027-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "aeat",
        title = "AEAT · algoritmo de retenciones 2026",
        url = "https://sede.agenciatributaria.gob.es/Sede/Retenciones.shtml",
        location = "Algoritmos de 2026, apartados III–VI",
        from = "2026-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "aeat2027",
        title = "AEAT · algoritmo de retenciones 2027",
        url = "https://sede.agenciatributaria.gob.es/static_files/Sede/Programas_ayuda/Retenciones/2027/ALGORITMO_2027.pdf",
        location = "Algoritmo de 2027 (16/12/2026), apartados III–VI; incorpora la minoración del art. 85.3 RIRPF",
        from = "2027-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "irpf",
        title = "Reglamento IRPF",
        url = "https://www.boe.es/eli/es/rd/2007/03/30/439/con",
        location = "Arts. 80–87; mínimo de relaciones laborales especiales, art. 86.2",
        from = "2026-01-01",
        status = "publicada",
    ),
    NormativeSource(
        key = "tax2027",
        title = "RDL 38/2026 · retenciones 2027",
        url = "https://www.boe.es/diario_boe/txt.php?id=BOE-A-2026-24120#a6",
        location = "Art. 6, nueva minoración del art. 85.3 del Reglamento del IRPF",
        from = "2027-01-01",
        status = "publicada",
    ),
)

fun sourceByKey(key: String): NormativeSource? = SOURCES.firstOrNull { it.key == key }

const val SALARY_2026: Double = 1387.24
// Estimación a céntimos sobre 1.387,24 × 1,045. RDL 37/2026; excluye el 0,5 % de 2026 condicionado al IPC.
const val GENERAL_INCREASE_2027: Double = 0.045
const val SALARY_2027: Double = 1449.67

val TRAINING_2026: List<Double> = listOf(138.31, 249.29, 388.01, 526.74, 665.46)
val TRAINING_2027: List<Double> = listOf(0.18, 0.28, 0.38, 0.48, 0.58)

// Anexo V.6.2.1.b: importe por guardia completa de 24 horas en Año Nuevo y Reyes de 2026.
val SPECIAL_SHIFT_JAN_2026: List<Double> = listOf(713.76, 833.28, 952.80, 1071.84, 1071.84)

data class GuardTable(
    val from: String,
    val status: String,
    val source: String,
    val labour: List<Double>,
    val holiday: List<Double>,
)

val GUARD_TABLES: List<GuardTable> = listOf(
    GuardTable(
        from = "2026-01-01",
        status = "publicada",
        source = "salary",
        labour = listOf(12.50, 15.0, 17.49, 19.99, 19.99),
        holiday = listOf(14.87, 17.36, 19.85, 22.33, 22.33),
    ),
    GuardTable(
        from = "2026-07-01",
        status = "publicada",
        source = "guards",
        labour = listOf(13.13, 15.75, 18.36, 20.99, 20.99),
        holiday = listOf(15.61, 18.23, 20.84, 23.45, 23.45),
    ),
    GuardTable(
        from = "2027-01-01",
        status = "publicada",
        source = "guards",
        labour = listOf(13.78, 16.54, 19.28, 22.04, 22.04),
        holiday = listOf(16.39, 19.14, 21.88, 24.62, 24.62),
    ),
)

val ALL_MONTHS: List<String> = (2026..2027).flatMap { year ->
    (1..12).map { month -> "$year-${month.toString().padStart(2, '0')}" }
}

val SPECIAL_DAYS: List<Pair<String, String>> = listOf(
    "12-24" to "Nochebuena",
    "12-25" to "Navidad",
    "12-31" to "Nochevieja",
    "01-01" to "Año Nuevo",
    "01-06" to "Reyes",
)

val SPECIAL_DATES: List<String> = listOf(
    "2025-12-24",
    "2025-12-25",
    "2025-12-31",
    "2026-01-01",
    "2026-01-06",
    "2026-12-24",
    "2026-12-25",
    "2026-12-31",
    "2027-01-01",
    "2027-01-06",
    "2027-12-24",
    "2027-12-25",
    "2027-12-31",
)

val SPECIAL_MODES: List<String> = listOf("special", "locatedSpecial")
val ROW_MODES: List<String> = listOf("labour", "holiday", "locatedLabour", "locatedHoliday")

// Horas por defecto: 24 h hasta agosto de 2027 y 17 h desde septiembre de 2027 (RD 951/2026).
const val SPECIAL_GUARD_HOURS: Double = 24.0
const val SPECIAL_GUARD_HOURS_POST_SEP_2027: Double = 17.0

// Parámetros de Seguridad Social 2026 (Orden PJC/297/2026) y 2027 (RDL 46/2026).
const val SS_MIN_CC_2026: Double = 1989.30
const val SS_MIN_AT_2026: Double = 1424.40
const val SS_MAX_2026: Double = 5101.20
const val SS_MEI_RATE_2026: Double = 0.15
val SS_SOLIDARITY_RATES_2026: List<Double> = listOf(0.19, 0.21, 0.24)

const val SS_SMI_2026: Double = 1221.0
const val SS_SMI_2027: Double = 1286.0
const val SS_MIN_CC_2027: Double = 2095.20 // round(1989.30 * 1286.0 / 1221.0)
const val SS_MIN_AT_2027: Double = 1500.33 // round(1286.0 * 14.0 / 12.0)
const val SS_MAX_2027: Double = 5340.90
const val SS_MEI_RATE_2027: Double = 0.17
val SS_SOLIDARITY_RATES_2027: List<Double> = listOf(0.23, 0.25, 0.29)

const val SS_COMMON_RATE: Double = 4.7
const val SS_TRAINING_RATE: Double = 0.1
const val SS_UNEMPLOYMENT_RATE_STANDARD: Double = 1.6
const val SS_UNEMPLOYMENT_RATE_REDUCED: Double = 1.55

// Parámetros fiscales AEAT 2026–2027 y REDUSMI (RDL 38/2026, art. 85.3 RIRPF).
const val TAX_MIN_SPECIAL_RATE: Double = 15.0
const val TAX_MAX_RATE: Double = 47.0
const val TAX_THRESHOLD_SITUATION_2: Double = 17197.0
const val TAX_THRESHOLD_SITUATION_3: Double = 15876.0
const val TAX_REDUSMI_BASE: Double = 1033.58
const val TAX_REDUSMI_START: Double = 18004.0
const val TAX_REDUSMI_LIMIT: Double = 23171.89
const val TAX_REDUSMI_SLOPE: Double = 0.20

fun defaultSpecialHours(date: String): Double =
    if (date >= "2027-09-01") SPECIAL_GUARD_HOURS_POST_SEP_2027 else SPECIAL_GUARD_HOURS

fun isSpecialDayKey(mmdd: String): Boolean = SPECIAL_DAYS.any { it.first == mmdd }

fun specialDayName(mmdd: String): String? = SPECIAL_DAYS.firstOrNull { it.first == mmdd }?.second

fun modeLabel(mode: String): String? = when (mode) {
    "labour" -> "Presencial · laborable"
    "holiday" -> "Presencial · sábado, domingo o festivo"
    "locatedLabour" -> "Localizada · laborable"
    "locatedHoliday" -> "Localizada · sábado, domingo o festivo"
    "special" -> "Especial · presencial"
    "locatedSpecial" -> "Especial · localizada"
    else -> null
}

fun isSpecialMode(mode: String): Boolean = mode in SPECIAL_MODES
