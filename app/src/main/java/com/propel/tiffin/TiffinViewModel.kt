
package com.propel.tiffin

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.propel.tiffin.data.Kitchen
import com.propel.tiffin.data.KitchenRepository
import com.propel.tiffin.data.SubscriptionStatus
import com.propel.tiffin.data.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

sealed interface KitchenListState {
    data object Loading : KitchenListState
    data class Success(val kitchens: List<Kitchen>) : KitchenListState
    data object Empty : KitchenListState
    data class Error(val message: String) : KitchenListState
}

data class TiffinUiState(
    val listState: KitchenListState = KitchenListState.Loading,
    val subscriptionStatus: SubscriptionStatus = SubscriptionStatus.FREE,
    val launchCount: Int = 0,
    val showPaywall: Boolean = false,
    val trialStartMillis: Long? = null,
    val trialExpiryMillis: Long? = null,
    val planActivatedMillis: Long? = null,
    val subscriptionName: String = "Tiffin Plus Monthly",
    val isReady: Boolean = false,
    val isPurchaseSaving: Boolean = false,
    val showPlanActivatedMessage: Boolean = false,
    val showTrialConfirmation: Boolean = false
) {
    val hasEntitlement: Boolean
        get() = subscriptionStatus != SubscriptionStatus.FREE
}

class TiffinViewModel(application: Application) : AndroidViewModel(application) {

    private val kitchenRepository = KitchenRepository(application)
    private val preferencesRepository = UserPreferencesRepository(application)
    private val analytics: Analytics = LogcatAnalytics()

    private val _uiState = MutableStateFlow(TiffinUiState())
    val uiState: StateFlow<TiffinUiState> = _uiState.asStateFlow()

    init {
        loadKitchens()
    }

    private fun loadKitchens() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                listState = KitchenListState.Loading
            )

            kitchenRepository.getKitchens()
                .onSuccess { kitchens ->
                    _uiState.value = _uiState.value.copy(
                        listState = if (kitchens.isEmpty()) {
                            KitchenListState.Empty
                        } else {
                            KitchenListState.Success(kitchens)
                        }
                    )

                    if (kitchens.isNotEmpty()) {
                        analytics.track("kitchen_list_loaded")
                    }
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        listState = KitchenListState.Error(
                            error.message ?: "Unable to load kitchens."
                        )
                    )
                }
        }
    }

    fun initialize(countAsLaunch: Boolean) {
        if (_uiState.value.isReady) return

        viewModelScope.launch {
            // Keep the branded TIFFIN splash visible for at least 2.5 seconds.
            val splashStartedAt = SystemClock.elapsedRealtime()

            val (prefs, thirdLaunchPaywall) = if (countAsLaunch) {
                preferencesRepository.recordLaunchAndGet()
            } else {
                preferencesRepository.get() to false
            }

            val newlyActivated =
                preferencesRepository.activatePlanIfExpired(
                    System.currentTimeMillis()
                )

            refreshSubscriptionState()
            scheduleExpiryNotification()

            if (newlyActivated) {
                TiffinNotifications.showPlanActivated(getApplication())
                analytics.track("subscription_activated")
            }

            val remainingSplashTime =
                2_500L - (SystemClock.elapsedRealtime() - splashStartedAt)

            if (remainingSplashTime > 0L) {
                delay(remainingSplashTime)
            }

            val current = _uiState.value

            _uiState.value = current.copy(
                launchCount = prefs.launchCount,
                showPaywall = thirdLaunchPaywall &&
                        current.subscriptionStatus == SubscriptionStatus.FREE,
                showPlanActivatedMessage = newlyActivated,
                isReady = true
            )

            if (_uiState.value.showPaywall) {
                analytics.track("paywall_opened source=third_launch")
            }
        }
    }

    /**
     * Called from Activity.onStart.
     * Timestamp evaluation also works after force-stop or process death.
     */
    fun refreshSubscription() {
        viewModelScope.launch {
            val newlyActivated =
                preferencesRepository.activatePlanIfExpired(
                    System.currentTimeMillis()
                )

            refreshSubscriptionState()

            if (newlyActivated) {
                TiffinNotifications.showPlanActivated(getApplication())
                analytics.track("subscription_activated")

                _uiState.value = _uiState.value.copy(
                    showPlanActivatedMessage = true
                )
            }
        }
    }

    private suspend fun refreshSubscriptionState() {
        val prefs = preferencesRepository.get()
        val now = System.currentTimeMillis()

        _uiState.value = _uiState.value.copy(
            subscriptionStatus = prefs.statusAt(now),
            trialStartMillis = prefs.trialStartMillis,
            trialExpiryMillis = prefs.trialExpiryMillis,
            planActivatedMillis = prefs.planActivatedMillis,
            subscriptionName = prefs.subscriptionName
        )
    }

    fun selectKitchen(kitchen: Kitchen) {
        analytics.track("kitchen_selected")
    }

    fun openPaywall() {
        if (
            _uiState.value.hasEntitlement ||
            _uiState.value.isPurchaseSaving
        ) return

        _uiState.value = _uiState.value.copy(showPaywall = true)

        analytics.track("paywall_opened source=subscribe")
    }

    fun closePaywall() {
        _uiState.value = _uiState.value.copy(showPaywall = false)
    }

    fun purchase() {
        val current = _uiState.value

        if (current.hasEntitlement || current.isPurchaseSaving) return

        _uiState.value = current.copy(isPurchaseSaving = true)

        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val expiry = start + TimeUnit.HOURS.toMillis(24)

            runCatching {
                preferencesRepository.saveTrial(start, expiry)
            }
                .onSuccess {
                    refreshSubscriptionState()
                    scheduleExpiryNotification()

                    TiffinNotifications.showTrialActivated(getApplication())

                    _uiState.value = _uiState.value.copy(
                        showPaywall = false,
                        isPurchaseSaving = false,
                        showTrialConfirmation = true
                    )

                    analytics.track("trial_purchase_completed")
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isPurchaseSaving = false
                    )
                }
        }
    }

    private fun scheduleExpiryNotification() {
        val expiry = _uiState.value.trialExpiryMillis ?: return

        if (_uiState.value.subscriptionStatus != SubscriptionStatus.TRIAL_ACTIVE) {
            return
        }

        val delayMillis =
            (expiry - System.currentTimeMillis()).coerceAtLeast(0L)

        val request = OneTimeWorkRequestBuilder<TrialExpiryWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(getApplication()).enqueueUniqueWork(
            "tiffin_trial_expiry",
            ExistingWorkPolicy.KEEP,
            request
        )

        // Keeps the visible UI in sync if the app remains open until expiry.
        viewModelScope.launch {
            kotlinx.coroutines.delay(delayMillis)
            refreshSubscription()
        }
    }

    fun dismissTrialConfirmation() {
        _uiState.value = _uiState.value.copy(
            showTrialConfirmation = false
        )
    }

    fun dismissPlanActivatedMessage() {
        _uiState.value = _uiState.value.copy(
            showPlanActivatedMessage = false
        )
    }

    fun retryKitchens() = loadKitchens()
}
