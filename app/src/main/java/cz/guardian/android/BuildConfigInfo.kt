package cz.guardian.android

import android.content.Context

/** Verze aplikace bez nutnosti zapínat generování BuildConfig. */
object BuildConfigInfo {
    @Suppress("DEPRECATION")
    fun versionName(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
}
