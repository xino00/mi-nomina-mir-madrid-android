# Mi nómina MIR Madrid · Android (Kotlin + Jetpack Compose)

Aplicación nativa Android en Kotlin y Jetpack Compose (Material 3) que replica al céntimo [mi-nomina-mir-madrid-lite](https://github.com/xino00/mi-nomina-mir-madrid-lite) (JS/Web, commit `ea8f0a8`) y [mi-nomina-mir-madrid-rs](https://github.com/xino00/mi-nomina-mir-madrid-rs) (Rust/GTK4, commit `0a2e6a2`): estimación mensual de nómina MIR R1–R5 del SERMAS, jornada completa y situación ordinaria, 2026–2027.

Funciona **100 % sin conexión** (el manifiesto no solicita el permiso `INTERNET`), sin cuenta y sin servidor. El perfil y el escenario se guardan en local mediante `DataStore<Preferences>` en el propio dispositivo, con normalización/migración automática y recuperación segura ante JSON corrupto.

## Criterios normativos (revisión 19/12/2026)

- **Guardias por fecha trabajada**, a mes vencido por defecto. Julio de 2026 y enero de 2027 son vigencias distintas. En 2027 se proyecta por defecto el +4,5 % del RDL 37/2026 sobre la tabla base de julio (desmarcable para comparar; no afecta a 2026 ni a tarifas manuales).
- **Formación 2027** (RD 951/2026): 18/28/38/48/58 % sobre sueldo, sustituyendo el complemento anterior. Sueldo base 2027 estimado en 1.449,67 € (+4,5 %), pendiente de tabla SERMAS.
- **Cotización por mes devengado** (Orden PJC/297/2026 + **RDL 46/2026**, BOE 16/12/2026): bases CC y CP distintas, prorrata, topes (**5.340,90 €** en 2027, +4,7 %), MEI (0,15 % / 0,17 %) y solidaridad. Tipos de CC, FP y desempleo (1,60 % ordinario) prorrogados en 2027.
- **Días especiales** (24, 25 y 31 de diciembre; 1 y 6 de enero): bloque propio aislado por fecha completa (`AAAA-MM-DD`), horas editables de 0 a 24 (24 h por defecto hasta agosto de 2027 y 17 h desde septiembre de 2027 por el RD 951/2026), tarifa fija de 24 h para el 1 y 6 de enero de 2026 y tarifa manual opcional del centro.
- **IRPF**: algoritmos oficiales **AEAT 2026 y 2027** (`ALGORITMO_2027.pdf`, 16/12/2026), incluyendo la minoración `REDUSMI` del art. 85.3 RIRPF (RDL 38/2026) en 2027 y mínimo del 15 % por relación laboral especial.
- **Comprobar una nómina emitida**: conciliación exacta al céntimo de total devengado, Seguridad Social, IRPF, demás descuentos y líquido declarado (admitiendo devoluciones con signo negativo).

Consulta [fuentes y criterios](docs/FUENTES.md) y [verificación](docs/VERIFICACION.md).

## Arquitectura

Proyecto Gradle multimódulo (wrapper `8.11.1`, AGP `8.7.3`, Kotlin `2.1.0`, bytecode JVM `17`):

- **`:core`** — Motor puro de cálculo en Kotlin JVM (`es.sermas.nominamir.core`), sin dependencias de Android ni de red: redondeo IEEE-754 al céntimo y `parseDecimal` estricto, reglas 2026–2027, cotizaciones, IRPF AEAT 2026/2027, modelo de recibo, serialización `kotlinx.serialization` (`1.7.3`), formateo en español y suite de pruebas JUnit 4 con los 19 sellos AEAT y los 720 recibos oráculo.
- **`:app`** — Aplicación Android Jetpack Compose (`es.sermas.nominamir`, `minSdk 26`, `compileSdk`/`targetSdk 35`, Compose BOM `2024.12.01`, Material 3): diseño adaptativo (`NavigationBar` en pantallas compactas `< 840 dp` y `NavigationRail` + doble panel en tablet/horizontal `>= 840 dp`), tema claro/oscuro/sistema, Edge-to-Edge, copia y compartición del recibo en texto plano, enlaces clicables a fuentes oficiales, persistencia local con `DataStore` (`1.1.1`) y validación estricta de decimales sin revertir en silencio a automático.

## Requisitos de compilación

- **JDK 21** (por ejemplo, Eclipse Temurin 21) para ejecutar Gradle; el bytecode generado apunta a Java 17.
- **Android SDK** con `platform-tools`, `platforms;android-35` y `build-tools;35.0.0`.
- Archivo `local.properties` en la raíz (ignorado por Git) apuntando a tu SDK:

```properties
sdk.dir=/ruta/a/tu/Android/Sdk
```

## Compilar, probar y verificar

```sh
./gradlew :core:test
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

O en una sola ejecución (la misma que valida el workflow de CI en `.github/workflows/ci.yml`):

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
```

### Salidas APK

- **Debug (instalable para pruebas):** `app/build/outputs/apk/debug/app-debug.apk`
- **Release (minificada con R8 + `shrinkResources`, recursos filtrados a `es`, sin `DebugProbesKt.bin`, `META-INF/*.version` ni `libdatastore_shared_counter.so`, sin firmar):** `app/build/outputs/apk/release/app-release-unsigned.apk`

No se incluye ningún keystore en el repositorio; para distribuir o instalar la variante `release`, fírmala con tu propia clave mediante `apksigner` o tu configuración local de firma.

### Instalación rápida del APK debug por ADB

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

En el dispositivo también puedes habilitar «Instalar aplicaciones desconocidas» e instalar el artefacto `app-debug-apk` generado por GitHub Actions (conservado 14 días).

## Paridad entre implementaciones

| Implementación | Motor | Interfaz | Estado normativo |
|---|---|---|---|
| `mi-nomina-mir-madrid-lite` (`ea8f0a8`) | JavaScript (ESM) | Web estática | Revisión 19/12/2026 |
| `mi-nomina-mir-madrid-rs` (`0a2e6a2`) | Rust (`nomina-core`) | GTK4 + libadwaita | Revisión 19/12/2026 |
| `mi-nomina-mir-madrid-android` (este repo) | Kotlin JVM (`:core`) | Jetpack Compose + Material 3 | Revisión 19/12/2026 |

## Licencia

MIT. Véase [LICENSE](LICENSE).
