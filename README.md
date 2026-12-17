# TIFFIN — Android Developer Intern Take-home

A single-module Android application built with **Kotlin** and **Jetpack Compose**. TIFFIN demonstrates local kitchen discovery and a simulated subscription lifecycle using bundled JSON data and on-device persistence.

> **Important:** This is an assessment prototype. It does not connect to a backend, process real payments, or create a real recurring subscription. No money is charged.

## 1. Project overview

### Main features

- Three primary destinations: kitchen list, kitchen details, and paywall.
- Twelve sample kitchens loaded from `app/src/main/assets/kitchens.json`.
- Loading, empty, and error states for kitchen data, including retry handling.
- Kitchen cards show the available kitchen information, including name, cuisine, price per tiffin, food type, and rating.
- The automatic paywall appears on the third cold launch for an unpaid user. It is not automatically shown again after it has been dismissed.
- A free user can open the paywall again using **Subscribe**.
- The paywall clearly explains the simulated ₹1 trial and the ₹249/month plan transition scheduled 24 hours later.
- A simulated purchase starts a 24-hour trial and saves its timestamps using Preferences DataStore.
- After the saved expiry time, the app changes the local entitlement to `PAID_ACTIVE`.
- WorkManager schedules the relevant notification. The saved expiry timestamp, rather than the worker, is the source of truth for subscription state.
- Trial and plan notifications use a notification channel. Android 13 and later require notification permission.
- Rotation and process recreation preserve the current screen, selected kitchen, and list scroll state where applicable. Subscription and launch information persist through DataStore across process death and force-stop/reopen.
- Material 3 styling, branded splash screen, system insets, and scrollable layouts for smaller screens and landscape.
- Weekly lunch and dinner menu information is available in the subscription-gated kitchen details experience.

### Subscription states

| State | Meaning |
|---|---|
| `FREE` | No trial has been started. |
| `TRIAL_ACTIVE` | Current time is before the saved trial expiry. Trial features are unlocked. |
| `PAID_ACTIVE` | The saved trial expiry has passed. The prototype marks the local ₹249/month plan active without charging money. |

The `PAID_ACTIVE` state remains active indefinitely in this prototype. A real subscription would require a billing provider and a trusted server-side entitlement source.

## 2. What I cut and why

- **Authentication and user accounts:** The three-screen brief did not require accounts. Local persistence keeps the prototype focused on the requested flow.
- **Backend, live location, and remote kitchen availability:** The assignment calls for locally bundled JSON data and does not require a backend.
- **Real payment processing and recurring billing:** The assignment specifies a fake purchase. The app therefore simulates the ₹1 trial and ₹249/month transition without a payment SDK or real charge.
- **Order tracking and advanced search/filtering:** These are outside the required scope. Development time was prioritised for the requested screens, persistence, subscription timing, and lifecycle behaviour.
- **Remote food photography:** Bundled/local assets keep the prototype self-contained and avoid external image services.

## 3. Architecture and persistence

The app is a **single-module** Android project. The UI is implemented with Jetpack Compose; screen state is exposed by a ViewModel and collected by Compose. Kitchen data is read from the local JSON asset through the repository on an IO dispatcher.

| Information | Storage / mechanism | Purpose |
|---|---|---|
| Kitchen catalogue | Bundled `kitchens.json` asset | Provides local kitchen data without a network dependency |
| Launch count and third-launch paywall state | Preferences DataStore | Retains launch/paywall behaviour across app restarts |
| Trial start and expiry timestamps | Preferences DataStore | Allows the app to recalculate entitlement after process death or force-stop |
| Plan activation timestamp and plan name | Preferences DataStore | Retains the local paid-demo state |
| Current screen, selected kitchen ID, and list scroll state | Compose saveable state / `LazyListState` | Restores UI state across recreation where supported |
| Observable screen state | ViewModel and `StateFlow` | Updates Compose UI when data or subscription state changes |
| Expiry notification | WorkManager | Schedules a notification; it is not the source of truth for entitlement |

On app start/resume, the app compares the current time with the saved expiry timestamp and refreshes the subscription state. This means the correct state can be recovered even if Android delays background work or the app was force-stopped.

## 4. Analytics

`analytics.kt` contains one `Analytics` interface and a Logcat implementation. The following five event types are implemented and were verified during development:

| Event | When it is logged |
|---|---|
| `kitchen_list_loaded` | Kitchen data loads successfully. |
| `kitchen_selected` | The user opens a kitchen detail screen. |
| `paywall_opened` | The paywall opens. The event includes `source=third_launch` or `source=subscribe`. |
| `trial_purchase_completed` | The simulated ₹1 trial purchase completes and is saved. |
| `subscription_activated` | The saved trial expires and the local monthly-plan state becomes active. |

The assignment requested four analytics moments. I implemented an additional `subscription_activated` event to observe the transition from trial to the active monthly-plan demo state.

**To inspect events:** Open Android Studio Logcat and filter by:

```text
TIFFIN_ANALYTICS
```

The paywall event should include the appropriate source value: `third_launch` for the automatic third-launch paywall or `subscribe` when opened from the Subscribe action.

## 5. Requirements and development environment

The project configuration used for this implementation:

- Language: Kotlin
- UI: Jetpack Compose / Material 3
- Project structure: single app module
- Minimum SDK: 24
- Compile / target SDK: 35
- JDK: 17
- Android Gradle Plugin: 8.7.3
- Gradle: 8.9
- Kotlin: 2.0.21

Use an Android Studio version compatible with the Android Gradle Plugin and Kotlin versions above, and install Android SDK Platform 35.

## 6. Clone, open, build, and install

### Clone the repository

Replace `https://github.com/kuljeetdhiman/TIFFIN` with the HTTPS or SSH URL of the submitted repository:

```bash
git clone https://github.com/kuljeetdhiman/TIFFIN
cd TIFFIN
```

### Open in Android Studio

1. Open Android Studio.
2. Choose **Open** and select the cloned project root (the folder containing `settings.gradle.kts`).
3. Set Gradle JDK to **JDK 17** if Android Studio does not select it automatically.
4. Install Android SDK Platform 35 if prompted.
5. Allow Gradle sync to finish.
6. Select an Android emulator or a connected Android device running Android 7.0 (API 24) or later.
7. Click **Run**.

### Build a debug APK

The repository should include the Gradle wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle/wrapper/gradle-wrapper.properties`) so the reviewer can use the project's pinned Gradle version.

On Windows, from the project root:

```powershell
.\gradlew.bat :app:assembleDebug
```

On macOS/Linux, from the project root:

```bash
./gradlew :app:assembleDebug
```

The generated debug APK is expected at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Alternatively, in Android Studio use **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

### Install using ADB

With an emulator or Android device connected and USB debugging enabled:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If the `adb` command is not on the system PATH, run it from the Android SDK `platform-tools` directory or use its full path.

## 7. Manual verification

### Verified during development

The following behaviours were exercised during development:

- Kitchen list and detail UI were checked.
- Rotation behaviour was tested.
- The automatic third-launch paywall was tested.
- Force-stop/reopen and process-death restoration were tested on the Pixel 8a emulator (`emulator-5554`).
- Subscription state remained available after process termination and reopening the app.
- All five analytics event types listed above were verified in Logcat, including the subscription activation event after a controlled expiry test.

### Reviewer test checklist

- [ ] Gradle sync completes using JDK 17 and the project's Gradle wrapper.
- [ ] Debug APK builds and installs on an API 24+ device/emulator.
- [ ] The kitchen list loads all 12 local records and displays the expected information.
- [ ] Loading, empty, and error/retry states behave as expected.
- [ ] Open a kitchen detail and return to the list.
- [ ] Rotate list and detail screens; verify that the current screen/selection and scroll position are restored sensibly.
- [ ] First and second cold launches do not show the automatic paywall.
- [ ] Third cold launch shows the automatic paywall for an unpaid user.
- [ ] Dismiss the third-launch paywall; it does not automatically reappear on later launches.
- [ ] Subscribe opens the paywall while the user is free.
- [ ] Complete the simulated purchase and verify `TRIAL_ACTIVE` and the displayed start/expiry information.
- [ ] Verify trial-gated weekly menu and delivery-slot features.
- [ ] Force-stop and reopen before expiry; verify that the trial remains active.
- [ ] In a controlled test environment, test the expiry boundary using a controlled clock or shortened test duration; verify transition to `PAID_ACTIVE`.
- [ ] Force-stop and reopen after expiry; verify that the state remains `PAID_ACTIVE` and the paywall does not return.
- [ ] Verify notifications; grant notification permission on Android 13+ when prompted.
- [ ] Verify analytics in Logcat using `TIFFIN_ANALYTICS`.
- [ ] Confirm that no real payment is attempted or charged.

## 8. Task 2 — Problems in the supplied code and corrected approach

### Four problems

1. **The ordinary mutable list is not observable Compose state.** Calling `items.addAll(...)` does not reliably trigger recomposition, so the UI may not display the loaded data.
2. **The `LaunchedEffect(items)` key is unstable.** The list is recreated during recomposition, so the effect can restart and repeat the load. A load operation should be owned by a ViewModel and started with a stable lifecycle/key.
3. **`URL.readText()` performs blocking I/O.** Running it from a composable effect on the main thread can freeze the UI and cause an Application Not Responding (ANR) condition.
4. **The API key is hardcoded in the app.** A secret embedded in an APK can be extracted and abused. The supplied assignment scenario does not need a network call or API key because the kitchens are provided as local JSON.

### Corrected version — recommended pattern

The corrected design uses a repository to read the bundled JSON on an IO dispatcher, a ViewModel to expose observable UI state, and a composable that observes that state. The following is a concise illustrative pattern; names can differ from the app's concrete implementation.

```kotlin
data class KitchenListUiState(
    val isLoading: Boolean = true,
    val kitchens: List<Kitchen> = emptyList(),
    val errorMessage: String? = null
)

class KitchenListViewModel(
    private val repository: KitchenRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(KitchenListUiState())
    val uiState: StateFlow<KitchenListUiState> = _uiState.asStateFlow()

    init {
        loadKitchens()
    }

    fun loadKitchens() {
        viewModelScope.launch {
            _uiState.value = KitchenListUiState(isLoading = true)
            try {
                val kitchens = withContext(Dispatchers.IO) {
                    repository.loadKitchens()
                }
                _uiState.value = KitchenListUiState(
                    isLoading = false,
                    kitchens = kitchens
                )
            } catch (exception: Exception) {
                _uiState.value = KitchenListUiState(
                    isLoading = false,
                    errorMessage = exception.message ?: "Unable to load kitchens"
                )
            }
        }
    }
}

@Composable
fun KitchenListScreen(viewModel: KitchenListViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when {
        state.isLoading -> CircularProgressIndicator()
        state.errorMessage != null -> {
            Column {
                Text(state.errorMessage)
                Button(onClick = viewModel::loadKitchens) {
                    Text("Retry")
                }
            }
        }
        state.kitchens.isEmpty() -> Text("No kitchens available")
        else -> LazyColumn {
            items(state.kitchens) { kitchen ->
                KitchenRow(kitchen)
            }
        }
    }
}
```

`KitchenRepository.loadKitchens()` should parse `app/src/main/assets/kitchens.json` using the application asset context. It should not embed a secret or make an unnecessary remote request. The actual project uses its repository/ViewModel structure for this purpose.

## 9. Task 3 — Release note and production considerations

### Release note

TIFFIN helps users discover home kitchens, review kitchen details, and explore a clearly disclosed trial subscription. Kitchen information is bundled locally, so the catalogue can be browsed without a backend. Trial and plan-demo state are saved on-device, and the weekly menu and delivery-slot features unlock while the user has an active entitlement.

### What I would test before release

I would test installation and launch on an API 24 emulator and a current Android device, including a compact-screen and landscape configuration. I would verify all 12 kitchen records, loading/empty/error states, navigation, rotation, the third-launch paywall, Subscribe, trial confirmation, timestamp calculation, force-stop/reopen persistence, the 24-hour transition, notification permission, and analytics events.

### Most likely production failure and detection

The highest-risk area is restoring subscription state around the exact trial-expiry boundary. I would cover this with deterministic timestamp tests around just-before, exactly-at, and just-after expiry. In a production release, I would also monitor crash/error reports and entitlement-transition telemetry for unexpected state changes.

### Rollback plan for an 11 PM release issue

1. Confirm the issue and assess its user impact using crash reports, logs, and support reports.
2. Halt or pause a staged rollout if the release is still being rolled out.
3. Identify the change that caused the regression and prepare a corrected build.
4. Publish a corrected build with a higher version code, then verify the affected flow before resuming rollout.
5. Communicate the issue and mitigation to the relevant team. Do not assume a published APK can simply be replaced by an older version.

### Next three features, in priority order

1. **Real subscription and entitlement handling:** Integrate a compliant billing provider and use a trusted server-side entitlement source of truth.
2. **Kitchen availability and delivery slots:** Add live availability and configurable delivery-slot inventory.
3. **Order placement and order management:** Let users place orders and view their order status/history.

## 10. Task 4 — Tools and AI usage report

- **Tools used:** ChatGPT for development assistance and Android Studio for implementation, Gradle builds, debugging, and testing.
- **Approximate AI contribution:** Approximately 60% AI-assisted and 40% my own work. This is my estimate of the overall development contribution, not a measured percentage of source-code lines.
- **My single best prompt (pasted as used):**

  > Help me build the TIFFIN Android Developer Intern assignment as a single-module Kotlin and Jetpack Compose app. Follow the assignment requirements closely. Use local JSON data for 12 kitchens, implement the kitchen list, kitchen detail and paywall screens, and handle loading, empty and error states. Implement the third-launch paywall and Subscribe flow, a simulated ₹1 trial followed by the ₹249/month plan after 24 hours, and persist subscription and launch state across rotation, process death and force-stop/reopen. Use a clean architecture with a repository, ViewModel, observable UI state and Logcat analytics. Provide integrated code and clear Android Studio build and testing instructions. Do not implement real payments or add unnecessary paid APIs.
  >
  > Ensure smooth and responsive scrolling throughout the application, especially on the kitchen list and kitchen detail screens. When a user opens a kitchen's weekly menu and then presses the Back button, navigate back to the kitchen list rather than exiting the application. Preserve the kitchen list's previous scroll position when returning from the kitchen detail screen, so the user can continue browsing from exactly where they left off. Also preserve the kitchen detail screen's scroll position when appropriate during screen recreation or navigation, avoiding unexpected jumps back to the top. Use appropriate Jetpack Compose state management, such as `LazyListState` and saveable state, to maintain scroll positions across navigation and configuration changes.

- **One actual AI mistake I caught:** AI-assisted time-related code was missing the `TimeUnit` import. Android Studio marked `TimeUnit` as unresolved. I identified the missing import and fixed it by adding `import java.util.concurrent.TimeUnit`.
- **One thing I completed manually:** I adjusted the splash-screen image size and inserted the image assets manually because getting the exact sizing and asset placement through prompting was taking too long.

## 11. Known prototype limitations

- The ₹1 purchase, 24-hour trial, and ₹249/month activation are simulated local states. No real payment is taken and no real recurring subscription is created.
- There is no backend account, server-side subscription validation, or remote kitchen inventory.
- The local `PAID_ACTIVE` demo state remains active indefinitely. It is not a production billing implementation.
- Notification delivery is subject to Android notification permission and background scheduling behaviour. The saved expiry timestamp remains the source of truth for entitlement state.

## 12. Additional implementation notes

### Weekly menu

Each kitchen provides separate lunch and dinner dishes for each day of the week. The local `kitchens.json` stores `day`, `lunch`, and `dinner` for each menu entry. The kitchen detail screen displays the day with distinct Lunch and Dinner information. The full weekly menu remains part of the subscription-gated experience.

### Branding and scrolling polish

- Replaced the temporary header symbol with the TIFFIN tiffin-container brand mark.
- Reused the brand mark in the kitchen detail hero and branded loading screen.
- Added launcher icon assets for Android density buckets and connected them through the application manifest.
- Kept the kitchen list as a single `LazyColumn`, with stable item keys and a shared card content type to reduce unnecessary item recomposition during scrolling.
- Kept kitchen detail in a single `LazyColumn` rather than nesting it inside another vertical scroll container, supporting native Compose scrolling in portrait and landscape.
