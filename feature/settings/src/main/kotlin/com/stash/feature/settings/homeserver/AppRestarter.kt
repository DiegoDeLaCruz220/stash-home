package com.stash.feature.settings.homeserver

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.delay

/** Restarts Stash after a restore, as Settings › Backup does: relaunch, then end this process. */
class AppRestarter @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun restart() {
        delay(1_500)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        if (launch != null) context.startActivity(launch)
        android.os.Process.killProcess(android.os.Process.myPid())
    }
}
