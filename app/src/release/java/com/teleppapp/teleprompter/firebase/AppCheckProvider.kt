package com.teleppapp.teleprompter.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** Bản phát hành: Play Integrity (không có debug token). */
object AppCheckProvider {
    @Suppress("UNUSED_PARAMETER")
    fun factory(context: Context, app: FirebaseApp): AppCheckProviderFactory =
        PlayIntegrityAppCheckProviderFactory.getInstance()
}
