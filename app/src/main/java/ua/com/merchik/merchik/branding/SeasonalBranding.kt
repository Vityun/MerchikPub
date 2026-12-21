package ua.com.merchik.merchik.branding

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import java.time.Instant
import java.util.concurrent.TimeUnit

object SeasonalBranding {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val boundary = Runnable { refresh() }
    private lateinit var app: Application
    private var period: BrandingPeriod? = null
    private var theme by mutableStateOf(BrandingCalendar.at(Instant.now()).theme)

    @JvmStatic
    fun install(application: Application) {
        app = application
        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                scope.launch { reconcile(force = true) }
            }
        }, IntentFilter(Intent.ACTION_TIME_CHANGED))
        refresh()
    }

    @JvmStatic
    fun refresh() {
        scope.launch { reconcile(force = false) }
    }

    // Resolve at display time: rows and their original placeholder IDs may outlive a season.
    @DrawableRes
    fun image(@DrawableRes original: Int): Int = when (original) {
        R.mipmap.merchik, R.mipmap.merchik_m, R.drawable.merchik ->
            if (theme == BrandingTheme.NEW_YEAR) R.drawable.merchik_new_year else original
        else -> original
    }

    @JvmStatic
    @DrawableRes
    fun notificationIcon(): Int =
        if (BrandingCalendar.at(Instant.now()).theme == BrandingTheme.NEW_YEAR)
            R.drawable.ic_merchik_notification_new_year
        else R.drawable.ic_merchik_notification

    // UI updates run on the main thread. Never recreate an activity with an unfinished report.
    internal fun reconcile(force: Boolean) {
        val now = Instant.now()
        val current = BrandingCalendar.at(now)
        if (!force && current == period) return
        period = current
        if (theme != current.theme) {
            theme = current.theme
            SeasonalLogoDrawable.refreshAll()
        }

        // The handler covers an open screen; the unique worker survives process death and reboot.
        val target = current.nextChange.toEpochMilli()
        val delay = (target - now.toEpochMilli()).coerceAtLeast(1L)
        handler.removeCallbacks(boundary)
        handler.postDelayed(boundary, delay)
        try {
            val work = OneTimeWorkRequestBuilder<BrandingWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(app).enqueueUniqueWork("branding-$target",
                if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, work)
        } catch (error: RuntimeException) {
            Globals.writeToMLOG("ERROR", "SeasonalBranding/schedule", error.toString())
        }
    }
}

@Keep
class BrandingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.Main.immediate) {
        SeasonalBranding.reconcile(force = true)
        Result.success()
    }
}
