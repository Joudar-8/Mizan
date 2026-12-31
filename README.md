# Mizan (ميزان) — Android

Arabic-first, offline-first personal finance application built with Kotlin, Jetpack Compose, Material 3, Room, and a ViewModel/repository architecture.

## Project structure
- `app/`: Android application module and Kotlin sources.
- `app/src/main/java/com/mizan/finance/data`: Room entities, DAO, database and migrations.
- `app/src/main/java/com/mizan/finance/domain`: finance calculations, repository and Fio CSV parser.
- `app/src/test`: JVM unit tests.
- `app/src/androidTest`: Room database, migration and Android instrumentation tests.
- `.github/workflows/android.yml`: automated build and test workflow.

## Build requirements
- Windows, macOS or Linux with Android Studio.
- JDK 17 and Android SDK Platform 35. The committed Gradle 8.9 wrapper downloads and selects the required Gradle version.
- Minimum Android SDK: 26.

The GitHub Actions workflow uses the committed Gradle wrapper. It runs JVM unit tests, Android lint, debug APK assembly, a minified unsigned release APK build, and instrumented tests on an Android emulator. A green workflow is required before an artifact is treated as verified.

Run `./gradlew testDebugUnitTest assembleDebug` on macOS/Linux, or `gradlew.bat testDebugUnitTest assembleDebug` on Windows. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The release APK is currently unsigned and is not suitable for distribution until a secure signing configuration is added.

## Implemented features
- Arabic RTL interface and light/dark appearance toggle.
- Local Room storage for transactions, monthly budgets, settings and bank-import staging.
- Add income and expense entries.
- Edit transactions and choose custom transaction dates.
- Search the ledger by description, category, notes, currency or amount; filter by transaction type.
- Individual and multi-select transaction deletion, with confirmation. Deleting a ledger transaction that came from a staged bank row returns that row to bank review so it can be imported again.
- Optional bulk income-category update for previous income entries matching the same merchant/source description.
- Daily, ISO-weekly and monthly dashboard totals.
- Annual comparison, cumulative balance across all recorded years, and balance as of a selected date.
- Monthly budget entry, progress indicator and 80%/100% warnings.
- Expense totals grouped by category.
- Localized amount entry supporting decimal comma and Arabic/Persian numerals.
- Primary currency selector: EUR, USD, IQD, GBP, CZK, HUF, PLN, SAR and AED.
- Fio CSV statement import with duplicate detection and a review-before-import flow.
- Initial Fio API Banking read-only token flow: on-device token entry, Android Keystore AES-GCM encryption, HTTPS GET client, request throttling, JSON parsing and review-before-import staging. This feature still requires validation against a real Fio account.
- Revolut CSV statement import only; non-completed rows are skipped when the export includes a transaction status column.
- Versioned JSON backup and restore for transactions, budgets, settings and bank-import data, with validation, preview and explicit replace confirmation.
- Bank import staging prevents a bank row from being committed into the ledger more than once.
- Offline-first operation; no sign-in and no bank passwords or PINs are requested.

## Banking status and security
- Fio: CSV import is available. An initial direct read-only API Banking flow is implemented using the user's 64-character account-monitoring token. The token is encrypted with Android Keystore and is not stored in Room or included in backups. The live flow has not yet been verified against a real Fio account and must remain labelled as under test.
- Revolut: CSV statement import only. Mizan does not request or store a Revolut token, password or login credentials.
- Other European banks: no provider has been selected or connected. Any future aggregator-based Open Banking integration requires coverage, pricing, legal-role and security review; provider secrets must not be embedded in the APK.
- No payment initiation is implemented. Fio requests use HTTPS GET only.

## Known limitations — work still required
- Advanced date/category filters and richer reporting views.
- Currency conversion, exchange-rate management and historical-rate snapshots. Changing the primary currency does not convert historical transactions; totals only include records already denominated in the selected currency.
- Budget conversion, charts, month-to-month comparisons and richer reports.
- Broader Compose UI and device-level testing, including non-UTC timezone coverage and accessibility verification.
- A signed release/AAB pipeline and secure signing-key management before Play Store publication.

Mizan is under active development. Do not treat the current debug build as a finished financial product. Review the latest GitHub Actions run and the known limitations above before installing or relying on a build.
