package com.hazemdev.hazemtakl.di

import android.content.Context
import com.hazemdev.hazemtakl.background.SchedulerContract
import com.hazemdev.hazemtakl.background.SchedulerService
import com.hazemdev.hazemtakl.core.database.HazemDatabase
import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.network.ConnectivityService
import com.hazemdev.hazemtakl.core.notifications.NotificationService
import com.hazemdev.hazemtakl.core.security.BiometricHelper
import com.hazemdev.hazemtakl.core.security.PreferencesManager
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.core.security.SecureStorageService
import com.hazemdev.hazemtakl.data.remote.ProgresApiDataSource
import com.hazemdev.hazemtakl.data.remote.ProgresDataSource
import com.hazemdev.hazemtakl.data.repository.ReservationRepository
import com.hazemdev.hazemtakl.data.service.ProgresService

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferencesManager = PreferencesManager(appContext)
    val secureStorage: SecureStorageContract = SecureStorageService(appContext)
    val connectivityService = ConnectivityService(appContext)
    val notificationService = NotificationService(appContext)
    val biometricHelper = BiometricHelper()
    val schedulerService: SchedulerContract = SchedulerService(appContext)

    private val database = HazemDatabase.getInstance(appContext)
    val databaseGateway = LocalDatabaseGateway(database)

    val progresDataSource: ProgresDataSource = ProgresApiDataSource()
    val progresService = ProgresService(
        dataSource = progresDataSource,
        secureStorage = secureStorage,
        database = databaseGateway,
        connectivity = connectivityService
    )
    val reservationRepository = ReservationRepository(
        progresService = progresService,
        database = databaseGateway,
        secureStorage = secureStorage
    )
}
