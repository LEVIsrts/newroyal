package com.hazemdev.hazemtakl.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hazemdev.hazemtakl.HazemRoyalApplication
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.CheckOutcome
import java.util.concurrent.atomic.AtomicBoolean

class HazemtaklWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!inProcessRunning.compareAndSet(false, true)) {
            return Result.success()
        }

        val container = (applicationContext as HazemRoyalApplication).container
        val prefs = container.preferencesManager

        return try {
            val nowMs = System.currentTimeMillis()
            val lockUntilMs = prefs.getWorkerLockUntilMs()
            if (nowMs < lockUntilMs) {
                return Result.success()
            }

            // 1. Verify automation consent & stored credentials
            val state = container.databaseGateway.getSchedulerState()
            if (!state.autoReserveEnabled) {
                return Result.success()
            }
            if (!container.secureStorage.hasActiveCredentials()) {
                return Result.success()
            }

            // 2. Check if scheduled run is due
            val todayStr = DateUtilsDz.formatIsoDate(DateUtilsDz.todayInAlgiers())
            val nextRun = state.nextScheduledRunDate
            if (!nextRun.isNullOrBlank() && todayStr < nextRun) {
                return Result.success()
            }

            // 3. Check network connectivity
            if (!container.connectivityService.hasNetworkConnection()) {
                return Result.retry()
            }

            // Acquire short 5-minute lock
            prefs.setWorkerLockUntilMs(nowMs + 5L * 60L * 1000L)

            // 4. Run rolling 3-day reservation engine
            val result = container.progresService.checkAndBook3Days(isAutomatic = true)

            // 5. Notify user strictly based on verified server results
            when (result.outcome) {
                CheckOutcome.SUCCESS, CheckOutcome.ALREADY_UP_TO_DATE -> {
                    container.notificationService.showSuccess(
                        lastReservedDate = result.lastReservedDate ?: todayStr,
                        nextScheduledRunDate = result.nextScheduledRunDate ?: todayStr
                    )
                    Result.success()
                }
                CheckOutcome.PARTIAL_SUCCESS -> {
                    container.notificationService.showPartialSuccess(
                        confirmedCount = result.confirmedCount,
                        requestedCount = result.requestedCount
                    )
                    Result.success()
                }
                CheckOutcome.FAILURE -> {
                    container.notificationService.showFailure(
                        result.errorMessage ?: "تعذر تأكيد الحجز على خادم الجامعة."
                    )
                    Result.retry()
                }
            }
        } catch (e: AppException) {
            container.databaseGateway.insertActivityLog(
                ActivityLog(
                    actionType = "auto_check",
                    status = "failure",
                    title = "فشل الفحص التلقائي في الخلفية",
                    details = e.messageAr,
                    createdAt = DateUtilsDz.nowInAlgiersIso()
                )
            )
            container.notificationService.showFailure(e.messageAr)
            if (e.isRetryable) Result.retry() else Result.success()
        } catch (_: Exception) {
            container.notificationService.showFailure("حدث خطأ غير متوقع أثناء الفحص التلقائي.")
            Result.retry()
        } finally {
            prefs.clearWorkerLock()
            inProcessRunning.set(false)
        }
    }

    companion object {
        private val inProcessRunning = AtomicBoolean(false)
    }
}
