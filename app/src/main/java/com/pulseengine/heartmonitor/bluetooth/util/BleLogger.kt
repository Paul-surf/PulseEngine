package com.pulseengine.heartmonitor.bluetooth.util

import android.util.Log

object BleLogger {
    private const val TAG = "BleEngine"
    // Gate logs here. In a real production app, this would use BuildConfig.DEBUG
    private const val isEnabled = true

    fun d(message: String) {
        if (isEnabled) Log.d(TAG, message)
    }

    fun i(message: String) {
        if (isEnabled) Log.i(TAG, message)
    }

    fun w(message: String) {
        if (isEnabled) Log.w(TAG, message)
    }

    fun e(message: String, throwable: Throwable? = null) {
        if (isEnabled) {
            if (throwable != null) {
                Log.e(TAG, message, throwable)
            } else {
                Log.e(TAG, message)
            }
        }
    }

    fun v(message: String) {
        if (isEnabled) Log.v(TAG, message)
    }
}
