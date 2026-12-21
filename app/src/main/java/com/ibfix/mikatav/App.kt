package com.ibfix.mikatav

import android.app.Application
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.speech.Speaker

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Speaker.init(this)
    }
}
