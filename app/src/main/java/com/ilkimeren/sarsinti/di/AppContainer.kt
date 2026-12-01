package com.ilkimeren.sarsinti.di

import android.content.Context
import com.ilkimeren.sarsinti.BuildConfig
import com.ilkimeren.sarsinti.data.firebase.AuthSource
import com.ilkimeren.sarsinti.data.firebase.FirestoreCircleSource
import com.ilkimeren.sarsinti.data.firebase.FirestoreFeltReportSource
import com.ilkimeren.sarsinti.data.firebase.FirestoreUserSource
import com.ilkimeren.sarsinti.data.firebase.MessagingTokenSource
import com.ilkimeren.sarsinti.data.local.AssemblyAreaAssets
import com.ilkimeren.sarsinti.data.local.ProvinceAssets
import com.ilkimeren.sarsinti.data.local.SarsintiDatabase
import com.ilkimeren.sarsinti.data.local.SyncPreferences
import com.ilkimeren.sarsinti.data.location.DeviceLocationSource
import com.ilkimeren.sarsinti.data.remote.AfadApi
import com.ilkimeren.sarsinti.data.remote.AfadJson
import com.ilkimeren.sarsinti.data.remote.OverpassApi
import com.ilkimeren.sarsinti.data.repository.AccountRepository
import com.ilkimeren.sarsinti.data.repository.AssemblyAreaRepository
import com.ilkimeren.sarsinti.data.repository.CircleRepository
import com.ilkimeren.sarsinti.data.repository.DataStoreSettingsRepository
import com.ilkimeren.sarsinti.data.repository.DefaultAssemblyAreaRepository
import com.ilkimeren.sarsinti.data.repository.DefaultEarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.DefaultLocationRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeResponder
import com.ilkimeren.sarsinti.data.repository.FeltReportRepository
import com.ilkimeren.sarsinti.data.repository.FirebaseAccountRepository
import com.ilkimeren.sarsinti.data.repository.FirebaseCircleRepository
import com.ilkimeren.sarsinti.data.repository.FirebaseFeltReportRepository
import com.ilkimeren.sarsinti.data.repository.KitRepository
import com.ilkimeren.sarsinti.data.repository.KitStatusProvider
import com.ilkimeren.sarsinti.data.repository.LocationRepository
import com.ilkimeren.sarsinti.data.repository.RoomKitRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.notification.AndroidKitReminderNotifier
import com.ilkimeren.sarsinti.notification.EarthquakeAlertChecker
import com.ilkimeren.sarsinti.notification.EarthquakeNotifier
import com.ilkimeren.sarsinti.notification.KitReminderChecker
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesSelections
import com.ilkimeren.sarsinti.widget.CircleWidgetDataSource
import com.ilkimeren.sarsinti.widget.WidgetDataSource
import com.ilkimeren.sarsinti.worker.EarthquakeCheckScheduler
import com.ilkimeren.sarsinti.worker.KitReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.MediaType.Companion.toMediaType
import com.ilkimeren.sarsinti.data.remote.NetworkDebugLogger
import com.ilkimeren.sarsinti.data.remote.NetworkMonitor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Uygulama genelindeki bağımlılıkların tek kaynağı (manuel DI).
 *
 * Kurallar:
 * - Repository'ler burada **arayüz tipiyle** tanımlanır; somut sınıflar [DefaultAppContainer] içinde kurulur.
 * - ViewModel'ler bağımlılıklarını yapıcı (constructor) üzerinden alır, container'ı doğrudan tanımaz.
 *   Bağlantı ViewModel'in `Factory`'sinde kurulur (bkz. `ui/ViewModelFactory.kt`).
 *
 * Eklenecekler (oturum sırasıyla):
 * - 11: `feltReportRepository`
 * - 12: `circleRepository`
 * - 15: `assemblyAreaRepository`
 */
interface AppContainer {
    /** Ekrandan bağımsız, uygulama boyunca süren işler için (ör. Firebase eşitlemesi). */
    val applicationScope: CoroutineScope
    val accountRepository: AccountRepository
    val feltReportRepository: FeltReportRepository
    val circleRepository: CircleRepository
    val assemblyAreaRepository: AssemblyAreaRepository
    val earthquakeResponder: EarthquakeResponder
    val earthquakeRepository: EarthquakeRepository
    val settingsRepository: SettingsRepository
    val locationRepository: LocationRepository
    val earthquakeNotifier: EarthquakeNotifier
    val earthquakeAlertChecker: EarthquakeAlertChecker
    val earthquakeCheckScheduler: EarthquakeCheckScheduler
    val kitRepository: KitRepository
    val kitReminderNotifier: AndroidKitReminderNotifier
    val kitReminderChecker: KitReminderChecker
    val kitReminderScheduler: KitReminderScheduler
    val kitStatusProvider: KitStatusProvider
    val widgetDataSource: WidgetDataSource

    /** 17g: acil durum widget'ı (112 + Aile Çemberi). */
    val circleWidgetDataSource: CircleWidgetDataSource
    val earthquakesSelections: EarthquakesSelections

    /** 17i: internet bağlantısı geri gelince yenileme için. */
    val networkMonitor: NetworkMonitor
}

class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext = context.applicationContext

    override val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database: SarsintiDatabase by lazy { SarsintiDatabase.create(appContext) }

    /** Tüm uzak servisler (AFAD, Overpass) aynı istemciyi paylaşır. */
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            // 17i: bağlantı yeni gelmişken açılan bir istek (DNS, yönlendirme dahil) dakikalarca takılı
            // kalabiliyordu; tüm çağrı en çok 20 sn sürer, sonra yeniden denenir.
            .callTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                // Servislere kim olduğumuzu söyleriz (OSM için de zorunlu olacak, Oturum 04).
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", AppInfo.USER_AGENT)
                        .build(),
                )
            }
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                    eventListener(NetworkDebugLogger())
                }
            }
            .build()
    }

    private val afadApi: AfadApi by lazy {
        Retrofit.Builder()
            .baseUrl(AfadApi.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(AfadJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AfadApi::class.java)
    }

    /**
     * Overpass (15b): ana sunucu yalnızca User-Agent'ı olan ama tarayıcıya benzemeyen isteklere 406
     * döndürüyor; geniş bir Accept ve Referer de gönderilir.
     */
    private val overpassClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Accept", "*/*")
                        .header("Referer", AppInfo.WEBSITE)
                        .build(),
                )
            }
            .build()
    }

    private fun overpassApi(baseUrl: String): OverpassApi =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(overpassClient)
            .addConverterFactory(AfadJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OverpassApi::class.java)

    override val assemblyAreaRepository: AssemblyAreaRepository by lazy {
        DefaultAssemblyAreaRepository(
            apis = listOf(overpassApi(OverpassApi.BASE_URL), overpassApi(OverpassApi.FALLBACK_BASE_URL)),
            dao = database.assemblyAreaDao(),
            assets = AssemblyAreaAssets(appContext),
        )
    }

    override val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(appContext) }

    override val locationRepository: LocationRepository by lazy {
        DefaultLocationRepository(
            device = DeviceLocationSource(appContext),
            provinceAssets = ProvinceAssets(appContext),
        )
    }

    override val earthquakeRepository: EarthquakeRepository by lazy {
        DefaultEarthquakeRepository(
            api = afadApi,
            dao = database.earthquakeDao(),
            syncPreferences = SyncPreferences(appContext),
        )
    }

    override val earthquakeNotifier: EarthquakeNotifier by lazy { EarthquakeNotifier(appContext) }

    override val earthquakeAlertChecker: EarthquakeAlertChecker by lazy {
        EarthquakeAlertChecker(
            earthquakeRepository = earthquakeRepository,
            settingsRepository = settingsRepository,
            notifiedEventDao = database.notifiedEventDao(),
            notifier = earthquakeNotifier,
        )
    }

    override val earthquakeCheckScheduler: EarthquakeCheckScheduler by lazy { EarthquakeCheckScheduler(appContext) }

    override val kitRepository: KitRepository by lazy { RoomKitRepository(database.kitDao()) }

    override val kitReminderNotifier: AndroidKitReminderNotifier by lazy { AndroidKitReminderNotifier(appContext) }

    override val kitReminderChecker: KitReminderChecker by lazy {
        KitReminderChecker(kitRepository, settingsRepository, kitReminderNotifier)
    }

    override val kitReminderScheduler: KitReminderScheduler by lazy { KitReminderScheduler(appContext) }

    override val kitStatusProvider: KitStatusProvider by lazy { KitStatusProvider(settingsRepository, kitRepository) }

    override val earthquakesSelections: EarthquakesSelections by lazy { EarthquakesSelections() }

    override val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }

    override val widgetDataSource: WidgetDataSource by lazy {
        WidgetDataSource(earthquakeRepository, settingsRepository)
    }

    override val circleWidgetDataSource: CircleWidgetDataSource by lazy { CircleWidgetDataSource(circleRepository) }

    private val authSource by lazy { AuthSource() }

    override val feltReportRepository: FeltReportRepository by lazy {
        FirebaseFeltReportRepository(
            auth = authSource,
            source = FirestoreFeltReportSource(),
            settingsRepository = settingsRepository,
            locationRepository = locationRepository,
        )
    }

    override val circleRepository: CircleRepository by lazy {
        FirebaseCircleRepository(
            auth = authSource,
            source = FirestoreCircleSource(),
            settingsRepository = settingsRepository,
        )
    }

    override val earthquakeResponder: EarthquakeResponder by lazy {
        EarthquakeResponder(earthquakeRepository, feltReportRepository, circleRepository, locationRepository, settingsRepository, applicationScope)
    }

    override val accountRepository: AccountRepository by lazy {
        FirebaseAccountRepository(
            auth = authSource,
            users = FirestoreUserSource(),
            messaging = MessagingTokenSource(),
            settingsRepository = settingsRepository,
        )
    }
}
