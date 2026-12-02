package com.itetsu.ma.core.time

import android.os.SystemClock

fun interface MonotonicClock {
    fun elapsedRealtime(): Long
    fun epochMillis(): Long = System.currentTimeMillis()
}

object AndroidClock : MonotonicClock {
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
}
