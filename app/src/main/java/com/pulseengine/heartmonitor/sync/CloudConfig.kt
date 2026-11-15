package com.pulseengine.heartmonitor.sync

import com.pulseengine.heartmonitor.BuildConfig

object CloudConfig {
    val apiBaseUrl: String = BuildConfig.PULSE_API_BASE_URL.trimEnd('/')
    val accessClientId: String = BuildConfig.PULSE_ACCESS_CLIENT_ID
    val redirectUri: String = "com.pulseengine.heartmonitor:/oauth2redirect"
    val resource: String get() = "$apiBaseUrl/"
}
