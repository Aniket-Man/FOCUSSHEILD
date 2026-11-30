package com.example.feature.applimits.engine

import android.content.Context

/**
 * Stores per-app daily UsageStats baselines captured on "Reset Today's Usage", so Android's
 * monotonic daily usage counter does not re-inflate FocusShield's usage after a manual reset.
 */
object UsageBaselineStore {

    private const val PREFS_NAME = "app_limit_usage_baselines"

    private fun key(packageName: String, dateString: String): String = "$dateString|$packageName"

    fun getBaseline(context: Context, packageName: String, dateString: String): Long {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(key(packageName, dateString), 0L)
                .coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        }
    }

    fun setBaseline(context: Context, packageName: String, dateString: String, baselineMillis: Long) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(key(packageName, dateString), baselineMillis.coerceAtLeast(0L))
                .apply()
        } catch (_: Exception) {
        }
    }

    fun effectiveSystemUsage(
        context: Context,
        packageName: String,
        dateString: String,
        rawSystemUsageMillis: Long
    ): Long {
        val baseline = getBaseline(context, packageName, dateString)
        return (rawSystemUsageMillis - baseline).coerceAtLeast(0L)
    }

    fun effectiveUsedMillis(
        context: Context,
        packageName: String,
        dateString: String,
        rawSystemUsageMillis: Long?,
        dbUsedMillis: Long
    ): Long {
        val sys = rawSystemUsageMillis?.let { effectiveSystemUsage(context, packageName, dateString, it) }
        return if (sys != null) maxOf(sys, dbUsedMillis) else dbUsedMillis
    }
}
