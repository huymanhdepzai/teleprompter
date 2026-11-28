package com.teleppapp.teleprompter

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import com.teleppapp.teleprompter.firebase.FirebaseStatus

@HiltAndroidApp
class TeleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseStatus.init(this)
    }
}
