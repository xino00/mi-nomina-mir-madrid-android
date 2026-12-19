# Verificación de `mi-nomina-mir-madrid-android`

Revisión del 19 de diciembre de 2026.

## Referencias canónicas

Esta implementación Android porta las reglas y la suite de pruebas de las dos referencias oficiales del proyecto:

- **JS/Web:** `mi-nomina-mir-madrid-lite` (commit `ea8f0a8`).
- **Rust/GTK4:** `mi-nomina-mir-madrid-rs` (commit `0a2e6a2`), documentación normativa en [`mi-nomina-mir-madrid-rs/docs/`](https://github.com/xino00/mi-nomina-mir-madrid-rs/tree/main/docs) (`FUENTES.md` y `VERIFICACION.md`).

Los criterios legales detallados (BOCM, BOE, RDL 37/2026, RD 951/2026, RDL 38/2026, RDL 46/2026 y `ALGORITMO_2027.pdf` de la AEAT) se recogen en [docs/FUENTES.md](FUENTES.md).

## Suites de pruebas incluidas

### Motor puro (`:core`, `core/src/test/kotlin/es/sermas/nominamir/core/`)

- `ContributionsTest.kt`: bases CC/CP, suelos, tope máximo 2026 (`5.101,20 €`) y 2027 (`5.340,90 €`, RDL 46/2026), tres tramos de solidaridad en ambos ejercicios, MEI (`0,15 %` / `0,17 %`), desempleo manual (`1,55 %`), altas parciales e incrementos de guardias.
- `TaxTest.kt`: los **19 casos sintéticos** contrastados con el servicio oficial de pruebas de la AEAT en 2026 (entre `PER=0` y `PER=1`), la minoración `REDUSMI` del art. 85.3 RIRPF en 2027 (`ALGORITMO_2027.pdf`), truncado de tipo, mínimo del 15 % y regularización con bruto restante cero.
- `ReceiptTest.kt`: conciliación aritmética de nóminas emitidas, campos obligatorios vacíos, devoluciones con signo negativo y validación de decimales/rangos.
- `EngineTest.kt`: vigencias de tablas 2026–2027, altas de R1 a mitad de mes (`activeGradesIn`), aislamiento de `overrides.training` en `extraFor`, días especiales con clave anual (`AAAA-MM-DD`), horas editables (`24 h` hasta agosto de 2027 y `17 h` desde septiembre de 2027), migración desde formato legado `MM-DD`, guardias pre-2026 con bruto cero y `parseDecimal` estricto.
- `NetoOracleTest.kt`: oráculo independiente en céntimos enteros para los **720 recibos** (5 cursos × 24 meses × 3 plazos de cobro × 2 modos de proyección 2027).

### Capa de aplicación (`:app`, `app/src/test/kotlin/es/sermas/nominamir/`)

- `NominaViewModelTest.kt`: validación decimal estricta (entradas inválidas como `"abc"` o `"12..3"` conservan el texto literal y muestran error sin revertir a automático), seguridad ante `NaN` en tarifas especiales, aislamiento de errores de `Comprobar` respecto a `Estimar`/`Perfil`, limpieza al desactivar secciones, revalidación de `dateError` al cambiar mes/plazo, borrado de filas sin desplazamiento de borradores, serialización de `save()`/`reset()`, `saveProfileAndCalculate()`, edición de horas en días especiales (`0..24`), botón `±` y coma decimal en conciliación, tema y restablecimiento confirmado.
- `StateRepositoryTest.kt`: serialización/deserialización JSON (incluida reapertura real de `.preferences_pb` con un `DataStore` nuevo), migración/normalización, recuperación segura ante JSON corrupto, propagación de `CancellationException` y estados `WRITE_ERROR`/`CORRUPT_RECOVERED`.

## Ronda de corrección y optimización (19/12/2026)

Tras la auditoría adversarial posterior a `19dc127` se reforzaron los tres ámbitos:

- **Motor (`:core`):** comprobación de finitud tras escalado en `round`/`roundChecked`, tolerancia IEEE-754 bajo `2^52` en `round`/`toCents`/`formatPercent`, protección de desbordamiento y `−0,00 €` en `formatEur`/`formatReceiptText`, validación real ISO en `formatReviewDate*`/`specialDayLabel`, límite `rows.size <= 100`, exclusión de secciones desactivadas en `validate()`, mensajes de error íntegramente en español, `contributionIncrement` con base cero, migración mixta `MM-DD` + `YYYY-MM-DD`, claves canónicas en `SPECIAL_DATES`, aviso de filas especiales legadas solo con `hours > 0`, ausencia de etiqueta `SS provisional` con `overrides.ss` manual y notas de origen en `ReceiptLineItem.note`.
- **UI y estado (`:app/src/`):** guarda `isFinite()` en vistas previas de tarifas especiales, desacoplamiento de errores ocultos, entrada de signo negativo `±` accesible, sincronización de `SystemBarStyle`/`WindowInsetsControllerCompat` al forzar tema claro/oscuro en API 26–35 (edge-to-edge), `.consumeWindowInsets(innerPadding)` antes de `.imePadding()`, serialización con `Mutex` en DataStore, pantalla de carga hasta `isLoaded`, `SavedStateHandle` y diseño adaptativo sin recortes a `360 dp`/`fontScale` elevado, además de paridad de detalles en recibo y accesibilidad TalkBack.
- **Build, ProGuard/R8 y CI:** limpieza de reglas duplicadas/excesivas en `app/proguard-rules.pro` (apoyándose en `kotlinx-serialization-common.pro` y `kotlinx-serialization-r8.pro`, sin keeps globales de `KSerializer` ni `Companion`), filtrado `resourceConfigurations += "es"` (equivalente AGP `8.7.3` a `localeFilters`), exclusión de `DebugProbesKt.bin`, `META-INF/*.version` y `**/libdatastore_shared_counter.so` (solo usado por `MultiProcessCoordinator`, descartado por R8 en modo uniproceso), retirada de `testInstrumentationRunner` huérfano, `actions/setup-java@v5`, comprobación explícita de `ANDROID_HOME`, `retention-days: 14` y subida de reportes de test/lint en caso de fallo en `.github/workflows/ci.yml`.

## Comandos de verificación

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
```

Comprobaciones adicionales recomendadas sobre los APK generados (`app/build/outputs/apk/debug/app-debug.apk` y `app/build/outputs/apk/release/app-release-unsigned.apk`):

```sh
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
aapt2 dump badging app/build/outputs/apk/release/app-release-unsigned.apk
unzip -l app/build/outputs/apk/release/app-release-unsigned.apk | grep classes.dex
```

Se comprueba que `package: name='es.sermas.nominamir'`, `sdkVersion:'26'`, `targetSdkVersion:'35'`, sin permisos inesperados (incluido `INTERNET`), `classes.dex` no vacío y reglas ProGuard/R8 activas para `kotlinx.serialization`.

## Límites pendientes

- Período exacto de extras MIR pendiente de confirmación primaria específica SERMAS. Supuestos visibles y ajustes manuales disponibles.
- Para 2027 siguen pendientes las tablas nominales SERMAS, las bases mínimas definitivas y el reparto oficial de solidaridad en la orden anual. El incremento salarial general (RDL 37/2026), el SMI (RD 1013/2026), la minoración de cuota (RDL 38/2026), el tope máximo de cotización de 5.340,90 € y prórroga de tipos (RDL 46/2026, BOE 16/12/2026) y el algoritmo AEAT 2027 (16/12/2026) ya están publicados.
- La aplicación Android no sustituye el contraste con nóminas reales emitidas por cada centro ni certifica descansos o jornada individual tras el RD 951/2026.
