package org.exambrodx

import android.app.Application
import org.exambrodx.crashrecovery.CrashRecoveryManager

class ExambroDXApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticLogStore.install(applicationContext)
        CrashRecoveryManager.install(this)
    }
}
