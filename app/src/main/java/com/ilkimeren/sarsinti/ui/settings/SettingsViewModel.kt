package com.ilkimeren.sarsinti.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.Province
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.data.model.UserSettings
import com.ilkimeren.sarsinti.data.repository.AccountRepository
import com.ilkimeren.sarsinti.data.repository.AccountState
import com.ilkimeren.sarsinti.data.repository.DefaultEarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.LocationRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.notification.EarthquakeAlertChecker
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.DisplayName
import com.ilkimeren.sarsinti.worker.EarthquakeCheckScheduler
import com.ilkimeren.sarsinti.worker.KitReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Geliştirici araçlarının (yalnızca debug derlemesi) sonucu. */
sealed interface DeveloperMessage {
    data class TestAlertSent(val notificationCount: Int) : DeveloperMessage
    data object NeedsHomeLocation : DeveloperMessage
    data object CheckStarted : DeveloperMessage
    data object TestDataDeleted : DeveloperMessage
    data object KitCheckStarted : DeveloperMessage
}

/** Görünen ad penceresi açıksa durumu; [error] son kaydetme denemesinin hatası. */
data class DisplayNameEditor(val error: DisplayName.Error? = null)

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val provinces: List<Province> = emptyList(),
    val developerMessage: DeveloperMessage? = null,
    val account: AccountState = AccountState.Connecting,
    val displayNameEditor: DisplayNameEditor? = null,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    locationRepository: LocationRepository,
    private val earthquakeRepository: EarthquakeRepository,
    private val alertChecker: EarthquakeAlertChecker,
    private val checkScheduler: EarthquakeCheckScheduler,
    private val kitReminderScheduler: KitReminderScheduler,
    private val accountRepository: AccountRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val provinces = MutableStateFlow<List<Province>>(emptyList())
    private val developerMessage = MutableStateFlow<DeveloperMessage?>(null)
    private val displayNameEditor = MutableStateFlow<DisplayNameEditor?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        provinces,
        developerMessage,
        accountRepository.state,
        displayNameEditor,
    ) { settings, list, message, account, editor ->
        SettingsUiState(
            settings = settings,
            provinces = list,
            developerMessage = message,
            account = account,
            displayNameEditor = editor,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    init {
        viewModelScope.launch { provinces.value = locationRepository.provinces() }
    }

    fun setNotificationRule(rule: NotificationRule) {
        viewModelScope.launch { settingsRepository.setNotificationRule(rule) }
    }

    fun addFollowedProvince(name: String) = updateFollowed { it + name }

    fun removeFollowedProvince(name: String) = updateFollowed { it - name }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDemoMode(enabled) }
    }

    fun editDisplayName() {
        displayNameEditor.value = DisplayNameEditor()
    }

    fun cancelDisplayName() {
        displayNameEditor.value = null
    }

    /** Ad geçerliyse kaydeder (Firebase'e eşitleme `SarsintiApplication`'da kendiliğinden başlar). */
    fun saveDisplayName(input: String) {
        when (val result = DisplayName.validate(input)) {
            is DisplayName.Result.Invalid -> displayNameEditor.value = DisplayNameEditor(result.error)
            is DisplayName.Result.Valid -> viewModelScope.launch {
                settingsRepository.setDisplayName(result.name)
                displayNameEditor.value = null
            }
        }
    }

    /** Firebase'e bağlanılamadıysa "Tekrar dene". */
    fun retryAccount() {
        viewModelScope.launch { accountRepository.sync() }
    }

    // ---------- Geliştirici araçları (yalnızca debug derlemesinde görünür) ----------

    /**
     * Konumum'a ~11 km uzaklıkta, kuraldaki büyüklüğün biraz üstünde sahte bir deprem yazar ve
     * bildirim kontrolünü AFAD'a gitmeden çalıştırır: gerçek bir depremdeki yolun aynısı (kural,
     * tekrar engeli, bildirim, dokununca detay). [label] listede görünecek yer adıdır.
     */
    fun sendTestAlert(label: String) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val home = settings.homeLocation
            if (home == null) {
                developerMessage.value = DeveloperMessage.NeedsHomeLocation
                return@launch
            }
            val now = clock()
            earthquakeRepository.insertTestEarthquake(
                Earthquake(
                    eventId = DefaultEarthquakeRepository.TEST_EVENT_PREFIX + now,
                    timeMillis = now,
                    latitude = home.latitude + TEST_LATITUDE_OFFSET,
                    longitude = home.longitude,
                    depthKm = 7.0,
                    magnitude = settings.notificationRule.minMagnitude + 0.3,
                    magnitudeType = "ML",
                    location = label,
                    province = home.province,
                    district = home.district,
                ),
            )
            developerMessage.value = DeveloperMessage.TestAlertSent(alertChecker.check(refresh = false))
        }
    }

    /** Arka plandaki kontrolü (AFAD'dan gerçek veriyle) hemen bir kez çalıştırır. */
    fun runCheckNow() {
        checkScheduler.runNow()
        developerMessage.value = DeveloperMessage.CheckStarted
    }

    /** Çanta hatırlatma kontrolünü (son kullanma, 6 aylık kontrol) hemen çalıştırır. */
    fun runKitRemindersNow() {
        kitReminderScheduler.runNow()
        developerMessage.value = DeveloperMessage.KitCheckStarted
    }

    fun deleteTestData() {
        viewModelScope.launch {
            alertChecker.deleteTestData()
            developerMessage.value = DeveloperMessage.TestDataDeleted
        }
    }

    private fun updateFollowed(change: (Set<String>) -> Set<String>) {
        viewModelScope.launch {
            settingsRepository.setFollowedProvinces(change(uiState.value.settings.followedProvinces))
        }
    }

    companion object {
        /** Sahte deprem Konumum'un ~11 km kuzeyine yazılır. */
        private const val TEST_LATITUDE_OFFSET = 0.1

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                SettingsViewModel(
                    settingsRepository = container.settingsRepository,
                    locationRepository = container.locationRepository,
                    earthquakeRepository = container.earthquakeRepository,
                    alertChecker = container.earthquakeAlertChecker,
                    checkScheduler = container.earthquakeCheckScheduler,
                    kitReminderScheduler = container.kitReminderScheduler,
                    accountRepository = container.accountRepository,
                )
            }
        }
    }
}
