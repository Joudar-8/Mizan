# Mizan (ميزان) — Android

Arabic-first personal finance tracker built with Kotlin, Jetpack Compose, Material 3, Room, and MVVM-style architecture.

## Project structure
- `app/`: Android application module and Kotlin sources.
- `gradle/wrapper/gradle-wrapper.properties`: Gradle distribution configuration.
- Root Gradle files: plugin versions and project settings.

## Build
Requirements: Android Studio, Android SDK Platform 35, JDK 17, and Gradle 8.9.
The GitHub Actions workflow provisions Gradle 8.9 and Android SDK automatically.

Run `gradle assembleDebug` from the project root when Gradle 8.9 is installed. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

**Wrapper note:** the Gradle wrapper properties are present, but the wrapper JAR and launch scripts are not included yet. Generate a complete wrapper locally with `gradle wrapper --gradle-version 8.9` if you have Gradle installed.

## Implemented starter features
- Arabic RTL UI and light/dark appearance toggle.
- Local Room storage for transactions, monthly budgets, and settings.
- Add income and expense entries; list and delete entries.
- Daily, weekly, and monthly dashboard totals (transactions in currencies other than the selected currency are excluded, not converted).
- Monthly budget entry, progress indicator, and 80%/100% warnings.
- Expense totals grouped by category.
- Primary currency selector (EUR, USD, IQD, GBP, CZK, HUF, PLN, SAR, AED).
- Offline-first operation; no sign-in or network permission.

## Not yet implemented
This is a starter version, not the full feature set originally requested. Missing features include editing transactions, custom transaction dates, date/category filters, working currency-rate management and historical conversion, budget conversion, charts and month-to-month comparisons, JSON/CSV backup and restore, Automated unit tests are being added to CI.

Changing the primary currency does not convert historical transactions; each transaction remains stored in its original currency. Dashboard, balance, and budget calculations include only transactions in the selected currency until proper exchange-rate conversion is implemented. Android cloud backup is disabled by default to avoid silently backing up private financial records.

## Verification
The source has been reorganized into a conventional Android project structure and a CI build workflow has been added. An actual Android build has not yet been executed in this environment. Check the GitHub Actions workflow result before treating the APK as build-verified.
