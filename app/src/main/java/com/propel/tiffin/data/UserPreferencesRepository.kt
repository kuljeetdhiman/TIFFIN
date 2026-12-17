package com.propel.tiffin.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "tiffin_preferences")

enum class SubscriptionStatus { FREE, TRIAL_ACTIVE, PAID_ACTIVE }

data class UserPreferences(
    val launchCount: Int = 0,
    val automaticPaywallShown: Boolean = false,
    val trialStartMillis: Long? = null,
    val trialExpiryMillis: Long? = null,
    val planActivatedMillis: Long? = null,
    val subscriptionName: String = "Tiffin Plus Monthly"
) {
    fun statusAt(now: Long): SubscriptionStatus = when {
        planActivatedMillis != null -> SubscriptionStatus.PAID_ACTIVE
        trialStartMillis != null && trialExpiryMillis != null && now < trialExpiryMillis -> SubscriptionStatus.TRIAL_ACTIVE
        trialExpiryMillis != null && now >= trialExpiryMillis -> SubscriptionStatus.PAID_ACTIVE
        else -> SubscriptionStatus.FREE
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LAUNCH_COUNT = intPreferencesKey("launch_count")
        val AUTOMATIC_PAYWALL_SHOWN = booleanPreferencesKey("automatic_paywall_shown")
        val TRIAL_START = longPreferencesKey("trial_start_millis")
        val TRIAL_EXPIRY = longPreferencesKey("trial_expiry_millis")
        val PLAN_ACTIVATED = longPreferencesKey("plan_activated_millis")
        val SUBSCRIPTION_NAME = stringPreferencesKey("subscription_name")
    }

    /** Atomically records a genuine cold launch and returns whether this is the third-launch paywall. */
    suspend fun recordLaunchAndGet(): Pair<UserPreferences, Boolean> {
        var result = UserPreferences()
        var showPaywall = false
        context.dataStore.edit { prefs ->
            val count = (prefs[Keys.LAUNCH_COUNT] ?: 0) + 1
            val alreadyShown = prefs[Keys.AUTOMATIC_PAYWALL_SHOWN] ?: false
            showPaywall = count == 3 && !alreadyShown
            prefs[Keys.LAUNCH_COUNT] = count
            if (showPaywall) prefs[Keys.AUTOMATIC_PAYWALL_SHOWN] = true
            result = read(prefs)
        }
        return result to showPaywall
    }

    suspend fun get(): UserPreferences = read(context.dataStore.data.first())

    suspend fun saveTrial(startMillis: Long, expiryMillis: Long, name: String = "Tiffin Plus Monthly") {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRIAL_START] = startMillis
            prefs[Keys.TRIAL_EXPIRY] = expiryMillis
            prefs.remove(Keys.PLAN_ACTIVATED)
            prefs[Keys.SUBSCRIPTION_NAME] = name
        }
    }

    /** Idempotent: can safely be called on every app resume after the expiry timestamp. */
    suspend fun activatePlanIfExpired(now: Long): Boolean {
        var newlyActivated = false
        context.dataStore.edit { prefs ->
            val expiry = prefs[Keys.TRIAL_EXPIRY]
            val activated = prefs[Keys.PLAN_ACTIVATED]
            if (expiry != null && now >= expiry && activated == null) {
                prefs[Keys.PLAN_ACTIVATED] = expiry
                newlyActivated = true
            }
        }
        return newlyActivated
    }

    private fun read(prefs: androidx.datastore.preferences.core.Preferences) = UserPreferences(
        launchCount = prefs[Keys.LAUNCH_COUNT] ?: 0,
        automaticPaywallShown = prefs[Keys.AUTOMATIC_PAYWALL_SHOWN] ?: false,
        trialStartMillis = prefs[Keys.TRIAL_START],
        trialExpiryMillis = prefs[Keys.TRIAL_EXPIRY],
        planActivatedMillis = prefs[Keys.PLAN_ACTIVATED],
        subscriptionName = prefs[Keys.SUBSCRIPTION_NAME] ?: "Tiffin Plus Monthly"
    )
}
