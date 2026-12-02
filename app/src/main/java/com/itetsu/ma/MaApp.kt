package com.itetsu.ma

import android.app.Application
import android.content.Context
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.engine.NotificationFactory

class MaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationFactory(this).createChannels()
    }
}

val Context.ma: AppContainer get() = (applicationContext as MaApp).container
