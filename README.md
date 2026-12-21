# Estrella

Estrella is an Android currency converter and travel budget tracker. Check a price in your home currency, save it as a trip expense, and see how much you have left. The app opens on the converter, so you can check a price without creating a trip or signing in.

| Convert a price | Track a trip | Review spending |
| :---: | :---: | :---: |
| ![Converting 1,200 Japanese yen to US dollars](docs/screenshots/convert.png) | ![Tokyo dashboard with a remaining budget of 1,650 USD](docs/screenshots/tokyo.png) | ![Tokyo spending grouped by lodging, shopping, food and transport](docs/screenshots/spending.png) |

## Try the Tokyo demo

The sample trip starts with a $2,000 budget and $350 in expenses. The screenshots show the starting balance and a separate price check.

1. On **Convert**, select JPY and USD, then enter **1200** for lunch. The result depends on the latest available rate.
2. Tap **Category & description**, choose **Food & drink**, and add a note. Tap **Done**, then **Add expense to Tokyo (sample)**.
3. Check the new balance on the dashboard. Open **Activity** and tap **Spending insights**. Expand **Food & drink** to see the purchases behind the total.
4. Return to **Activity** and tap the new expense to edit or delete it. Deleting it restores the original balance.

Use the gear on **Convert** to choose your home currency and decide whether to remember the last currency pair. Each trip keeps its own budget currency, even when the default changes.

## Engineering decisions

- **Currency precision.** [ConversionCalculator.kt](app/src/main/java/com/example/estrella/domain/ConversionCalculator.kt) computes cross rates with Kotlin and BigDecimal. It rounds once to the destination currency's precision. New expenses retain both rate components so that editing the amount uses the original quote, even after a rate refresh.
- **Local storage.** [Room](app/src/main/java/com/example/estrella/data/EstrellaDatabase.kt) stores trips and expenses on the device. Budget costs use integer minor units. The version 4 migration preserves existing totals and derives a fixed ratio from the two amounts saved by older versions. Their exact historical quotes are unavailable.
- **Offline use.** The [rate repository](app/src/main/java/com/example/estrella/data/ExchangeRateRepository.kt) fetches reference rates from [Frankfurter v2](https://frankfurter.dev/) and caches them locally. The converter labels cached rates and shows their date. A first cross-currency conversion requires a connection. Same-currency expenses work offline.
- **Interface.** Jetpack Compose and Material 3 render the converter, trip dashboard, and activity screens. ViewModels coordinate rate updates and changes to saved trips.

Reference rates are estimates. Card fees and settlement rates can change the final charge. Estrella has no account system or cross-device sync.

## Run locally

Open the project in Android Studio with JDK 17 and Android SDK 36. Sync Gradle, select an Android 8.0 or newer device (API 26+), and run the app module. No API key is required.

### Build and test

Run these commands from the repository root in PowerShell.

~~~powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
~~~

The [local tests](app/src/test/java/com/example/estrella) cover conversion and rounding, rate availability, spending totals, preferences, and Room migrations. Robolectric downloads Android runtime artifacts on the first run.

With a device or emulator connected, run the [Compose navigation test](app/src/androidTest/java/com/example/estrella/ConverterNavigationTest.kt) to check that dismissing Settings returns to the converter.

~~~powershell
.\gradlew.bat :app:connectedDebugAndroidTest
~~~
