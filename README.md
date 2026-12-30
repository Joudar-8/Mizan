# Mizan (ميزان) — Native Android project

A native Android finance-tracking project using Kotlin, Jetpack Compose, Material 3, Room, and an MVVM-style ViewModel/repository structure.

## Open the project
1. Extract this archive.
2. In Android Studio, choose **Open** and select the `Mizan` directory (the directory containing `settings.gradle.kts`).
3. Install Android SDK Platform 35 and Android Build Tools when Android Studio prompts you.
4. Allow Gradle sync to finish, then run the `app` configuration on an Android 8.0+ device or emulator.

## Build a debug APK
From the project root, run:

```bash
 gradle assembleDebug
```

If you have a Gradle wrapper configured locally, use `./gradlew assembleDebug` instead.

Expected output after a successful build:

`app/build/outputs/apk/debug/app-debug.apk`

## Current implementation
- Native Android application (minSdk 26, target/compile SDK 35).
- Kotlin, Compose, Material 3, Room, KSP, and lifecycle ViewModel.
- Arabic-first RTL layout and light/dark theme toggle.
- Room persistence for transactions, monthly budgets, and app settings.
- Add income/expense transactions with amount, category, description, notes, and current timestamp.
- Transaction list with income/expense filters and delete action.
- Daily/weekly/monthly dashboard summaries, total recorded balance, monthly budget consumption and threshold warnings.
- Category-based expense summary.
- Primary-currency selector for EUR, USD, IQD, GBP, CZK, HUF, PLN, SAR, and AED.
- Decimal amounts stored as strings to avoid binary floating-point representation errors.
- Offline operation; no account or internet permission is required.

## Important: scope and verification status
This archive is a **starter implementation, not a finished production finance app**. The following requested features are not yet implemented: transaction editing, custom transaction dates, date/category filtering, exchange-rate entry and historical currency conversion, budget conversion on currency changes, graphical charts/month-to-month comparisons, and JSON/CSV backup import/export. Automated unit/UI tests have not been added.

No APK is included. This environment does not have Android SDK, Android build-tools, or a Gradle installation, so an APK could not be built or tested here. Do not rely on this starter project as a complete accounting record until the missing functionality is implemented and the app is built and tested in Android Studio.
