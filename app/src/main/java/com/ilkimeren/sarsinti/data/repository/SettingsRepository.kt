package com.ilkimeren.sarsinti.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.LocalHelpRequest
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Kullanıcı ayarları (bağlam 3.12). Yalnızca cihazda, DataStore'da tutulur. */
interface SettingsRepository {
    val settings: Flow<UserSettings>

    suspend fun setHomeLocation(location: HomeLocation)
    suspend fun setNotificationRule(rule: NotificationRule)
    suspend fun setFollowedProvinces(provinces: Set<String>)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun completeOnboarding()
    suspend fun setHousehold(household: HouseholdInfo)
    /** "Çantamı kontrol ettim" (09). */
    suspend fun markKitChecked()
    suspend fun setKitCheckReminderSent(atMillis: Long)
    /** Görünen ad (10); kurallara uyduğu çağıran tarafta denetlenir (`util/DisplayName`). */
    suspend fun setDisplayName(name: String)
    suspend fun setDemoMode(enabled: Boolean)
    /** 18: çembersiz yardım isteği; `null` kapatır. */
    suspend fun setLocalHelpRequest(request: LocalHelpRequest?)
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStoreSettingsRepository(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) : SettingsRepository {

    private val dataStore = context.applicationContext.settingsDataStore

    override val settings: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[ONBOARDING_COMPLETED] ?: false,
            homeLocation = readHomeLocation(prefs),
            notificationRule = NotificationRule(
                minMagnitude = prefs[RULE_MIN_MAGNITUDE] ?: NotificationRule.DEFAULT_MIN_MAGNITUDE,
                maxDistanceKm = prefs[RULE_MAX_DISTANCE_KM] ?: NotificationRule.DEFAULT_MAX_DISTANCE_KM,
            ),
            followedProvinces = prefs[FOLLOWED_PROVINCES] ?: emptySet(),
            themeMode = prefs[THEME_MODE]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: ThemeMode.SYSTEM,
            alertsSinceMillis = prefs[ALERTS_SINCE] ?: 0L,
            household = readHousehold(prefs),
            kitCheckedAtMillis = prefs[KIT_CHECKED_AT],
            kitCheckReminderSentAtMillis = prefs[KIT_CHECK_REMINDER_SENT_AT],
            displayName = prefs[DISPLAY_NAME],
            demoMode = prefs[DEMO_MODE] ?: false,
            localHelpRequest = prefs[LOCAL_HELP_EVENT_ID]?.let { eventId ->
                LocalHelpRequest(eventId, prefs[LOCAL_HELP_LABEL], prefs[LOCAL_HELP_CREATED_AT] ?: 0L)
            },
        )
    }

    override suspend fun setHomeLocation(location: HomeLocation) {
        dataStore.edit {
            it[HOME_LATITUDE] = location.latitude
            it[HOME_LONGITUDE] = location.longitude
            it[HOME_SOURCE] = location.source.name
            if (location.province != null) it[HOME_PROVINCE] = location.province else it.remove(HOME_PROVINCE)
            if (location.district != null) it[HOME_DISTRICT] = location.district else it.remove(HOME_DISTRICT)
            it[ALERTS_SINCE] = clock()
        }
    }

    override suspend fun setNotificationRule(rule: NotificationRule) {
        dataStore.edit {
            it[RULE_MIN_MAGNITUDE] = rule.minMagnitude
            it[RULE_MAX_DISTANCE_KM] = rule.maxDistanceKm
            it[ALERTS_SINCE] = clock()
        }
    }

    override suspend fun setFollowedProvinces(provinces: Set<String>) {
        dataStore.edit {
            it[FOLLOWED_PROVINCES] = provinces
            it[ALERTS_SINCE] = clock()
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    override suspend fun completeOnboarding() {
        dataStore.edit {
            it[ONBOARDING_COMPLETED] = true
            it[ALERTS_SINCE] = clock()
        }
    }

    override suspend fun setHousehold(household: HouseholdInfo) {
        dataStore.edit {
            it[HOUSEHOLD_PERSONS] = household.personCount
                .coerceIn(HouseholdInfo.MIN_PERSONS, HouseholdInfo.MAX_PERSONS)
            it[HOUSEHOLD_BABY] = household.hasBaby
            it[HOUSEHOLD_ELDERLY] = household.hasElderly
            it[HOUSEHOLD_DISABLED] = household.hasDisabled
            it[HOUSEHOLD_MEDICATION] = household.hasMedication
            it[HOUSEHOLD_PET] = household.hasPet
            // 6 aylık kontrol hatırlatması hane bilgilerinin ilk girildiği andan sayılmaya başlar.
            if (it[KIT_CHECKED_AT] == null) it[KIT_CHECKED_AT] = clock()
        }
    }

    override suspend fun markKitChecked() {
        dataStore.edit { it[KIT_CHECKED_AT] = clock() }
    }

    override suspend fun setKitCheckReminderSent(atMillis: Long) {
        dataStore.edit { it[KIT_CHECK_REMINDER_SENT_AT] = atMillis }
    }

    override suspend fun setDisplayName(name: String) {
        dataStore.edit { it[DISPLAY_NAME] = name }
    }

    override suspend fun setDemoMode(enabled: Boolean) {
        dataStore.edit { it[DEMO_MODE] = enabled }
    }

    override suspend fun setLocalHelpRequest(request: LocalHelpRequest?) {
        dataStore.edit { prefs ->
            if (request == null) {
                prefs.remove(LOCAL_HELP_EVENT_ID)
                prefs.remove(LOCAL_HELP_LABEL)
                prefs.remove(LOCAL_HELP_CREATED_AT)
            } else {
                prefs[LOCAL_HELP_EVENT_ID] = request.eventId
                if (request.eventLabel != null) prefs[LOCAL_HELP_LABEL] = request.eventLabel else prefs.remove(LOCAL_HELP_LABEL)
                prefs[LOCAL_HELP_CREATED_AT] = request.createdAtMillis
            }
        }
    }

    private fun readHousehold(prefs: Preferences): HouseholdInfo? {
        val persons = prefs[HOUSEHOLD_PERSONS] ?: return null
        return HouseholdInfo(
            personCount = persons,
            hasBaby = prefs[HOUSEHOLD_BABY] ?: false,
            hasElderly = prefs[HOUSEHOLD_ELDERLY] ?: false,
            hasDisabled = prefs[HOUSEHOLD_DISABLED] ?: false,
            hasMedication = prefs[HOUSEHOLD_MEDICATION] ?: false,
            hasPet = prefs[HOUSEHOLD_PET] ?: false,
        )
    }

    private fun readHomeLocation(prefs: Preferences): HomeLocation? {
        val latitude = prefs[HOME_LATITUDE] ?: return null
        val longitude = prefs[HOME_LONGITUDE] ?: return null
        return HomeLocation(
            latitude = latitude,
            longitude = longitude,
            province = prefs[HOME_PROVINCE],
            district = prefs[HOME_DISTRICT],
            source = prefs[HOME_SOURCE]?.let { name -> LocationSource.entries.firstOrNull { it.name == name } }
                ?: LocationSource.LIST,
        )
    }

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val HOME_LATITUDE = doublePreferencesKey("home_latitude")
        val HOME_LONGITUDE = doublePreferencesKey("home_longitude")
        val HOME_PROVINCE = stringPreferencesKey("home_province")
        val HOME_DISTRICT = stringPreferencesKey("home_district")
        val HOME_SOURCE = stringPreferencesKey("home_source")
        val RULE_MIN_MAGNITUDE = doublePreferencesKey("rule_min_magnitude")
        val RULE_MAX_DISTANCE_KM = intPreferencesKey("rule_max_distance_km")
        val FOLLOWED_PROVINCES = stringSetPreferencesKey("followed_provinces")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ALERTS_SINCE = longPreferencesKey("alerts_since_millis")
        val HOUSEHOLD_PERSONS = intPreferencesKey("household_persons")
        val HOUSEHOLD_BABY = booleanPreferencesKey("household_baby")
        val HOUSEHOLD_ELDERLY = booleanPreferencesKey("household_elderly")
        val HOUSEHOLD_DISABLED = booleanPreferencesKey("household_disabled")
        val HOUSEHOLD_MEDICATION = booleanPreferencesKey("household_medication")
        val HOUSEHOLD_PET = booleanPreferencesKey("household_pet")
        val KIT_CHECKED_AT = longPreferencesKey("kit_checked_at_millis")
        val KIT_CHECK_REMINDER_SENT_AT = longPreferencesKey("kit_check_reminder_sent_at_millis")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val LOCAL_HELP_EVENT_ID = stringPreferencesKey("local_help_event_id")
        val LOCAL_HELP_LABEL = stringPreferencesKey("local_help_label")
        val LOCAL_HELP_CREATED_AT = longPreferencesKey("local_help_created_at")
    }
}
