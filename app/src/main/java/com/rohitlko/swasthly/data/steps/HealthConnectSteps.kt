package com.rohitlko.swasthly.data.steps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.ext.SdkExtensions
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.Period
import javax.inject.Inject

private const val PLAY_STORE = "com.android.vending"

/** Only a separate app before Android 14. */
private const val HEALTH_CONNECT = "com.google.android.apps.healthdata"
private const val WAIT_MILLIS = 10_000L

/** Reading steps is all the app ever asks for. */
val STEPS_PERMISSIONS = setOf(HealthPermission.getReadPermission(StepsRecord::class))

/** Android's shared place for health data. It adds up phone, watch and apps without counting anything twice. */
class HealthConnectSteps @Inject constructor(@param:ApplicationContext private val context: Context) : StepsSource {

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    override val availability: StepsAvailability
        get() = when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> StepsAvailability.Installed
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                if (hasPlayStore()) StepsAvailability.CanBeInstalled else StepsAvailability.Impossible
            else -> StepsAvailability.Impossible
        }

    override val phoneCounts: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 20

    override suspend fun isAllowed(): Boolean? = orNull {
        client.permissionController.getGrantedPermissions().containsAll(STEPS_PERMISSIONS)
    }

    override suspend fun read(first: LocalDate, last: LocalDate): Map<LocalDate, Int>? = orNull {
        // Times without a time zone: a day is a day where the user is.
        val range = TimeRangeFilter.between(first.atStartOfDay(), last.plusDays(1).atStartOfDay())
        client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), range, Period.ofDays(1)))
            .mapNotNull { day ->
                val steps = day.result[StepsRecord.COUNT_TOTAL]?.takeIf { it > 0 } ?: return@mapNotNull null
                day.startTime.toLocalDate() to steps.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            .toMap()
    }

    /** Health Connect is another app: it can be gone, busy or refuse, each with its own kind of exception. */
    private suspend fun <T : Any> orNull(ask: suspend () -> T): T? = try {
        withTimeoutOrNull(WAIT_MILLIS) { ask() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun hasPlayStore() = try {
        context.packageManager.getApplicationInfo(PLAY_STORE, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}

/** Opens Health Connect in the Play Store. */
fun Context.installHealthConnect() {
    openFirst(
        Intent(Intent.ACTION_VIEW, "market://details?id=$HEALTH_CONNECT&url=healthconnect%3A%2F%2Fonboarding".toUri())
            .setPackage(PLAY_STORE)
            .putExtra("overlay", true)
            .putExtra("callerId", packageName),
        Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$HEALTH_CONNECT".toUri()),
    )
}

/** Opens Health Connect's start page. Android doesn't let an app open its own switches there. */
fun Context.openHealthConnect() = openFirst(
    Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS),
    HealthConnectClient.getHealthConnectManageDataIntent(this),
)

private fun Context.openFirst(vararg intents: Intent) {
    for (intent in intents) {
        try {
            return startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        }
    }
}
