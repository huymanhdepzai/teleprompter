package com.teleppapp.teleprompter.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Mạng đang dùng có ra được internet không (Wi-Fi chưa đăng nhập hay không có mạng ngoài thì tính là không). */
fun Context.hasInternet(): Boolean {
    val cm = getSystemService(ConnectivityManager::class.java) ?: return true
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
