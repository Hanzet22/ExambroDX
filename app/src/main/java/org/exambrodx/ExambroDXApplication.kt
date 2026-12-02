package org.exambrodx

import android.app.Application

class ExambroDXApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticLogStore.install(applicationContext)
    }
}
